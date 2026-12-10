package tech.kayys.manazir.media.probe;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import tech.kayys.manazir.media.time.MediaTimestamp;

/** FFprobe process adapter for packet and decoded-frame timestamp enumeration. */
public final class FfprobeTimestampEnumerator implements MediaTimestampEnumerator {
    public static final String BACKEND_ID = "ffprobe-timestamps-process";
    private static final int STDERR_LIMIT = 64 * 1024;
    private final String executable;
    private final ObjectMapper mapper;

    public FfprobeTimestampEnumerator() { this("ffprobe", new ObjectMapper()); }
    public FfprobeTimestampEnumerator(String executable) { this(executable, new ObjectMapper()); }
    FfprobeTimestampEnumerator(String executable, ObjectMapper mapper) {
        if (executable == null || executable.isBlank()) throw new IllegalArgumentException("executable must not be blank");
        this.executable = executable;
        this.mapper = java.util.Objects.requireNonNull(mapper, "mapper");
    }

    @Override public String backendId() { return BACKEND_ID; }

    @Override
    public TimestampEnumerationResult enumerate(TimestampEnumerationRequest request) throws MediaProbeException {
        java.util.Objects.requireNonNull(request, "request");
        Path source = localSource(request.source());
        if (!Files.isRegularFile(source) || !Files.isReadable(source)) {
            throw failure(MediaProbeException.Code.INVALID_SOURCE, "Source is not a readable regular file: " + source, null);
        }
        final Process process;
        try {
            process = new ProcessBuilder(command(request, source)).start();
        } catch (IOException exception) {
            throw failure(MediaProbeException.Code.BACKEND_UNAVAILABLE, "Unable to start FFprobe executable '" + executable + "'", exception);
        }
        CompletableFuture<Capture> stdout = captureAsync(process.getInputStream(), request.maxJsonBytes(), process, true);
        CompletableFuture<Capture> stderr = captureAsync(process.getErrorStream(), STDERR_LIMIT, process, false);
        try {
            if (!process.waitFor(timeoutMillis(request.timeout()), TimeUnit.MILLISECONDS)) {
                terminate(process);
                process.waitFor();
                throw failure(MediaProbeException.Code.TIMEOUT, "FFprobe timestamp enumeration exceeded " + request.timeout(), null);
            }
            Capture json = stdout.get();
            Capture errors = stderr.get();
            if (json.truncated()) throw failure(MediaProbeException.Code.RESOURCE_LIMIT,
                    "FFprobe timestamp JSON exceeded maxJsonBytes=" + request.maxJsonBytes(), null);
            String diagnostic = new String(errors.bytes(), StandardCharsets.UTF_8).strip();
            if (process.exitValue() != 0) throw failure(MediaProbeException.Code.PROBE_FAILED,
                    diagnostic.isEmpty() ? "FFprobe exited with code " + process.exitValue() : diagnostic, null);
            return parse(request, json.bytes());
        } catch (InterruptedException exception) {
            terminate(process);
            Thread.currentThread().interrupt();
            throw failure(MediaProbeException.Code.CANCELLED, "FFprobe timestamp enumeration was interrupted", exception);
        } catch (ExecutionException exception) {
            terminate(process);
            throw failure(MediaProbeException.Code.PROBE_FAILED, "Unable to collect FFprobe timestamp output", exception.getCause());
        } finally {
            if (process.isAlive()) terminate(process);
        }
    }

    private List<String> command(TimestampEnumerationRequest request, Path source) {
        List<String> args = new ArrayList<>(List.of(executable, "-v", "error",
                "-select_streams", Integer.toString(request.streamIndex())));
        if (request.recordKind() == TimestampRecordKind.PACKET) {
            args.add("-show_packets");
            args.add("-show_entries");
            args.add("packet=stream_index,pts,dts,duration");
        } else {
            args.add("-show_frames");
            args.add("-show_entries");
            args.add("frame=stream_index,best_effort_timestamp,pkt_dts,pkt_duration,duration");
        }
        args.add("-of"); args.add("json");
        args.add("-i"); args.add(source.toString());
        return List.copyOf(args);
    }

    private TimestampEnumerationResult parse(TimestampEnumerationRequest request, byte[] bytes)
            throws MediaProbeException {
        try {
            JsonNode root = mapper.readTree(bytes);
            String field = request.recordKind() == TimestampRecordKind.PACKET ? "packets" : "frames";
            JsonNode records = root == null ? null : root.path(field);
            if (records == null || !records.isArray()) throw new IOException("FFprobe output has no " + field + " array");
            List<MediaTimestampEntry> entries = new ArrayList<>();
            for (JsonNode node : records) {
                if (!node.isObject()) continue;
                Optional<Long> sourceStreamIndex = integer(node, "stream_index");
                if (sourceStreamIndex.isEmpty()) throw new IOException("timestamp record is missing stream_index");
                if (sourceStreamIndex.get() != request.streamIndex()) continue;
                int streamIndex = request.streamIndex();
                if (entries.size() >= request.maxEntries()) {
                    throw failure(MediaProbeException.Code.RESOURCE_LIMIT, "Timestamp count exceeds maxEntries=" + request.maxEntries(), null);
                }
                Optional<MediaTimestamp> pts;
                Optional<MediaTimestamp> dts;
                Optional<MediaTimestamp> duration;
                if (request.recordKind() == TimestampRecordKind.PACKET) {
                    pts = timestamp(node, "pts", request);
                    dts = timestamp(node, "dts", request);
                    duration = timestamp(node, "duration", request);
                } else {
                    pts = timestamp(node, "best_effort_timestamp", request);
                    dts = timestamp(node, "pkt_dts", request);
                    duration = timestamp(node, "duration", request);
                    if (duration.isEmpty()) duration = timestamp(node, "pkt_duration", request);
                }
                entries.add(new MediaTimestampEntry(streamIndex, entries.size(), request.recordKind(), pts, dts, duration));
            }
            return new TimestampEnumerationResult(request.source(), BACKEND_ID, request.streamIndex(),
                    request.streamTimeBase(), request.recordKind(), entries);
        } catch (IOException | IllegalArgumentException exception) {
            throw failure(MediaProbeException.Code.PROBE_FAILED,
                    "Unable to parse FFprobe timestamp JSON: " + exception.getMessage(), exception);
        }
    }

    private static Optional<MediaTimestamp> timestamp(JsonNode node, String field, TimestampEnumerationRequest request) {
        return integer(node, field).map(value -> new MediaTimestamp(value, request.streamTimeBase()));
    }
    private static Optional<Long> integer(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() || !value.canConvertToLong()
                ? Optional.empty() : Optional.of(value.longValue());
    }
    private static Path localSource(URI uri) throws MediaProbeException {
        if (!"file".equalsIgnoreCase(uri.getScheme())) throw failureStatic(MediaProbeException.Code.INVALID_SOURCE,
                "This FFprobe provider currently accepts file: URIs only", null);
        try { return Path.of(uri).toAbsolutePath().normalize(); }
        catch (RuntimeException exception) { throw failureStatic(MediaProbeException.Code.INVALID_SOURCE, "Invalid local media URI: " + uri, exception); }
    }
    private static CompletableFuture<Capture> captureAsync(InputStream input, long limit, Process process, boolean killOnLimit) {
        CompletableFuture<Capture> future = new CompletableFuture<>();
        Thread.ofVirtual().start(() -> {
            try (input) { future.complete(capture(input, limit, process, killOnLimit)); }
            catch (IOException exception) { future.completeExceptionally(exception); }
        });
        return future;
    }
    private static Capture capture(InputStream input, long limit, Process process, boolean killOnLimit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream((int)Math.min(limit, 8192));
        byte[] buffer = new byte[8192]; long count = 0; boolean truncated = false; int read;
        while ((read = input.read(buffer)) != -1) {
            int keep = (int)Math.min(read, Math.max(0, limit - count));
            if (keep > 0) { output.write(buffer, 0, keep); count += keep; }
            if (keep < read) { truncated = true; if (killOnLimit) { terminate(process); break; } }
        }
        return new Capture(output.toByteArray(), truncated);
    }
    private static void terminate(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }
    private static long timeoutMillis(Duration timeout) {
        try { return Math.max(1, timeout.toMillis()); }
        catch (ArithmeticException exception) { return Long.MAX_VALUE; }
    }
    private MediaProbeException failure(MediaProbeException.Code code, String message, Throwable cause) {
        return cause == null ? new MediaProbeException(code, Optional.of(BACKEND_ID), message)
                : new MediaProbeException(code, Optional.of(BACKEND_ID), message, cause);
    }
    private static MediaProbeException failureStatic(MediaProbeException.Code code, String message, Throwable cause) {
        return cause == null ? new MediaProbeException(code, Optional.of(BACKEND_ID), message)
                : new MediaProbeException(code, Optional.of(BACKEND_ID), message, cause);
    }
    private record Capture(byte[] bytes, boolean truncated) {}
}

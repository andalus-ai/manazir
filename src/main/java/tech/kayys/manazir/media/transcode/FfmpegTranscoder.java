package tech.kayys.manazir.media.transcode;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import tech.kayys.manazir.media.probe.FfprobeMediaProbe;
import tech.kayys.manazir.media.probe.MediaProbe;
import tech.kayys.manazir.media.probe.MediaProbeException;
import tech.kayys.manazir.media.probe.MediaProbeRequest;
import tech.kayys.manazir.media.probe.MediaProbeResult;
import tech.kayys.manazir.media.probe.MediaStreamType;

/** Bounded FFmpeg process adapter; it is not an OS sandbox for untrusted media. */
public final class FfmpegTranscoder implements Transcoder {
    public static final String BACKEND_ID = "ffmpeg-transcode-process";
    private static final int DIAGNOSTIC_LIMIT = 64 * 1024;
    private final String executable;
    private final MediaProbe probe;

    public FfmpegTranscoder() { this("ffmpeg", new FfprobeMediaProbe()); }
    public FfmpegTranscoder(String executable, MediaProbe probe) {
        if (executable == null || executable.isBlank()) throw new IllegalArgumentException("executable must not be blank");
        this.executable = executable;
        this.probe = java.util.Objects.requireNonNull(probe, "probe");
    }
    @Override public String backendId() { return BACKEND_ID; }

    @Override
    public TranscodeResult transcode(TranscodeRequest request, CancellationToken cancellation,
                                     TranscodeProgressListener listener) throws TranscodeException {
        java.util.Objects.requireNonNull(request, "request");
        java.util.Objects.requireNonNull(cancellation, "cancellation");
        java.util.Objects.requireNonNull(listener, "listener");
        Path source = localPath(request.source());
        if (!Files.isRegularFile(source) || !Files.isReadable(source)) {
            throw failure(TranscodeException.Code.INVALID_SOURCE, "Source is not a readable regular file: " + source, null);
        }
        Path destination = request.output();
        Path parent = destination.getParent();
        if (parent == null || !Files.isDirectory(parent) || !Files.isWritable(parent)) {
            throw failure(TranscodeException.Code.INVALID_DESTINATION, "Output parent must be an existing writable directory", null);
        }
        if (Files.exists(destination)) throw failure(TranscodeException.Code.INVALID_DESTINATION,
                "Refusing to overwrite existing output: " + destination, null);
        Path temporary;
        try { temporary = Files.createTempFile(parent, ".manazir-transcode-", request.container().extension()); }
        catch (IOException exception) { throw failure(TranscodeException.Code.INVALID_DESTINATION, "Unable to create temporary output", exception); }
        long started = System.nanoTime();
        try {
            execute(request, source, temporary, cancellation, listener);
            long bytes = Files.size(temporary);
            if (bytes <= 0) throw failure(TranscodeException.Code.TRANSCODE_FAILED, "FFmpeg produced an empty output", null);
            if (bytes > request.maxOutputBytes()) throw failure(TranscodeException.Code.RESOURCE_LIMIT,
                    "Output exceeds maxOutputBytes=" + request.maxOutputBytes(), null);
            MediaProbeResult verified;
            try { verified = probe.probe(new MediaProbeRequest(temporary.toUri(), Optional.empty(),
                    Duration.ofSeconds(30), 16L * 1024 * 1024)); }
            catch (MediaProbeException exception) {
                throw failure(TranscodeException.Code.OUTPUT_INVALID, "Unable to probe transcoded output: " + exception.getMessage(), exception);
            }
            boolean videoPresent = verified.streams().stream().anyMatch(stream -> stream.type() == MediaStreamType.VIDEO);
            if (!videoPresent) throw failure(TranscodeException.Code.OUTPUT_INVALID, "Transcoded output has no video stream", null);
            if (request.audioStreamIndex().isPresent()) {
                boolean audioPresent = verified.streams().stream().anyMatch(stream -> stream.type() == MediaStreamType.AUDIO);
                if (!audioPresent) throw failure(TranscodeException.Code.OUTPUT_INVALID, "Requested audio stream is missing from output", null);
            }
            Files.move(temporary, destination);
            return new TranscodeResult(destination, bytes, Duration.ofNanos(System.nanoTime() - started), BACKEND_ID, verified);
        } catch (IOException exception) {
            throw failure(TranscodeException.Code.TRANSCODE_FAILED, "Unable to validate or commit transcode output", exception);
        } finally {
            try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
        }
    }

    private void execute(TranscodeRequest request, Path source, Path output,
                         CancellationToken cancellation, TranscodeProgressListener listener) throws TranscodeException {
        final Process process;
        try { process = new ProcessBuilder(command(request, source, output)).start(); }
        catch (IOException exception) { throw failure(TranscodeException.Code.BACKEND_UNAVAILABLE,
                "Unable to start FFmpeg executable '" + executable + "'", exception); }
        CompletableFuture<String> diagnostics = captureDiagnostics(process.getErrorStream(), process);
        long deadline = deadlineNanos(request.timeout());
        try (BufferedReader progress = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            OptionalLong frame = OptionalLong.empty();
            OptionalLong outTime = OptionalLong.empty();
            TranscodeProgress.OptionalDoubleValue speed = TranscodeProgress.OptionalDoubleValue.empty();
            String line;
            while (process.isAlive() || progress.ready()) {
                if (cancellation.isCancellationRequested()) {
                    terminate(process);
                    throw failure(TranscodeException.Code.CANCELLED, "Transcode cancellation requested", null);
                }
                if (System.nanoTime() >= deadline) {
                    terminate(process);
                    throw failure(TranscodeException.Code.TIMEOUT, "FFmpeg transcode exceeded " + request.timeout(), null);
                }
                if (!progress.ready()) { Thread.sleep(20); continue; }
                line = progress.readLine();
                if (line == null) break;
                int split = line.indexOf('=');
                if (split <= 0) continue;
                String key = line.substring(0, split);
                String value = line.substring(split + 1).strip();
                try {
                    switch (key) {
                        case "frame" -> frame = OptionalLong.of(Long.parseLong(value));
                        case "out_time_us", "out_time_ms" -> outTime = OptionalLong.of(Long.parseLong(value));
                        case "speed" -> {
                            String numeric = value.endsWith("x") ? value.substring(0, value.length() - 1) : value;
                            double parsed = Double.parseDouble(numeric);
                            if (Double.isFinite(parsed) && parsed >= 0) speed = new TranscodeProgress.OptionalDoubleValue(true, parsed);
                        }
                        case "progress" -> {
                            listener.onProgress(new TranscodeProgress(frame, outTime, speed, value));
                            if (value.equals("end")) { frame = OptionalLong.empty(); outTime = OptionalLong.empty(); speed = TranscodeProgress.OptionalDoubleValue.empty(); }
                        }
                        default -> { }
                    }
                } catch (NumberFormatException ignored) { /* Ignore malformed optional progress fields. */ }
            }
            if (!process.waitFor(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                terminate(process);
                throw failure(TranscodeException.Code.TIMEOUT, "FFmpeg transcode exceeded " + request.timeout(), null);
            }
            String diagnostic = diagnostics.get();
            if (process.exitValue() != 0) throw failure(TranscodeException.Code.TRANSCODE_FAILED,
                    "FFmpeg exited with code " + process.exitValue() + (diagnostic.isBlank() ? "" : ": " + diagnostic), null);
        } catch (InterruptedException exception) {
            terminate(process);
            Thread.currentThread().interrupt();
            throw failure(TranscodeException.Code.CANCELLED, "Transcode interrupted", exception);
        } catch (ExecutionException exception) {
            terminate(process);
            throw failure(TranscodeException.Code.TRANSCODE_FAILED, "Unable to collect FFmpeg diagnostics", exception.getCause());
        } catch (IOException exception) {
            terminate(process);
            throw failure(TranscodeException.Code.TRANSCODE_FAILED, "Unable to read FFmpeg progress", exception);
        } finally {
            if (process.isAlive()) terminate(process);
        }
    }

    private List<String> command(TranscodeRequest request, Path source, Path output) {
        List<String> args = new ArrayList<>(List.of(executable, "-nostdin", "-hide_banner", "-y",
                "-i", source.toString(), "-map", "0:" + request.videoStreamIndex()));
        request.audioStreamIndex().ifPresent(index -> args.addAll(List.of("-map", "0:" + index)));
        args.addAll(List.of("-c:v", request.videoCodec().ffmpegEncoder(),
                "-crf", Integer.toString(request.quality())));
        if (request.videoCodec() == VideoCodec.H264 || request.videoCodec() == VideoCodec.HEVC) {
            args.addAll(List.of("-preset", request.preset().name().toLowerCase(java.util.Locale.ROOT)));
        } else {
            int cpuUsed = switch (request.preset()) {
                case VERYFAST -> 8; case FAST -> 6; case MEDIUM -> 4; case SLOW -> 2;
            };
            args.addAll(List.of("-cpu-used", Integer.toString(cpuUsed)));
        }
        if (!request.filterGraph().isEmpty()) args.addAll(List.of("-vf", request.filterGraph().toFfmpegExpression()));
        if (request.audioCodec().isPresent()) args.addAll(List.of("-c:a", request.audioCodec().orElseThrow().ffmpegEncoder()));
        else args.add("-an");
        args.addAll(List.of("-sn", "-dn", "-max_muxing_queue_size", "1024",
                "-progress", "pipe:1", "-nostats", "-fs", Long.toString(request.maxOutputBytes()),
                "-f", request.container().muxer(), output.toString()));
        return List.copyOf(args);
    }

    private static CompletableFuture<String> captureDiagnostics(InputStream input, Process process) {
        return CompletableFuture.supplyAsync(() -> {
            try (input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (output.size() + read > DIAGNOSTIC_LIMIT) {
                        terminate(process);
                        throw new IOException("FFmpeg diagnostics exceeded " + DIAGNOSTIC_LIMIT + " bytes");
                    }
                    output.write(buffer, 0, read);
                }
                return output.toString(StandardCharsets.UTF_8).strip();
            } catch (IOException exception) { throw new java.util.concurrent.CompletionException(exception); }
        });
    }

    private static Path localPath(URI uri) throws TranscodeException {
        if (!"file".equalsIgnoreCase(uri.getScheme())) throw failure(TranscodeException.Code.INVALID_SOURCE, "Only file: URIs are supported by this provider", null);
        try { return Path.of(uri).toAbsolutePath().normalize(); }
        catch (RuntimeException exception) { throw failure(TranscodeException.Code.INVALID_SOURCE, "Invalid local source URI: " + uri, exception); }
    }
    private static long deadlineNanos(Duration timeout) {
        long now = System.nanoTime();
        try { return Math.addExact(now, timeout.toNanos()); }
        catch (ArithmeticException exception) { return Long.MAX_VALUE; }
    }
    private static void terminate(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }
    private static TranscodeException failure(TranscodeException.Code code, String message, Throwable cause) {
        return cause == null ? new TranscodeException(code, Optional.of(BACKEND_ID), message)
                : new TranscodeException(code, Optional.of(BACKEND_ID), message, cause);
    }
}

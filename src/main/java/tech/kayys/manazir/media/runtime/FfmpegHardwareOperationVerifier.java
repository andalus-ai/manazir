package tech.kayys.manazir.media.runtime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * Executes a small, bounded encode through an explicitly selected hardware encoder.
 * Only allowlisted method/codec pairs are accepted; no caller-supplied FFmpeg arguments,
 * filter graphs, input paths, or output paths are interpolated.
 */
public final class FfmpegHardwareOperationVerifier {
    private static final int DIAGNOSTIC_LIMIT = 64 * 1024;
    private final String executable;

    public FfmpegHardwareOperationVerifier() { this("ffmpeg"); }

    public FfmpegHardwareOperationVerifier(String executable) {
        if (executable == null || executable.isBlank()) throw new IllegalArgumentException("executable must not be blank");
        this.executable = executable;
    }

    public HardwareOperationReport verify(HardwareEncodeRequest request) {
        java.util.Objects.requireNonNull(request, "request");
        List<String> command = command(request);
        long started = System.nanoTime();
        final Process process;
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
        } catch (IOException exception) {
            return report(request, HardwareOperationReport.Status.EXECUTABLE_UNAVAILABLE, -1, started,
                    exception.getMessage());
        }

        CompletableFuture<Capture> capture = CompletableFuture.supplyAsync(() -> {
            try (InputStream input = process.getInputStream()) {
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > DIAGNOSTIC_LIMIT) {
                        terminate(process);
                        throw new IOException("FFmpeg diagnostic output exceeded " + DIAGNOSTIC_LIMIT + " bytes");
                    }
                    output.write(buffer, 0, count);
                }
                return new Capture(output.toByteArray());
            } catch (IOException exception) {
                throw new java.util.concurrent.CompletionException(exception);
            }
        });

        try {
            if (!process.waitFor(request.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
                terminate(process);
                process.waitFor();
                return report(request, HardwareOperationReport.Status.TIMEOUT, -1, started,
                        "FFmpeg hardware encode exceeded " + request.timeout());
            }
            Capture result = capture.get();
            int exit = process.exitValue();
            String diagnostic = new String(result.bytes(), StandardCharsets.UTF_8).strip();
            return report(request, exit == 0 ? HardwareOperationReport.Status.SUCCEEDED
                    : HardwareOperationReport.Status.INITIALIZATION_OR_OPERATION_FAILED, exit, started, diagnostic);
        } catch (InterruptedException exception) {
            terminate(process);
            Thread.currentThread().interrupt();
            return report(request, HardwareOperationReport.Status.INTERRUPTED, -1, started,
                    "Hardware verification was interrupted");
        } catch (ExecutionException exception) {
            terminate(process);
            Throwable cause = exception.getCause();
            String message = cause == null ? "Unable to capture FFmpeg diagnostics" : cause.getMessage();
            HardwareOperationReport.Status status = message != null && message.contains("exceeded " + DIAGNOSTIC_LIMIT)
                    ? HardwareOperationReport.Status.DIAGNOSTIC_LIMIT
                    : HardwareOperationReport.Status.INITIALIZATION_OR_OPERATION_FAILED;
            return report(request, status, -1, started, message);
        } finally {
            if (process.isAlive()) terminate(process);
        }
    }

    private List<String> command(HardwareEncodeRequest request) {
        List<String> args = new ArrayList<>(List.of(executable, "-nostdin", "-hide_banner", "-loglevel", "error",
                "-nostats", "-y"));
        String encoder;
        if (request.method() == HardwareEncodeRequest.Method.VAAPI) {
            encoder = "h264_vaapi";
            args.addAll(List.of("-init_hw_device", "vaapi=va:" + request.device().orElseThrow(),
                    "-filter_hw_device", "va"));
        } else {
            encoder = "h264_nvenc";
            args.addAll(List.of("-init_hw_device", "cuda=cuda"));
        }
        args.addAll(List.of("-f", "lavfi", "-i",
                "testsrc2=size=" + request.width() + "x" + request.height() + ":rate=1",
                "-frames:v", Integer.toString(request.frames())));
        if (request.method() == HardwareEncodeRequest.Method.VAAPI) {
            args.addAll(List.of("-vf", "format=nv12,hwupload"));
        }
        args.addAll(List.of("-an", "-sn", "-dn", "-c:v", encoder, "-f", "null", "-"));
        return List.copyOf(args);
    }

    private static HardwareOperationReport report(HardwareEncodeRequest request,
            HardwareOperationReport.Status status, int exit, long started, String diagnostic) {
        return new HardwareOperationReport(request.method(), request.codec(), status, exit,
                Duration.ofNanos(Math.max(0, System.nanoTime() - started)), diagnostic);
    }

    private static void terminate(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    private record Capture(byte[] bytes) { }
}

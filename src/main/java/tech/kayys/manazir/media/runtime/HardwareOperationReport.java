package tech.kayys.manazir.media.runtime;

import java.time.Duration;
import java.util.Objects;

/** Result of an actual FFmpeg hardware encode smoke test; never inferred from inventory. */
public record HardwareOperationReport(
        HardwareEncodeRequest.Method method,
        HardwareEncodeRequest.Codec codec,
        Status status,
        int exitCode,
        Duration elapsed,
        String diagnostic) {

    public enum Status {
        SUCCEEDED,
        EXECUTABLE_UNAVAILABLE,
        INITIALIZATION_OR_OPERATION_FAILED,
        TIMEOUT,
        DIAGNOSTIC_LIMIT,
        INTERRUPTED
    }

    public HardwareOperationReport {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(codec, "codec");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(elapsed, "elapsed");
        diagnostic = diagnostic == null ? "" : diagnostic;
    }

    public boolean operationVerified() { return status == Status.SUCCEEDED; }
}

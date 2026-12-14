package tech.kayys.manazir.media.transcode;

import java.util.Objects;
import java.util.Optional;

public final class TranscodeException extends Exception {
    private final Code code;
    private final Optional<String> backendId;
    public TranscodeException(Code code, Optional<String> backendId, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
        this.backendId = Objects.requireNonNull(backendId, "backendId");
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message must not be blank");
    }
    public TranscodeException(Code code, Optional<String> backendId, String message, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code");
        this.backendId = Objects.requireNonNull(backendId, "backendId");
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message must not be blank");
    }
    public Code code() { return code; }
    public Optional<String> backendId() { return backendId; }
    public enum Code { INVALID_SOURCE, INVALID_DESTINATION, BACKEND_UNAVAILABLE, TIMEOUT, CANCELLED, RESOURCE_LIMIT, TRANSCODE_FAILED, OUTPUT_INVALID }
}

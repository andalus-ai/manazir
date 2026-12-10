package tech.kayys.manazir.media.probe;

import java.util.Objects;
import java.util.Optional;

/** Structured failure from packet/frame timestamp enumeration. */
public final class MediaTimestampEnumerationException extends Exception {
    private final Code code;
    private final Optional<String> backendId;

    public MediaTimestampEnumerationException(Code code, Optional<String> backendId, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
        this.backendId = Objects.requireNonNull(backendId, "backendId");
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message must not be blank");
        backendId.ifPresent(id -> { if (id.isBlank()) throw new IllegalArgumentException("backendId must not be blank"); });
    }

    public MediaTimestampEnumerationException(Code code, Optional<String> backendId, String message, Throwable cause) {
        super(message, cause);
        this.code = Objects.requireNonNull(code, "code");
        this.backendId = Objects.requireNonNull(backendId, "backendId");
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message must not be blank");
        backendId.ifPresent(id -> { if (id.isBlank()) throw new IllegalArgumentException("backendId must not be blank"); });
    }

    public Code code() { return code; }
    public Optional<String> backendId() { return backendId; }

    public enum Code {
        INVALID_SOURCE, STREAM_NOT_FOUND, UNSUPPORTED_KIND, TIMEOUT,
        RESOURCE_LIMIT, BACKEND_UNAVAILABLE, CANCELLED, ENUMERATION_FAILED
    }
}

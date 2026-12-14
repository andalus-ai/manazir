package tech.kayys.manazir.media.operation;

/** Checked signal raised when a cooperative media operation observes cancellation. */
public final class MediaCancellationException extends Exception {
    public MediaCancellationException(String message) {
        super(requireMessage(message));
    }

    private static String requireMessage(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
        return message;
    }
}

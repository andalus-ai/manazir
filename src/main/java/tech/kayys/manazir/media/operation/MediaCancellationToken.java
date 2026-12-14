package tech.kayys.manazir.media.operation;

/**
 * Cooperative cancellation signal shared by media operations.
 *
 * <p>Cancellation is monotonic: once requested it cannot be reset. Providers
 * must still enforce their own timeout and resource limits; a token is an
 * additional caller-controlled stop signal, not a replacement for them.</p>
 */
@FunctionalInterface
public interface MediaCancellationToken {
    MediaCancellationToken NONE = () -> false;

    /** Returns whether cancellation has been requested. */
    boolean isCancellationRequested();

    /** Throws when cancellation has been requested. */
    default void throwIfCancellationRequested() throws MediaCancellationException {
        if (isCancellationRequested()) {
            throw new MediaCancellationException("Media operation cancellation was requested");
        }
    }
}

package tech.kayys.manazir.media.operation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Thread-safe owner of a {@link MediaCancellationToken}.
 *
 * <p>Listeners are useful for promptly terminating child processes. A listener
 * registered after cancellation runs immediately. Listener failures do not
 * prevent other listeners from being notified.</p>
 */
public final class MediaCancellationSource implements AutoCloseable {
    private final Object lock = new Object();
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean cancellationRequested;
    private String reason;

    private final MediaCancellationToken token = this::isCancellationRequested;

    public MediaCancellationToken token() {
        return token;
    }

    public boolean isCancellationRequested() {
        synchronized (lock) {
            return cancellationRequested;
        }
    }

    public Optional<String> reason() {
        synchronized (lock) {
            return Optional.ofNullable(reason);
        }
    }

    /**
     * Requests cancellation once and notifies registered listeners.
     *
     * @return true only for the call that first requested cancellation
     */
    public boolean cancel(String reason) {
        if (reason != null && reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank when present");
        }
        List<Runnable> notify;
        synchronized (lock) {
            if (cancellationRequested) {
                return false;
            }
            cancellationRequested = true;
            this.reason = reason;
            notify = List.copyOf(listeners);
            listeners.clear();
        }
        notify.forEach(MediaCancellationSource::notifyListener);
        return true;
    }

    public boolean cancel() {
        return cancel(null);
    }

    /**
     * Registers a cancellation listener. The returned handle unregisters it
     * when closed. If already cancelled, the listener runs before this method
     * returns and the returned handle is a no-op.
     */
    public AutoCloseable onCancellation(Runnable listener) {
        Objects.requireNonNull(listener, "listener");
        synchronized (lock) {
            if (!cancellationRequested) {
                listeners.add(listener);
                return () -> {
                    synchronized (lock) {
                        listeners.remove(listener);
                    }
                };
            }
        }
        notifyListener(listener);
        return () -> { };
    }

    @Override
    public void close() {
        cancel();
    }

    private static void notifyListener(Runnable listener) {
        try {
            listener.run();
        } catch (RuntimeException ignored) {
            // One faulty listener must not prevent process/resource cleanup by others.
        }
    }
}

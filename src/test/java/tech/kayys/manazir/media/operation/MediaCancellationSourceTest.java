package tech.kayys.manazir.media.operation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class MediaCancellationSourceTest {
    @Test
    void tokenIsNotCancelledUntilFirstRequest() throws Exception {
        try (MediaCancellationSource source = new MediaCancellationSource()) {
            assertFalse(source.token().isCancellationRequested());
            source.token().throwIfCancellationRequested();
            assertTrue(source.cancel("user requested stop"));
            assertTrue(source.token().isCancellationRequested());
            assertEquals("user requested stop", source.reason().orElseThrow());
            assertThrows(MediaCancellationException.class,
                    source.token()::throwIfCancellationRequested);
            assertFalse(source.cancel("later reason"));
            assertEquals("user requested stop", source.reason().orElseThrow());
        }
    }

    @Test
    void listenersRunOnceAndCanBeUnregistered() throws Exception {
        try (MediaCancellationSource source = new MediaCancellationSource()) {
            AtomicInteger invoked = new AtomicInteger();
            source.onCancellation(invoked::incrementAndGet);
            AutoCloseable registration = source.onCancellation(() -> invoked.addAndGet(100));
            registration.close();

            assertTrue(source.cancel());
            assertFalse(source.cancel());
            assertEquals(1, invoked.get());
        }
    }

    @Test
    void listenerRegisteredAfterCancellationRunsImmediately() {
        MediaCancellationSource source = new MediaCancellationSource();
        source.cancel();
        AtomicInteger invoked = new AtomicInteger();

        source.onCancellation(invoked::incrementAndGet);

        assertEquals(1, invoked.get());
    }

    @Test
    void failingListenerDoesNotPreventOtherListeners() {
        MediaCancellationSource source = new MediaCancellationSource();
        AtomicInteger invoked = new AtomicInteger();
        source.onCancellation(() -> { throw new IllegalStateException("listener failure"); });
        source.onCancellation(invoked::incrementAndGet);

        source.cancel();

        assertEquals(1, invoked.get());
    }

    @Test
    void noneTokenNeverCancels() throws Exception {
        assertFalse(MediaCancellationToken.NONE.isCancellationRequested());
        MediaCancellationToken.NONE.throwIfCancellationRequested();
    }
}

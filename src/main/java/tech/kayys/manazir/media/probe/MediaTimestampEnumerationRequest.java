package tech.kayys.manazir.media.probe;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

/** Bounded request to enumerate packet or decoded-frame timestamps for one stream. */
public record MediaTimestampEnumerationRequest(
        URI source,
        int streamIndex,
        MediaTimestampKind kind,
        Duration timeout,
        int maxEntries,
        long maxOutputBytes) {

    public MediaTimestampEnumerationRequest {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(timeout, "timeout");
        if (!source.isAbsolute()) throw new IllegalArgumentException("source URI must be absolute");
        if (streamIndex < 0) throw new IllegalArgumentException("streamIndex must not be negative");
        if (timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("timeout must be positive");
        if (maxEntries <= 0 || maxEntries > 1_000_000) {
            throw new IllegalArgumentException("maxEntries must be between 1 and 1,000,000");
        }
        if (maxOutputBytes <= 0) throw new IllegalArgumentException("maxOutputBytes must be positive");
    }
}

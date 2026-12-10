package tech.kayys.manazir.media.probe;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import tech.kayys.manazir.media.time.RationalTimeBase;

/** Bounded timestamp enumeration for one known stream and its probed time base. */
public record TimestampEnumerationRequest(URI source, int streamIndex, RationalTimeBase streamTimeBase,
        TimestampRecordKind recordKind, int maxEntries, Duration timeout, long maxJsonBytes) {
    public static final int MAX_ENTRIES_LIMIT = 100_000;
    public static final long MAX_JSON_BYTES_LIMIT = 64L * 1024 * 1024;
    public TimestampEnumerationRequest {
        Objects.requireNonNull(source, "source"); Objects.requireNonNull(streamTimeBase, "streamTimeBase");
        Objects.requireNonNull(recordKind, "recordKind"); Objects.requireNonNull(timeout, "timeout");
        if (!source.isAbsolute()) throw new IllegalArgumentException("source URI must be absolute");
        if (streamIndex < 0) throw new IllegalArgumentException("streamIndex must not be negative");
        if (maxEntries <= 0 || maxEntries > MAX_ENTRIES_LIMIT) throw new IllegalArgumentException("maxEntries must be between 1 and " + MAX_ENTRIES_LIMIT);
        if (timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("timeout must be positive");
        if (maxJsonBytes <= 0 || maxJsonBytes > MAX_JSON_BYTES_LIMIT) throw new IllegalArgumentException("maxJsonBytes must be between 1 and " + MAX_JSON_BYTES_LIMIT);
    }
    public static TimestampEnumerationRequest defaults(URI source, int streamIndex, RationalTimeBase timeBase, TimestampRecordKind kind) {
        return new TimestampEnumerationRequest(source, streamIndex, timeBase, kind, 50_000, Duration.ofSeconds(30), 32L * 1024 * 1024);
    }
}

package tech.kayys.manazir.media.probe;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import tech.kayys.manazir.media.time.RationalTimeBase;

/** Bounded request for one stream; time base must come from that stream's metadata probe. */
public record MediaTimestampEnumerationRequest(
        URI source, int streamIndex, MediaTimestampKind kind, RationalTimeBase timeBase,
        Duration timeout, int maxEntries, long maxOutputBytes) {
    public static final int MAX_ENTRIES = 100_000;
    public static final long MAX_OUTPUT_BYTES = 64L * 1024 * 1024;

    public MediaTimestampEnumerationRequest {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(timeBase, "timeBase");
        Objects.requireNonNull(timeout, "timeout");
        if (!source.isAbsolute()) throw new IllegalArgumentException("source URI must be absolute");
        if (streamIndex < 0) throw new IllegalArgumentException("streamIndex must not be negative");
        if (timeout.isZero() || timeout.isNegative()) throw new IllegalArgumentException("timeout must be positive");
        if (maxEntries <= 0 || maxEntries > MAX_ENTRIES) throw new IllegalArgumentException("maxEntries must be between 1 and " + MAX_ENTRIES);
        if (maxOutputBytes <= 0 || maxOutputBytes > MAX_OUTPUT_BYTES) throw new IllegalArgumentException("maxOutputBytes must be between 1 and " + MAX_OUTPUT_BYTES);
    }

    public static MediaTimestampEnumerationRequest defaults(
            URI source, int streamIndex, MediaTimestampKind kind, RationalTimeBase timeBase) {
        return new MediaTimestampEnumerationRequest(source, streamIndex, kind, timeBase,
                Duration.ofSeconds(30), 50_000, 32L * 1024 * 1024);
    }
}

package tech.kayys.manazir.media.probe;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import tech.kayys.manazir.media.time.RationalTimeBase;

/** Complete, ordered timestamp enumeration for one stream. */
public record MediaTimestampEnumerationResult(
        URI source,
        String backendId,
        int streamIndex,
        MediaTimestampKind kind,
        RationalTimeBase timeBase,
        List<MediaTimestampEntry> entries) {

    public MediaTimestampEnumerationResult {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(backendId, "backendId");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(timeBase, "timeBase");
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        if (!source.isAbsolute()) throw new IllegalArgumentException("source URI must be absolute");
        if (backendId.isBlank()) throw new IllegalArgumentException("backendId must not be blank");
        if (streamIndex < 0) throw new IllegalArgumentException("streamIndex must not be negative");
        long expectedOrdinal = 0;
        for (MediaTimestampEntry entry : entries) {
            if (entry.ordinal() != expectedOrdinal) {
                throw new IllegalArgumentException("entries must have contiguous zero-based ordinals; expected " + expectedOrdinal);
            }
            expectedOrdinal++;
            entry.presentationTimestamp().ifPresent(value -> requireTimeBase(timeBase, value.timeBase()));
            entry.decodeTimestamp().ifPresent(value -> requireTimeBase(timeBase, value.timeBase()));
            entry.duration().ifPresent(value -> requireTimeBase(timeBase, value.timeBase()));
        }
    }

    private static void requireTimeBase(RationalTimeBase expected, RationalTimeBase candidate) {
        if (!expected.equals(candidate)) throw new IllegalArgumentException("all timestamps must use the result stream time base");
    }
}

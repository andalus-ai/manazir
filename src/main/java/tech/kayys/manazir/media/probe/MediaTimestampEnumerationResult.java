package tech.kayys.manazir.media.probe;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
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
        Set<Long> ordinals = new HashSet<>();
        long previous = -1;
        for (MediaTimestampEntry entry : entries) {
            if (!ordinals.add(entry.ordinal())) throw new IllegalArgumentException("duplicate timestamp ordinal: " + entry.ordinal());
            if (entry.ordinal() <= previous) throw new IllegalArgumentException("entries must be ordered by increasing ordinal");
            previous = entry.ordinal();
            entry.presentationTimestamp().ifPresent(value -> requireTimeBase(timeBase, value.timeBase()));
            entry.decodeTimestamp().ifPresent(value -> requireTimeBase(timeBase, value.timeBase()));
            entry.duration().ifPresent(value -> requireTimeBase(timeBase, value.timeBase()));
        }
    }

    private static void requireTimeBase(RationalTimeBase expected, RationalTimeBase candidate) {
        if (!expected.equals(candidate)) throw new IllegalArgumentException("all timestamps must use the result stream time base");
    }
}

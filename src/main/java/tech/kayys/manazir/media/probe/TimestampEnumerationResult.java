package tech.kayys.manazir.media.probe;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import tech.kayys.manazir.media.time.RationalTimeBase;

/** Immutable timestamp observations in source order; no frame-rate interpolation is performed. */
public record TimestampEnumerationResult(URI source, String backendId, int streamIndex,
        RationalTimeBase streamTimeBase, TimestampRecordKind recordKind, List<MediaTimestampEntry> entries) {
    public TimestampEnumerationResult {
        Objects.requireNonNull(source, "source"); Objects.requireNonNull(backendId, "backendId");
        Objects.requireNonNull(streamTimeBase, "streamTimeBase"); Objects.requireNonNull(recordKind, "recordKind");
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        if (!source.isAbsolute() || backendId.isBlank() || streamIndex < 0) throw new IllegalArgumentException("invalid source, backend or stream index");
        for (int i = 0; i < entries.size(); i++) {
            MediaTimestampEntry e = entries.get(i);
            if (e.streamIndex() != streamIndex || e.ordinal() != i || e.recordKind() != recordKind) throw new IllegalArgumentException("entries must match result stream, kind and contiguous source-order ordinals");
            if (e.presentationTimestamp().filter(t -> !t.timeBase().equals(streamTimeBase)).isPresent()
                    || e.decodeTimestamp().filter(t -> !t.timeBase().equals(streamTimeBase)).isPresent()
                    || e.duration().filter(t -> !t.timeBase().equals(streamTimeBase)).isPresent()) throw new IllegalArgumentException("entry timestamp time base mismatch");
        }
    }
}

package tech.kayys.manazir.media.probe;

import java.util.Objects;
import java.util.Optional;
import tech.kayys.manazir.media.time.MediaTimestamp;

/** One packet or decoded-frame timestamp observation; presentation and decode clocks remain distinct. */
public record MediaTimestampEntry(int streamIndex, long ordinal, TimestampRecordKind recordKind,
        Optional<MediaTimestamp> presentationTimestamp, Optional<MediaTimestamp> decodeTimestamp,
        Optional<MediaTimestamp> duration) {
    public MediaTimestampEntry {
        if (streamIndex < 0 || ordinal < 0) throw new IllegalArgumentException("streamIndex and ordinal must not be negative");
        Objects.requireNonNull(recordKind, "recordKind");
        presentationTimestamp = Objects.requireNonNull(presentationTimestamp, "presentationTimestamp");
        decodeTimestamp = Objects.requireNonNull(decodeTimestamp, "decodeTimestamp");
        duration = Objects.requireNonNull(duration, "duration");
        duration.ifPresent(value -> { if (value.ticks() < 0) throw new IllegalArgumentException("duration must not be negative"); });
        var timeBase = presentationTimestamp.map(MediaTimestamp::timeBase).or(() -> decodeTimestamp.map(MediaTimestamp::timeBase)).or(() -> duration.map(MediaTimestamp::timeBase));
        if (timeBase.isPresent() && (presentationTimestamp.filter(t -> !t.timeBase().equals(timeBase.get())).isPresent()
                || decodeTimestamp.filter(t -> !t.timeBase().equals(timeBase.get())).isPresent()
                || duration.filter(t -> !t.timeBase().equals(timeBase.get())).isPresent())) throw new IllegalArgumentException("timestamp time bases must match");
    }
}

package tech.kayys.manazir.media.probe;

import java.util.Objects;
import java.util.Optional;
import tech.kayys.manazir.media.time.MediaTimestamp;

/** One packet or decoded-frame timestamp observation, retaining integer ticks and stream time base. */
public record MediaTimestampEntry(
        long ordinal,
        Optional<MediaTimestamp> presentationTimestamp,
        Optional<MediaTimestamp> decodeTimestamp,
        Optional<MediaTimestamp> duration,
        boolean keyFrame) {

    public MediaTimestampEntry {
        if (ordinal < 0) throw new IllegalArgumentException("ordinal must not be negative");
        presentationTimestamp = Objects.requireNonNull(presentationTimestamp, "presentationTimestamp");
        decodeTimestamp = Objects.requireNonNull(decodeTimestamp, "decodeTimestamp");
        duration = Objects.requireNonNull(duration, "duration");
        if (presentationTimestamp.isEmpty() && decodeTimestamp.isEmpty()) {
            throw new IllegalArgumentException("at least one of PTS or DTS must be present");
        }
        // Avoid capturing reassigned compact-constructor parameters in a lambda.
        var timeBase = presentationTimestamp.isPresent()
                ? presentationTimestamp.get().timeBase()
                : decodeTimestamp.orElseThrow().timeBase();
        if (decodeTimestamp.isPresent() && !decodeTimestamp.get().timeBase().equals(timeBase)) {
            throw new IllegalArgumentException("PTS and DTS must use the same stream time base");
        }
        if (duration.isPresent()) {
            MediaTimestamp value = duration.orElseThrow();
            if (!value.timeBase().equals(timeBase)) throw new IllegalArgumentException("duration must use the same stream time base");
            if (value.ticks() < 0) throw new IllegalArgumentException("duration must not be negative");
        }
    }
}

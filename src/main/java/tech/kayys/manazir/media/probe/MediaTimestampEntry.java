package tech.kayys.manazir.media.probe;

import java.util.Objects;
import java.util.Optional;
import tech.kayys.manazir.media.time.MediaTimestamp;

/**
 * One packet or decoded-frame timestamp observation.
 *
 * <p>Values retain their native stream time base. Missing PTS/DTS/duration
 * remain absent; callers must not synthesize timestamps from frame rate.</p>
 */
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
        var timeBase = presentationTimestamp.map(MediaTimestamp::timeBase)
                .orElseGet(() -> decodeTimestamp.orElseThrow().timeBase());
        decodeTimestamp.ifPresent(value -> {
            if (!value.timeBase().equals(timeBase)) throw new IllegalArgumentException("PTS and DTS must use the same stream time base");
        });
        duration.ifPresent(value -> {
            if (!value.timeBase().equals(timeBase)) throw new IllegalArgumentException("duration must use the same stream time base");
            if (value.ticks() < 0) throw new IllegalArgumentException("duration must not be negative");
        });
    }
}

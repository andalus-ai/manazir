package tech.kayys.manazir.media.transcode;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/** Parsed FFmpeg machine-readable progress snapshot. */
public record TranscodeProgress(
        OptionalLong frame,
        OptionalLong outputTimeMicros,
        OptionalDoubleValue speed,
        String state) {
    public TranscodeProgress {
        Objects.requireNonNull(frame, "frame");
        Objects.requireNonNull(outputTimeMicros, "outputTimeMicros");
        Objects.requireNonNull(speed, "speed");
        Objects.requireNonNull(state, "state");
        if (frame.isPresent() && frame.getAsLong() < 0) throw new IllegalArgumentException("frame must not be negative");
        if (outputTimeMicros.isPresent() && outputTimeMicros.getAsLong() < 0) throw new IllegalArgumentException("outputTimeMicros must not be negative");
        if (state.isBlank()) throw new IllegalArgumentException("state must not be blank");
    }
    public record OptionalDoubleValue(boolean present, double value) {
        public OptionalDoubleValue {
            if (present && (!Double.isFinite(value) || value < 0)) throw new IllegalArgumentException("speed must be finite and nonnegative");
        }
        public static OptionalDoubleValue empty() { return new OptionalDoubleValue(false, 0); }
    }
}

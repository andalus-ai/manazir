package tech.kayys.manazir.media.extract;

import java.util.List;
import java.util.Objects;

/** Successful sequence result; entries retain the same order as requested timestamps. */
public record FrameSequenceResult(List<FrameExtractionResult> frames, String backendId) {
    public FrameSequenceResult {
        frames = List.copyOf(Objects.requireNonNull(frames, "frames"));
        Objects.requireNonNull(backendId, "backendId");
        if (frames.isEmpty()) throw new IllegalArgumentException("frames must not be empty");
        if (backendId.isBlank()) throw new IllegalArgumentException("backendId must not be blank");
    }
}

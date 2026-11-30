package tech.kayys.manazir.media.extract;

import java.util.List;
import java.util.Objects;

/** Failure while extracting a sequence; completed artifacts remain available to the caller. */
public final class FrameSequenceExtractionException extends Exception {
    private final int failedFrameIndex;
    private final List<FrameExtractionResult> completedFrames;

    public FrameSequenceExtractionException(
            int failedFrameIndex, List<FrameExtractionResult> completedFrames, FrameExtractionException cause) {
        super("Frame sequence failed at zero-based frame index " + failedFrameIndex
                + " after " + Objects.requireNonNull(completedFrames, "completedFrames").size()
                + " successful frame(s): " + Objects.requireNonNull(cause, "cause").getMessage(), cause);
        if (failedFrameIndex < 0) throw new IllegalArgumentException("failedFrameIndex must not be negative");
        this.failedFrameIndex = failedFrameIndex;
        this.completedFrames = List.copyOf(completedFrames);
    }

    public int failedFrameIndex() { return failedFrameIndex; }
    public List<FrameExtractionResult> completedFrames() { return completedFrames; }
}

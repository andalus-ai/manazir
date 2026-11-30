package tech.kayys.manazir.media.extract;

/** Backend-neutral port for ordered, bounded multi-frame extraction. */
@FunctionalInterface
public interface FrameSequenceExtractor {
    FrameSequenceResult extract(FrameSequenceRequest request) throws FrameSequenceExtractionException;
}

package tech.kayys.manazir.media.extract;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Portable sequence implementation composed from the single-frame port.
 * Extraction is deliberately sequential to bound concurrent decoder and memory use.
 */
public final class SequentialFrameSequenceExtractor implements FrameSequenceExtractor {
    private final FrameExtractor frameExtractor;

    public SequentialFrameSequenceExtractor(FrameExtractor frameExtractor) {
        this.frameExtractor = Objects.requireNonNull(frameExtractor, "frameExtractor");
    }

    @Override
    public FrameSequenceResult extract(FrameSequenceRequest request) throws FrameSequenceExtractionException {
        Objects.requireNonNull(request, "request");
        Path directory = request.outputDirectory();
        if (!Files.isDirectory(directory) || !Files.isWritable(directory)) {
            throw new FrameSequenceExtractionException(0, List.of(),
                    new FrameExtractionException(FrameExtractionException.Code.INVALID_DESTINATION,
                            java.util.Optional.of(frameExtractor.backendId()),
                            "Output directory must already exist and be writable"));
        }

        List<FrameExtractionResult> completed = new ArrayList<>(request.timestamps().size());
        for (int i = 0; i < request.timestamps().size(); i++) {
            Path output = directory.resolve(request.fileNamePrefix() + "-"
                    + String.format(java.util.Locale.ROOT, "%06d", i + 1)
                    + "." + request.imageFormat().extension());
            FrameExtractionRequest frameRequest = new FrameExtractionRequest(
                    request.source(), request.videoStreamIndex(), request.timestamps().get(i),
                    request.selectionPolicy(), output, request.imageFormat(), request.outputSize(),
                    request.perFrameTimeout());
            try {
                completed.add(frameExtractor.extract(frameRequest));
            } catch (FrameExtractionException failure) {
                throw new FrameSequenceExtractionException(i, completed, failure);
            }
        }
        return new FrameSequenceResult(completed, frameExtractor.backendId());
    }
}

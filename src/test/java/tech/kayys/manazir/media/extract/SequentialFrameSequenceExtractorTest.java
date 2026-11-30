package tech.kayys.manazir.media.extract;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kayys.manazir.media.time.MediaTimestamp;
import tech.kayys.manazir.media.time.RationalTimeBase;

class SequentialFrameSequenceExtractorTest {
    @TempDir Path temporaryDirectory;

    @Test
    void extractsInTimestampOrderAndUsesDeterministicNames() throws Exception {
        var timeBase = RationalTimeBase.of(1, 25);
        FrameExtractor fake = request -> new FrameExtractionResult(
                request.output(), request.imageFormat(), Optional.of(request.targetTimestamp()),
                Optional.empty(), 12, "test");
        var request = new FrameSequenceRequest(URI.create("file:///tmp/input.mp4"), 0,
                List.of(new MediaTimestamp(1, timeBase), new MediaTimestamp(4, timeBase)),
                temporaryDirectory, "scene", FrameImageFormat.PNG, FrameSelectionPolicy.FIRST_AT_OR_AFTER,
                Optional.empty(), Duration.ofSeconds(2));

        FrameSequenceResult result = new SequentialFrameSequenceExtractor(fake).extract(request);

        assertEquals(2, result.frames().size());
        assertEquals("scene-000001.png", result.frames().get(0).output().getFileName().toString());
        assertEquals("scene-000002.png", result.frames().get(1).output().getFileName().toString());
        assertEquals(1, result.frames().get(0).actualTimestamp().orElseThrow().ticks());
        assertEquals(4, result.frames().get(1).actualTimestamp().orElseThrow().ticks());
    }

    @Test
    void reportsPartialProgressAndStopsAtFirstFailure() throws Exception {
        var timeBase = RationalTimeBase.of(1, 25);
        FrameExtractor fake = request -> {
            if (request.targetTimestamp().ticks() == 4) {
                throw new FrameExtractionException(FrameExtractionException.Code.EXTRACTION_FAILED,
                        Optional.of("test"), "synthetic failure");
            }
            return new FrameExtractionResult(request.output(), request.imageFormat(),
                    Optional.of(request.targetTimestamp()), Optional.empty(), 12, "test");
        };
        var request = new FrameSequenceRequest(URI.create("file:///tmp/input.mp4"), 0,
                List.of(new MediaTimestamp(1, timeBase), new MediaTimestamp(4, timeBase),
                        new MediaTimestamp(9, timeBase)), temporaryDirectory, "scene",
                FrameImageFormat.JPEG, FrameSelectionPolicy.FIRST_AT_OR_AFTER,
                Optional.empty(), Duration.ofSeconds(2));

        FrameSequenceExtractionException failure = assertThrows(FrameSequenceExtractionException.class,
                () -> new SequentialFrameSequenceExtractor(fake).extract(request));
        assertEquals(1, failure.failedFrameIndex());
        assertEquals(1, failure.completedFrames().size());
    }

    @Test
    void rejectsUnorderedOrDuplicateTimestamps() {
        var timeBase = RationalTimeBase.of(1, 25);
        assertThrows(IllegalArgumentException.class, () -> new FrameSequenceRequest(
                URI.create("file:///tmp/input.mp4"), 0,
                List.of(new MediaTimestamp(4, timeBase), new MediaTimestamp(1, timeBase)),
                temporaryDirectory, "scene", FrameImageFormat.PNG, FrameSelectionPolicy.FIRST_AT_OR_AFTER,
                Optional.empty(), Duration.ofSeconds(2)));
    }
}

package tech.kayys.manazir.media.transcode;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class FilterGraphTest {
    @Test
    void serializesOnlyTypedFilterOperations() {
        FilterGraph graph = new FilterGraph(List.of(
                new VideoFilter.Scale(new VideoSize(1280, 720)),
                new VideoFilter.FramesPerSecond(30000, 1001),
                VideoFilter.PixelFormat.YUV420P));
        assertEquals("scale=1280:720:flags=lanczos,fps=30000/1001,format=yuv420p",
                graph.toFfmpegExpression());
    }

    @Test
    void boundsFilterCountAndDimensions() {
        assertThrows(IllegalArgumentException.class, () -> new VideoSize(1, 720));
        assertThrows(IllegalArgumentException.class, () -> new FilterGraph(
                java.util.Collections.nCopies(17, VideoFilter.PixelFormat.YUV420P)));
    }
}

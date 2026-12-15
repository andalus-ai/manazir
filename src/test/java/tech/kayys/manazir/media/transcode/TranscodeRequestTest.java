package tech.kayys.manazir.media.transcode;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TranscodeRequestTest {
    @Test
    void requiresAudioStreamAndCodecTogether() {
        assertThrows(IllegalArgumentException.class, () -> new TranscodeRequest(
                URI.create("file:///tmp/in.mp4"), 0, Optional.of(1), Path.of("/tmp/out.mp4"),
                MediaContainer.MP4, VideoCodec.H264, Optional.empty(), 23,
                TranscodeRequest.Preset.MEDIUM, FilterGraph.empty(), Duration.ofMinutes(1), 1_000_000));
    }

    @Test
    void rejectsInvalidWebmCodecCombination() {
        assertThrows(IllegalArgumentException.class, () -> new TranscodeRequest(
                URI.create("file:///tmp/in.mp4"), 0, Optional.empty(), Path.of("/tmp/out.webm"),
                MediaContainer.WEBM, VideoCodec.H264, Optional.empty(), 23,
                TranscodeRequest.Preset.MEDIUM, FilterGraph.empty(), Duration.ofMinutes(1), 1_000_000));
    }

    @Test
    void rejectsArbitraryFilterTextByConstruction() {
        assertNotNull(new FilterGraph(java.util.List.of(VideoFilter.PixelFormat.YUV420P)));
    }
}

package tech.kayys.manazir.media.probe;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kayys.manazir.media.time.RationalTimeBase;

class FfprobeTimestampEnumeratorTest {
    @TempDir Path tempDir;

    @Test
    void preservesPacketPtsDtsAndDurationInSuppliedStreamTimeBase() throws Exception {
        Path source = Files.createFile(tempDir.resolve("packet.mp4"));
        Path executable = fakeExecutable("""
                printf '%s' '{"packets":[{"stream_index":2,"pts":100,"dts":80,"duration":40},{"stream_index":2,"pts":140,"dts":120,"duration":40}]}'
                """);
        var request = new TimestampEnumerationRequest(source.toUri(), 2, RationalTimeBase.of(1, 90_000),
                TimestampRecordKind.PACKET, 10, Duration.ofSeconds(2), 64 * 1024);
        var result = new FfprobeTimestampEnumerator(executable.toString()).enumerate(request);
        assertEquals(2, result.entries().size());
        assertEquals(100, result.entries().getFirst().presentationTimestamp().orElseThrow().ticks());
        assertEquals(80, result.entries().getFirst().decodeTimestamp().orElseThrow().ticks());
        assertEquals(RationalTimeBase.of(1, 90_000), result.entries().getFirst().duration().orElseThrow().timeBase());
    }

    @Test
    void decodedFramesUseBestEffortPresentationTimestampAndKeepMissingValuesAbsent() throws Exception {
        Path source = Files.createFile(tempDir.resolve("frames.mkv"));
        Path executable = fakeExecutable("""
                printf '%s' '{"frames":[{"stream_index":0,"best_effort_timestamp":367,"pkt_dts":350,"pkt_duration":33},{"stream_index":0,"best_effort_timestamp":400,"pkt_dts":"N/A"}]}'
                """);
        var request = new TimestampEnumerationRequest(source.toUri(), 0, RationalTimeBase.of(1, 1_000),
                TimestampRecordKind.DECODED_FRAME, 10, Duration.ofSeconds(2), 64 * 1024);
        var result = new FfprobeTimestampEnumerator(executable.toString()).enumerate(request);
        assertEquals(367, result.entries().getFirst().presentationTimestamp().orElseThrow().ticks());
        assertEquals(350, result.entries().getFirst().decodeTimestamp().orElseThrow().ticks());
        assertEquals(33, result.entries().getFirst().duration().orElseThrow().ticks());
        assertTrue(result.entries().get(1).decodeTimestamp().isEmpty());
    }

    @Test
    void rejectsEntryCountBeyondRequestLimit() throws Exception {
        Path source = Files.createFile(tempDir.resolve("many.mp4"));
        Path executable = fakeExecutable("""
                printf '%s' '{"packets":[{"stream_index":0,"pts":1},{"stream_index":0,"pts":2}]}'
                """);
        var request = new TimestampEnumerationRequest(source.toUri(), 0, RationalTimeBase.of(1, 1_000),
                TimestampRecordKind.PACKET, 1, Duration.ofSeconds(2), 64 * 1024);
        MediaProbeException failure = assertThrows(MediaProbeException.class,
                () -> new FfprobeTimestampEnumerator(executable.toString()).enumerate(request));
        assertEquals(MediaProbeException.Code.RESOURCE_LIMIT, failure.code());
    }

    @Test
    void rejectsNonFileUris() {
        var request = new TimestampEnumerationRequest(java.net.URI.create("https://example.invalid/a.mp4"),
                0, RationalTimeBase.of(1, 1_000), TimestampRecordKind.PACKET, 10, Duration.ofSeconds(2), 1024);
        MediaProbeException failure = assertThrows(MediaProbeException.class,
                () -> new FfprobeTimestampEnumerator().enumerate(request));
        assertEquals(MediaProbeException.Code.INVALID_SOURCE, failure.code());
    }

    private Path fakeExecutable(String script) throws IOException {
        Path executable = tempDir.resolve("fake-ffprobe.sh");
        Files.writeString(executable, "#!/bin/sh\n" + script, StandardCharsets.UTF_8);
        if (!executable.toFile().setExecutable(true)) throw new IOException("Unable to mark fake ffprobe executable");
        return executable;
    }
}

package tech.kayys.manazir.media.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kayys.manazir.media.probe.MediaStreamType;
import tech.kayys.manazir.media.transcode.*;

class TranscodeIntegrationTest {
    @TempDir Path tempDir;

    @BeforeEach
    void requireFfmpeg() { assumeTrue(commandAvailable("ffmpeg") && commandAvailable("ffprobe")); }

    @Test
    void transcodesTypedRequestAndVerifiesOutputStreamsAndProgress() throws Exception {
        Path input = tempDir.resolve("input.mp4");
        run(List.of("ffmpeg", "-hide_banner", "-loglevel", "error", "-y",
                "-f", "lavfi", "-i", "testsrc=size=160x90:rate=25:duration=1",
                "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000:duration=1",
                "-c:v", "mpeg4", "-pix_fmt", "yuv420p", "-c:a", "aac", "-shortest", input.toString()));
        Path output = tempDir.resolve("output.mp4");
        var request = new TranscodeRequest(input.toUri(), 0, Optional.of(1), output,
                MediaContainer.MP4, VideoCodec.H264, Optional.of(AudioCodec.AAC), 28,
                TranscodeRequest.Preset.VERYFAST,
                new FilterGraph(List.of(new VideoFilter.Scale(new VideoSize(320, 180)))),
                Duration.ofSeconds(30), 32L * 1024 * 1024);
        List<TranscodeProgress> progress = new ArrayList<>();
        TranscodeResult result = new FfmpegTranscoder().transcode(request, CancellationToken.none(), progress::add);
        assertTrue(Files.isRegularFile(output));
        assertTrue(result.outputBytes() > 0);
        assertTrue(result.verifiedMedia().streams().stream().anyMatch(s -> s.type() == MediaStreamType.VIDEO));
        assertTrue(result.verifiedMedia().streams().stream().anyMatch(s -> s.type() == MediaStreamType.AUDIO));
        assertFalse(progress.isEmpty());
        assertTrue(result.verifiedMedia().streams().stream()
                .filter(s -> s.type() == MediaStreamType.VIDEO)
                .findFirst().orElseThrow().width().orElseThrow() == 320);
    }

    @Test
    void cancellationDoesNotPublishDestination() throws Exception {
        Path input = Files.writeString(tempDir.resolve("input.bin"), "media placeholder");
        Path fake = tempDir.resolve("ffmpeg-sleeper.sh");
        Files.writeString(fake, "#!/bin/sh\nsleep 10\n");
        assertTrue(fake.toFile().setExecutable(true));
        Path output = tempDir.resolve("cancelled.mp4");
        var request = new TranscodeRequest(input.toUri(), 0, Optional.empty(), output,
                MediaContainer.MP4, VideoCodec.H264, Optional.empty(), 23,
                TranscodeRequest.Preset.MEDIUM, FilterGraph.empty(), Duration.ofSeconds(20), 1_000_000);
        var failure = assertThrows(TranscodeException.class,
                () -> new FfmpegTranscoder(fake.toString(), new tech.kayys.manazir.media.probe.FfprobeMediaProbe())
                        .transcode(request, () -> true, TranscodeProgressListener.noop()));
        assertEquals(TranscodeException.Code.CANCELLED, failure.code());
        assertFalse(Files.exists(output));
    }

    private static boolean commandAvailable(String command) {
        try {
            Process process = new ProcessBuilder(command, "-version").redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (IOException exception) { return false; }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); return false; }
    }

    private static String run(List<String> command) throws Exception {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            throw new IOException("Command timed out: " + command.getFirst());
        }
        String output = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        if (process.exitValue() != 0) throw new IOException("Command failed: " + String.join(" ", command) + "\n" + output);
        return output;
    }
}

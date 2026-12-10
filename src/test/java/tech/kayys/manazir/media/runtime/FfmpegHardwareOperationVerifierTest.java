package tech.kayys.manazir.media.runtime;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FfmpegHardwareOperationVerifierTest {
    @TempDir Path tempDir;

    @Test
    void buildsAllowlistedVaapiCommandAndRecordsSuccessfulProcessEvidence() throws Exception {
        Path executable = script("""
                printf '%s\n' "$@"
                exit 0
                """);
        HardwareEncodeRequest request = HardwareEncodeRequest.vaapiH264(Path.of("/dev/dri/renderD128"));
        // The fake executable validates process orchestration only, not hardware capability.
        var report = new FfmpegHardwareOperationVerifier(executable.toString()).verify(request);

        assertTrue(report.operationVerified());
        assertEquals(HardwareOperationReport.Status.SUCCEEDED, report.status());
        assertEquals(HardwareEncodeRequest.Method.VAAPI, report.method());
        assertTrue(report.diagnostic().contains("h264_vaapi"));
        assertTrue(report.diagnostic().contains("/dev/dri/renderD128"));
    }

    @Test
    void reportsNonZeroExitAsOperationFailure() throws Exception {
        Path executable = script("echo 'device initialization failed' >&2\nexit 7");
        var report = new FfmpegHardwareOperationVerifier(executable.toString())
                .verify(HardwareEncodeRequest.nvencH264());
        assertEquals(HardwareOperationReport.Status.INITIALIZATION_OR_OPERATION_FAILED, report.status());
        assertTrue(report.diagnostic().contains("device initialization failed"));
    }

    @Test
    void enforcesTimeout() throws Exception {
        Path executable = script("sleep 2");
        var request = new HardwareEncodeRequest(HardwareEncodeRequest.Method.NVENC,
                HardwareEncodeRequest.Codec.H264, Optional.empty(), 128, 128, 1, Duration.ofMillis(50));
        var report = new FfmpegHardwareOperationVerifier(executable.toString()).verify(request);
        assertEquals(HardwareOperationReport.Status.TIMEOUT, report.status());
    }

    @Test
    void rejectsUnmappedDevicePathsAndUnboundedRequests() {
        assertThrows(IllegalArgumentException.class, () -> new HardwareEncodeRequest(
                HardwareEncodeRequest.Method.VAAPI, HardwareEncodeRequest.Codec.H264,
                Optional.of(Path.of("/tmp/fake-render")), 128, 128, 2, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> new HardwareEncodeRequest(
                HardwareEncodeRequest.Method.NVENC, HardwareEncodeRequest.Codec.H264,
                Optional.empty(), 8192, 128, 2, Duration.ofSeconds(1)));
    }

    private Path script(String body) throws IOException {
        Path path = tempDir.resolve("fake-ffmpeg-" + UUID.randomUUID() + ".sh");
        Files.writeString(path, "#!/bin/sh\n" + body + "\n");
        if (!path.toFile().setExecutable(true)) throw new IOException("cannot make test executable");
        return path;
    }
}

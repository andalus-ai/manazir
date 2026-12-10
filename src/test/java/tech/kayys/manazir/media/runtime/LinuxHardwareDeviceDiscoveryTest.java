package tech.kayys.manazir.media.runtime;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LinuxHardwareDeviceDiscoveryTest {
    @TempDir Path tempDir;

    @Test
    void findsVisibleDrmAndNvidiaDeviceNodesWithoutClaimingInitialization() throws Exception {
        Path dri = Files.createDirectories(tempDir.resolve("dri"));
        Files.createFile(dri.resolve("renderD128"));
        Files.createFile(tempDir.resolve("nvidia0"));
        var report = new LinuxHardwareDeviceDiscovery("Linux", tempDir)
                .inspect(Set.of("vaapi", "cuda"));

        assertTrue(report.platformSupported());
        assertEquals(HardwareDeviceDiscoveryReport.Status.DEVICE_NODE_ACCESSIBLE,
                report.methods().get("vaapi").status());
        assertEquals(HardwareDeviceDiscoveryReport.Status.DEVICE_NODE_ACCESSIBLE,
                report.methods().get("cuda").status());
        assertEquals(dri.resolve("renderD128"), report.methods().get("vaapi").devices().getFirst().path());
        assertTrue(report.diagnostics().stream().anyMatch(value -> value.contains("initialization")));
    }

    @Test
    void reportsMissingDeviceAndUnknownMethodSeparately() {
        var report = new LinuxHardwareDeviceDiscovery("Linux", tempDir)
                .inspect(Set.of("vaapi", "unknown-backend"));

        assertEquals(HardwareDeviceDiscoveryReport.Status.DEVICE_NOT_FOUND,
                report.methods().get("vaapi").status());
        assertEquals(HardwareDeviceDiscoveryReport.Status.METHOD_NOT_MAPPED,
                report.methods().get("unknown-backend").status());
    }

    @Test
    void doesNotApplyLinuxDeviceConventionsOnOtherPlatforms() {
        var report = new LinuxHardwareDeviceDiscovery("Mac OS X", tempDir).inspect(Set.of("videotoolbox", "cuda"));

        assertFalse(report.platformSupported());
        assertEquals(HardwareDeviceDiscoveryReport.Status.PLATFORM_NOT_SUPPORTED,
                report.methods().get("cuda").status());
        assertEquals(HardwareDeviceDiscoveryReport.Status.PLATFORM_NOT_SUPPORTED,
                report.methods().get("videotoolbox").status());
    }

    @Test
    void ignoresNonDeviceNameLookalikes() throws Exception {
        Files.createFile(tempDir.resolve("nvidia-control"));
        Files.createFile(tempDir.resolve("nvidiafoo"));
        var report = new LinuxHardwareDeviceDiscovery("Linux", tempDir).inspect(Set.of("cuda"));
        assertEquals(HardwareDeviceDiscoveryReport.Status.DEVICE_NOT_FOUND,
                report.methods().get("cuda").status());
    }
}

package tech.kayys.manazir.media.runtime;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Snapshot of OS-visible device-node evidence. It is not proof that a driver can initialize
 * the device or that a particular codec operation will succeed.
 */
public record HardwareDeviceDiscoveryReport(
        String operatingSystem,
        boolean platformSupported,
        Map<String, DeviceEvidence> methods,
        List<String> diagnostics) {

    public HardwareDeviceDiscoveryReport {
        operatingSystem = operatingSystem == null ? "unknown" : operatingSystem;
        methods = Map.copyOf(methods);
        diagnostics = List.copyOf(diagnostics);
    }

    public enum Status {
        DEVICE_NODE_ACCESSIBLE,
        DEVICE_NODE_INACCESSIBLE,
        DEVICE_NOT_FOUND,
        PLATFORM_NOT_SUPPORTED,
        METHOD_NOT_MAPPED
    }

    public record DeviceEvidence(String method, Status status, List<DeviceNode> devices, String diagnostic) {
        public DeviceEvidence {
            if (method == null || method.isBlank()) throw new IllegalArgumentException("method must not be blank");
            java.util.Objects.requireNonNull(status, "status");
            devices = List.copyOf(devices);
            diagnostic = diagnostic == null ? "" : diagnostic;
        }
    }

    public record DeviceNode(Path path, boolean readable, boolean writable) {
        public DeviceNode {
            java.util.Objects.requireNonNull(path, "path");
        }
    }
}

package tech.kayys.manazir.media.runtime;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Conservative Linux device-node inventory; metadata checks only, no driver initialization. */
public final class LinuxHardwareDeviceDiscovery {
    private static final Pattern NVIDIA_DEVICE = Pattern.compile("nvidia[0-9]+");
    private final String operatingSystem;
    private final Path deviceRoot;

    public LinuxHardwareDeviceDiscovery() { this(System.getProperty("os.name", "unknown"), Path.of("/dev")); }

    public LinuxHardwareDeviceDiscovery(String operatingSystem, Path deviceRoot) {
        this.operatingSystem = operatingSystem == null ? "unknown" : operatingSystem;
        this.deviceRoot = java.util.Objects.requireNonNull(deviceRoot, "deviceRoot");
    }

    public HardwareDeviceDiscoveryReport inspect(Set<String> advertisedMethods) {
        java.util.Objects.requireNonNull(advertisedMethods, "advertisedMethods");
        Map<String, HardwareDeviceDiscoveryReport.DeviceEvidence> evidence = new LinkedHashMap<>();
        List<String> diagnostics = new ArrayList<>();
        boolean linux = operatingSystem.toLowerCase(Locale.ROOT).contains("linux");
        for (String rawMethod : advertisedMethods.stream().sorted().toList()) {
            if (rawMethod == null || rawMethod.isBlank()) continue;
            String method = rawMethod.toLowerCase(Locale.ROOT);
            if (!linux) {
                evidence.put(method, new HardwareDeviceDiscoveryReport.DeviceEvidence(method,
                        HardwareDeviceDiscoveryReport.Status.PLATFORM_NOT_SUPPORTED, List.of(),
                        "Linux device-node discovery is not applicable to this operating system"));
                continue;
            }
            List<Path> candidates = candidates(method);
            if (candidates == null) {
                evidence.put(method, new HardwareDeviceDiscoveryReport.DeviceEvidence(method,
                        HardwareDeviceDiscoveryReport.Status.METHOD_NOT_MAPPED, List.of(),
                        "No Linux device-node mapping is defined for this hardware method"));
                continue;
            }
            List<HardwareDeviceDiscoveryReport.DeviceNode> nodes = candidates.stream()
                    .filter(Files::exists)
                    .filter(LinuxHardwareDeviceDiscovery::isRegularOrOther)
                    .sorted(Comparator.comparing(Path::toString))
                    .map(path -> new HardwareDeviceDiscoveryReport.DeviceNode(path,
                            Files.isReadable(path), Files.isWritable(path)))
                    .toList();
            if (nodes.isEmpty()) {
                evidence.put(method, new HardwareDeviceDiscoveryReport.DeviceEvidence(method,
                        HardwareDeviceDiscoveryReport.Status.DEVICE_NOT_FOUND, List.of(),
                        "No matching device nodes were visible under " + deviceRoot));
            } else {
                boolean accessible = nodes.stream().anyMatch(node -> node.readable() || node.writable());
                evidence.put(method, new HardwareDeviceDiscoveryReport.DeviceEvidence(method,
                        accessible ? HardwareDeviceDiscoveryReport.Status.DEVICE_NODE_ACCESSIBLE
                                : HardwareDeviceDiscoveryReport.Status.DEVICE_NODE_INACCESSIBLE,
                        nodes, accessible
                                ? "Device nodes are visible and at least one has read or write access; initialization is unverified"
                                : "Device nodes are visible but none has read or write access"));
            }
        }
        if (!linux) diagnostics.add("Device discovery currently supports Linux device-node conventions only");
        diagnostics.add("Filesystem visibility and access flags do not verify driver initialization, API compatibility, or codec execution");
        return new HardwareDeviceDiscoveryReport(operatingSystem, linux, evidence, diagnostics);
    }

    private List<Path> candidates(String method) {
        return switch (method) {
            case "vaapi", "qsv", "vdpau" -> drmNodes();
            case "cuda", "nvenc", "nvdec" -> nvidiaNodes();
            default -> null;
        };
    }

    private List<Path> drmNodes() {
        Path dri = deviceRoot.resolve("dri");
        List<Path> nodes = new ArrayList<>();
        nodes.addAll(glob(dri, "renderD*"));
        nodes.addAll(glob(dri, "card*"));
        return nodes;
    }

    private List<Path> nvidiaNodes() {
        List<Path> nodes = new ArrayList<>();
        try (Stream<Path> stream = Files.list(deviceRoot)) {
            nodes.addAll(stream.filter(path -> NVIDIA_DEVICE.matcher(path.getFileName().toString()).matches()).toList());
        } catch (IOException ignored) { }
        return nodes;
    }

    private static boolean isRegularOrOther(Path path) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class);
            return attributes.isRegularFile() || attributes.isOther();
        } catch (IOException ignored) {
            return false;
        }
    }

    private static List<Path> glob(Path directory, String pattern) {
        if (!Files.isDirectory(directory)) return List.of();
        try (var entries = Files.newDirectoryStream(directory, pattern)) {
            List<Path> result = new ArrayList<>();
            for (Path entry : entries) result.add(entry);
            return result;
        } catch (IOException ignored) { return List.of(); }
    }
}

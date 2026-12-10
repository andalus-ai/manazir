package tech.kayys.manazir.media.runtime;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/** A deliberately narrow, typed hardware-encode smoke-test request. */
public record HardwareEncodeRequest(
        Method method,
        Codec codec,
        Optional<Path> device,
        int width,
        int height,
        int frames,
        Duration timeout) {

    public enum Method { VAAPI, NVENC }
    public enum Codec { H264 }

    public HardwareEncodeRequest {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(codec, "codec");
        device = Objects.requireNonNull(device, "device").map(path -> path.toAbsolutePath().normalize());
        Objects.requireNonNull(timeout, "timeout");
        if (width < 16 || width > 4096 || height < 16 || height > 4096) {
            throw new IllegalArgumentException("width and height must be between 16 and 4096");
        }
        if (frames < 1 || frames > 120) throw new IllegalArgumentException("frames must be between 1 and 120");
        if (timeout.isZero() || timeout.isNegative() || timeout.compareTo(Duration.ofMinutes(2)) > 0) {
            throw new IllegalArgumentException("timeout must be positive and at most two minutes");
        }
        if (method == Method.VAAPI) {
            Path selected = device.orElseThrow(() -> new IllegalArgumentException("VAAPI requires an explicit DRM render device"));
            if (!selected.toString().matches("/dev/dri/renderD[0-9]+")) {
                throw new IllegalArgumentException("VAAPI device must be a /dev/dri/renderD* path");
            }
        } else if (device.isPresent()) {
            throw new IllegalArgumentException("NVENC device selection is managed by CUDA; do not pass a device path");
        }
    }

    public static HardwareEncodeRequest vaapiH264(Path renderDevice) {
        return new HardwareEncodeRequest(Method.VAAPI, Codec.H264, Optional.of(renderDevice),
                128, 128, 2, Duration.ofSeconds(15));
    }

    public static HardwareEncodeRequest nvencH264() {
        return new HardwareEncodeRequest(Method.NVENC, Codec.H264, Optional.empty(),
                128, 128, 2, Duration.ofSeconds(15));
    }
}

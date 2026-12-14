package tech.kayys.manazir.media.transcode;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import tech.kayys.manazir.media.probe.MediaProbeResult;

public record TranscodeResult(
        Path output, long outputBytes, Duration elapsed, String backendId,
        MediaProbeResult verifiedMedia) {
    public TranscodeResult {
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(elapsed, "elapsed");
        Objects.requireNonNull(backendId, "backendId");
        Objects.requireNonNull(verifiedMedia, "verifiedMedia");
        if (outputBytes <= 0) throw new IllegalArgumentException("outputBytes must be positive");
        if (elapsed.isNegative()) throw new IllegalArgumentException("elapsed must not be negative");
        if (backendId.isBlank()) throw new IllegalArgumentException("backendId must not be blank");
    }
}

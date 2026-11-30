package tech.kayys.manazir.media.extract;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import tech.kayys.manazir.media.time.MediaTimestamp;

/** A bounded, ordered request to extract several frames from one video stream. */
public record FrameSequenceRequest(
        URI source,
        int videoStreamIndex,
        List<MediaTimestamp> timestamps,
        Path outputDirectory,
        String fileNamePrefix,
        FrameImageFormat imageFormat,
        FrameSelectionPolicy selectionPolicy,
        java.util.Optional<FrameSize> outputSize,
        Duration perFrameTimeout) {

    public static final int MAX_FRAMES = 10_000;

    public FrameSequenceRequest {
        Objects.requireNonNull(source, "source");
        timestamps = List.copyOf(Objects.requireNonNull(timestamps, "timestamps"));
        Objects.requireNonNull(outputDirectory, "outputDirectory");
        Objects.requireNonNull(fileNamePrefix, "fileNamePrefix");
        Objects.requireNonNull(imageFormat, "imageFormat");
        Objects.requireNonNull(selectionPolicy, "selectionPolicy");
        outputSize = Objects.requireNonNull(outputSize, "outputSize");
        Objects.requireNonNull(perFrameTimeout, "perFrameTimeout");
        if (!source.isAbsolute()) throw new IllegalArgumentException("source URI must be absolute");
        if (videoStreamIndex < 0) throw new IllegalArgumentException("videoStreamIndex must not be negative");
        if (timestamps.isEmpty() || timestamps.size() > MAX_FRAMES) {
            throw new IllegalArgumentException("timestamps must contain between 1 and " + MAX_FRAMES + " entries");
        }
        for (int i = 0; i < timestamps.size(); i++) {
            Objects.requireNonNull(timestamps.get(i), "timestamps[" + i + "]");
            if (i > 0 && timestamps.get(i - 1).compareTo(timestamps.get(i)) >= 0) {
                throw new IllegalArgumentException("timestamps must be strictly increasing");
            }
        }
        if (!fileNamePrefix.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            throw new IllegalArgumentException("fileNamePrefix must be a safe 1-64 character filename prefix");
        }
        outputDirectory = outputDirectory.toAbsolutePath().normalize();
        if (perFrameTimeout.isZero() || perFrameTimeout.isNegative()) {
            throw new IllegalArgumentException("perFrameTimeout must be positive");
        }
    }
}

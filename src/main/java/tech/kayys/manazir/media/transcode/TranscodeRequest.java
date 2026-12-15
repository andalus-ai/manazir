package tech.kayys.manazir.media.transcode;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/** Typed, bounded transcode request. Inputs are local-file-only in the initial process adapter. */
public record TranscodeRequest(
        URI source, int videoStreamIndex, Optional<Integer> audioStreamIndex, Path output,
        MediaContainer container, VideoCodec videoCodec, Optional<AudioCodec> audioCodec,
        int quality, Preset preset, FilterGraph filterGraph, Duration timeout, long maxOutputBytes) {
    public enum Preset { VERYFAST, FAST, MEDIUM, SLOW }

    public TranscodeRequest {
        Objects.requireNonNull(source, "source");
        audioStreamIndex = Objects.requireNonNull(audioStreamIndex, "audioStreamIndex");
        Objects.requireNonNull(output, "output");
        Objects.requireNonNull(container, "container");
        Objects.requireNonNull(videoCodec, "videoCodec");
        audioCodec = Objects.requireNonNull(audioCodec, "audioCodec");
        Objects.requireNonNull(preset, "preset");
        Objects.requireNonNull(filterGraph, "filterGraph");
        Objects.requireNonNull(timeout, "timeout");
        if (!source.isAbsolute()) throw new IllegalArgumentException("source URI must be absolute");
        if (videoStreamIndex < 0) throw new IllegalArgumentException("videoStreamIndex must not be negative");
        audioStreamIndex.ifPresent(index -> { if (index < 0) throw new IllegalArgumentException("audioStreamIndex must not be negative"); });
        if (audioStreamIndex.isPresent() != audioCodec.isPresent()) {
            throw new IllegalArgumentException("audio stream selection and audio codec must either both be present or both be absent");
        }
        output = output.toAbsolutePath().normalize();
        if (quality < 0 || quality > (videoCodec == VideoCodec.H264 || videoCodec == VideoCodec.HEVC ? 51 : 63)) {
            throw new IllegalArgumentException("quality is outside the selected encoder's supported CRF range");
        }
        if (timeout.isZero() || timeout.isNegative() || timeout.compareTo(Duration.ofHours(6)) > 0) {
            throw new IllegalArgumentException("timeout must be positive and at most six hours");
        }
        if (maxOutputBytes < 1024 || maxOutputBytes > 100L * 1024 * 1024 * 1024) {
            throw new IllegalArgumentException("maxOutputBytes must be between 1 KiB and 100 GiB");
        }
        if (container == MediaContainer.WEBM && videoCodec != VideoCodec.VP9 && videoCodec != VideoCodec.AV1) {
            throw new IllegalArgumentException("WebM requires VP9 or AV1 video in this API");
        }
        if (container == MediaContainer.WEBM && audioCodec.filter(codec -> codec != AudioCodec.OPUS).isPresent()) {
            throw new IllegalArgumentException("WebM supports Opus audio in this API");
        }
        if (container == MediaContainer.MP4 && audioCodec.filter(codec -> codec != AudioCodec.AAC).isPresent()) {
            throw new IllegalArgumentException("MP4 supports AAC audio in this API");
        }
    }

    public static TranscodeRequest mp4H264(URI source, int videoStreamIndex, Path output) {
        return new TranscodeRequest(source, videoStreamIndex, Optional.empty(), output,
                MediaContainer.MP4, VideoCodec.H264, Optional.empty(),
                23, Preset.MEDIUM, FilterGraph.empty(), Duration.ofMinutes(10), 4L * 1024 * 1024 * 1024);
    }
}

package tech.kayys.manazir.media.transcode;

/** Allowlisted portable software video encoders. Hardware encoders use a separate verified path. */
public enum VideoCodec {
    H264("libx264"), HEVC("libx265"), VP9("libvpx-vp9"), AV1("libaom-av1");
    private final String ffmpegEncoder;
    VideoCodec(String ffmpegEncoder) { this.ffmpegEncoder = ffmpegEncoder; }
    public String ffmpegEncoder() { return ffmpegEncoder; }
}

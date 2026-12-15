package tech.kayys.manazir.media.transcode;

/** Allowlisted audio encoder selection. */
public enum AudioCodec {
    AAC("aac"), OPUS("libopus"), MP3("libmp3lame");
    private final String ffmpegEncoder;
    AudioCodec(String ffmpegEncoder) { this.ffmpegEncoder = ffmpegEncoder; }
    public String ffmpegEncoder() { return ffmpegEncoder; }
}

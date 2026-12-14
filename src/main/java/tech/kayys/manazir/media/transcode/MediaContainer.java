package tech.kayys.manazir.media.transcode;

/** Explicit output muxer selection; extension guessing is not used. */
public enum MediaContainer {
    MP4("mp4", ".mp4"), MATROSKA("matroska", ".mkv"), WEBM("webm", ".webm");
    private final String muxer;
    private final String extension;
    MediaContainer(String muxer, String extension) { this.muxer = muxer; this.extension = extension; }
    public String muxer() { return muxer; }
    public String extension() { return extension; }
}

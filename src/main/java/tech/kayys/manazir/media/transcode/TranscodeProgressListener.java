package tech.kayys.manazir.media.transcode;

@FunctionalInterface
public interface TranscodeProgressListener {
    void onProgress(TranscodeProgress progress);
    static TranscodeProgressListener noop() { return progress -> { }; }
}

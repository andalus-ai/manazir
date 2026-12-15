package tech.kayys.manazir.media.transcode;

/** Explicit output dimensions. */
public record VideoSize(int width, int height) {
    public VideoSize {
        if (width < 16 || width > 16_384 || height < 16 || height > 16_384) {
            throw new IllegalArgumentException("dimensions must be between 16 and 16384");
        }
    }
}

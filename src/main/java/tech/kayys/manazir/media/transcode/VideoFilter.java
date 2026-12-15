package tech.kayys.manazir.media.transcode;

/**
 * Safe, typed subset of FFmpeg video filters. No arbitrary filter strings are accepted.
 */
public sealed interface VideoFilter permits VideoFilter.Scale, VideoFilter.FramesPerSecond, VideoFilter.PixelFormat {
    String toFfmpegExpression();

    record Scale(VideoSize size) implements VideoFilter {
        public Scale { java.util.Objects.requireNonNull(size, "size"); }
        @Override public String toFfmpegExpression() {
            return "scale=" + size.width() + ":" + size.height() + ":flags=lanczos";
        }
    }

    record FramesPerSecond(int numerator, int denominator) implements VideoFilter {
        public FramesPerSecond {
            if (numerator <= 0 || denominator <= 0 || numerator > 240_000 || denominator > 10_000) {
                throw new IllegalArgumentException("fps rational must be positive and within supported bounds");
            }
        }
        @Override public String toFfmpegExpression() { return "fps=" + numerator + "/" + denominator; }
    }

    enum PixelFormat implements VideoFilter {
        YUV420P("yuv420p"), YUV422P("yuv422p"), YUV444P("yuv444p");
        private final String value;
        PixelFormat(String value) { this.value = value; }
        @Override public String toFfmpegExpression() { return "format=" + value; }
    }
}

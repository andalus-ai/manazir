package tech.kayys.manazir.media.transcode;

/** Cooperative cancellation signal checked while the FFmpeg process is running. */
@FunctionalInterface
public interface CancellationToken {
    boolean isCancellationRequested();
    static CancellationToken none() { return () -> false; }
}

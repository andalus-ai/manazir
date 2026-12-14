package tech.kayys.manazir.media.transcode;

public interface Transcoder {
    String backendId();
    TranscodeResult transcode(TranscodeRequest request, CancellationToken cancellation,
                              TranscodeProgressListener progress) throws TranscodeException;
}

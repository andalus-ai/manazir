package tech.kayys.manazir.media.probe;

/** Backend-neutral port for enumerating packet or decoded-frame timestamp observations. */
public interface MediaTimestampEnumerator {
    String backendId();
    TimestampEnumerationResult enumerate(TimestampEnumerationRequest request) throws MediaProbeException;
}

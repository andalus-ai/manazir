package tech.kayys.manazir.media.probe;

/** Backend-neutral port for bounded packet/frame timestamp enumeration. */
public interface MediaTimestampEnumerator {
    /** Stable identifier for the selected implementation. */
    String backendId();

    /**
     * Enumerates timestamps in demux/decode output order.
     *
     * @throws MediaTimestampEnumerationException on failure or when a configured
     *         resource limit prevents a complete result; partial results are never
     *         returned as if they were complete
     */
    MediaTimestampEnumerationResult enumerate(MediaTimestampEnumerationRequest request)
            throws MediaTimestampEnumerationException;
}

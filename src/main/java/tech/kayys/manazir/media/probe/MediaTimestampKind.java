package tech.kayys.manazir.media.probe;

/** The FFmpeg timeline event domain being enumerated. */
public enum MediaTimestampKind {
    /** Demuxed compressed packets; PTS and DTS are packet-level values. */
    PACKET,
    /** Decoded frames; presentation timestamp is the frame timestamp reported by the decoder. */
    DECODED_FRAME
}

# Timestamp enumeration API

## Purpose

Expose packet and decoded-frame timestamp observations without collapsing their distinct meanings or converting source clocks to floating-point seconds.

## Event domains

- PACKET: one entry per demuxed packet. PTS is presentation scheduling evidence; DTS is decode-order evidence. Either may be absent.
- DECODED_FRAME: one entry per decoded frame. The presentation timestamp is frame-level evidence and must not be presented as the source packet timestamp.

These domains are intentionally separate. A packet and a decoded frame do not have a guaranteed one-to-one relationship: codecs may reorder frames, packets may contain multiple frames, and frames may be delayed or dropped.

## Contract

MediaTimestampEnumerator is the backend-neutral provider port. A request identifies an absolute source URI, one non-negative stream index, event domain, timeout, maximum entry count (1–1,000,000), and maximum output-byte budget.

Each MediaTimestampEntry carries an observation ordinal, optional PTS, optional DTS, optional duration, and key-frame flag. Every present timestamp is represented as integer ticks in the selected stream's rational timebase. Negative values are valid. Missing values remain absent; average/nominal frame rates must never be used to synthesize timestamps.

A successful result is complete and ordered by increasing observation ordinal. If the provider cannot complete within its time, entry, or output budget, it raises MediaTimestampEnumerationException; it must not return a truncated list as a successful result. The current contract does not promise globally monotonic PTS or DTS: decode order and presentation order can differ.

## Provenance limits

The ordinal records the order emitted by the selected backend for the requested event domain. It is not a stable identity across remuxing, decoder versions, or backend implementations. Packet-to-frame correlation requires explicit backend evidence and is not inferred by matching nearby timestamps. Container timestamps, packet timestamps, decoded-frame timestamps, and extraction seek targets remain distinct concepts.

## Implementation status

The backend-neutral Java contracts and validation tests are present. FFprobe packet/frame enumeration, bounded streaming JSON parsing, real-media tests, and any packet-to-frame correlation are not yet implemented. No capability should be advertised until a provider implements and verifies the requested event domain.

# Typed media-probe API

## Scope

The first Manazir operation is read-only container and stream inspection. The public API is backend-neutral and has no dependency on Dalang, FFmpeg-generated bindings, FFM types, or process execution.

## Contract

- `MediaProbeRequest` carries an absolute source URI, optional format hint, timeout, and maximum probe-byte budget.
- `MediaProbe` is the provider port. Each implementation exposes a stable `backendId`.
- `MediaProbeResult` returns source identity, backend identity, container metadata, stream metadata, and non-fatal diagnostics.
- `MediaContainerInfo` uses its own optional timestamp clock. Each `MediaStreamInfo` carries its own optional exact rational timebase.
- Stream timestamps are integer ticks in that stream's timebase. Negative start timestamps and absent timestamps are valid.
- Frame rates use `FrameRate` (frames per second), not `RationalTimeBase` (seconds per tick). Average and nominal rates remain independently optional; neither reconstructs VFR presentation timestamps.
- Unknown codec, dimensions, audio parameters, frame rates, and durations remain absent. A provider must not guess.
- Failures use `MediaProbeException.Code`; callers must not parse FFmpeg stderr or backend-specific messages.

## Capability-routed facade

`SelectingMediaProbe` adapts a `MediaProviderRegistry<MediaProbe>` to the `MediaProbe` port. It requests `MEDIA_PROBE` for each operation, applies the configured preferred provider and selection policy, and delegates to the selected provider. Selection failures become `BACKEND_UNAVAILABLE` with the registry diagnostics preserved in the exception message. Backend execution errors are passed through unchanged.

Provider registration, executable checks and capability evidence are explicit application setup responsibilities. The facade does not discover tools, load native libraries, or infer capabilities.

## FFprobe process provider

`FfprobeMediaProbe` implements the port with backend id `ffprobe-process`.

- Accepts local `file:` URIs only; remote protocols are not enabled by this provider.
- Invokes FFprobe using `ProcessBuilder` argument vectors, never a shell command assembled from user input.
- Restricts an optional format hint to a conservative character allowlist.
- Enforces the request wall-clock timeout, terminates the child process tree on timeout or stdout overflow, and bounds captured stdout to `maxProbeBytes`.
- Retains at most 64 KiB of stderr for structured failure diagnostics.
- The byte budget applies to captured JSON stdout, not the size of the input media file.
- Container decimal timestamps are represented on a microsecond timebase; stream PTS and duration ticks retain the exact stream timebase.
- Missing stream timebases, timestamps, and metadata remain absent. Diagnostics explain timestamps that cannot be interpreted.

This is a metadata-only process adapter. It does not decode or extract media, support remote URLs, or provide OS-level CPU/memory/filesystem sandboxing. Do not expose it to hostile multi-tenant workloads without additional isolation. The native FFM provider remains separate future work.

## Dalang mapping

Dalang maps `MediaContainerInfo` and `MediaStreamInfo` into its own media-domain records. It should preserve timebases and ticks exactly and keep its own domain types at its public boundary. No dependency from Manazir to Dalang is permitted.


## Packet and decoded-frame timestamp enumeration

MediaTimestampEnumerator is a separate backend-neutral port because enumerating timestamp observations is distinct from container/stream metadata probing. TimestampEnumerationRequest requires a stream index and the exact RationalTimeBase obtained from that stream's MediaStreamInfo; it also carries a record kind, maximum entry count, JSON byte budget and timeout.

- PACKET records expose packet PTS, DTS and duration ticks.
- DECODED_FRAME records expose FFprobe's best_effort_timestamp as presentation time, pkt_dts as decode time, and decoded-frame duration where available.
- Each timestamp remains an integer MediaTimestamp on the supplied stream timebase. Missing PTS/DTS/duration remains absent; no frame-rate interpolation or timestamp synthesis occurs.
- Result ordinals preserve FFprobe's source order. They are not sorted by PTS, since decode and presentation order can differ.
- FfprobeTimestampEnumerator accepts local file: URIs, passes argv directly, applies a wall-clock timeout, bounds JSON stdout and stderr, and rejects a result exceeding maxEntries.
- maxEntries bounds returned records; maxJsonBytes independently bounds captured JSON. A resource-limit failure is explicit rather than silently returning an incomplete prefix.

The caller must use the timebase from the same source stream probe. The process adapter does not re-probe metadata or guess a timebase. Packet timestamps are packet-level observations; decoded-frame timestamps are post-demux/decode observations. Neither is interchangeable with container start/duration metadata.

# Typed transcoding API

## Scope

The first M3 slice introduces a backend-neutral Transcoder port and an FFmpeg process adapter. It supports one selected video stream, an optional selected audio stream, an explicit container, allowlisted codecs, bounded quality/preset settings, a typed video filter graph, progress callbacks, cooperative cancellation, a wall-clock deadline, an output-size ceiling, temporary output and post-encode probing.

The initial adapter accepts local file URIs only. It is a process boundary, not an OS sandbox. Do not expose it directly to hostile multi-tenant workloads.

## Contracts

- TranscodeRequest owns the immutable request and validates stream indexes, container/codec compatibility, quality range, timeout and maximum output bytes.
- VideoCodec, AudioCodec, MediaContainer and Preset are enums; arbitrary encoder names and command-line arguments are not accepted.
- FilterGraph accepts only typed VideoFilter operations. Initial operations are scale, rational FPS conversion and a small pixel-format enum. A raw filter string is intentionally not part of the public API.
- CancellationToken is checked while the process runs. Cancellation destroys the process and descendants and does not publish the destination.
- TranscodeProgressListener receives FFmpeg progress pipe snapshots. out_time_us/out_time_ms are represented in microseconds, not guessed from frame count.
- TranscodeResult includes the verified MediaProbeResult, output size and elapsed time.
- Output is written to a temporary sibling file. The final destination is published only after process success, size validation, and a successful metadata probe with the required video/audio streams. Existing destinations are never overwritten.

## FFmpeg invocation

The process adapter builds an argument vector directly. It does not invoke a shell. Stream selection uses explicit global stream indexes. The output muxer is selected from the typed container enum. H.264/HEVC use CRF and x264/x265 presets; VP9/AV1 use the mapped cpu-used setting. The adapter does not claim hardware acceleration.

## Failure model

TranscodeException.Code distinguishes invalid source/destination, unavailable executable, timeout, cancellation, resource limit, transcode failure and invalid output. Diagnostics are bounded. Temporary artifacts are deleted on failure.

## Sequence

```mermaid
sequenceDiagram
    participant App
    participant API as Transcoder
    participant FF as FFmpeg process
    participant Probe as MediaProbe
    App->>API: TranscodeRequest + token + listener
    API->>API: validate paths and policy
    API->>FF: typed argv, temp output, progress pipe
    loop While process runs
        FF-->>API: progress key/value records
        API-->>App: TranscodeProgress
        App-->>API: cancellation signal (optional)
    end
    FF-->>API: exit status and bounded diagnostics
    API->>API: validate output size
    API->>Probe: probe temporary output
    Probe-->>API: stream/container metadata
    API->>API: verify required streams
    API->>API: publish destination
    API-->>App: TranscodeResult
```

## Not yet provided

The first slice does not yet provide encoded-audio profile tuning, subtitles/data-stream copy policies, arbitrary multi-input graphs, trim/concat/audio filter graphs, hardware transcoding, timestamp continuity policy, process concurrency quotas, OS-level CPU/memory/filesystem isolation, or native FFM transcode. Timestamp-level output validation is a follow-up; current postflight validation confirms stream presence and parseable container metadata only.

# AGENTS.md — Manazir

## Mission
Manazir is the reusable Java-native media execution layer for the Andalus ecosystem. It owns media-format semantics and safe FFmpeg integration, not product workflows such as Dalang projects, editing timelines, clipper UX or agent orchestration.

## Read first
README.md; docs/architecture/FFM_FOUNDATION.md; docs/architecture/ARCHITECTURE.md; docs/architecture/DIAGRAMS.md; docs/development/BUILDING.md; docs/roadmap/ROADMAP.md.

## Architecture rules
1. Layer generated bindings -> explicit native runtime -> typed public media API -> backend SPI/adapters -> product integrations.
2. Keep native loading lazy and explicit. Loading API types must not load native libraries.
3. Define ownership/lifetime for every arena, allocation, callback, handle and returned buffer. Never return a segment whose arena has closed.
4. Represent time as integer ticks and rational timebase. Preserve source stream, packet and decoded-frame timestamp distinctions.
5. Keep native pointers, MemorySegment, generated structs and ABI enums out of public APIs.
6. Use typed options. Process backend uses argument vectors; never interpolate user paths/options into shell strings.
7. Bound duration, memory, temporary storage, output size and concurrency.
8. Support cancellation, progress, structured diagnostics and deterministic cleanup.
9. Backend-specific details stay behind interfaces; native FFM and isolated process backend may coexist.
10. No Dalang, Andalus-agent or AQLI product-domain dependencies in core media API.
11. OS library-load success is not ABI/symbol verification; do not advertise capabilities before checks pass.
12. Component API symbol presence is not codec/container/hardware support. Keep per-codec enumeration and execution probes separate from symbol-surface checks.
13. The Java 22 FFM adapter requires native access at runtime; keep native integration tests opt-in and enable native access only for that test JVM.
14. The canonical extraction port is FrameExtractor with FrameExtractionRequest and FrameExtractionResult. Do not reintroduce the pre-contract FrameArtifact shape into new provider APIs.
15. A provider must reject a selection policy or output format it cannot honor; never silently downgrade NEAREST to FIRST_AT_OR_AFTER.
16. Transcoding uses Transcoder, TranscodeRequest, typed codec/container values and FilterGraph. Do not accept arbitrary FFmpeg argv, shell fragments or raw filter expressions in the safe API.
17. Keep FFmpeg build advertisement, device-node visibility, hardware initialization and successful hardware operations as separate evidence.

## Timestamp enumeration contract
MediaTimestampEnumerator is a backend-neutral port for bounded packet or decoded-frame timestamp enumeration. Requests identify one stream and enforce timeout, entry-count and output-byte budgets. Results are complete ordered observations only; resource exhaustion must fail rather than return a partial result as complete. Each entry preserves optional PTS, DTS and duration in the stream time base. Missing values remain absent, negative timestamps are valid, and frame rates must never be used to synthesize packet/frame timestamps. The caller supplies the timebase from the matching MediaStreamInfo.

## Current process adapter limitations
FfprobeMediaProbe provides local-file metadata probing. FfmpegFrameExtractor implements the canonical typed extraction contract and supports one local-file frame as PNG/JPEG with timeout, bounded diagnostics, temporary output validation and non-overwriting publication. FfmpegAudioExtractor extracts one selected local-file audio stream interval to PCM S16LE WAV and validates the WAV structure and sample metadata. SequentialFrameSequenceExtractor composes single-frame extraction in timestamp order with a 10,000-frame request cap and explicit partial-progress failures. FfprobeTimestampEnumerator exposes packet and decoded-frame records separately and preserves PTS, DTS, duration, source order and supplied stream timebase.

FfmpegTranscoder is the initial M3 software process adapter. It supports typed H.264/HEVC/VP9/AV1 video encoders, constrained MP4/Matroska/WebM combinations, AAC/Opus/MP3 audio where container policy allows, and a typed video filter subset (scale, rational FPS, pixel format). It writes to a temporary sibling, parses FFmpeg progress, checks cooperative cancellation and timeout, bounds diagnostics/output, probes the generated container and verifies required stream presence before publication. It does not yet validate codec identity, timestamp continuity, full stream metadata, hardware operation, multi-input graphs, subtitles/data streams, encoded audio profiles, global concurrency, or OS-level CPU/memory/filesystem isolation. It is not a sandbox for hostile media.
MediaTimestampEnumerator is a backend-neutral port for bounded packet or decoded-frame timestamp enumeration. FfprobeTimestampEnumerator implements it for local files using direct argv, bounded JSON stdout/stderr, timeout/process-tree termination, and entry/output limits. The caller must pass the exact time base from the matching MediaStreamInfo. Packet and decoded-frame event domains remain distinct; entries preserve optional PTS, DTS, duration, key-frame evidence and backend observation order. Missing values remain absent, negative timestamps are valid, and frame rates must never synthesize packet/frame timestamps. Fake-process and generated real-media tests cover packet and decoded-frame paths, including VFR.

## Current process adapter limitations
`FfprobeMediaProbe` provides local-file metadata probing. `FfmpegFrameExtractor` implements the canonical typed extraction contract and supports one local-file frame as PNG/JPEG with a wall-clock timeout, bounded diagnostics, temporary output validation and non-overwriting publication. `FfmpegAudioExtractor` extracts one selected local-file audio stream interval to PCM S16LE WAV, validates the WAV header and sample metadata, and bounds execution and output size. It captures stderr asynchronously with a 64 KiB ceiling, includes bounded diagnostics on non-zero exits, and terminates the process if the diagnostic ceiling is exceeded. Seek serialization to the FFmpeg CLI is decimal (12 fractional places); the original requested timestamp remains intact, and decoded-frame PTS is optional `showinfo` evidence. The current process provider explicitly rejects `NEAREST` and WEBP rather than pretending to support them. Neither process adapter is an OS-level sandbox. `SequentialFrameSequenceExtractor` composes the single-frame port in timestamp order, caps requests at 10,000 frames, uses deterministic filenames, stops on first failure, and returns completed artifacts with the failing zero-based index. It is sequential by design to avoid multiplying decoder concurrency; per-frame timeout is applied independently, not as an overall sequence deadline. The caller owns cleanup of partial artifacts after failure. FfprobeTimestampEnumerator exposes packet and decoded-frame records separately, preserving PTS, DTS, duration, source order and the caller-supplied stream timebase. It enforces timeout, JSON byte and entry-count limits; missing timestamps remain absent. The caller must pass the timebase from the matching MediaStreamInfo. Packet-to-decoded-frame cross-reference provenance, encoded audio formats, cancellation tokens, native FFM decoding and OS-level CPU/memory/filesystem isolation remain open.

## Implementation workflow
Inspect generated source/provenance first. Establish reproducible build and tests before broad API. Add typed contracts and tests before native operations. Validate ABI on supported platforms. Keep generated and handwritten changes separate. Run narrow tests then full build; report exactly what ran and environmental limits.

## Definition of done
Public contract has lifecycle, failure, cancellation, resource and compatibility semantics; tests and examples cover it; docs and roadmap are updated; no unverified native compatibility claims.

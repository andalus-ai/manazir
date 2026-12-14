# AGENTS.md — Manazir

## Mission
Manazir is the reusable Java-native media execution layer for the Andalus ecosystem. It owns media-format semantics and safe FFmpeg integration, not product workflows such as Dalang projects, editing timelines, clipper UX or agent orchestration.

## Read first
README.md; docs/architecture/FFM_FOUNDATION.md; docs/architecture/ARCHITECTURE.md; docs/architecture/DIAGRAMS.md; docs/development/BUILDING.md; docs/roadmap/ROADMAP.md.

## Source baseline
The checked-in avutil snapshot was generated against a macOS SDK and is excluded from the portable Maven compile; it is not a supported FFmpeg ABI. The FFmpeg runtime inspector uses a narrow FFM loader-symbol adapter rather than treating generated declarations as complete FFmpeg bindings. Before regenerating generated code, establish pinned FFmpeg headers/version, jextract version, exact generation command, target platform and reproducibility.

## Architecture rules
1. Layer generated bindings -> explicit native runtime -> typed public media API -> backend SPI/adapters -> product integrations.
2. Keep native loading lazy and explicit. Loading API types must not load native libraries.
3. Define ownership/lifetime for every arena, allocation, callback, handle and returned buffer. Never return a segment whose arena has closed.
4. Represent time as integer ticks and rational timebase. Preserve source stream, packet and decoded-frame timestamp distinctions.
5. Keep native pointers, MemorySegment, generated structs and ABI enums out of public APIs.
6. Use typed options. Process backend uses argument vectors; never interpolate user paths/options into shell strings.
7. Bound duration, memory, temporary storage, output size and concurrency.
8. Support cancellation, progress, structured diagnostics and deterministic cleanup. The shared cancellation contract is `tech.kayys.manazir.media.operation`; it is cooperative and does not replace provider timeouts or resource budgets.
9. Backend-specific details stay behind interfaces; native FFM and isolated process backend may coexist.
10. No Dalang, Andalus-agent or AQLI product-domain dependencies in core media API.
11. OS library-load success is not ABI/symbol verification; do not advertise capabilities before checks pass.
12. Component API symbol presence is not codec/container/hardware support. Keep per-codec enumeration and execution probes separate from symbol-surface checks.
13. The Java 22 FFM adapter requires native access at runtime; keep native integration tests opt-in and enable native access only for that test JVM.
14. The canonical extraction port is `FrameExtractor` with `FrameExtractionRequest` and `FrameExtractionResult`. Do not reintroduce the pre-contract `FrameArtifact` shape into new provider APIs.
15. A provider must reject a selection policy or output format it cannot honor; never silently downgrade `NEAREST` to `FIRST_AT_OR_AFTER`.

## Timestamp enumeration contract
MediaTimestampEnumerator is a backend-neutral port for bounded packet or decoded-frame timestamp enumeration. Requests identify one stream and enforce timeout, entry-count (maximum 1,000,000) and output-byte budgets. Results are complete ordered observations only; resource exhaustion must fail rather than return a partial result as complete. Each entry preserves optional PTS, DTS and duration in the stream time base. Missing values remain absent, negative timestamps are valid, and frame rates must never be used to synthesize packet/frame timestamps. The contract is defined and `FfprobeTimestampEnumerator` provides the process implementation for packet and decoded-frame observations.

## Current process adapter limitations
`FfprobeMediaProbe` provides local-file metadata probing. `FfmpegFrameExtractor` implements the canonical typed extraction contract and supports one local-file frame as PNG/JPEG with a wall-clock timeout, bounded diagnostics, temporary output validation and non-overwriting publication. `FfmpegAudioExtractor` extracts one selected local-file audio stream interval to PCM S16LE WAV, validates the WAV header and sample metadata, and bounds execution and output size. It captures stderr asynchronously with a 64 KiB ceiling, includes bounded diagnostics on non-zero exits, and terminates the process if the diagnostic ceiling is exceeded. Seek serialization to the FFmpeg CLI is decimal (12 fractional places); the original requested timestamp remains intact, and decoded-frame PTS is optional `showinfo` evidence. The current process provider explicitly rejects `NEAREST` and WEBP rather than pretending to support them. Neither process adapter is an OS-level sandbox. `SequentialFrameSequenceExtractor` composes the single-frame port in timestamp order, caps requests at 10,000 frames, uses deterministic filenames, stops on first failure, and returns completed artifacts with the failing zero-based index. It is sequential by design to avoid multiplying decoder concurrency; per-frame timeout is applied independently, not as an overall sequence deadline. The caller owns cleanup of partial artifacts after failure. FfprobeTimestampEnumerator exposes packet and decoded-frame records separately, preserving PTS, DTS, duration, source order and the caller-supplied stream timebase. It enforces timeout, JSON byte and entry-count limits; missing timestamps remain absent. The caller must pass the timebase from the matching MediaStreamInfo. Stream-to-packet/frame cross-reference provenance, encoded audio formats, wiring the shared cancellation token into each process adapter, native FFM decoding and OS-level CPU/memory/filesystem isolation remain open.

## Implementation workflow
Inspect generated source/provenance first. Establish reproducible build and tests before broad API. Add typed contracts and tests before native operations. Validate ABI on supported platforms. Keep generated and handwritten changes separate. Run narrow tests then full build; report exactly what ran and environmental limits.

## Definition of done
Public contract has lifecycle, failure, cancellation, resource and compatibility semantics; tests and examples cover it; docs and roadmap are updated; no unverified native compatibility claims.


## Hardware capability evidence

Keep FFmpeg build advertisement, OS device-node inventory, hardware API initialization, and successful codec operations as distinct evidence. FfmpegHardwareOperationVerifier currently supports only bounded H.264 encode smoke tests for VAAPI and NVENC. Do not accept arbitrary FFmpeg arguments/filter graphs, do not silently select devices, and do not mutate provider registries from a probe. A successful report is scoped to the requested method/codec/encode invocation and host; fake-executable tests prove process orchestration only, never hardware availability. Do not advertise a broad or permanent HARDWARE_ACCELERATION capability from these reports without an explicit policy and freshness model.

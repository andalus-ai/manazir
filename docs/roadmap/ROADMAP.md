# Manazir roadmap

The roadmap separates portable handwritten media APIs from generated native ABI declarations. Native integration is gated on reproducible generation and an explicit platform matrix.

## M0 — Foundation audit and architecture
- [x] Inspect original generated avutil snapshot and document its platform-specific provenance.
- [x] Define layering, timebase, native ownership and Dalang integration boundaries.
- [x] Confirm Java 22 source baseline from FFM API usage.

## M1 — Reproducible build and runtime foundation
- [x] Add Maven build and CI on JDK 22 and 25.
- [x] Exclude non-portable macOS-SDK-generated avutil snapshot from portable compilation.
- [x] Add explicit native library bootstrap, typed inspection, version/symbol verification and capability registry.
- [x] Add exact rational/time-base value types and conversion tests.
- [x] Add bounded FFmpeg decoder/encoder/filter/muxer/demuxer capability inspection.
- [x] Record hardware build advertisement separately from Linux device-node inventory and operation verification.
- [ ] Pin FFmpeg headers, jextract version and exact generation inputs; regenerate FFmpeg-specific bindings.
- [ ] Define supported FFmpeg ABI/version matrix and native integration CI.
- [ ] Add platform-specific hardware API initialization and real execution probes before advertising hardware acceleration.

## M2 — Typed media probe and extraction
- [x] Define backend-neutral probe, container, stream, frame-rate, diagnostic and failure contracts.
- [x] Implement local-file FFprobe metadata provider with argv, timeout and bounded JSON capture.
- [x] Preserve independent container/stream clocks, exact stream PTS ticks, negative stream starts and optional metadata.
- [x] Add fake-process and real-media tests for MP4, MOV, MKV, audio-only, CFR, VFR and malformed media.
- [x] Add capability-based provider selection with explicit availability, strict selection and opt-in fallback.
- [x] Add timestamped PNG/JPEG frame extraction and actual decoded-frame PTS provenance where available.
- [x] Add ordered frame-sequence extraction with bounded request size and partial-progress failures.
- [x] Add selected-stream PCM S16LE WAV extraction with validation and output limits.
- [x] Add typed packet and decoded-frame timestamp enumeration preserving PTS/DTS/duration, source order and supplied stream timebase.
- [ ] Add sparse-metadata fixtures and broader malformed/container edge cases.
- [ ] Add encoded audio formats, cancellation tokens, OS-level CPU/memory/filesystem limits, concurrency limits and multi-tenant isolation.
- [ ] Add native FFM providers after reproducible bindings and ABI verification.

**Current M2 slice:** local-file metadata probing, frame extraction, ordered frame-sequence extraction, PCM WAV extraction and packet/frame timestamp enumeration work through explicit FFprobe/FFmpeg process adapters. Full M2 exit criteria remain open for native FFM, encoded audio, OS-level isolation, quotas and broader edge-case coverage.

## M3 — Transcode, filter and mux primitives
- [x] Add typed encoding/container options for constrained software codec/container combinations.
- [x] Add safe typed video filter graph (scale, rational FPS, pixel format); no arbitrary shell/filter strings.
- [x] Add progress, cooperative cancellation, timeout, bounded diagnostics/output and temporary-file cleanup.
- [x] Verify output container metadata and required video/audio stream presence before publication.
- [ ] Verify output codec identity, stream time bases, duration and timestamp continuity against explicit policy.
- [ ] Add encoded-audio profiles and typed audio filters.
- [ ] Add trim/concat/multi-input graphs and subtitle/data-stream policies.
- [ ] Add bounded global concurrency and OS-level CPU/memory/filesystem isolation.
- [ ] Expand real-media matrix across supported codec/container combinations and malformed outputs.
- [ ] Add provider selection/capability evidence for the Transcoder port; advertised codec tables are not execution proof.
- [ ] Add hardware transcode only after per-method execution evidence and platform coverage.

**Current M3 slice:** the initial Transcoder port and FfmpegTranscoder process adapter accept typed options and local files, report progress, honor cancellation/timeout, write to a temporary sibling, enforce output limits, probe output and publish only when required streams exist. This is not an OS sandbox and does not yet establish timestamp continuity or hardware execution.

## M4 — Production hardening and ecosystem integration
- [ ] Add platform-specific native packaging/discovery strategy.
- [ ] Add native leak/resource lifecycle tests and concurrency tests.
- [ ] Publish versioned Java API and compatibility policy.
- [ ] Provide examples and integration tests for Dalang without introducing Dalang dependencies into Manazir.

## Hardware verification follow-up
- [x] Add typed, bounded H.264 encode smoke-test API for VAAPI and NVENC with per-invocation evidence.
- [ ] Add opt-in integration tests on representative VAAPI and NVIDIA hardware runners.
- [ ] Add hardware decode verification and broaden codec/format coverage only when fixture/device matrices exist.
- [ ] Define freshness/expiry and policy for using successful operation evidence; never infer permanent global capability from a one-time probe.

# Offline-first and owner-independent model continuity plan

Date: 2026-12-23
Status: architecture plan only. No production app code, dependency, model binary, or voice asset has been added.

## Objective

The Android product must not depend on a model owner's live API, hosted inference service, or download endpoint to generate speech. Once a legally obtained model package has been imported and verified on the device, inference must run locally. The app must continue to work if the upstream repository, API, release page, or download URL disappears.

## What is already evidenced

- The tested DviTTS-Nano Android implementation performs inference through local ONNX Runtime sessions; it is not a cloud TTS API.
- Its Android model store exposes local readiness/open/verification and an `unpack(InputStream, ...)` path. This is a suitable seam for importing a model from Android's document picker or app-private storage rather than requiring the upstream download helper.
- The user's Samsung SM-S928B test loaded DviTTS-Nano v1.0, verified all package files against the publisher manifest, and generated clear Hindi and English speech. The reported benchmark was 0.722 average RTF over eight items, 836 MB model-loaded memory and 1,082 MB peak RSS. This proves feasibility on that device only.
- The production app is still using Android's installed system TTS provider. DviTTS has not been integrated into production.

## Required product behaviour

### 1. First install / model acquisition

- Offer an explicit **Import voice model** action using Android's Storage Access Framework document picker.
- Accept a model archive only after checking its expected package identity, version, archive paths, required files, file sizes and SHA-256.
- Extract into an app-private staging directory; reject path traversal, missing files, unexpected files where policy requires an allowlist, and hash mismatches.
- Verify the model's own manifest/checksums before atomically promoting the staged directory to the active model directory.
- Keep the existing model active until the replacement is fully verified. Never delete a working model during a failed import.
- Show model version, size, verification result, and required free-space estimate before import.
- Do not silently fetch a model from an upstream URL. A future optional download feature may use a project-controlled host only after redistribution rights are cleared; local import must remain available.

### 2. Runtime / offline guarantee

- The speech-generation path must open local model files and run ONNX inference on-device.
- No account, API key, network permission, remote request, telemetry dependency, or hosted inference service may be required for speech generation.
- Once imported, airplane-mode tests must cover app launch, model readiness, Hindi synthesis, English synthesis, playback, WAV save/share, and history.
- The app must preserve Android system TTS as a fallback while the neural engine remains opt-in and under test.
- If the model is missing/corrupt, explain that import or repair is needed; do not fall back to a hidden network call.

### 3. Upstream owner disappears

| Upstream change | Expected result |
|---|---|
| Owner removes an API | No effect: production inference must not call that API. |
| Owner removes the download link | Existing installed model continues working; new installs use a lawful project-controlled copy or user import. |
| Owner deletes the source repository | Pinned source/build records and lawful source mirror preserve our ability to audit and rebuild. |
| Owner deletes a release/model package | Existing verified device copies continue working; a new distribution copy is possible only if redistribution rights allow it. |
| Maven/runtime repository is unavailable | Existing installed app continues running; future builds need a cached or project-controlled copy of the exact approved dependency and its notices/source obligations. |

A public Git mirror or private archive is not, by itself, permission to redistribute model weights, voice embeddings, or third-party datasets. Preserve source and assets only to the extent permitted by their licences and terms.

## Provenance and reproducible-build records

For every approved model/runtime release, retain:

- Exact upstream repository URL, commit/tag, release identifier and retrieval date.
- Original archive filename, byte size and SHA-256.
- Complete file inventory and per-file checksum manifest.
- Model/config/tokenizer/voice metadata versions.
- Exact Android runtime Maven coordinate, AAR/POM hashes, ABI inventory, native SBOM or link manifest, and build logs.
- Licence texts, NOTICE files, attribution text, source-offer/source-access instructions, and a component-to-file inventory.
- A tested import procedure and an airplane-mode acceptance report.

Do not place model binaries or voice embeddings in Git history. Use controlled artifact storage only after redistribution rights are established; keep checksums and provenance metadata in Git.

## Current DviTTS-Nano release facts and open gates

- Candidate package: DviTTS-Nano v1.0, 350,921,787 bytes.
- Candidate SHA-256: `ccda7ff6ca30968f5b85705cafae59b9aab71c9cd7b577b19d5545d35113d59f`.
- Package integrity workflow passed: 35 archive entries, 32 manifest entries checked, zero missing required files, zero MD5 mismatches, zero unsafe ZIP paths.
- The model package declares Apache-2.0; preset voice sources are attributed to CC BY 4.0 datasets. The project may accept CC BY 4.0 with correct attribution, but asset-level rights and creator attribution for the trained weights and individual embeddings still require review.
- The Android Kotlin implementation avoids the upstream Python `num2words` runtime dependency; do not package the Python frontend.
- ONNX Runtime Android 1.32.0 remains outside production pending an exact native-binary SBOM/link inventory and notices/source-availability review. The synthetic ONNX smoke test is not evidence of real TTS model integration.
- The DviTTS candidate is therefore **not yet approved for production or public model redistribution**.

## Acceptance checklist before production integration

- [ ] Model and every preset voice embedding have documented commercial redistribution rights.
- [ ] Attribution and all Apache/MIT/CC BY notices are complete and displayed in-app.
- [ ] Exact ONNX Runtime native component inventory is complete; all licence obligations are met.
- [ ] Local document-picker import works without network access.
- [ ] Archive safety, SHA-256, manifest verification and atomic install are tested.
- [ ] Model loads and synthesizes Hindi and English in airplane mode.
- [ ] Missing/corrupt model recovery preserves existing app data and system-TTS fallback.
- [ ] Repeated load/generate/unload cycles do not leak memory or crash.
- [ ] At least one lower-memory Android device has passed a defined memory/latency test.
- [ ] Production integration is behind a feature flag until device coverage is sufficient.

## Next engineering step

Keep production code unchanged. Complete the asset-level redistribution review and exact ONNX Runtime native SBOM investigation. Once both gates pass, build a small isolated Android import/verification spike using the local `InputStream` model-install path, then test it on the user's phone in airplane mode. Only after that should the adapter be connected to the existing production WAV/history/subtitle pipeline.

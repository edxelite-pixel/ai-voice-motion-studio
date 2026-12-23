# Safe offline model-import audit — 2026-12-23

## Finding in the upstream DviTTS Android importer

Pinned upstream source: `codeprakhar25/dvitts-nano` commit `b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087`, file `android/android/src/main/kotlin/ai/dvitts/android/DviTTSAndroid.kt`.

The upstream `ModelStore.unpack()` currently:
- Deletes the existing active model directory before extraction/verification.
- Extracts directly into the active model directory rather than a staging directory.
- Checks manifest MD5 values after extraction, but does not first authenticate the complete archive with an independently pinned SHA-256.
- Has a path check based on a substring test for `..`, rather than canonical-path containment and explicit rejection of absolute/drive paths.
- Therefore a corrupt or malicious replacement archive can destroy a previously working local model before verification completes.

This is an upstream implementation observation, not a claim that the user's current production app has this vulnerability. DviTTS has not been integrated into production.

## Project-side isolated implementation

Added `app/src/main/java/com/edxelite/aivoicemotionstudio/model/VerifiedModelInstaller.kt`.

The helper is not wired into the app UI or production TTS engine. It provides a safer base for a later isolated import test:
1. Requires an explicitly pinned 64-character SHA-256 for the archive.
2. Enforces archive byte, expanded byte, and entry-count limits.
3. Extracts into a temporary staging directory.
4. Rejects absolute paths, drive paths, NUL bytes, dot segments, duplicate paths, and canonical paths escaping staging.
5. Verifies publisher-manifest MD5 values before activation.
6. Preserves the current active model until the candidate passes verification; uses a backup/rollback path for activation.
7. Validates the DviTTS-Nano package layout: config, manifest, tokenizer, text map, constants, voice index, at least one voice embedding, and config-declared ONNX graphs for s1/mf/dec/wm/vad.
8. Requires manifest checksum coverage for required assets (excluding config.json and manifest.json themselves).
9. Leaves the existing production system-TTS path untouched.

Added `app/src/test/java/com/edxelite/aivoicemotionstudio/model/VerifiedModelInstallerTest.kt` with tests for:
- Successful verified install and replacement using a synthetic DviTTS-style package (10 manifest-covered assets).
- Wrong archive SHA-256 preserving the existing model.
- ZIP path traversal rejection preserving the existing model.
- Manifest checksum mismatch preserving the existing model.
- Required DviTTS package layout and config graph declarations.

## CI status

- Initial Android build run #110 (`51274773144`) failed during Kotlin compilation because the NUL-byte check used an invalid escaped character literal. This was a code error in the new helper, not an Android SDK/setup failure.
- Run #114 (`51275062665`) failed at Kotlin test compilation because the new test class used deprecated `createTempDir()`; replaced with `Files.createTempDirectory(...).toFile()`.
- Run #115 (`51278655607`) passed the Android lint/debug APK workflow.
- Subsequent model-specific validation commits added DviTTS asset/layout checks, manifest coverage checks, config-file-map parsing correction, and synthetic package tests.
- **Latest run #119 (`51279153085`) completed successfully.** All steps passed, including Android lint and debug APK assembly, runtime dependency report capture, and artifact upload. Job: `158402285154`.
- This green CI validates compilation and the synthetic unit-test package. It does **not** prove compatibility with the real upstream model archive.

## Boundaries / next steps

- Do not connect this helper to production UI yet.
- The actual upstream model archive and its exact SHA-256/manifest/config must still be fetched and compared against these checks. A synthetic package is not a substitute.
- If the real package has a legitimate optional/conditional asset layout, adjust the allowlist only after inspecting the pinned upstream runner/config; do not weaken checks speculatively.
- Complete the model/voice asset redistribution review and exact ONNX Runtime native SBOM/licence review before any public distribution.
- Next bounded step: inspect the pinned upstream Android loader and model config/package metadata, then obtain the exact phone-only archive and validate it in an isolated test. Keep production TTS unchanged.


## Follow-up validation — 2026-12-23

- Android build #121 (`51287341117`) passed after adding support for phone-only packages: a manifest entry marked `laptop_only: true` may be absent from the phone archive; if present, its MD5 is still verified. Other missing manifest files remain errors.
- Added `frontend_numwords.json` to the mandatory DviTTS frontend assets after checking the upstream Kotlin loader's data requirements.
- Expanded the synthetic package test to include this asset and increased the expected manifest-covered asset count from 10 to 11.
- Android build #123 (`51291502169`) passed on commit `484c1ab1e08159317b47aa81197c7a00cb11e212`. Android SDK setup, lint/debug APK assembly, runtime dependency report capture, and artifact upload all completed successfully.
- These green runs validate the helper against synthetic fixtures and the phone-only omission rule. **The actual upstream phone-only ZIP, its exact archive SHA-256, and its real config/manifest/file list have still not been fetched and validated.** Do not treat synthetic CI as real-archive compatibility proof.

## Updated next steps

1. Obtain the exact official phone-only archive (or a user-provided copy) and record its SHA-256 before attempting isolated verification.
2. Compare its real manifest/config/file layout with the verifier, including the exact `laptop_only` entries and all required ONNX graphs.
3. Keep the helper isolated; do not wire it into production UI/TTS until real-archive verification and the asset-level redistribution and ONNX Runtime native SBOM/licence gates are resolved.

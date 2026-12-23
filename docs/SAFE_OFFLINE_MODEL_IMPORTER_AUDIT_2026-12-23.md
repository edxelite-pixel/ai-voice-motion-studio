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


## Real Hugging Face phone-only snapshot validation — 2026-12-23

- Added workflow `.github/workflows/dvitts-nano-phone-model-audit.yml` to download the official phone-only file set from `prakharkhatri/dvitts-nano`, verify the actual files, and upload audit evidence without redistributing model binaries.
- Successful run #4 (`51298100781`) resolved and pinned Hugging Face model revision `64d8dc359770a59ec46cbc1a1d2e19390119330f` before download. The download and validation steps both completed successfully.
- Real snapshot result: publisher-manifest MD5 mismatches **0**; missing required manifest files **0**; the required frontend assets, voice index/embedding, and config-declared ONNX graphs were present and covered by the manifest.
- Three manifest entries marked `laptop_only: true` were absent as expected: `dec_lite_fp32.onnx`, `s1_q8_0.gguf`, and `wm_fp32.onnx`. The explicit phone-only exclusion check also passed.
- Downloaded snapshot size: 214,071,159 bytes. A locally repacked ZIP (not an upstream-published ZIP) was 214,071,159 bytes and had SHA-256 `0a02db793689d2623f483aad2c3d39411b2c0f86d854ee883cd5a25f8f057b03`.
- Audit artifact: `dvitts-nano-phone-only-model-audit`, run #4, artifact ID `17647646109`. It contains the report and hash only; the model binary ZIP was deliberately not uploaded or committed.
- An earlier run against the same moving default branch also passed. A subsequent attempt to pin a guessed revision failed because that revision was not a model-repository revision; the workflow was corrected to query Hugging Face `model_info().sha` and pin the actual resolved model revision. The successful run above is the pinned result.

## Updated integration boundary

- The real phone-only package now passes the structural and publisher-MD5 checks used by the isolated importer. This is stronger than the earlier synthetic-only evidence.
- The SHA-256 above belongs to the workflow's locally repacked snapshot ZIP, not a publisher-hosted archive. If the app imports this exact repacked ZIP, use this hash; if packaging changes, regenerate and pin the new hash.
- This audit does not yet prove ONNX inference with this exact downloaded snapshot, voice/data redistribution rights, or the complete ONNX Runtime native licence/SBOM gate. Do not wire the helper into production until those separate gates are resolved and the real archive is exercised through the Android installer/runtime path.

## Real package installer and ONNX graph validation — 2026-12-23

- Workflow run 51299167227 passed on commit f68e9c52e4ca8d132cf710ac9efe5529f1a606c8 (job 158469512968). It downloaded the same pinned Hugging Face model revision 64d8dc359770a59ec46cbc1a1d2e19390119330f.
- The exact downloaded phone-only archive was passed to the Kotlin VerifiedModelInstaller.install(...) test. The real archive installation test passed, including archive SHA-256 verification, publisher manifest verification, and expected required files.
- Added .github/scripts/audit_dvitts_onnx_graphs.py using pinned ONNX 1.19.0. All five config-declared graphs passed onnx.checker.check_model: s1_q8e4.onnx, mf_q4_a4.onnx, dec_lite_i8.onnx, wm_q8.onnx, and silero_vad.onnx. The audit records each graph's inputs, outputs, shapes, opsets, node count and initializer count.
- This is graph-format/static validation only. It does not prove ONNX Runtime 1.32.0 can load or execute these exact graphs on Android, and it does not yet prove the complete DviTTS speech pipeline.
- Important reproducibility finding: the ZIP size remained 214,071,159 bytes but its SHA-256 differed between two workflow runs because ZIP entry timestamps/metadata were inherited from downloaded files. The hash from run 51299167227 is therefore not accepted as a stable package pin.
- The workflow was corrected to write sorted entries with fixed timestamps, fixed Unix file mode, and explicit compression settings. Run 51300014663 passed the explicit reproducibility pin for this exact model revision.
- Audit artifact for run 51299167227: dvitts-nano-phone-only-model-audit, ID 17648610784 (reports and hash only; no model binaries).

## Updated boundary

- Real package layout, publisher MD5s, Kotlin installer compatibility, and ONNX graph-file validity have now passed in CI.
- The repeatable archive hash is now pinned for this exact model revision: 214,072,079 bytes; SHA-256 cf639350a59f88aadee224a6954ef49468f43fce485a2da91edc6c9f8b9e3389. Run 51300014663 passed that explicit pin check and reran the real Kotlin installer test. This is a locally repacked ZIP hash, not an upstream-hosted ZIP hash.
- Still outstanding: Android ONNX Runtime session loading/execution on a physical phone with this exact model, offline end-to-end speech generation, model/voice asset redistribution rights, and exact ONNX Runtime native SBOM/licence closure.
- Keep the installer and runtime isolated from production UI/TTS until those separate gates pass.

## Isolated real-model Android probe APK built — 2026-12-23

- Added an isolated research APK that imports a user-selected ZIP using a research copy of the verified Kotlin installer, then uses ONNX Runtime Android 1.32.0 to create sessions for the five real config-declared DviTTS graphs.
- The probe executes a small CPU inference through the real Silero VAD graph and checks that its two outputs contain finite values. S1, MF, decoder and waveform are session-load tested only; this does not yet run the complete speech synthesis pipeline.
- Successful build workflow: 51307464720, commit e51c91cd940ffa901f8323af84683b0734522640. All build, APK staging and artifact upload steps passed.
- APK artifact: android-dvitts-real-model-probe, artifact ID 17649744697. The artifact contains the APK, its SHA-256 sidecar and the phone-test README; no model binaries are included.
- APK file size: 151,964,195 bytes. APK SHA-256: fa7580041689ca6778840ee1d087976b937e57338c9eb981a13bf481dd1659e6.
- The phone probe computes SHA-256 of the selected archive during copy, then the installer verifies the publisher manifest and required package layout. The user must select a ZIP made from the official reviewed Hugging Face snapshot revision 64d8dc359770a59ec46cbc1a1d2e19390119330f. The app does not fetch or upload model binaries.
- Remaining: install and run this APK on the physical Android phone with the exact model package; capture session-load and VAD results; then build/validate the complete DviTTS synthesis path. Model/voice redistribution rights and ONNX Runtime native SBOM/licence closure remain open. Production app remains unchanged.

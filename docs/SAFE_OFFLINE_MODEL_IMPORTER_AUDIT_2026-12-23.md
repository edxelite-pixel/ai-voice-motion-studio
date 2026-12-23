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
5. Verifies each publisher-manifest MD5 before activation.
6. Preserves the current active model until the candidate passes verification; uses a backup/rollback path for activation.
7. Leaves the existing production system-TTS path untouched.

Added `app/src/test/java/com/edxelite/aivoicemotionstudio/model/VerifiedModelInstallerTest.kt` with tests for:
- Successful verified install and replacement.
- Wrong archive SHA-256 preserving the existing model.
- ZIP path traversal rejection preserving the existing model.
- Manifest checksum mismatch preserving the existing model.

## CI status

- Initial Android build run #110 (`51274773144`) failed during Kotlin compilation because the NUL-byte check used an invalid escaped character literal. This was a code error in the new helper, not an Android SDK/setup failure.
- The NUL check was changed to a code-point check; manifest whitespace parsing and rollback handling were corrected.
- Run #114 (`51275062665`) completed **failed** at Kotlin test compilation. The new test class used deprecated `createTempDir()`, which the project's Kotlin compiler treats as an error; Android SDK/JDK/Gradle setup all succeeded. Replaced it with `Files.createTempDirectory(...).toFile()` in commit `5f81794bc2931807775d17f9ac0f84b149873934`. Android build run #115 (`51278655607`) is now in progress. Do not call this helper build-tested until #115 completes green.

## Boundaries / next steps

- Do not connect this helper to production UI yet.
- Before testing a real DviTTS archive, confirm the exact package SHA-256 and the real manifest structure against the approved artifact.
- Strengthen model-specific required-file validation; generic manifest verification alone is not sufficient to guarantee a usable DviTTS model.
- Complete the model/voice asset redistribution review and exact ONNX Runtime native SBOM/licence review before any public distribution.
- After CI passes, test the import helper with a small synthetic archive in CI; then use the real model package only in a separate research app and run airplane-mode synthesis on the user's phone.

# Windows Reference Audit — Android-first Project

Audit date: 2026-12-19
Reference snapshot: `dev.zip` (root folder `ai_studio/`)
Target repository: `edxelite-pixel/ai-voice-motion-studio`

## Decision

Use the Windows project as a **feature and behavior reference only**. Do not copy it wholesale into the Android-first repository. The current Android-first repository remains the clean project.

## What the snapshot already demonstrates

- Hindi and English Kokoro synthesis through the `sherpa_onnx` Flutter package.
- Custom Hindi grapheme-to-phoneme conversion and number normalization.
- English number/symbol normalization.
- Sentence/paragraph chunking, configurable pauses, WAV assembly and SRT/VTT timing.
- Pronunciation overrides, test pronunciation, settings/history, TXT/DOCX import.
- Background isolate for model inference.

These are useful product requirements and behavior references; they are not yet independently validated in this audit.

## Android blockers found in the snapshot

1. `home_page.dart` hard-codes the Windows model path `D:\dev\models\kokoro-multi-lang-v1_0`.
2. Pronunciation dictionaries and history also use Windows-only `D:\dev\...` paths. Android needs app-private storage and a model install/import flow.
3. The ZIP does **not** contain `model.onnx`, `voices.bin`, `tokens.txt`, or the lexicon files. The running Windows setup relies on files outside the project.
4. Android `applicationId` and namespace are still the template placeholder `com.yourname.ai_studio`; app label is `ai_studio`.
5. Android build files pin AGP 9.1.0, Kotlin 2.4.0 and Gradle 9.3.1. This combination must be checked against the exact Flutter SDK used for the Android build before relying on it.
6. `android/local.properties`, `.flutter-plugins-dependencies`, Windows/Apple/Linux generated platform files, logs and file inventories are machine/generated artifacts. They must not be copied into the clean repository as source configuration.
7. The Windows log contains an audioplayers platform-thread warning. Android playback must be tested independently; do not assume the Windows warning proves Android is affected.

## License audit — current findings, not a final clearance

- Kokoro-82M model card declares the weights Apache-2.0.
- The same official model documentation discloses CC BY 3.0 Koniwa audio and CC BY 4.0 SIWIS audio in the v1.0 training corpus. Under the current strict MIT/Apache-only rule for models and training data, Kokoro is **not cleared** unless the user explicitly changes that rule.
- `sherpa_onnx 2.0.1` declares Apache-2.0. Its v2.x release notes say espeak-ng was removed; do not bundle `espeak-ng-data` without a separate need and license review.
- The English lexicon generation script points to Misaki `us_gold.json` and `us_silver.json`. Misaki publishes Apache-2.0, but the exact source revision and generated lexicon contents must be pinned and retained with notices before redistribution.
- The Chinese lexicon is not needed for a Hindi/English-only first release; omit it unless Chinese is deliberately added and its data chain is audited.
- In the Windows snapshot, `audioplayers`, `file_picker`, `archive`, and `xml` are MIT; `sherpa_onnx` is Apache-2.0. `path_provider`, `shared_preferences`, `flutter_lints`, and the Flutter/Dart SDK are BSD-3-Clause. These conflict with a literal MIT/Apache-only dependency rule and need a policy decision before adding those packages to the clean app.
- This is not yet a complete transitive dependency/SBOM audit and is not legal advice.

## Android-first implementation plan

1. Keep the current repository's replaceable `TtsEngine` boundary.
2. Build the TTS screen, text metrics, speed/pause settings and subtitle core without binding to an unapproved model.
3. Add app-private storage and model import/verification only after choosing license-cleared runtime/model assets.
4. Audit every direct and transitive package, native library, model, voice, lexicon and data source before enabling synthesis.
5. Validate with one controlled Android CI build after code review; do not repeatedly retry failed builds.

## Snapshot hygiene

Do not commit the ZIP's machine-specific `local.properties`, generated plugin metadata, ephemeral platform folders, logs, or external model directory. Keep only reproducible source/configuration and the required license notices.

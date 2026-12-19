# AI Voice & Motion Studio

Android-first, offline Hindi + English text-to-speech studio. The application is being rebuilt natively with Kotlin and Jetpack Compose.

## Current milestone

- Native Android project structure and Compose Material 3 UI.
- Hindi / English language selection.
- Text editor, word and character counts, estimated speech duration.
- Speaking-speed and pause controls.
- TXT and DOCX text import using Android platform APIs.
- SRT / WebVTT subtitle formatting core.
- Speech generation remains disabled until the model, voice assets, runtime and their provenance pass the project's license audit.

## Build

The canonical build currently runs in GitHub Actions. Open **Actions → Android build → Run workflow** to build a debug APK. The workflow also runs Android Lint and uploads the APK as an artifact.

Toolchain pinned in the project:
- Android Gradle Plugin 9.6.0
- Gradle 9.9.3
- Kotlin 2.5.0 (AGP built-in Kotlin)
- Jetpack Compose BOM 2026.12.00
- AndroidX Activity Compose 1.13.1
- JDK 17
- Android compile / target SDK 37; minimum SDK 26

## License policy

Do not add a runtime or build dependency until its exact version, transitive dependencies, license text and redistribution obligations have been checked. Current inventory and unresolved items: [docs/LICENSE_AUDIT.md](docs/LICENSE_AUDIT.md).

No TTS model or voice asset is currently bundled. Do not assume a model is approved merely because its inference runtime is permissively licensed.

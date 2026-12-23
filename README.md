# AI Voice & Motion Studio

Android-first, offline Hindi + English text-to-speech studio. The application is being rebuilt natively with Kotlin and Jetpack Compose.

## Current milestone

- Native Android project structure and Compose Material 3 UI.
- Hindi / English language selection.
- Text editor, word and character counts, estimated speech duration.
- Speaking-speed control.
- TXT and DOCX text import using Android platform APIs.
- WAV generation through an installed Android TTS provider.
- Generated-audio playback and sharing.
- SRT / WebVTT export. Current cue timing is approximate and is not guaranteed to be word-synchronized.
- Speech uses the phone's installed voice provider. Offline availability and voice choices depend on the device.
- No bundled neural TTS model or voice assets yet; model integration remains blocked pending a complete license/provenance review.

## Build

The canonical build runs in GitHub Actions. Open **Actions → Android build → Run workflow** to build a debug APK. The workflow runs Android Lint and uploads the APK plus a resolved runtime dependency report.

Toolchain pinned in the project:
- Android Gradle Plugin 9.4.1
- Gradle 9.8.1 (GitHub Actions)
- Kotlin / Compose compiler plugin 2.5.0
- Jetpack Compose BOM 2026.12.00
- AndroidX Activity Compose 1.13.1
- JDK 17
- Android compile SDK 37.2; target SDK 37; minimum SDK 26

## License policy

Commercial distribution must not require royalties, per-use fees or mandatory licence payments. Attribution is acceptable; MPL-2.0 covered-file source obligations are acceptable while the rest of the app remains closed-source. Do not add a runtime, model, dataset or build dependency until its exact version, provenance, transitive dependencies, licence text and redistribution obligations have been checked. Current policy, inventory and unresolved items: [docs/LICENSE_AUDIT.md](docs/LICENSE_AUDIT.md).

No TTS model or voice asset is currently bundled. Do not assume a model is approved merely because its inference runtime is permissively licensed.

# AI Voice & Motion Studio

Android-first, offline-first Flutter app for Hindi and English text-to-speech with subtitle export.

## Current status

Foundation only. No TTS model or third-party runtime is included until its model weights, voice assets, data, runtime and transitive licenses pass the project's commercial-use audit.

## Local Android testing (no GitHub Actions)

On Windows with Flutter installed, run `flutter create . --platforms android`, connect an Android phone with USB debugging enabled, then run `flutter pub get` and `flutter run`. Builds and tests are local; this repository does not use GitHub Actions.

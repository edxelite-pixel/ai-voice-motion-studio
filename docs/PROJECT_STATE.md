# Project state — AI Voice & Motion Studio

Last updated: 2026-12-20

## Active project direction

The active project is the fresh native Android application in Kotlin + Jetpack Compose. Older Flutter/Windows project notes are historical reference only and must not be treated as the current source tree or implementation.

## Current verified baseline

- Repository: `edxelite-pixel/ai-voice-motion-studio`, branch `main`.
- Last verified Android build before this state update: Build #39, commit `442021828fd1f2d73c4619b66fc4eabbc1c258d3`; Android Lint and debug APK build succeeded.
- App supports Hindi/English selection, text entry, text metrics, speed control, TXT/DOCX import, WAV generation through an installed Android TTS provider, saved-audio playback/share, and SRT/VTT export.
- App does not bundle a neural TTS model or voice pack. Offline availability and voice options depend on the installed Android TTS provider.
- SRT/VTT cue timing is approximate in current real-world use and has been deferred. Do not spend more time changing subtitle timing until a reliable alignment strategy is selected.
- Advanced pause sliders are currently UI-only and are not applied to Android provider synthesis.
- No voice selection screen, voice preview, pronunciation dictionary, history, or batch generation is implemented in this native Android baseline yet.
- The Android app package ID is currently `com.edxelite.aivoicemotionstudio`.

## License and model gate

The project policy remains MIT/Apache-2.0-only for shipped third-party code and assets, with clear provenance and redistribution rights. Do not add GPL/AGPL/LGPL, non-commercial, CC-BY-NC, unclear-provenance, or research-only components.

The current license inventory is in `docs/LICENSE_AUDIT.md`. No reviewed Hindi + English neural TTS candidate has yet passed the complete model, voice, dataset, tokenizer/lexicon, phonemizer and Android-runtime audit. Do not bundle Kokoro or another candidate until the full chain is cleared. Android platform TTS is only a temporary provider-backed mode; it is not a bundled model.

## Next work, in order

1. Improve the current Android provider mode safely: enumerate installed offline voices by selected language, let the user choose a voice by its actual provider name, and add voice preview. Do not infer male/female gender from voice names; show only provider metadata that Android exposes.
2. Persist language, selected voice and speaking speed using Android app-private preferences.
3. Make the app's user-facing generation states and error handling reliable; verify file save/play/share paths and lifecycle behavior.
4. Add a real local history and batch workflow after the single-file flow is stable.
5. Continue model research and licensing audit in parallel. Only after a model passes the strict license/provenance gate should it replace the temporary platform TTS provider.
6. Revisit accurate subtitle alignment later; do not describe current SRT/VTT timing as exact.
7. Before release: package ID decision, third-party notices/credits, dependency report review, crash diagnostics, tests, memory/battery profiling, and Play Store policy review.
8. Plan photo + audio lip-sync as a separate module only after Module 1 is stable and every model/component license is cleared.

## Build discipline

- Preserve the known green toolchain unless a verified need requires a change.
- Build in GitHub Actions and inspect the actual run result after every code change.
- Do not claim a feature is tested on-device unless the owner has confirmed it.
- Make one focused change at a time; do not mix model integration, UI refactors and release changes in one commit.

# DviTTS-Nano to AI Voice Motion Studio integration plan

Status: design only. No production app files or dependencies changed.

## Existing production app boundary

The current app is a Kotlin/Jetpack Compose Android app (minSdk 26). Its speech generation is currently built around Android `TextToSpeech` and `synthesizeToFile`. It already owns WAV validation/storage, history, batch generation, merged story WAV, subtitle timing/export, and playback.

DviTTS-Nano's Android API at pinned upstream commit `b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087` exposes:
- `ModelStore.ready(context)`, `ModelStore.unpack(...)`, `ModelStore.verify(...)`, `ModelStore.open(...)`
- `DviTTS.say(text, voice, seed, lang, normalize, info)` returning a mono 24 kHz `FloatArray`
- `DviTTS.voices()`, `DviTTS.index`, and `DviTTS.close()`
- `AudioOut.wav(FloatArray, 24000)` and `AudioOut.play(...)`

Upstream API sources:
- https://github.com/codeprakhar25/dvitts-nano/blob/b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087/android/android/src/main/kotlin/ai/dvitts/android/DviTTSAndroid.kt
- https://github.com/codeprakhar25/dvitts-nano/blob/b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087/android/core/src/main/kotlin/ai/dvitts/DviTTS.kt

## Safe integration shape

Do not replace the existing TTS implementation in one step. Add a speech-engine boundary with two implementations:
1. Existing Android system TTS engine (current default/fallback).
2. DviTTS engine (opt-in, only after legal clearance and model import).

The DviTTS adapter should:
- Load model once on a dedicated background executor; never block Compose's main thread.
- Keep one `DviTTS` instance alive while the neural engine is selected; close sessions on engine switch/app lifecycle shutdown as appropriate.
- Map supported preset labels from `voices/index.json` to language and gender metadata; never expose source speaker identity as the label.
- Generate audio into an internal temporary PCM/WAV file, validate it, then hand it to the existing save/history/subtitle pipeline.
- Keep generated WAV at 24 kHz mono PCM16; do not assume the current system-TTS sample rate.
- Generate subtitle cues from chunk information and measured audio duration; do not reuse inaccurate timing assumptions from system TTS.
- Keep AudioSeal watermark enabled by default.
- Preserve existing system-TTS path and all existing app features if model absent, load fails, unsupported script is entered, or memory is insufficient.
- Provide explicit UI state for model not imported, verifying, ready, loading, generating, and error.
- Add a low-memory strategy: default 4 threads only after device tests; consider lower thread count/memory mode on constrained devices.
- Make generation cancellable between chunks, and never leave partial WAV files in history.

## Integration phases

### Phase A — compliance and dependency lock
- Complete exact ONNX Runtime Android AAR native SBOM/build provenance and Eigen/MPL-2.0 source/notice package.
- Verify model weights and individual voice embeddings redistribution rights and exact CC BY attribution.
- Bundle required Apache-2.0, MIT, CC BY 4.0, MPL-2.0 and third-party notices.
- Lock exact model ZIP SHA-256 and source commits.

### Phase B — isolated engine spike
- Add a research-only Android screen or separate sample app, not the production UI.
- Import model using Android document picker and verify manifest before opening.
- Test load/unload, one Hindi and one English phrase, WAV export, memory/latency, repeated generation, interruption and cleanup.
- Compare saved WAV playback against the upstream demo output.
- Validate no crash/leak after repeated open/close cycles.

### Phase C — production adapter
- Implement the engine interface and DviTTS adapter behind a feature flag.
- Keep Android system TTS as default fallback.
- Connect neural audio to the existing WAV/history/subtitle pipeline.
- Add licence credits and synthetic voice disclosure.
- Do not remove the existing system TTS option.

### Phase D — rollout
- Internal testing on the known Samsung SM-S928B first.
- Test lower-memory Android devices before enabling neural TTS broadly.
- Enable DviTTS only on supported ABIs/devices after measured memory limits are defined.

## Current decision

The user's Samsung SM-S928B device test has demonstrated successful model loading and clear Hindi/English audio. Reported benchmark: 4 threads, 0.722 average RTF across 8 benchmark items, 836 MB model-loaded memory and 1,082 MB peak RSS. This is a positive result for that phone only, not a universal device guarantee.

**No production app integration is approved yet.** The remaining compliance gate is the exact ONNX Runtime native binary provenance/SBOM and model/voice asset redistribution review. This plan intentionally avoids changing the stable production app before those gates pass.

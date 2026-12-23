# Real DviTTS-Nano Android ONNX probe

This is an isolated research APK. It does not add ONNX Runtime or neural TTS to the production app.

## Prepare the model ZIP

1. Download the **phone-only** snapshot of the official `prakharkhatri/dvitts-nano` repository at the reviewed revision:
   `64d8dc359770a59ec46cbc1a1d2e19390119330f`.
2. Exclude laptop-only files and keep the package root containing `config.json`, `manifest.json`, the five ONNX graphs, tokenizer/frontend files and `voices/`.
3. Create a ZIP from that package root. The ZIP may contain the package files directly or one enclosing folder.
4. Keep the ZIP on the Android phone. Do not use a model ZIP from an unknown source.

The research APK does not download model binaries or upload them to GitHub. Model asset redistribution rights are still being reviewed.

## Run on the Android phone

1. Download the `android-dvitts-real-model-probe` artifact from the successful GitHub Actions run and install `android-dvitts-real-model-probe-debug.apk`.
2. Open **VITS Android Smoke Test**.
3. Tap **Select and verify model ZIP** and choose the ZIP you prepared.
4. Wait for the installer to report PASS. It checks the archive SHA-256 while copying, then verifies the publisher manifest MD5 checksums and required phone-package layout.
5. Tap **Load real ONNX graphs + run VAD**.
6. Share the full PASS/FAIL text shown by the app.

## What this test proves

- The selected archive can be safely imported by the same verified Kotlin installer used in the project.
- Android ONNX Runtime 1.32.0 can create sessions for the five real config-declared graphs: S1, MF, decoder, waveform and VAD.
- The real Silero VAD graph can execute a small CPU inference with finite output and recurrent state.

The four DviTTS synthesis graphs are session-load tested only in this stage. This is **not** a complete DviTTS speech-generation pipeline, does not yet prove Hindi/English audio output, and is not a performance or licence approval.

## Integrity note

The APK computes the selected ZIP's SHA-256 locally and passes that value into the installer, so it detects corruption during the import copy. The publisher manifest is then checked for file integrity. This does not cryptographically authenticate the source revision by itself; use only the official reviewed Hugging Face snapshot revision above. The previously recorded deterministic CI archive hash identifies the CI repack and may differ from a ZIP created on the phone.

## Device and privacy

The probe runs graph loading/inference locally on the Android phone. It does not send model files or text to a server. The first model acquisition may require internet; after the model is imported, this probe's model loading and VAD test are local. The production app remains unchanged and continues to use Android system TextToSpeech.

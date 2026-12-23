# Android ONNX Runtime feasibility — 2026-12-23

## Current Android app baseline

- Native Android app: Kotlin + Jetpack Compose.
- Package: `com.edxelite.aivoicemotionstudio`.
- Current app `minSdk = 26`; current compile SDK is Android 37.2.
- Production app still uses the installed Android TTS provider as a temporary fallback. No neural model/runtime is wired into production.

## Runtime candidate

- Artifact: `com.microsoft.onnxruntime:onnxruntime-android:1.32.0`.
- Packaging: Android AAR from Maven Central.
- Maven metadata declares MIT. This is a useful initial licence signal, not a complete audit of every native binary/third-party notice inside the AAR.
- Official ONNX Runtime mobile guidance lists Android Java/C/C++ through `onnxruntime-android`, CPU as the default execution provider, and NNAPI/XNNPACK as Android acceleration options.
- Official NNAPI documentation requires Android 8.1+ (API 27+) for that provider. Our app minimum is API 26, so NNAPI cannot be the baseline for every supported device; CPU remains the compatibility baseline.
- Official XNNPACK documentation describes it as an Android/iOS CPU acceleration provider. Performance remains device/model-specific.

## Exported graph under test

- Source is the tiny synthetic ESPnet VITS ONNX graph emitted by successful PyTorch/VITS research run #57 (workflow run ID `51200226351`).
- Exporter: pinned ESPnet-ONNX commit `3c2cb0dafd885746073831ef4dd97d13aa8d61e1`.
- Opset: 18.
- Linux CI already passed ONNX full checker and ONNX Runtime CPU parity against the patched PyTorch wrapper for text lengths 2 and 6.
- This is a synthetic architecture/runtime smoke graph, not a trained Hindi/English voice model.

## Android validation being run

A separate instrumentation-only gate has been added:
- `app/src/androidTest/java/com/edxelite/aivoicemotionstudio/research/VitsOnnxRuntimeSmokeTest.kt`.
- ONNX Runtime is added only as an `androidTestImplementation` dependency; it is not a production `implementation` dependency and no production Kotlin code was changed.
- The test downloads the exact graph artifact from run #57, loads it through the Android Java API, and runs CPU inference for two input lengths (2 and 6), checking expected input/output names and finite tensor values.
- Workflow: `.github/workflows/android-onnx-runtime-smoke.yml`.
- Emulator target is x86_64 / API 35. A passing emulator run proves Android AAR/JNI/operator compatibility on that emulator only; it does not prove ARM64 phone performance.

## Decision and remaining gates

- Do not integrate ONNX Runtime or the graph into the production app yet.
- First require the Android emulator instrumentation test to pass.
- Then inspect the exact AAR contents/native ABI inventory and third-party notices; Maven POM metadata alone is insufficient for final licence approval.
- Then run a small ARM64 physical-device test: model load, first inference, repeated inference, peak memory, latency/real-time factor, output WAV sanity and thermal behaviour.
- Separately audit the full ESPnet/exporter/PyTorch build dependency and licence chain. The successful synthetic VITS training and ONNX tests do not clear every component for commercial distribution.
- The Hindi/English frontend, tokenizer/G2P, training data/voice rights, and quality of a real trained voice remain unresolved.

## Sources

- ONNX Runtime Android installation: https://onnxruntime.ai/docs/install/
- ONNX Runtime mobile deployment and execution providers: https://onnxruntime.ai/docs/tutorials/mobile/
- ONNX Runtime NNAPI requirements: https://onnxruntime.ai/docs/execution-providers/NNAPI-ExecutionProvider.html
- ONNX Runtime XNNPACK provider: https://onnxruntime.ai/docs/execution-providers/Xnnpack-ExecutionProvider.html
- Maven Central AAR metadata: https://central.sonatype.com/artifact/com.microsoft.onnxruntime/onnxruntime-android/1.32.0

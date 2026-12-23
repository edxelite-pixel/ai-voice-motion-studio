# DviTTS-Nano Android build and audit record — 2026-12-23

## Build result

**PASS — pinned upstream Android library and demo build.**

- Upstream: https://github.com/codeprakhar25/dvitts-nano
- Pinned source commit: `b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087`
- Project workflow commit: `9512ce063c5ab0edcd8957f7f14d9b81ebec6d19`
- GitHub Actions run: https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/runs/51269523371
- Run ID: `51269523371`
- Result: success. Android SDK setup, source pin verification, Android library release build, demo debug APK build, dependency graph capture, and artifact upload all completed.
- Artifact: `dvitts-nano-android-source-audit`, 22,556,716 bytes, retained until 2027-01-22.
- Artifact SHA-256: `880dbb5eba8fdaab106aabaa5e88775297b32d4f52812218cc5b406bda3864f63`

## What the artifact contains

- `android-release.aar` — built Android library.
- `demo-debug.apk` — built demo application.
- `dvitts-android-runtime-dependencies.txt` — resolved Android library release runtime graph.
- `dvitts-demo-runtime-dependencies.txt` — resolved demo debug runtime graph.

The library runtime graph resolves to the project core/Kotlin standard library and `com.microsoft.onnxruntime:onnxruntime-android:1.32.0`. The Python `num2words` package does not appear in this Android runtime graph. The demo has a much larger AndroidX/Compose/coroutines dependency graph; it is a reference demo, not a reason to import all demo UI dependencies into our app.

The built demo APK contains `libonnxruntime.so` and `libonnxruntime4j_jni.so` under `lib/arm64-v8a/`. The inspected APK archive has only this ABI directory and contains `META-INF/LICENSE-1DS`; no complete third-party notice inventory was present in the APK archive listing. The AAR is a small wrapper artifact; ONNX Runtime is resolved as a separate Maven runtime dependency rather than embedded in that AAR.

## What this proves

1. The pinned DviTTS Android Kotlin source compiles into a release AAR.
2. The upstream demo compiles into a debug APK.
3. The Android-specific runtime dependency graph is now captured, rather than inferred from the Python package.
4. The Android frontend does not pull the LGPL Python `num2words` package into its resolved runtime graph.

## What this does not prove

- It does not prove that the DviTTS ONNX model weights or preset voice assets are cleared for redistribution.
- It does not prove the exact licence/version of every native object linked into ONNX Runtime's Android shared libraries.
- It does not prove Hindi/English synthesis on our target phone, audio quality, latency, memory use, or compatibility with the actual model files.
- It does not approve copying the AAR, ONNX Runtime, model weights, voices, or demo UI into the production app.
- The debug demo APK is built for the arm64-v8a ABI shown in its archive; this is not a complete ABI compatibility matrix.

## Licence and product gates still open

- DviTTS model card declares Apache-2.0 for the package, and separately discloses CC-BY-4.0 training corpora and preset-voice speakers. Preserve attribution and verify the exact asset rights and redistribution terms before bundling any model/voice files.
- The published Python frontend uses LGPL-2.1 `num2words`; do not ship that Python frontend. The Android build's resolved runtime graph does not include it.
- The Android Kotlin number-normalization source and MIT-derived Hindi/Indic tables still need a full source-level and attribution review.
- ONNX Runtime 1.32.0 remains research-only until the native binary component/SBOM and MPL-2.0 source-availability obligations are mapped to the exact shipped ABI binaries.
- The model package, tokenizer, preset voices, AudioSeal watermark and all third-party data/code notices need an asset-by-asset inventory.

## Next technical gate

Create an isolated Android feasibility test using the actual pinned DviTTS-Nano model files and the built Android runtime, without changing the production app. Verify model file hashes, load each required ONNX graph, run one short Hindi and one English synthesis, save WAV output, and record peak memory, first-audio latency, real-time factor and failures on the target phone. Do not proceed to production integration unless the test succeeds and the licence gates are separately cleared.

# DviTTS-Nano isolated Android phone test

This is a research-only test. It does not modify or replace the production TTS app.

## Files

1. Test APK: open https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/runs/51270480929 and download the `dvitts-nano-android-source-audit` artifact. Inside it, install `demo-debug.apk`.
2. Official model package (about 351 MB): https://github.com/codeprakhar25/dvitts-nano/releases/download/v1.0/dvitts-nano-v1.0.zip

The model package SHA-256 checked by CI is:
`ccda7ff6ca30968f5b85705cafae59b9aab71c9cd7b577b19d5545d35113d59f`.

## Phone test steps

1. Download the APK and model ZIP to the Android phone.
2. Install the debug APK. Android may ask permission to install from the browser or file manager you used.
3. Open DviTTS. On the first screen, choose **Choose .zip file** and select `dvitts-nano-v1.0.zip`. Wait for model setup and file verification to finish.
4. The Studio screen opens with Hindi selected. Keep the default Hindi sample, select a Hindi voice, and tap **Speak**. Listen to the result.
5. Select **English**, use the English sample, select an English voice, and tap **Speak**.
6. Open **Settings → Phone bench** and wait for the benchmark to finish.
7. In Settings, tap **Copy log** and paste the full log into this project chat. If possible, also share one Hindi WAV and one English WAV from the app's Share button.

## What we need to learn

- Does the real Hindi model load and speak?
- Does the real English model load and speak?
- Does the app crash or run out of memory?
- What are the reported load time, memory, real-time factor, and first-audio latency?
- Is the pronunciation and audio quality acceptable?

The app's model setup checks the model package manifest. CI has independently verified all 32 required model-package hashes. Audio carries the model's AudioSeal watermark. Preset voices are CC BY 4.0 dataset speakers; do not use them to impersonate real people.

## Important limits

- This is the upstream DviTTS demo, not an integration into our production app.
- The built APK contains arm64-v8a native libraries only. It is suitable only for a compatible 64-bit ARM Android device.
- ONNX Runtime native SBOM/MPL-2.0 obligations are not yet fully cleared. This isolated feasibility test is not production approval.
- Do not publish or redistribute the APK/model package as our product.

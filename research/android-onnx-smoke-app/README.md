# Physical Android ONNX smoke test

This is an isolated research APK. It does not add ONNX Runtime to the production app.

The APK embeds the exact tiny synthetic VITS ONNX graph exported by the successful research workflow. On a physical Android phone:

1. Install `android-onnx-smoke-app-debug.apk`.
2. Open **VITS Android Smoke Test**.
3. Tap **Run Android CPU inference test**.
4. A successful run displays `PASS`; otherwise share the full `FAIL` message.

The test checks model loading, the expected input/output names, and finite CPU inference for two input lengths. It is not a trained Hindi/English voice model, a performance benchmark, or a licence approval.

The GitHub Actions workflow builds the APK and uploads it as the `android-onnx-physical-device-smoke` artifact. The workflow cannot access a phone physically connected to the user's computer, so the on-device button test must be run on the phone itself.

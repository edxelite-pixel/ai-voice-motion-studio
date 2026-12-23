# Android CPU runtime alternatives after ONNX Runtime AAR audit — 2026-12-23

## Context

The synthetic VITS graph passed ONNX Runtime CPU inference on the owner's physical Android phone. However, the exact Microsoft Android AAR (1.32.0) is not cleared for production redistribution under this project's strict MIT / Apache-2.0 / BSD-only allowlist. Its POM says MIT, but the AAR has no complete native third-party notice/SBOM. Upstream v1.32.0 notices include Eigen under MPL-2.0; the Android-specific binary mapping is not yet proven. See `docs/ONNXRUNTIME_ANDROID_AAR_LICENSE_AUDIT_2026-12-23.md`.

## Runtime alternatives to investigate

### 1. ExecuTorch — first technical candidate

- Upstream project states the framework is BSD-licensed.
- Official documentation provides Android Java/Kotlin APIs and a packaged Android runtime.
- The deployment path starts with a PyTorch model, captures it using `torch.export`, lowers it to a backend, and runs a `.pte` program on device.
- XNNPACK is a documented CPU backend for Android.
- This is architecturally attractive because our source model is ESPnet VITS in PyTorch; it may avoid the ONNX Runtime AAR entirely.
- Not approved yet: inspect exact release source, Android AAR/native libraries, all bundled backend dependencies/notices, export support for our exact VITS operators/dynamic shapes, and compatibility with our pinned PyTorch 2.16.0 source build.
- Risk: ExecuTorch's export/lowering and runtime APIs evolve; the current PyTorch/ExecuTorch version pair may require newer PyTorch or additional kernels. A small real export experiment must decide this.

### 2. ncnn — second technical candidate

- Upstream describes ncnn as BSD-3-Clause, mobile-focused C++ inference, no third-party runtime dependencies, CPU/Vulkan support, and ONNX/PyTorch conversion through pnnx.
- The project also has separate third-party components in its source distribution; audit the exact Android binary/source package before approval.
- Main risk is graph/operator coverage: the exported VITS graph uses dynamic sequence/waveform shapes and flow/attention operations. pnnx's supported-operator list must be checked and a conversion + numerical parity test is mandatory.
- Treat as a fallback experiment, not a chosen runtime.

### 3. MNN — not selected yet

- Upstream README declares Apache-2.0.
- It acknowledges a broad set of referenced projects, including projects with varied licences. Its exact Android runtime package and transitive native components require a full allowlist audit.
- No VITS operator-coverage or export parity proof is currently available.

## Recommended next experiment

1. Keep production app unchanged.
2. Pin a stable ExecuTorch release and matching source revision.
3. Audit the exact Android AAR and XNNPACK/native dependency notices against MIT / Apache-2.0 / BSD only.
4. Attempt `torch.export` / ExecuTorch export of the existing tiny synthetic ESPnet VITS generator with the exact required operators and dynamic token lengths.
5. Run ExecuTorch CPU/XNNPACK inference on host and compare waveform/attention/duration to PyTorch.
6. If export and parity pass, build an isolated Android physical-device smoke APK and test on the same phone.
7. If export fails due unsupported operators/dynamic shapes, inspect ncnn/pnnx coverage as the next bounded experiment.

## Evidence and limits

- ExecuTorch Android API, export workflow and XNNPACK route: official PyTorch documentation.
- ExecuTorch licence: upstream repository declares BSD.
- ncnn mobile runtime, conversion and licence: upstream Tencent documentation/repository.
- MNN licence: upstream Alibaba repository.
- No runtime has been approved or added to the production app by this report.

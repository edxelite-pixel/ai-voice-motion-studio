# ONNX Runtime Android 1.32.0 — MPL/Eigen source availability record

Status: provisional engineering assessment; exact published Android binary link map/SBOM has not been obtained.

## Artifact examined

- DviTTS-Nano Android demo APK from project workflow run 51270480929:
  https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/runs/51270480929
- APK contains `lib/arm64-v8a/libonnxruntime.so` (36,307,784 bytes) and `libonnxruntime4j_jni.so` (122,192 bytes).
- Resolved Android runtime dependency: `com.microsoft.onnxruntime:onnxruntime-android:1.32.0`.
- APK ABI inventory: arm64-v8a only.
- ELF dynamic dependency inspection identifies Android system libraries only; it cannot identify static/header-only code compiled into the shared object.

## Source-level evidence at ONNX Runtime rel-1.32.0

Pinned upstream source:
https://github.com/microsoft/onnxruntime/tree/rel-1.32.0

Relevant files:
- Third-party notices (includes Eigen under MPL-2.0):
  https://github.com/microsoft/onnxruntime/blob/rel-1.32.0/ThirdPartyNotices.txt
- Android default full AAR settings:
  https://github.com/microsoft/onnxruntime/blob/rel-1.32.0/tools/ci_build/github/android/default_full_aar_build_settings.json
- Android AAR build script:
  https://github.com/microsoft/onnxruntime/blob/rel-1.32.0/tools/ci_build/github/android/build_aar_package.py
- CPU provider CMake:
  https://github.com/microsoft/onnxruntime/blob/rel-1.32.0/cmake/onnxruntime_providers_cpu.cmake
- Eigen fetch declaration:
  https://github.com/microsoft/onnxruntime/blob/rel-1.32.0/cmake/external/eigen.cmake
- Eigen source pin:
  https://github.com/microsoft/onnxruntime/blob/rel-1.32.0/cmake/deps.txt
- ORT's Eigen patches:
  https://github.com/microsoft/onnxruntime/tree/rel-1.32.0/cmake/patches/eigen

The upstream default full Android AAR settings enable CPU, NNAPI, XNNPACK and WebGPU providers. The CPU provider CMake declares Eigen as an include dependency. ORT's dependency pin identifies Eigen 5.0.1 (mirror archive commit `bc3b39870ecb690a623a3f49149a358b95c5781d`) and applies two upstream patch files during the build.

This is strong source/build-configuration evidence that Eigen is part of the standard Android full-build dependency graph. It is not a binary link map proving the exact Eigen translation units/headers retained by the particular Maven AAR that was resolved in this project. The upstream Maven artifact may be produced by a build configuration that differs from the checked-in default; the exact binary build provenance remains unverified.

## MPL-2.0 handling plan if Eigen code is included

- Include the MPL-2.0 text and retain the Eigen copyright/licence notices.
- Make the corresponding Eigen 5.0.1 source available, together with the exact ORT-applied patch files and instructions needed to reconstruct the patched source form.
- Do not imply that the whole Android application or unrelated files must be open-sourced. MPL obligations attach to covered files and modifications, not the entire larger application.
- If our team modifies any MPL-covered Eigen file, publish that covered file's source and our modifications under MPL-2.0 as required.
- Keep the ONNX Runtime rel-1.32.0 source and build metadata available as the source/provenance reference for the native runtime itself, subject to its own MIT and third-party notices.

## Decision

**Not yet production-cleared.** Before shipping, obtain one of:
1. Microsoft's build SBOM/link map or written confirmation for the exact `onnxruntime-android:1.32.0` AAR/arm64 binary; or
2. Rebuild a pinned ONNX Runtime Android AAR ourselves from the audited source/configuration, retain build logs and generated SBOM, and publish the corresponding source/notice bundle.

Until then, treat Eigen/MPL-2.0 as a likely relevant component and prepare source availability rather than assuming it is absent. This record is an engineering compliance note, not legal advice.

# ONNX Runtime Android 1.32.0 AAR licence inventory — 2026-12-23

## Decision

**Technically promising; production redistribution remains on hold pending a complete native-component inventory.** The Android physical-device CPU inference smoke test passed. The project policy was revised on 2026-12-23 to accept MPL-2.0 for dependencies, provided covered source and modifications are made available and notices/source-access instructions are supplied. Therefore Eigen's MPL-2.0 notice is no longer, by itself, a reason to reject this AAR. However, the POM and embedded Java notice still do not establish the licence and exact version of every native object linked into the shipped `.so` files. Keep ONNX Runtime in the isolated research test app until that inventory and redistribution obligations are verified.

## Exact artifact inspected

- Maven coordinate: `com.microsoft.onnxruntime:onnxruntime-android:1.32.0`
- AAR SHA-256: `8e8dbb412ed4939675a157702f0c1e3621b436a645af7f7244536ac20bfad628`
- POM SHA-256: `929d24f6eb184096113b34dfcc81944492aba3ed4f49df689e49bf22e56bce37`
- AAR entry count: 42.
- Native libraries present: `libonnxruntime.so` and `libonnxruntime4j_jni.so` for arm64-v8a, armeabi-v7a, x86 and x86_64.
- The AAR contains no standalone `LICENSE`, `NOTICE` or `ThirdPartyNotices` file.
- `classes.jar` contains `META-INF/LICENSE-1DS`, which is Apache-2.0.
- POM declares MIT. That declaration is useful metadata, but does not supersede the licences of bundled third-party code.

## Upstream source cross-check

Pinned upstream source inspected at ONNX Runtime tag `v1.32.0`:
- `java/build-android.gradle` builds the Android AAR from native libraries supplied by the build and includes Java source sets. It does not itself enumerate the native libraries' complete third-party licence inventory.
- `cmake/CMakeLists.txt` and `cmake/external/onnxruntime_external_deps.cmake` show the native build's dependency graph and include Eigen in the ONNX Runtime target dependency set.
- Upstream `ThirdPartyNotices.txt` lists Eigen under Mozilla Public License 2.0, alongside other components. This is a source-release-wide notice, not proof by itself that every listed component is present in this exact Android AAR.

## Updated policy impact (2026-12-23)

MPL-2.0 is now an accepted dependency licence under the project policy. If MPL-covered code is distributed in the AAR, the release must preserve the applicable notices and provide recipients a practical way to obtain the corresponding source for the covered files, including any modifications made by the distributor. The rest of the proprietary app can remain closed-source.

This policy change removes the earlier blanket MPL objection, but does **not** establish which third-party objects are actually linked into each Android ABI's `libonnxruntime.so`. The exact Eigen version, whether Eigen code is present in each shipped binary, other native dependencies, and the source-offer obligations remain unverified. Do not add this dependency to the production app until those points are mapped.

## What is proven

- The isolated Android phone smoke test ran ONNX Runtime CPU inference successfully for the synthetic VITS graph.
- The test does not prove real Hindi/English voice generation, speed, memory suitability, full model compatibility, or licence clearance.
- No production app dependency or production neural-engine code has been added.

## Next gate

1. Obtain an Android ABI-specific native dependency/SBOM or build/link manifest for the exact 1.32.0 AAR, and map each linked component to its licence.
2. If any shipped component is outside MIT/Apache-2.0/BSD, reject this AAR for the product and evaluate an allowlist-clean runtime/build instead.
3. Keep the existing phone PASS as a technical milestone only.

# ExecuTorch Android AAR inventory — 2026-12-23

## Result

The exact ExecuTorch 1.6.0 XNNPACK AAR was downloaded from the release S3 path and its publisher-provided SHA-256 checksum passed.

- Artifact: `org.pytorch:executorch-android:1.6.0` direct AAR
- AAR SHA-256: `e7b396227f0911938d4e6e3a6d1fbb1a4c2cffb243faf7a513d7d3f9c96a1cc7`
- AAR entries: 10
- Native libraries: `jni/arm64-v8a/libexecutorch.so`, `jni/x86_64/libexecutorch.so`
- No LICENSE/LICENCE/NOTICE/COPYING/THIRDPARTY file was found in the AAR or its nested JAR.
- The S3 AAR has no Maven POM, so dependency metadata is not embedded.

## Native dependency finding

ELF `DT_NEEDED` inspection of both ABI libraries found:

- `libfbjni.so` — external dependency; must be supplied and audited separately.
- Android platform libraries: `libjnigraphics.so`, `libm.so`, `liblog.so`, `libdl.so`, `libc.so`.

The official ExecuTorch 1.6 Android documentation instructs direct-AAR users to add:
- `com.facebook.fbjni:fbjni:0.7.0`
- `com.facebook.soloader:nativeloader:0.10.5`
- `androidx.core:core-ktx:1.13.1`
- `org.jetbrains.kotlin:kotlin-stdlib:1.9.23`

These dependencies are not yet individually audited here. The official documentation also says the Java/Kotlin Module and task-level APIs are experimental; stable C++ runtime use is available when API stability is required.

## ABI impact

The inspected AAR only contains arm64-v8a and x86_64. This is compatible with a modern 64-bit ARM Android phone, but does not support 32-bit ARM-only devices.

## Decision

**Not approved for production yet.** The AAR checksum and inventory pass, but the bundled runtime's complete component/licence provenance is not established, and the FBJNI/SoLoader/AndroidX/Kotlin dependencies still require exact-version review. Keep this candidate in research only. No production dependency was added.

## Evidence

- GitHub Actions run: https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/runs/51229894873
- Exact AAR SHA-256: `e7b396227f0911938d4e6e3a6d1fbb1a4c2cffb243faf7a513d7d3f9c96a1cc7`
- Official Android integration documentation: https://docs.pytorch.org/executorch/1.6/using-executorch-android.html

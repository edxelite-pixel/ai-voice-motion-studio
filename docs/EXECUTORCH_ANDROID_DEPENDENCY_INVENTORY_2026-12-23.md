# ExecuTorch Android dependency inventory — 2026-12-23

## CI result

- Workflow: `ExecuTorch Android dependency licence inventory`
- Run ID: `51230252307`
- Result: **PASS**
- Commit tested: `2d10374e8ce0004d4a9c44ac0490efa363509997`
- Artifact ID: `17619833069`

Gradle resolved the four exact dependencies listed by the official ExecuTorch 1.6 Android direct-AAR instructions and all their transitive dependencies.

## Resolved artifacts

The captured artifact contains 22 dependency archives:

- FBJNI 0.7.0
- NativeLoader 0.10.5
- AndroidX Core KTX/Core 1.13.1
- AndroidX Annotation 1.6.0 and Annotation Experimental 1.4.0
- AndroidX Collection 1.0.0
- AndroidX Concurrent Futures 1.1.0
- AndroidX Interpolator 1.0.0
- AndroidX Lifecycle Runtime/Common 2.6.2
- AndroidX Arch Core Common/Runtime 2.2.0
- AndroidX Profile Installer 1.3.0
- AndroidX Startup Runtime 1.1.1
- AndroidX Tracing 1.0.0
- AndroidX Versioned Parcelable 1.1.1
- Kotlin Standard Library 1.9.23
- Kotlin Annotations 13.0
- Kotlin Coroutines Android/Core JVM 1.6.4
- Guava ListenableFuture 1.0

The complete Gradle dependency tree and all downloaded archives are retained in GitHub Actions artifact `executorch-android-dependency-audit` (artifact ID `17619833069`).

## Licence status

The dependency-resolution workflow is an inventory, not a licence approval. The 22 downloaded JAR/AAR archives did not contain embedded LICENSE/NOTICE files at their archive roots. Therefore, licence metadata must be checked against the exact-version upstream POMs and source tags, and native binary contents/provenance must be checked separately.

No dependency is approved for production redistribution by this workflow alone. In particular, the ExecuTorch 1.6.0 AAR itself still has no embedded notice file and its complete native component provenance is not established.

## Torch version compatibility gate

The project-built PyTorch source is v2.16.0, while the official ExecuTorch 1.6.0 release installation instructions pair it with PyTorch 2.15.0. Do not assume the current v2.16.0 build can export a compatible ExecuTorch program. The next technical experiment must use the documented 2.15.0 pairing in an isolated research workflow, export a small synthetic VITS graph, and verify it with the exact Android 1.6.0 runtime before considering any production integration.

## Decision

**Research only; not production approved.** No dependency has been added to the production Android app. The next step is a host-side export compatibility experiment, followed by an isolated physical-device runtime test if export succeeds.

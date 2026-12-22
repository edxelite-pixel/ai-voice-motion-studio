# PyTorch 2.11 source-build feasibility audit — 2026-12-21

## Scope

Follow-up to `PYTORCH_CPU_WHEEL_AUDIT_2026-12-21.md`. This review pins the exact third-party submodules and checks whether the official CMake configuration has a supported way to remove the remaining CPU math and formatting dependencies. It is source inspection only: no PyTorch package was installed and no source build was run.

## Confirmed build switches

- PyTorch v2.11.0 declares `USE_OPENMP` as an option, default ON. With `USE_OPENMP=OFF`, Caffe2 selects the native ATen thread-pool backend instead of OpenMP. This is a supported route to avoid the Linux wheel's bundled `libgomp.so.1` and the Windows wheel's bundled Intel OpenMP runtime.
- `USE_SYSTEM_SLEEF=ON` does not remove SLEEF. It changes the dependency from PyTorch's vendored submodule to a system-provided SLEEF library.
- No `USE_SLEEF=OFF` option exists in the pinned v2.11.0 top-level CMake options. In `aten/src/ATen/CMakeLists.txt`, desktop builds append `sleef` to `ATen_CPU_DEPENDENCY_LIBS` whenever `NOT EMSCRIPTEN AND NOT INTERN_BUILD_MOBILE`.
- The SLEEF block is skipped when `INTERN_BUILD_MOBILE` is true, but PyTorch only sets that flag automatically for Android/iOS targets or when `BUILD_PYTORCH_MOBILE_WITH_HOST_TOOLCHAIN` is set. Mobile mode changes other build behavior too: it selects Eigen instead of the normal desktop BLAS preference, uses native threading, skips several desktop-only dependencies/headers, and is not documented as a supported desktop Python training build. Do not treat this as a clean or supported workaround without a separate successful host-Python build and full tests.
- Runtime `ATEN_CPU_CAPABILITY=default` only selects the generic CPU dispatch path. It does not remove AVX2/AVX512 code from the binary or remove the SLEEF link dependency.

## Exact third-party source pins

### SLEEF

- PyTorch v2.11.0 pins submodule `third_party/sleef` to `shibatch/sleef` commit `5a1d179df9cf652951b59010a2d2075372d67f68`.
- The exact pinned `LICENSE.txt` is Boost Software License 1.0 (BSL-1.0), not MIT/Apache/BSD.
- ATen's AVX2 and AVX512 float vector headers include `sleef.h` and call SLEEF vector math functions (for example exp/log/trigonometric/power functions). SLEEF is therefore not just an unused notice file in the ordinary desktop CPU build.
- Decision: the standard desktop source build remains blocked by the project's strict licence allowlist unless a first-party replacement/patch is developed and tested, or the project owner explicitly changes the policy. Do not silently substitute a system SLEEF package; it has the same licence issue.

### fmt

- PyTorch v2.11.0 pins `third_party/fmt` to `fmtlib/fmt` commit `407c905e45ad75fc29bf0f9bb7c5c2fd3475976f`.
- The exact `LICENSE` contains the MIT licence followed by an explicitly optional exception that permits object-code redistribution without carrying the MIT notices. The exception adds permission; it does not add a restriction. Nevertheless, the wheel audit inventory labels this entry "MIT with exception", so keep it marked for explicit policy review rather than silently normalizing it to plain MIT.
- Desktop CMake always adds fmt and links `fmt::fmt-header-only` into Caffe2 dependencies. It is not conditional on CUDA or OpenMP.
- Decision: fmt is a much smaller policy question than SLEEF. Preserve its MIT notice and do not rely on the optional exception unless the exact redistribution scenario requires it.

## Practical consequence

The official wheel route remains unsuitable under the current policy:
- Linux CPU wheel: bundled `libgomp.so.1` has GPLv3 + GCC Runtime Library Exception provenance; reject.
- Windows CPU wheel: bundled `libiomp5md.dll` exact provenance/redistribution notice remains unverified; do not approve.

A custom desktop build with `USE_OPENMP=OFF` removes the OpenMP runtime concern, but it does **not** solve SLEEF. The exact pinned SLEEF is BSL-1.0 and is a normal desktop ATen CPU dependency. The mobile-only CMake branch that skips SLEEF is not yet proven to produce a usable desktop Python training package.

## Next technical gate

1. Inspect whether PyTorch's CPU capability build can be configured to omit AVX2/AVX512 translation units and their SLEEF vector math calls while retaining a usable generic CPU build. Runtime dispatch selection alone is insufficient.
2. If there is no supported build knob, estimate a narrowly scoped first-party vector-math fallback or stop this PyTorch route under the current licence policy.
3. Resolve fmt's optional exception interpretation without weakening the user's MIT/Apache/BSD-only policy.
4. Only after the native dependency closure is clean should we attempt an actual Torch import, VITS forward/backward smoke test, or training environment.

## Primary pinned source references

- PyTorch v2.11.0 top-level options: https://github.com/pytorch/pytorch/blob/v2.11.0/CMakeLists.txt
- PyTorch v2.11.0 ATen SLEEF dependency block: https://github.com/pytorch/pytorch/blob/v2.11.0/aten/src/ATen/CMakeLists.txt
- PyTorch v2.11.0 OpenMP selection: https://github.com/pytorch/pytorch/blob/v2.11.0/caffe2/CMakeLists.txt
- PyTorch v2.11.0 SLEEF submodule pin: https://github.com/shibatch/sleef/tree/5a1d179df9cf652951b59010a2d2075372d67f68
- Exact pinned SLEEF licence: https://github.com/shibatch/sleef/blob/5a1d179df9cf652951b59010a2d2075372d67f68/LICENSE.txt
- PyTorch v2.11.0 fmt submodule pin: https://github.com/fmtlib/fmt/tree/407c905e45ad75fc29bf0f9bb7c5c2fd3475976f
- Exact pinned fmt licence: https://github.com/fmtlib/fmt/blob/407c905e45ad75fc29bf0f9bb7c5c2fd3475976f/LICENSE
- PyTorch v2.11.0 CPU dispatch implementation: https://github.com/pytorch/pytorch/blob/v2.11.0/aten/src/ATen/native/DispatchStub.cpp


## Additional x86 CPU-capability build path found

PyTorch v2.11.0's `cmake/Modules/FindAVX.cmake` uses cached CMake results `CXX_AVX2_FOUND` and `CXX_AVX512_FOUND`. Its `CHECK_SSE` macro does not rerun a compiler probe when the corresponding `*_FOUND` variable is already defined. `cmake/Codegen.cmake` always emits the `DEFAULT` CPU capability, and only adds `AVX2` / `AVX512` variants when those variables are true.

This gives a **testable but unsupported experimental route** on x86_64:
- configure with `-DCXX_AVX2_FOUND=FALSE -DCXX_AVX512_FOUND=FALSE` to request only the generic DEFAULT ATen capability;
- patch the desktop ATen CMake SLEEF block so it does not create/link SLEEF when neither AVX2 nor AVX512 capability is compiled;
- audit all remaining SLEEF header and symbol references in the exact source closure, including JIT/Inductor/header-only code, before claiming the dependency is removed;
- build a CPU-only PyTorch package with `USE_OPENMP=OFF`, then inspect the resulting binaries for both `libgomp` and SLEEF symbols/DT_NEEDED entries and run import + autograd + VITS forward/backward tests.

Important limitations:
- This is not an upstream-supported PyTorch configuration; it requires a small maintained CMake patch.
- It intentionally removes AVX2/AVX512 ATen kernels, so CPU performance may be materially lower. VITS training throughput must be measured before relying on it.
- Runtime `ATEN_CPU_CAPABILITY=default` is not enough; the build-time capability variables and CMake SLEEF dependency must both be addressed.
- Other architecture-specific SLEEF paths (SVE/VSX/NEON) must remain excluded by the x86_64 build target, and optional LLVM/JIT/Inductor paths still need exact-source review.
- No configuration or build has yet been executed. This is a hypothesis to test, not a cleared dependency chain.

Relevant source:
- AVX feature probe/cache logic: https://github.com/pytorch/pytorch/blob/v2.11.0/cmake/Modules/FindAVX.cmake
- CPU capability generation: https://github.com/pytorch/pytorch/blob/v2.11.0/cmake/Codegen.cmake
- AVX2/AVX512 SLEEF includes: https://github.com/pytorch/pytorch/blob/v2.11.0/aten/src/ATen/cpu/vec/vec256/vec256_float.h and https://github.com/pytorch/pytorch/blob/v2.11.0/aten/src/ATen/cpu/vec/vec512/vec512_float.h


## Exact v2.11.0 optional SLEEF consumers checked

- `torch/csrc/jit/tensorexpr/llvm_codegen.cpp` looks up vector SLEEF symbols dynamically through `jit_->hasSymbol(sleefName)`. This code can fall back when the symbol is not present; it is not evidence that the shared library must always be bundled. The exact runtime path still needs a smoke test with no SLEEF library.
- `torch/_inductor/cpp_builder.py` adds the SLEEF library on Windows. Its Linux SLEEF include path is in the `config.is_fbcode()` branch, not the ordinary standalone Linux path. For a Linux-only CPU training build that does not use Inductor compilation, this looks avoidable; it does not clear the Windows route.
- The ordinary desktop ATen CMake dependency remains unconditional unless patched, so the build still needs the narrowly scoped CMake change described above.
- This review does not yet prove the entire Python/JIT/Inductor import and runtime closure is SLEEF-free. A source build plus binary and functional tests is still required.


## New upstream positive finding — current PyTorch development branch (pinned snapshot)

A follow-up check pinned the current upstream PyTorch main branch to commit `3c4f896e98b3c297f15b6ec1eefeaac05044b8fe` (committed 2026-12-21 UTC). This exact snapshot contains a documented build environment variable:

- `USE_CPU_VECTORIZATION=0` disables vectorized CPU kernel variants (AVX2, AVX512, VSX, ZVECTOR, SVE) and builds only scalar DEFAULT kernels.
- PyTorch's current `CONTRIBUTING.md` includes this setting in its recommended minimal CPU build configuration.
- Current `cmake/Codegen.cmake` checks this environment variable before emitting AVX2/AVX512 and other vector capability definitions.

This is better than manually forcing `CXX_AVX2_FOUND=FALSE` / `CXX_AVX512_FOUND=FALSE`: it is an upstream-documented knob on the current development branch.

**Important version boundary:** this variable was not found in the pinned PyTorch v2.11.0 `cmake/Codegen.cmake` or its contributor build instructions. Do not assume it works on v2.11.0. It is available in the current development branch snapshot checked on 2026-12-21.

**SLEEF is still not automatically removed.** Current `aten/src/ATen/CMakeLists.txt` still creates/links SLEEF inside the desktop non-Emscripten block. Therefore the remaining plan is:
1. use the upstream `USE_CPU_VECTORIZATION=0` knob on a development-branch snapshot;
2. verify generated ATen sources contain only scalar DEFAULT CPU capability;
3. add the smallest CMake patch to skip SLEEF only when all vectorized CPU capabilities are disabled;
4. scan all compiled sources and generated build/link commands for SLEEF headers, symbols and library references;
5. run correctness/autograd/VITS tests, then benchmark training throughput.

The upstream docs explicitly say this scalar-only build is suitable for correctness/dispatch work, **not CPU benchmarking**. It may be too slow for practical training, so it is a licence-feasibility experiment rather than a production training recommendation. We must measure before deciding.

Current upstream source snapshots inspected:
- `CONTRIBUTING.md`: blob `204098296ad284dd2cc51e5b04f9f8a304ccae3b`, lines 974 and 1097–1099.
- `cmake/Codegen.cmake`: blob `7fedc5346b175e5de728e64d65bc325fac352b8d`, lines 378, 392, 428, 434 and 440.
- `aten/src/ATen/CMakeLists.txt`: blob `f145143690dfb1a8780216cf1eed15e1532d915c`, SLEEF dependency remains in the desktop CPU build.


Exact upstream snapshot:
- Main HEAD commit: https://github.com/pytorch/pytorch/commit/3c4f896e98b3c297f15b6ec1eefeaac05044b8fe
- Its `CONTRIBUTING.md` recommends `USE_CPU_VECTORIZATION=0` in a minimal CPU build and explicitly warns that scalar-only kernels are not for CPU benchmarking.
- This makes the finding reproducible against a pinned source commit rather than an unpinned moving branch.

## Stable-release confirmation and x86_64 scalar-build audit (2026-12-21)

A check against the released PyTorch v2.16.0 tag (GA 2026-12-17) confirms that the scalar-only option is no longer limited to the moving development branch:

- cmake/Codegen.cmake in v2.16.0 gates AVX512, AVX2, VSX, ZVECTOR and SVE capability variants on USE_CPU_VECTORIZATION not being "0".
- The v2.16.0 contributor documentation describes USE_CPU_VECTORIZATION=0 as building only scalar DEFAULT CPU kernels, and warns that this is suitable for correctness/dispatch work, not CPU benchmarking.
- The option was added after v2.13 and is present in stable v2.14 and v2.16. Do not apply it to v2.11.

Exact release references:
- v2.16.0 release announcement: https://dev-discuss.pytorch.org/t/pytorch-2-16-0-general-availability/3689
- v2.16.0 cmake/Codegen.cmake: https://github.com/pytorch/pytorch/blob/v2.16.0/cmake/Codegen.cmake
- v2.16.0 aten/src/ATen/CMakeLists.txt: https://github.com/pytorch/pytorch/blob/v2.16.0/aten/src/ATen/CMakeLists.txt
- v2.16.0 .gitmodules: https://github.com/pytorch/pytorch/blob/v2.16.0/.gitmodules

### What this improves

For a Linux x86_64 research build, USE_CPU_VECTORIZATION=0 is a supported way to avoid generating the AVX2/AVX512 ATen dispatch variants that contain the normal SLEEF header/function references. In the inspected source:
- ATen AVX2/AVX512 vector headers gate SLEEF includes and calls on CPU_CAPABILITY_AVX2 / CPU_CAPABILITY_AVX512.
- The generic x86 DEFAULT capability does not set either macro through the vector-capability generation path when the option is zero.
- The pinned SLEEF submodule in v2.16.0 is still exactly 5a1d179df9cf652951b59010a2d2075372d67f68, whose licence is BSL-1.0. This remains outside the project's strict MIT/Apache-2.0/BSD allowlist.

### Remaining SLEEF consumers and the narrow experiment

The option does not remove SLEEF from the build by itself:
1. v2.16.0 aten/src/ATen/CMakeLists.txt still builds or imports SLEEF and unconditionally appends sleef to ATen_CPU_DEPENDENCY_LIBS.
2. torch/csrc/jit/tensorexpr/intrinsic_symbols.cpp has x86 SLEEF symbol declarations under TORCH_ENABLE_LLVM. For a first eager-mode training experiment, explicitly disable optional LLVM support (USE_LLVM=0); do not assume the JIT/LLVM path is SLEEF-free.
3. SLEEF references in the x86 AVX2/AVX512 header-only vector code are capability-guarded. A static source search is not a substitute for checking the actual compile commands and final binary.
4. ARM SVE/NEON and POWER VSX sources have their own SLEEF consumers; this proposed first experiment is x86_64-only and must not be generalized to those targets.

**Next experiment (not yet executed):**
- Pin PyTorch v2.16.0 and its exact submodules.
- Configure a Linux x86_64 CPU-only build with USE_CPU_VECTORIZATION=0, USE_OPENMP=0, USE_LLVM=0, and tests/optional acceleration backends disabled.
- Apply a narrowly scoped CMake patch: only skip SLEEF setup/link when the build is Linux x86_64, CPU vectorization is disabled, and LLVM is disabled. Keep the normal SLEEF path for all other configurations.
- Inspect generated capability lists, compile commands, undefined symbols, ELF dependencies, and wheel notices. Then run import, tensor math, autograd, patched ESPnet VITS forward/backward smoke tests and measure training throughput.
- If the generic build still references SLEEF, stop and do not broaden the patch without identifying the exact consumer.

This is a materially better, testable route than the old v2.11 experiment, but it is not a cleared licence chain or a successful build. No PyTorch package has been installed, no source build or training has been run, and no Android code has changed.


## Guarded SLEEF patch implemented and CI-validated (2026-12-21)

A small research patch has now been added under `research/torch_source_build/`:

- `patch_scalar_x86_sleef.py` validates the exact PyTorch v2.16.0 commit `27e20e8715c941909a0fabc8d9efb408936a04b1` and makes one exact CMake edit.
- The edit skips the ATen SLEEF setup/link block only for Linux x86_64 when the environment has `USE_CPU_VECTORIZATION=0` and CMake has `USE_LLVM` disabled. All other configurations retain the upstream block.
- Re-application and source-shape mismatches are rejected rather than fuzzy-patched.
- Unit tests cover the four guards, preservation of the original block, unexpected upstream shape and repeat application.
- Dedicated GitHub Actions workflow checks out the exact upstream commit, runs the unit tests, dry-runs the patch, applies it and asserts the guard is present.

**CI result:** workflow run `50715385023` completed successfully. All three unit tests passed, both Python files syntax-checked, and the exact PyTorch v2.16.0 CMake file was successfully patched and verified. The first run failed on a test-ordering bug; that was corrected and the subsequent run passed.

**Scope limit:** this is a patch-application/static-validation pass only. It did not configure or compile PyTorch, inspect produced ELF binaries, install Torch, run VITS, or benchmark training. The SLEEF dependency is not yet cleared for shipping. The next gate is an actual Linux x86_64 source configure/build and post-build binary audit.


### Follow-up source evidence: vector SLEEF calls are capability-gated

The exact v2.16.0 source was checked in the four x86 vector headers:
- `vec256_float.h` and `vec256_double.h` include `sleef.h` only under `CPU_CAPABILITY_AVX2`.
- `vec512_float.h` and `vec512_double.h` include `sleef.h` only under `CPU_CAPABILITY_AVX512`.
- Their SLEEF function calls are inside the corresponding AVX2/AVX512 specialization blocks.

The exact v2.16.0 `cmake/Codegen.cmake` adds only DEFAULT when `USE_CPU_VECTORIZATION=0`; the AVX2, AVX512, VSX, ZVECTOR and SVE capability additions are all gated by that environment variable. This gives a concrete source-level reason to expect those vector-header SLEEF calls not to compile in the proposed x86 scalar-only build.

Still, this is not a complete binary proof. The TensorExpr LLVM SLEEF declarations remain a separate consumer, hence the non-LLVM requirement. The final compiled objects and link dependencies must be inspected after a real build.


## Pinned scalar-build contract audit (2026-12-21)

The patch workflow now checks more than the ATen edit itself. It checks the exact v2.16.0 source commit and verifies:

- The top-level CMake includes `cmake/EnvVarForwarding.cmake` before configuring the native build.
- That forwarding module generically passes `USE_*` environment variables into CMake cache variables. Therefore `USE_LLVM=0` reaches the CMake variable used by the guarded ATen condition.
- `cmake/Codegen.cmake` gates AVX512, AVX2, VSX, ZVECTOR and SVE256 capability generation on `USE_CPU_VECTORIZATION` not being zero. The setting is read directly from the environment by codegen.
- The narrow SLEEF patch is present and still contains the non-LLVM guard.

**CI result:** workflow run #5 (`50721711586`) completed successfully. Unit tests, Python syntax checks, exact source checkout, patch application and all static source-contract checks passed.

**Important boundary:** this is still a static contract check. It does not run CMake configure, generate ATen build files, compile PyTorch, or prove the final ELF is free of SLEEF.

A configure-only route was found in the pinned v2.16.0 source: `tools/build_libtorch.py --rerun-cmake --cmake-only`. It calls CMake with `BUILD_PYTHON=OFF` and exits immediately after successful configuration, before compiling. This is distinct from the removed setup.py `CMAKE_ONLY` environment switch. The script still requires a complete source checkout/submodules and CMake/Python build prerequisites. This gives us a bounded next CI experiment: verify that the patched scalar configuration can generate CMake files without paying for a full PyTorch compile.

No CMake configure/compile has been run yet. No PyTorch package was installed, no model training was run, and no Android source or APK was changed.

No PyTorch package was installed, no model training was run, and no Android source or APK was changed.


## Real configure and C10 compile milestone (2026-12-21)

GitHub Actions run #7 (`50721884321`) completed successfully on Ubuntu 24.04 for the exact PyTorch v2.16.0 commit `27e20e8715c941909a0fabc8d9efb408936a04b1`, including recursive submodules. The narrowly guarded Linux x86_64 scalar-only patch applied, CMake reported the SLEEF skip marker, and configuration/generation completed.

GitHub Actions run #8 (`50725662647`) then repeated that configuration and **compiled the native C10 target**. The build linked `libc10.so`; `readelf -d` inspection found no direct SLEEF or `libgomp` dynamic dependency. CI uploaded the CMake cache, Ninja graph and C10 dynamic-section report as artifact `pytorch-scalar-c10-audit` (artifact ID `17405789133`).

This is the first successful native C++ compile in the experiment. It is still only C10, not ATen or the full PyTorch runtime. It does not prove the complete PyTorch binary closure, absence of SLEEF references in ATen objects, model execution, VITS training or practical performance. The vendored SLEEF source remains checked out as a submodule; the patch skips its CMake integration for this narrow configuration, it does not remove the source from the repository.

**Next gate:** build the ATen CPU libraries with the same scalar-only configuration, inspect the generated Ninja graph and resulting ATen archives/shared libraries for SLEEF references, and then run a small Torch tensor/autograd smoke test if the relevant runtime target can be built.


## Full scalar CPU runtime compile milestone (2026-12-21)

GitHub Actions run #12 (`50732977840`) completed successfully on Ubuntu 24.04 for the exact pinned PyTorch v2.16.0 source and the guarded Linux x86_64 scalar-only configuration. The generated Ninja graph contained no SLEEF reference. C10 compiled and linked, then the complete `torch_cpu` target compiled and linked `libtorch_cpu.so` (the build reached 1,259 Ninja actions).

Post-build checks passed:
- `nm -D -u libtorch_cpu.so` found no unresolved `Sleef_*` / SLEEF symbols.
- `readelf -d libtorch_cpu.so` found no direct SLEEF or `libgomp` dependency.
- The observed direct runtime dependencies include `libopenblas.so.0`, `libc10.so`, and standard system C/C++ libraries. These still need to be included in the final native dependency/licence audit.

Artifact `pytorch-scalar-cpu-runtime-audit` (ID `17412207957`) preserves the CMake cache, generated Ninja graph, target list and ELF dynamic-section reports. This is a meaningful build milestone: the complete CPU runtime target compiles under the experimental scalar-only SLEEF-free configuration.

**Not yet proven:** Python `import torch`, full Python binding build, patched ESPnet VITS forward/backward, training throughput/memory, and complete dependency/licence closure. A successful native compile is not licence approval. The vendored SLEEF source remains in the checkout, though the compiled build graph and resulting `torch_cpu` binary show no SLEEF integration in this configuration.

**Next bounded gate:** compile and run a small C++ ATen tensor/autograd test against the built `libtorch_cpu.so`. If that passes, investigate the smallest reproducible Python binding/runtime route needed to execute the patched ESPnet VITS model.


## Tensor/autograd smoke-test diagnostic (2026-12-21)

A later rerun, workflow run #16 (`50759938652`), confirmed that the `torch_cpu` target compiles and links successfully again. Its ELF check passed: no direct SLEEF/`libgomp` dependency and no unresolved SLEEF symbol was reported.

The C++ tensor/autograd smoke-test step then exited with code 1 before printing its expected PASS line. The job log did not contain a useful application-level diagnostic, so this is **not yet evidence that autograd itself is broken**; the failure could be at process startup or within the test. The earlier workflow command also piped the executable through `tee` without `pipefail`, which could hide the executable's exit status.

Follow-up diagnostic changes were committed:
- `research/torch_source_build/tests/tensor_autograd_smoke.cpp` now prints checkpoints at main entry, tensor creation, loss computation and backward completion.
- The workflow enables `set -o pipefail`, records `ldd` dependencies, and preserves the dependency report as an artifact.

Those diagnostic commits are newer than run #16; no CI result for them is recorded here yet. The next gate is to execute that updated smoke test, identify the exact failing stage, and only then claim tensor/autograd validation. No Android app source or APK was changed.


## Scalar tensor/autograd and VITS-operator smoke milestone (2026-12-22)

GitHub Actions run #26 (`50967877528`) completed successfully on the exact pinned PyTorch v2.16.0 source. Both workflow jobs passed. The native scalar CPU runtime build completed, its existing SLEEF symbol/direct-dependency checks passed, and the C++ tensor/autograd smoke test passed. The smoke test creates a tensor first and then enables gradient tracking; this avoids passing `requires_grad=true` through TensorOptions to a tensor factory.

A follow-on bounded check was added in `research/torch_source_build/tests/vits_operator_smoke.cpp`. It exercises a small CPU forward/backward graph using 1-D convolution, tanh, matrix multiplication, softmax and autograd, then checks output and gradients for finite values. The workflow compiles/runs this against the same scalar `libtorch_cpu.so` and records its runtime dependencies.

**Boundary:** this operator smoke is a compatibility probe, not an ESPnet VITS model execution. It does not validate STFT/mel preprocessing, the complete VITS graph, Python `import torch`, model training, throughput, Android performance or licence clearance. Those remain separate gates. No Android source or APK was changed.


## Python binding build gate added (2026-12-22)

The successful scalar tensor/autograd and VITS-operator smoke run (#28, workflow run `50978205703`) establishes that the compiled CPU runtime can execute the tested native operators and produce finite gradients. The run log also records the smoke executable's direct runtime dependencies, including `libopenblas.so.0` and `libgfortran.so.5`; these remain in the separate native dependency/licence audit.

The next CI gate now reconfigures the same exact-source scalar build with `BUILD_PYTHON=ON`, compiles the `torch_python` binding library, and checks its direct ELF dependencies and unresolved symbols for SLEEF/OpenMP runtime references. The workflow artifact has also been extended to retain the VITS operator smoke output and dependency list.

**Scope boundary:** this new gate has been committed but has not yet run. A successful `torch_python` compile would still not prove `import torch`, patched ESPnet VITS execution, training throughput, Android feasibility or licence clearance. Those remain subsequent checks. No Android source or APK was changed.


**Workflow correction:** the first push attempt (run #29) failed before creating jobs because the newly inserted YAML step was malformed. The workflow block was rewritten and the corrected file committed as `8e756d18063348b577be0d5e27e9df7eda4deee9`. No successful run for that corrected commit is visible yet; do not count the Python-binding gate as tested.


## Python binding milestone and next import gate (2026-12-22)

Workflow run #32 (`50992470459`) passed both jobs. The configure job compiled the `torch_python` target (177 Ninja actions for this stage) and linked `build/lib/libtorch_python.so`; the log emitted the explicit PASS marker after checking for direct SLEEF/OpenMP references. This validates the Python binding shared library compile, **not** Python package import.

The next CI step builds the CMake `_C` module (the thin `torch._C` extension), places it beside the pinned source package for the smoke test, and attempts `import torch`, CPU tensor arithmetic and Python autograd. This gate is committed but not yet verified.

Remaining major gates for this research route:
1. Successful Python `import torch` plus Python tensor/autograd smoke.
2. Actual pinned, patched ESPnet VITS Python forward/backward test (not just VITS-like C++ operators).
3. Complete dependency/SBOM and licence/provenance audit, including BLAS, Fortran runtime, Python build/runtime packages and all transitive native libraries.
4. Practical scratch-training throughput, peak memory and stability measurement on representative hardware.
5. If the desktop route is viable, ONNX export/operator parity and package audit.
6. Android ARM64 integration/device inference, Hindi-English listening quality, latency, RAM/battery and APK-size checks.

These are six **major gates**, not six tiny unit tests; some will contain multiple subtests and any licence or performance blocker can stop the route. No Android code/APK has changed.

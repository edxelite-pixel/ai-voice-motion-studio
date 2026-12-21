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

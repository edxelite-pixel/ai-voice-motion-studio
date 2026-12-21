# PyTorch 2.11 CPU wheel artifact audit — 2026-12-21

## Scope and method

The audit workflow downloads the official PyTorch 2.11.0 CPU wheel for Python 3.13 on Linux x86_64 and Windows x64. It does **not** install either wheel. The standard-library audit script records the SHA256, verifies every hashed entry in wheel `RECORD`, parses the bundled `LICENSE` inventory, and inspects ELF/PE native-library imports.

Latest combined research workflow: run #49 (`50712520005`), Ubuntu + Windows jobs successful. The wheel-audit jobs are artifact inspections only; they do not approve a licence or test PyTorch execution.

## Exact wheel artifacts

| Platform | Wheel | Size | SHA256 | RECORD |
|---|---|---:|---|---|
| Linux x86_64 | `torch-2.11.0+cpu-cp313-cp313-manylinux_2_28_x86_64.whl` | 190,315,159 bytes | `45025d7752dbc6b4c784c03afaee9c5f19730ce084b2e43fc9a2fe1677d9ff86` | 11,945 entries verified |
| Windows x64 | `torch-2.11.0+cpu-cp313-cp313-win_amd64.whl` | 114,468,993 bytes | `ed70d4a4fc9f8b826c02fa1a9800a83820fb2fa6ae607680b53390f9ef394d85` | 11,782 entries verified |

Both wheels report package metadata `License: BSD-3-Clause`. That field is not the full redistribution inventory.

## Bundled licence inventory

The Linux wheel notice contains 66 component entries:
- 23 BSD-3-Clause
- 21 MIT
- 11 Apache-2.0
- 5 BSD-2-Clause
- 3 Apache-2.0 with exception
- 2 MIT with exception
- 1 BSL-1.0

The Windows wheel notice contains 94 component entries:
- 38 BSD-3-Clause
- 27 MIT
- 14 Apache-2.0
- 7 BSD-2-Clause
- 4 MIT with exception
- 3 Apache-2.0 with exception
- 1 BSL-1.0

The entries outside the project's exact MIT / Apache-2.0 / BSD allowlist include NVTX exception-labelled entries, fmt / cpr-test MIT-with-exception entries, and SLEEF under Boost Software License 1.0. Some notice entries are test or documentation paths and may not be compiled into the wheel. SLEEF is a material CPU dependency: the pinned PyTorch CMake configuration adds `sleef` to ATen CPU dependencies.

The notice file also contains a GNU GPLv3 text block and an NVIDIA proprietary notice. The component inventory does not map those text blocks cleanly to the wheel's native binaries. Treat this as an unresolved notice/provenance item, not proof by itself that a GPL or NVIDIA binary is present.

## Native binary findings

### Linux

The wheel bundles `torch/lib/libgomp.so.1`. ELF dependency inspection confirms that `libtorch_cpu.so`, `libtorch_global_deps.so`, and `libshm.so` require it.

GCC's libgomp source identifies the library as GPL version 3 with the GCC Runtime Library Exception 3.1. This remains outside the project's explicit no-GPL dependency policy even though the exception grants additional permissions. The wheel's bundled notice did not contain the GCC Runtime Library Exception text.

**Decision: reject the official Linux CPU wheel under the current policy.**

### Windows

The wheel bundles `torch/lib/libiomp5md.dll` and `libiompstubs5md.dll`; PE import inspection confirms `torch_cpu.dll` imports `libiomp5md.dll`. Its exact binary build provenance and licence notice are not mapped in the wheel's PyTorch component inventory. The upstream Intel/LLVM OpenMP runtime has permissive licence history, but that is not a substitute for proving the licence of this exact DLL.

The wheel also contains the BSL-1.0 SLEEF dependency and the exception-labelled components listed above. The external imports include the Python 3.13 DLL and Microsoft Visual C++ runtime DLLs, which are not bundled in the wheel.

**Decision: do not approve the official Windows CPU wheel yet.** It avoids the Linux `libgomp` finding, but the strict allowlist and exact OpenMP DLL provenance remain unresolved.

## Python runtime requirements

Wheel metadata lists these runtime requirements:
- `filelock`
- `typing-extensions>=4.10.0`
- `setuptools<82`
- `sympy>=1.13.3`
- `networkx>=2.5.1`
- `jinja2`
- `fsspec>=0.8.5`

PyPI identifies `typing-extensions` as PSF-2.0, outside the exact allowlist. A Python 3.13 standard-library compatibility shim has been exercised only with PyTorch 2.10 CPU, not this exact 2.11 wheel. No dependency has been installed.

## Source-build route checked

The pinned PyTorch v2.11.0 source exposes `USE_OPENMP=OFF`; Caffe2 then selects the native ATen thread-pool backend instead of OpenMP. This is a plausible way to avoid the Linux `libgomp` runtime in a custom build, but it has not been built or tested.

The same source still requires SLEEF for ATen CPU dependencies. `USE_SYSTEM_SLEEF=ON` changes whether SLEEF is bundled or supplied by the system; it does not remove the SLEEF dependency. No `USE_SLEEF=OFF` option was found in the pinned CMake source. A source build therefore still needs a policy decision or a maintained replacement for the BSL-1.0 SLEEF path. The fmt MIT-with-exception component also remains to be resolved.

## Current decision

- Do not install or bundle either official PyTorch 2.11 CPU wheel under the current exact licence policy.
- A custom source build with OpenMP disabled is only a research candidate; it is not yet a clean build.
- No PyTorch wheel was installed, no training environment was created, no VITS training was run, and no Android app code or APK was changed.

## Primary references

- PyTorch v2.11.0 CMake configuration: https://github.com/pytorch/pytorch/blob/v2.11.0/CMakeLists.txt
- PyTorch v2.11.0 ATen SLEEF dependency: https://github.com/pytorch/pytorch/blob/v2.11.0/aten/src/ATen/CMakeLists.txt
- PyTorch v2.11.0 OpenMP selection: https://github.com/pytorch/pytorch/blob/v2.11.0/caffe2/CMakeLists.txt
- GCC libgomp GPLv3 + GCC Runtime Library Exception notice: https://gcc.gnu.org/pipermail/gcc-patches/2026-October/734328.html
- LLVM licence framework and legacy licence note: https://www.llvm.org/docs/DeveloperPolicy.html
- PyPI typing-extensions PSF-2.0 metadata: https://pypi.org/project/typing-extensions/

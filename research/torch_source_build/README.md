# PyTorch scalar x86 SLEEF experiment

This is a research-only patch for the exact PyTorch v2.16.0 source commit
`27e20e8715c941909a0fabc8d9efb408936a04b1`.

It skips the vendored SLEEF CMake dependency only when all of these hold:

- target system is Linux;
- target processor is x86_64 / AMD64;
- `USE_CPU_VECTORIZATION=0` is present in the build environment;
- `USE_LLVM` is disabled.

Every other configuration keeps the upstream SLEEF build/link block. The patch
does not claim that a full PyTorch build is SLEEF-free. It only guards the
known ATen SLEEF target setup. The resulting build must still be checked for
SLEEF headers, symbols, link arguments and ELF dependencies.

## Local use

```bash
git clone --branch v2.16.0 --depth 1 https://github.com/pytorch/pytorch.git pytorch
python research/torch_source_build/patch_scalar_x86_sleef.py pytorch
python research/torch_source_build/patch_scalar_x86_sleef.py pytorch --apply
```

Configure the experimental build with at least:

```bash
export USE_CPU_VECTORIZATION=0
export USE_OPENMP=0
export USE_LLVM=0
export USE_CUDA=0
export USE_ROCM=0
export USE_XPU=0
export USE_MKLDNN=0
export USE_DISTRIBUTED=0
export BUILD_TEST=0
```

These flags are an initial experiment, not a complete reproducible build recipe.

For a configure-only test with the pinned source, install the Python/CMake build
prerequisites and run this from the PyTorch source root:

```bash
python tools/build_libtorch.py --rerun-cmake --cmake-only
```

In v2.16.0 this script configures CMake and exits before compilation. This is
different from the old setup.py `CMAKE_ONLY` environment switch, which was
removed. The patch is not upstream-supported and must not be used for Windows,
ARM, POWER, vectorized builds, or LLVM-enabled builds. Scalar-only CPU
performance may be too low for practical VITS training.

## Python source-build packaging correction

The Python import smoke test must stage the CMake-built runtime libraries in the
layout expected by the source-tree package. In the pinned v2.16.0 source,
`torch/__init__.py` looks for `torch/lib/libtorch_global_deps.so`, while
`caffe2/CMakeLists.txt` defines `torch_global_deps` as a separate shared
target. Building only `torch_python` and `_C` does not guarantee that this
runtime library has been built or staged.

The CI workflow now performs a short source-contract preflight, explicitly
builds `torch_global_deps`, and copies the shared libraries from `build/lib`
into `torch/lib` before importing the source-tree package. It also enables
CMake's C and C++ compiler launchers through ccache and persists the ccache
directory between Actions runs. Cache hits are expected to help only when
compiler inputs remain unchanged; they do not guarantee a shorter first build.

This fixes the identified missing-file cause in the workflow. It does not yet
prove Python import success, VITS execution, performance, or licence clearance;
those remain gated on the next Actions result.

## Validation gate

A successful CMake configure is not enough. Before considering the route:

1. Confirm generated ATen capabilities contain DEFAULT only.
2. Inspect compile_commands.json and final link commands for SLEEF includes,
   symbols and libraries.
3. Inspect every produced ELF shared object with readelf/objdump and verify
   there is no SLEEF DT_NEEDED entry or unresolved Sleef_* symbol.
4. Build the optional Python binding target with BUILD_PYTHON=ON; audit its symbols and ELF dependencies.
5. Import torch from the resulting build; run tensor math and autograd checks through Python.
6. Run the pinned, patched ESPnet VITS forward/backward smoke tests.
7. Measure representative training throughput and memory use.

No PyTorch package is installed by this patch or its tests. No Android files are
changed.

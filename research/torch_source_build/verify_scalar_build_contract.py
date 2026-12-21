#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Static contract check for the pinned PyTorch scalar-only SLEEF experiment."""
from __future__ import annotations

import argparse
import re
import subprocess
from pathlib import Path

EXPECTED_COMMIT = "27e20e8715c941909a0fabc8d9efb408936a04b1"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("pytorch_root", type=Path)
    args = parser.parse_args()
    root = args.pytorch_root.resolve()
    actual = subprocess.check_output(
        ["git", "-C", str(root), "rev-parse", "HEAD"], text=True
    ).strip()
    if actual != EXPECTED_COMMIT:
        raise SystemExit(f"Wrong PyTorch source: {actual}; expected {EXPECTED_COMMIT}")

    root_cmake = (root / "CMakeLists.txt").read_text(encoding="utf-8")
    forwarding = (root / "cmake/EnvVarForwarding.cmake").read_text(encoding="utf-8")
    codegen = (root / "cmake/Codegen.cmake").read_text(encoding="utf-8")
    aten = (root / "aten/src/ATen/CMakeLists.txt").read_text(encoding="utf-8")

    assert "include(cmake/EnvVarForwarding.cmake)" in root_cmake
    assert re.search(r'select = re\\.compile\\(r"\\^\\(BUILD_\\|USE_\\|CMAKE_\\)', forwarding), (
        "USE_* environment variables are no longer generically forwarded"
    )
    for capability in ("AVX512", "AVX2", "VSX", "ZVECTOR", "SVE256"):
        pattern = (
            rf'if\\(CXX_{capability}_FOUND AND NOT '
            r'"\\$ENV\\{USE_CPU_VECTORIZATION\\}" STREQUAL "0"\\)'
        )
        if not re.search(pattern, codegen):
            raise SystemExit(
                f"Scalar-only guard missing for {capability}; source contract changed"
            )
    if "_PROJECT_SKIP_SLEEF_SCALAR_X86" not in aten:
        raise SystemExit("The guarded SLEEF patch was not applied")
    if "AND NOT USE_LLVM" not in aten:
        raise SystemExit("The SLEEF patch no longer excludes LLVM-enabled builds")

    print("PASS: exact PyTorch commit")
    print("PASS: USE_* environment forwarding")
    print("PASS: scalar-only guards for AVX512, AVX2, VSX, ZVECTOR and SVE256")
    print("PASS: narrowly guarded SLEEF bypass is applied")
    print("NOTE: static source contract only; no CMake configure or compilation")


if __name__ == "__main__":
    main()

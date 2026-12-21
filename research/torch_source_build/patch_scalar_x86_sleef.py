# SPDX-License-Identifier: MIT
"""Apply the narrowly scoped PyTorch v2.16.0 scalar-x86 SLEEF CMake patch.

Only edits a local PyTorch checkout at the exact pinned commit. It does not
install PyTorch, build binaries, or modify the Android application.
"""
from __future__ import annotations

import argparse
import difflib
import subprocess
from pathlib import Path

EXPECTED_COMMIT = "27e20e8715c941909a0fabc8d9efb408936a04b1"
ATEN_CMAKE = Path("aten/src/ATen/CMakeLists.txt")

OLD = """if(NOT EMSCRIPTEN)
  if(NOT MSVC)"""
NEW = """# Project research patch: skip the vendored BSL-1.0 SLEEF dependency only
# for the explicitly constrained Linux x86_64 scalar-only, non-LLVM build.
# All other platforms/configurations retain upstream's original SLEEF path.
set(_PROJECT_SKIP_SLEEF_SCALAR_X86 OFF)
if(CMAKE_SYSTEM_NAME STREQUAL "Linux"
    AND CMAKE_SYSTEM_PROCESSOR MATCHES "^(x86_64|AMD64|amd64)$"
    AND "$ENV{USE_CPU_VECTORIZATION}" STREQUAL "0"
    AND NOT USE_LLVM)
  set(_PROJECT_SKIP_SLEEF_SCALAR_X86 ON)
  message(STATUS "Project research: skipping SLEEF for Linux x86_64 scalar-only build")
endif()

if(NOT EMSCRIPTEN AND NOT _PROJECT_SKIP_SLEEF_SCALAR_X86)
  if(NOT MSVC)"""

def git_commit(root: Path) -> str:
    return subprocess.check_output(
        ["git", "-C", str(root), "rev-parse", "HEAD"], text=True
    ).strip()

def prepare(root: Path) -> tuple[Path, str, str]:
    path = root / ATEN_CMAKE
    if not path.is_file():
        raise RuntimeError(f"Missing expected file: {ATEN_CMAKE}")
    original = path.read_text(encoding="utf-8")
    if "_PROJECT_SKIP_SLEEF_SCALAR_X86" in original:
        raise RuntimeError("Patch marker already exists; refusing ambiguous re-application")
    if original.count(OLD) != 1:
        raise RuntimeError(
            "Refusing patch: expected exactly one upstream SLEEF block opener; "
            f"found {original.count(OLD)}"
        )
    return path, original, original.replace(OLD, NEW, 1)

def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("pytorch_root", type=Path)
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    root = args.pytorch_root.resolve()
    actual = git_commit(root)
    if actual != EXPECTED_COMMIT:
        raise SystemExit(f"Refusing PyTorch commit {actual}; expected {EXPECTED_COMMIT}")
    path, original, updated = prepare(root)
    print("".join(difflib.unified_diff(
        original.splitlines(True), updated.splitlines(True),
        fromfile=str(path), tofile=str(path)
    )), end="")
    if args.apply:
        path.write_text(updated, encoding="utf-8", newline="")
        print("\nApplied one guarded CMake edit.")
    else:
        print("\nDry run only. Pass --apply to modify the checkout.")

if __name__ == "__main__":
    main()

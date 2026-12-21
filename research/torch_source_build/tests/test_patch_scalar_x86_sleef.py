# SPDX-License-Identifier: MIT
from __future__ import annotations

import importlib.util
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "patch_scalar_x86_sleef.py"
spec = importlib.util.spec_from_file_location("patch_scalar_x86_sleef", SCRIPT)
module = importlib.util.module_from_spec(spec)
assert spec and spec.loader
spec.loader.exec_module(module)

class PatchPreparationTests(unittest.TestCase):
    def test_patch_adds_all_four_guards_and_preserves_other_configs(self):
        source = "prefix\n" + module.OLD + "\n  body\nendif()\n"
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / module.ATEN_CMAKE).parent.mkdir(parents=True)
            (root / module.ATEN_CMAKE).write_text(source, encoding="utf-8")
            path, original, updated = module.prepare(root)
        self.assertEqual(original, source)
        self.assertIn('CMAKE_SYSTEM_NAME STREQUAL "Linux"', updated)
        self.assertIn('CMAKE_SYSTEM_PROCESSOR MATCHES "^(x86_64|AMD64|amd64)$"', updated)
        self.assertIn('"$ENV{USE_CPU_VECTORIZATION}" STREQUAL "0"', updated)
        self.assertIn("AND NOT USE_LLVM", updated)
        self.assertIn("if(NOT EMSCRIPTEN AND NOT _PROJECT_SKIP_SLEEF_SCALAR_X86)", updated)
        self.assertIn("  body\nendif()", updated)

    def test_refuses_unexpected_upstream_shape(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / module.ATEN_CMAKE).parent.mkdir(parents=True)
            (root / module.ATEN_CMAKE).write_text("changed upstream", encoding="utf-8")
            with self.assertRaisesRegex(RuntimeError, "expected exactly one"):
                module.prepare(root)

    def test_refuses_double_application(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / module.ATEN_CMAKE).parent.mkdir(parents=True)
            (root / module.ATEN_CMAKE).write_text(
                module.NEW + "\n", encoding="utf-8"
            )
            with self.assertRaisesRegex(RuntimeError, "already exists"):
                module.prepare(root)

if __name__ == "__main__":
    unittest.main()

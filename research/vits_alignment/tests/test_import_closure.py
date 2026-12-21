# SPDX-License-Identifier: MIT
"""Tests for the AST-based ESPnet import-closure scanner."""
import tempfile
import unittest
from pathlib import Path

from audit_import_closure import audit


class ImportClosureAuditTest(unittest.TestCase):
    def _write(self, root: Path, relative: str, content: str) -> None:
        path = root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def test_follows_relative_imports_from_package_initializers(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self._write(root, "espnet2/__init__.py", "")
            self._write(root, "espnet2/tts/__init__.py", "from .model import Model\n")
            self._write(root, "espnet2/tts/model.py", "from espnet2.layers import helper\nimport torch\n")
            self._write(root, "espnet2/layers.py", "helper = object()\n")

            report = audit(root, ["espnet2.tts"])
            self.assertIn("espnet2.tts.model", report["visited_modules"])
            self.assertIn("espnet2.layers", report["visited_modules"])
            self.assertEqual(report["forbidden_imports"], [])
            self.assertEqual(report["unresolved_espnet_imports"], [])
            self.assertIn("torch", report["external_import_roots"])

    def test_follows_first_party_helper_package_outside_espnet_namespace(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self._write(root, "espnet2/__init__.py", "")
            self._write(root, "espnet2/tts.py", "from vits_alignment import helper\\n")
            self._write(root, "vits_alignment/__init__.py", "from .helper import run\\n")
            self._write(root, "vits_alignment/helper.py", "import torch\\ndef run():\\n    return torch.ones(1)\\n")

            report = audit(root, ["espnet2.tts"])
            self.assertIn("vits_alignment", report["visited_modules"])
            self.assertIn("vits_alignment.helper", report["visited_modules"])
            self.assertEqual(report["forbidden_imports"], [])
            self.assertNotIn("vits_alignment", report["external_import_roots"])

    def test_detects_forbidden_transitive_import(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self._write(root, "espnet2/__init__.py", "")
            self._write(root, "espnet2/tts.py", "import numpy\n")

            report = audit(root, ["espnet2.tts"])
            self.assertEqual(report["forbidden_imports"], ["numpy"])


if __name__ == "__main__":
    unittest.main()

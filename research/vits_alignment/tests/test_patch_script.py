# SPDX-License-Identifier: MIT
"""Unit tests for exact-source patch preparation; no ESPnet checkout required."""
import tempfile
import unittest
from pathlib import Path

from apply_espnet_narrow_patches import PATCHES, prepare_changes


class NarrowPatchPreparationTest(unittest.TestCase):
    def _fixture_tree(self, root: Path) -> None:
        for relative_path, replacements in PATCHES.items():
            path = root / relative_path
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(
                "\n".join(old for old, _ in replacements) + "\n",
                encoding="utf-8",
            )

    def test_prepares_all_expected_files_without_writing(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self._fixture_tree(root)
            changes = prepare_changes(root)
            self.assertEqual(len(changes), len(PATCHES))
            for path, (original, updated) in changes.items():
                self.assertNotEqual(original, updated)
                self.assertTrue(path.is_file())
                self.assertEqual(path.read_text(encoding="utf-8"), original)

    def test_rejects_missing_or_duplicate_source_snippet_before_any_write(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            self._fixture_tree(root)
            relative_path = next(iter(PATCHES))
            path = root / relative_path
            original = path.read_text(encoding="utf-8")
            path.write_text(original + PATCHES[relative_path][0][0], encoding="utf-8")

            with self.assertRaises(RuntimeError):
                prepare_changes(root)

            # Validation is read-only: no other file was modified.
            for candidate in PATCHES:
                if candidate == relative_path:
                    continue
                current = (root / candidate).read_text(encoding="utf-8")
                expected = "\n".join(old for old, _ in PATCHES[candidate]) + "\n"
                self.assertEqual(current, expected)


if __name__ == "__main__":
    unittest.main()

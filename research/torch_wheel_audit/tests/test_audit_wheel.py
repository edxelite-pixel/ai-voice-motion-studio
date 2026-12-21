# SPDX-License-Identifier: MIT
"""Standard-library tests for the no-install PyTorch wheel auditor."""
import base64
import csv
import hashlib
import io
import tempfile
import unittest
import zipfile
from pathlib import Path

from audit_wheel import parse_bundled_licenses, verify_record


class WheelAuditTest(unittest.TestCase):
    def test_parses_bundled_license_inventory(self):
        text = """PyTorch bundled licences.

Name: alpha
License: MIT
Files: third_party/alpha
  For details, see: third_party/alpha/LICENSE

Name: beta
License: GPL-3.0
Files: third_party/beta
  For details, see: third_party/beta/COPYING
"""
        parsed = parse_bundled_licenses(text)
        self.assertEqual([item["name"] for item in parsed], ["alpha", "beta"])
        self.assertTrue(parsed[0]["allowlist_match"])
        self.assertFalse(parsed[1]["allowlist_match"])

    def test_parses_windows_crlf_license_inventory_and_exception_labels(self):
        text = (
            "Name: runtime\\r\\n"
            "License: Apache-2.0 with exception\\r\\n"
            "Files: third_party/runtime\\r\\n"
            "  For details, see: third_party/runtime/LICENSE\\r\\n"
        )
        parsed = parse_bundled_licenses(text)
        self.assertEqual(len(parsed), 1)
        self.assertEqual(parsed[0]["name"], "runtime")
        self.assertEqual(parsed[0]["license"], "Apache-2.0 with exception")
        self.assertFalse(parsed[0]["allowlist_match"])

    def test_record_verification_checks_hash_and_size(self):
        payload = b"wheel payload"
        digest = base64.urlsafe_b64encode(
            hashlib.sha256(payload).digest()
        ).rstrip(b"=").decode("ascii")
        record = (
            "demo/file.txt,sha256=" + digest + "," + str(len(payload)) + "\n"
            "demo.dist-info/RECORD,,\n"
        )
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "demo.whl"
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr("demo/file.txt", payload)
                archive.writestr("demo.dist-info/RECORD", record)
            with zipfile.ZipFile(path) as archive:
                result = verify_record(archive, "demo.dist-info/RECORD")
        self.assertTrue(result["valid"])
        self.assertEqual(result["files_checked"], 1)
        self.assertEqual(result["errors"], [])

    def test_record_verification_detects_corrupt_payload(self):
        payload = b"original"
        digest = base64.urlsafe_b64encode(
            hashlib.sha256(payload).digest()
        ).rstrip(b"=").decode("ascii")
        record = (
            "demo/file.txt,sha256=" + digest + "," + str(len(payload)) + "\n"
            "demo.dist-info/RECORD,,\n"
        )
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "demo.whl"
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr("demo/file.txt", b"tampered")
                archive.writestr("demo.dist-info/RECORD", record)
            with zipfile.ZipFile(path) as archive:
                result = verify_record(archive, "demo.dist-info/RECORD")
        self.assertFalse(result["valid"])
        self.assertTrue(any("mismatch" in item for item in result["errors"]))


if __name__ == "__main__":
    unittest.main()

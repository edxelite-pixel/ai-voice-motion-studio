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
            "Name: runtime\r\n"
            "License: Apache-2.0 with exception\r\n"
            "Files: third_party/runtime\r\n"
            "  For details, see: third_party/runtime/LICENSE\r\n"
        )
        parsed = parse_bundled_licenses(text)
        self.assertEqual(len(parsed), 1)
        self.assertEqual(parsed[0]["name"], "runtime")
        self.assertEqual(parsed[0]["license"], "Apache-2.0 with exception")
        self.assertFalse(parsed[0]["allowlist_match"])

    def test_reads_pe_import_table_from_windows_binary(self):
        import struct
        from audit_wheel import inspect_pe_dependencies

        data = bytearray(0x260)
        data[0:2] = b"MZ"
        struct.pack_into("<I", data, 0x3C, 0x80)
        data[0x80:0x84] = b"PE\0\0"
        coff = 0x84
        struct.pack_into("<HHIIIHH", data, coff, 0x8664, 1, 0, 0, 0, 0xF0, 0)
        optional = coff + 20
        struct.pack_into("<H", data, optional, 0x20B)
        struct.pack_into("<II", data, optional + 112 + 8, 0x2000, 40)
        section = optional + 0xF0
        struct.pack_into("<8sIIII", data, section, b".rdata\0\0", 0x1000, 0x2000, 0x200, 0x200)
        struct.pack_into("<IIIII", data, 0x200, 0, 0, 0, 0x2040, 0)
        data[0x240:0x24D] = b"KERNEL32.dll\0"

        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "pe.whl"
            with zipfile.ZipFile(path, "w") as archive:
                archive.writestr("torch/lib/demo.dll", data)
            with zipfile.ZipFile(path) as archive:
                result = inspect_pe_dependencies(archive, ["torch/lib/demo.dll"])

        self.assertEqual(result["binaries"][0]["imports"], ["KERNEL32.dll"])
        self.assertEqual(result["external_import_names"], ["KERNEL32.dll"])
        self.assertNotIn("parse_error", result["binaries"][0])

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

# SPDX-License-Identifier: MIT
"""Audit a downloaded PyTorch CPU wheel without installing it.

The report verifies wheel RECORD integrity, hashes the artifact, inventories
bundled licence declarations, captures Python runtime requirements, and lists
ELF DT_NEEDED entries for native shared libraries. It is a triage report, not
a legal opinion or a complete SBOM.
"""
from __future__ import annotations

import argparse
import base64
import csv
import hashlib
import json
import os
import re
import shutil
import subprocess
import tempfile
import zipfile
from email.parser import Parser
from pathlib import Path

ALLOWED = {"MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause", "BSD-Source-Code"}
SYSTEM_LIBS = {
    "libc.so.6", "libm.so.6", "libdl.so.2", "libpthread.so.0",
    "librt.so.1", "libutil.so.1", "libresolv.so.2", "libgcc_s.so.1",
    "libstdc++.so.6", "ld-linux-x86-64.so.2", "ld-linux-aarch64.so.1",
}


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def verify_record(archive: zipfile.ZipFile, record_name: str) -> dict:
    errors = []
    checked = 0
    with archive.open(record_name) as stream:
        rows = csv.reader(line.decode("utf-8") for line in stream)
        for name, hash_field, size_field in rows:
            if name == record_name:
                continue
            try:
                data = archive.read(name)
            except KeyError:
                errors.append(f"missing RECORD entry: {name}")
                continue
            if size_field and len(data) != int(size_field):
                errors.append(f"size mismatch: {name}")
            if hash_field:
                algorithm, encoded = hash_field.split("=", 1)
                digest = hashlib.new(algorithm, data).digest()
                actual = base64.urlsafe_b64encode(digest).rstrip(b"=").decode("ascii")
                if actual != encoded:
                    errors.append(f"hash mismatch: {name}")
            checked += 1
    return {"files_checked": checked, "errors": errors, "valid": not errors}


def parse_bundled_licenses(text: str) -> list[dict]:
    normalized = text.replace("\r\n", "\n").replace("\r", "\n")
    blocks = re.split(r"(?m)^Name: ", normalized)
    records = []
    for block in blocks[1:]:
        lines = block.splitlines()
        if not lines:
            continue
        name = lines[0].strip()
        license_line = next(
            (line[len("License: "):].strip() for line in lines if line.startswith("License: ")),
            "",
        )
        files_line = next(
            (line[len("Files: "):].strip() for line in lines if line.startswith("Files: ")),
            "",
        )
        if not license_line:
            continue
        records.append({
            "name": name,
            "license": license_line,
            "files": [files_line] if files_line else [],
            "allowlist_match": license_line in ALLOWED,
        })
    return records


def inspect_elf_dependencies(archive: zipfile.ZipFile, members: list[str]) -> dict:
    readelf = shutil.which("readelf")
    if not readelf:
        return {"available": False, "reason": "readelf not found"}
    results = []
    unresolved = set()
    with tempfile.TemporaryDirectory(prefix="torch-wheel-elf-") as temp:
        root = Path(temp)
        for member in members:
            if not member.endswith(".so") and ".so." not in member:
                continue
            destination = root / member
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(archive.read(member))
            proc = subprocess.run(
                [readelf, "-d", str(destination)],
                check=False,
                capture_output=True,
                text=True,
            )
            needed = re.findall(r"Shared library: \[(.+?)\]", proc.stdout)
            for dependency in needed:
                if dependency not in SYSTEM_LIBS and dependency not in {
                    Path(item).name for item in members
                }:
                    unresolved.add(dependency)
            results.append({
                "member": member,
                "readelf_exit": proc.returncode,
                "needed": needed,
            })
    return {
        "available": True,
        "libraries": results,
        "unresolved_needed_names": sorted(unresolved),
    }


def inspect_pe_dependencies(archive: zipfile.ZipFile, members: list[str]) -> dict:
    """Read PE import tables using only the Python standard library."""
    import posixpath
    import stat
    import struct

    binaries = [
        name for name in members
        if name.lower().endswith((".dll", ".pyd"))
    ]
    bundled_names = {Path(name).name.lower() for name in binaries}
    results = []
    external = set()

    def c_string(data: bytes, offset: int) -> str:
        end = data.find(b"\0", offset)
        if end < 0:
            end = len(data)
        return data[offset:end].decode("ascii", "replace")

    def read_member(member: str, seen: tuple[str, ...] = ()) -> tuple[bytes, str | None]:
        if member in seen:
            raise ValueError("wheel symlink cycle")
        info = archive.getinfo(member)
        mode = info.external_attr >> 16
        if stat.S_ISLNK(mode):
            target = archive.read(member).decode("utf-8", "replace").strip()
            resolved = posixpath.normpath(
                posixpath.join(posixpath.dirname(member), target.replace("\\\\", "/"))
            )
            data, _ = read_member(resolved, seen + (member,))
            return data, resolved
        return archive.read(member), None

    for member in binaries:
        imports = []
        symlink_target = None
        data = b""
        try:
            data, symlink_target = read_member(member)
            if data[:2] != b"MZ":
                raise ValueError(f"missing MZ signature; first bytes={data[:8].hex()}")
            pe_offset = struct.unpack_from("<I", data, 0x3C)[0]
            if data[pe_offset:pe_offset + 4] != b"PE\0\0":
                raise ValueError("missing PE signature")
            coff = pe_offset + 4
            section_count = struct.unpack_from("<H", data, coff + 2)[0]
            optional_size = struct.unpack_from("<H", data, coff + 16)[0]
            optional = coff + 20
            magic = struct.unpack_from("<H", data, optional)[0]
            if magic == 0x10B:
                directory_offset = optional + 96
            elif magic == 0x20B:
                directory_offset = optional + 112
            else:
                raise ValueError(f"unsupported PE optional header: {magic:#x}")
            import_rva, import_size = struct.unpack_from(
                "<II", data, directory_offset + 8
            )
            section_offset = optional + optional_size
            sections = []
            for index in range(section_count):
                offset = section_offset + index * 40
                _, virtual_size, virtual_address, raw_size, raw_pointer = (
                    struct.unpack_from("<8sIIII", data, offset)
                )
                sections.append((virtual_address, max(virtual_size, raw_size), raw_pointer))

            def rva_to_offset(rva: int) -> int:
                for virtual_address, span, raw_pointer in sections:
                    if virtual_address <= rva < virtual_address + span:
                        return raw_pointer + (rva - virtual_address)
                raise ValueError(f"unmapped PE RVA: {rva:#x}")

            if import_rva:
                import_offset = rva_to_offset(import_rva)
                descriptor_count = max(1, import_size // 20 + 1)
                for index in range(descriptor_count):
                    descriptor = struct.unpack_from(
                        "<IIIII", data, import_offset + index * 20
                    )
                    if not any(descriptor):
                        break
                    dll_name = c_string(data, rva_to_offset(descriptor[3]))
                    imports.append(dll_name)
                    if dll_name.lower() not in bundled_names:
                        external.add(dll_name)
        except (ValueError, IndexError, struct.error) as exc:
            results.append({
                "member": member,
                "size_bytes": len(data) if "data" in locals() else None,
                "symlink_target": symlink_target,
                "imports": imports,
                "parse_error": str(exc),
            })
        else:
            results.append({
                "member": member,
                "size_bytes": len(data),
                "symlink_target": symlink_target,
                "imports": imports,
            })

    return {
        "available": True,
        "binaries": results,
        "external_import_names": sorted(external),
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("wheel", type=Path)
    parser.add_argument("--output", type=Path, default=Path("torch_cpu_wheel_audit.json"))
    args = parser.parse_args()

    wheel = args.wheel.resolve()
    if wheel.is_dir():
        candidates = sorted(wheel.glob("*.whl"))
        if len(candidates) != 1:
            raise SystemExit(f"expected exactly one wheel in {wheel}, found {len(candidates)}")
        wheel = candidates[0]
    report = {
        "artifact": wheel.name,
        "size_bytes": wheel.stat().st_size,
        "sha256": sha256_file(wheel),
        "installed": False,
        "legal_approval": False,
    }

    with zipfile.ZipFile(wheel) as archive:
        names = archive.namelist()
        dist_info = next(
            (name.split("/")[0] for name in names if name.endswith(".dist-info/METADATA")),
            None,
        )
        if dist_info is None:
            raise RuntimeError("wheel METADATA not found")
        metadata_text = archive.read(f"{dist_info}/METADATA").decode("utf-8", "replace")
        metadata = Parser().parsestr(metadata_text)
        record_name = f"{dist_info}/RECORD"
        record = verify_record(archive, record_name)

        license_related_paths = [
            name for name in names
            if any(token in name.lower() for token in ("license", "copying", "copyright"))
        ]
        license_candidates = [
            name for name in license_related_paths
            if not name.endswith("/")
            and Path(name).name.lower() in {"license", "license.txt", "copying", "copying.txt"}
        ]
        bundled = []
        license_text = ""
        if license_candidates:
            license_text = archive.read(license_candidates[0]).decode("utf-8", "replace")
            bundled = parse_bundled_licenses(license_text)

        native = [
            name for name in names
            if name.endswith(".so") or ".so." in name
            or name.lower().endswith((".dll", ".pyd"))
        ]
        report.update({
            "metadata": {
                "name": metadata.get("Name"),
                "version": metadata.get("Version"),
                "license_expression": metadata.get("License-Expression"),
                "license_field": metadata.get("License"),
                "requires_python": metadata.get("Requires-Python"),
                "requires_dist": metadata.get_all("Requires-Dist", []),
            },
            "record_integrity": record,
            "license_notice_files": license_candidates,
            "license_related_paths": license_related_paths,
            "license_notice_size_bytes": len(license_text.encode("utf-8")),
            "license_notice_sha256": hashlib.sha256(
                license_text.encode("utf-8")
            ).hexdigest() if license_text else None,
            "license_notice_markers": {
                "gpl": bool(re.search(r"\bGPL\b|GNU General Public License", license_text, re.I)),
                "gcc_runtime_exception": "GCC Runtime Library Exception" in license_text,
                "openmp": "OpenMP" in license_text,
                "intel": "Intel" in license_text,
                "university_of_illinois": "University of Illinois" in license_text,
                "boost_software_license": "Boost Software License" in license_text,
                "sleef": "SLEEF" in license_text,
            },
            "license_notice_keyword_contexts": {
                term: (
                    license_text[max(0, license_text.lower().find(term.lower()) - 120):
                                 license_text.lower().find(term.lower()) + len(term) + 220]
                    .replace("\r", " ").replace("\n", " ")
                )
                for term in (
                    "GPL", "GNU General Public License", "Intel",
                    "Boost Software License", "SLEEF", "OpenMP",
                )
                if license_text.lower().find(term.lower()) >= 0
            },
            "license_notice_keyword_entry_contexts": {
                term: {
                    "preceding_name": (
                        license_text[:license_text.lower().find(term.lower())]
                        .rsplit("Name: ", 1)[-1].splitlines()[0].strip()
                        if "Name: " in license_text[:license_text.lower().find(term.lower())]
                        else None
                    ),
                    "preceding_license": (
                        license_text[:license_text.lower().find(term.lower())]
                        .rsplit("License: ", 1)[-1].splitlines()[0].strip()
                        if "License: " in license_text[:license_text.lower().find(term.lower())]
                        else None
                    ),
                }
                for term in ("GNU GENERAL PUBLIC LICENSE", "Intel", "Boost Software License")
                if license_text.lower().find(term.lower()) >= 0
            },
            "bundled_license_entries": bundled,
            "bundled_licenses_outside_allowlist": [
                item for item in bundled if not item["allowlist_match"]
            ],
            "native_binaries": native,
            "elf_dependencies": inspect_elf_dependencies(archive, native),
            "pe_dependencies": inspect_pe_dependencies(archive, native),
        })

    args.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    if not report["record_integrity"]["valid"]:
        raise SystemExit("Wheel RECORD integrity check failed")


if __name__ == "__main__":
    main()

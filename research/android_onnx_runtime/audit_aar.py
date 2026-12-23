#!/usr/bin/env python3
"""Inventory ONNX Runtime Android AAR contents; not a legal approval."""
import argparse
import hashlib
import re
import zipfile
from pathlib import Path


def sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--aar", required=True, type=Path)
    parser.add_argument("--pom", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()

    with zipfile.ZipFile(args.aar) as aar:
        names = sorted(aar.namelist())
        native = [name for name in names if name.endswith(".so")]
        embedded = [name for name in names if re.search(
            r"(^|/)(license|licence|notice|copying)([^/]*)$", name, re.I)]
        jar_entries = []
        for name in names:
            if name.endswith(".jar"):
                try:
                    with zipfile.ZipFile(aar.open(name)) as jar:
                        jar_entries.extend(
                            name + "!/" + item for item in sorted(jar.namelist())
                            if re.search(r"(^|/)(license|licence|notice|copying)([^/]*)$", item, re.I)
                        )
                except zipfile.BadZipFile:
                    pass

    pom_text = args.pom.read_text(encoding="utf-8", errors="replace")
    lines = [
        "# ONNX Runtime Android AAR content inventory",
        "",
        "> Evidence inventory only. Not a legal approval; compiled/native component licences may require separate upstream evidence.",
        "",
        "- AAR file: " + args.aar.name,
        "- AAR SHA-256: " + sha256(args.aar),
        "- POM file: " + args.pom.name,
        "- POM SHA-256: " + sha256(args.pom),
        "- AAR entry count: " + str(len(names)),
        "",
        "## Native libraries",
        "",
    ]
    lines += ["- " + item for item in native] or ["- None found"]
    lines += ["", "## Licence/notice files in AAR", ""]
    lines += ["- " + item for item in embedded] or ["- No matching files found"]
    lines += ["", "## Licence/notice files inside JARs", ""]
    lines += ["- " + item for item in jar_entries] or ["- No matching files found"]
    lines += ["", "## Maven POM declarations", ""]
    lines += ["    " + line for line in pom_text[:30000].splitlines()]
    lines += ["", "## Complete AAR entry list", ""]
    lines += ["- " + item for item in names]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

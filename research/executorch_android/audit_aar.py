#!/usr/bin/env python3
"""Inventory the pinned ExecuTorch Android AAR. Evidence only, not legal approval."""
import argparse
import hashlib
import re
import zipfile
from pathlib import Path


def digest(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def notice_name(name: str) -> bool:
    return bool(re.search(r"(^|/)(license|licence|notice|copying|thirdparty)([^/]*)$", name, re.I))


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("--aar", required=True, type=Path)
    p.add_argument("--pom", type=Path)
    p.add_argument("--output", required=True, type=Path)
    a = p.parse_args()
    with zipfile.ZipFile(a.aar) as z:
        names = sorted(z.namelist())
        native = [n for n in names if n.endswith(".so")]
        notices = [n for n in names if notice_name(n)]
        nested = []
        for name in names:
            if name.endswith(".jar"):
                try:
                    with zipfile.ZipFile(z.open(name)) as j:
                        nested += [name + "!/" + n for n in sorted(j.namelist()) if notice_name(n)]
                except zipfile.BadZipFile:
                    pass
    pom = a.pom.read_text(encoding="utf-8", errors="replace") if a.pom else None
    lines = [
        "# ExecuTorch Android AAR inventory — v1.6.0 XNNPACK",
        "",
        "> This is an evidence inventory, not legal approval. Confirm every native component against the exact release source and notices.",
        "",
        "- Coordinate: org.pytorch:executorch-android:1.6.0",
        "- AAR: " + a.aar.name,
        "- AAR SHA-256: " + digest(a.aar),
        "- POM SHA-256: " + digest(a.pom) if a.pom else "- POM: not published with this S3 release artifact",
        "- AAR entries: " + str(len(names)),
        "",
        "## Native libraries",
        "",
    ]
    lines += ["- " + n for n in native] or ["- None"]
    lines += ["", "## AAR notice/license files", ""]
    lines += ["- " + n for n in notices] or ["- No matching files"]
    lines += ["", "## Nested JAR notice/license files", ""]
    lines += ["- " + n for n in nested] or ["- No matching files"]
    lines += ["", "## Maven POM", ""]
    lines += ["    " + line for line in pom.splitlines()] if pom else ["- No POM supplied; inspect the pinned source release metadata instead."]
    lines += ["", "## Complete AAR entry list", ""]
    lines += ["- " + n for n in names]
    a.output.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

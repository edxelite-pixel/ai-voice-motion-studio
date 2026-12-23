#!/usr/bin/env python3
"""Inventory resolved ExecuTorch Android dependencies; evidence only."""
import hashlib, pathlib, re, zipfile
root=pathlib.Path("build/audit-artifacts")
out=[]
for p in sorted(root.glob("*")):
    h=hashlib.sha256(p.read_bytes()).hexdigest()
    out += [f"## {p.name}", "", f"- SHA-256: {h}", f"- Size: {p.stat().st_size} bytes"]
    if zipfile.is_zipfile(p):
        with zipfile.ZipFile(p) as z:
            names=z.namelist()
            licenses=[n for n in names if re.search(r"(^|/)(license|licence|notice|copying|thirdparty)([^/]*)$",n,re.I)]
            native=[n for n in names if n.endswith(".so")]
            out += ["- Archive entries: "+str(len(names)), "- Licence/notice entries: "+(", ".join(licenses) if licenses else "NONE FOUND"), "- Native libraries: "+(", ".join(native) if native else "none")]
            for n in native:
                data=z.read(n)
                out += [f"  - {n}: {len(data)} bytes"]
    out += [""]
pathlib.Path("dependency-audit-inventory.md").write_text("\n".join(out)+"\n")

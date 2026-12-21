# SPDX-License-Identifier: MIT
"""Static Python import-closure audit for the patched ESPnet VITS module.

This is a conservative AST-based audit: it follows imports resolvable inside
the checked-out ESPnet tree, records external roots, and fails if a forbidden
package is imported. Dynamic imports and imports hidden in generated code are
outside its scope.
"""
from __future__ import annotations

import argparse
import ast
import json
from pathlib import Path

FORBIDDEN = {
    "numpy", "librosa", "torchaudio", "soundfile", "omniio", "numba",
    "torch_complex", "espnet_model_zoo", "tqdm", "pyworld",
    "espnet_tts_frontend", "phonemizer", "g2p_en",
}
START_MODULES = ["espnet2.gan_tts.vits.vits"]


def module_path(root: Path, module: str) -> Path | None:
    if not module:
        return None
    parts = module.split(".")
    source = root.joinpath(*parts).with_suffix(".py")
    package = root.joinpath(*parts, "__init__.py")
    if source.is_file():
        return source
    if package.is_file():
        return package
    return None


def absolute_from_import(
    current: str,
    current_is_package: bool,
    level: int,
    module: str | None,
) -> str:
    package_parts = current.split(".")
    if not current_is_package:
        package_parts = package_parts[:-1]
    base_parts = package_parts
    climb = max(level - 1, 0)
    if climb:
        base_parts = base_parts[: max(0, len(base_parts) - climb)]
    if module:
        base_parts.extend(module.split("."))
    return ".".join(part for part in base_parts if part)


def imports_in(path: Path, module_name: str) -> list[str]:
    tree = ast.parse(path.read_text(encoding="utf-8"), filename=str(path))
    current_is_package = path.name == "__init__.py"
    found = []
    for node in ast.walk(tree):
        if isinstance(node, ast.Import):
            found.extend(alias.name for alias in node.names)
        elif isinstance(node, ast.ImportFrom):
            if node.level == 0:
                base = node.module or ""
            else:
                base = absolute_from_import(
                    module_name, current_is_package, node.level, node.module
                )
            if base:
                found.append(base)
            for alias in node.names:
                if alias.name == "*":
                    continue
                candidate = f"{base}.{alias.name}" if base else alias.name
                found.append(candidate)
    return found


def audit(root: Path, starts: list[str]) -> dict:
    visited: dict[str, str] = {}
    external_roots: set[str] = set()
    forbidden: set[str] = set()
    unresolved_espnet: set[str] = set()
    queue = list(starts)

    while queue:
        module = queue.pop()
        if module in visited:
            continue
        path = module_path(root, module)
        if path is None:
            top = module.split(".", 1)[0]
            if top == "espnet2":
                unresolved_espnet.add(module)
            else:
                external_roots.add(top)
                if top in FORBIDDEN:
                    forbidden.add(top)
            visited[module] = "<external-or-unresolved>"
            continue

        visited[module] = str(path.relative_to(root))
        for imported in imports_in(path, module):
            top = imported.split(".", 1)[0]
            if module_path(root, imported):
                queue.append(imported)
                continue

            # Imported class/function names are not submodules; follow their
            # parent module when it is present in the source tree.
            parent = imported.rpartition(".")[0]
            if parent and module_path(root, parent):
                queue.append(parent)
                continue

            if top in FORBIDDEN:
                forbidden.add(top)
            if top == "espnet2":
                unresolved_espnet.add(imported)
            else:
                external_roots.add(top)

    return {
        "start_modules": starts,
        "visited_module_count": len(visited),
        "visited_modules": visited,
        "external_import_roots": sorted(external_roots),
        "forbidden_imports": sorted(forbidden),
        "unresolved_espnet_imports": sorted(unresolved_espnet),
        "dynamic_imports_checked": False,
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("espnet_root", type=Path)
    parser.add_argument("--output", type=Path, default=Path("vits_import_closure.json"))
    parser.add_argument("--start", action="append", default=[])
    args = parser.parse_args()

    root = args.espnet_root.resolve()
    report = audit(root, args.start or START_MODULES)
    args.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, indent=2))
    if report["forbidden_imports"]:
        raise SystemExit("Forbidden package imports remain in the selected VITS closure")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Validate the real DviTTS-Nano ONNX graphs and emit input/output metadata."""
from __future__ import annotations

import json
import pathlib
import sys

import onnx
from onnx import TensorProto

ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "dvitts-phone-model").resolve()
CONFIGS = list(ROOT.rglob("config.json"))
if len(CONFIGS) != 1:
    raise SystemExit(f"Expected exactly one config.json under {ROOT}, found {len(CONFIGS)}")

config_path = CONFIGS[0]
config = json.loads(config_path.read_text(encoding="utf-8"))
file_map = config.get("files")
if not isinstance(file_map, dict):
    raise SystemExit("config.json has no object-valued 'files' map")

required_graphs = ("s1", "mf", "dec", "wm", "vad")


def shape_of(value_info):
    tensor_type = value_info.type.tensor_type
    dims = []
    for dim in tensor_type.shape.dim:
        if dim.HasField("dim_value"):
            dims.append(dim.dim_value)
        elif dim.dim_param:
            dims.append(dim.dim_param)
        else:
            dims.append("?")
    return dims


def describe(value_info):
    tensor_type = value_info.type.tensor_type
    return {
        "name": value_info.name,
        "dtype": TensorProto.DataType.Name(tensor_type.elem_type),
        "shape": shape_of(value_info),
    }


report = [
    "DviTTS-Nano real ONNX graph audit",
    f"ONNX package version: {onnx.__version__}",
    f"Config: {config_path.relative_to(ROOT).as_posix()}",
]
errors = []
seen_paths = set()

for key in required_graphs:
    rel = file_map.get(key)
    if not isinstance(rel, str) or not rel:
        errors.append(f"config.json missing files.{key}")
        continue

    candidate = (config_path.parent / rel).resolve()
    if not candidate.is_relative_to(ROOT) or not candidate.is_file() or candidate.suffix.lower() != ".onnx":
        errors.append(f"Unsafe or missing ONNX graph for {key}: {rel}")
        continue

    if candidate in seen_paths:
        errors.append(f"Graph path is reused by multiple config keys: {rel}")
        continue
    seen_paths.add(candidate)

    try:
        model = onnx.load(str(candidate), load_external_data=False)
        onnx.checker.check_model(model, full_check=False)
        graph = model.graph
        if not graph.input:
            errors.append(f"{key}: graph has no inputs")
        if not graph.output:
            errors.append(f"{key}: graph has no outputs")

        external_initializers = []
        for initializer in graph.initializer:
            if initializer.data_location == TensorProto.EXTERNAL or initializer.external_data:
                external_initializers.append(initializer.name)
        if external_initializers:
            errors.append(
                f"{key}: external tensor data is not supported by this package audit: "
                + ", ".join(external_initializers[:10])
            )

        imports = [
            f"{item.domain or 'ai.onnx'}:{item.version}"
            for item in model.opset_import
        ]
        report += [
            "",
            f"[{key}] {rel}",
            f"Bytes: {candidate.stat().st_size}",
            f"IR version: {model.ir_version}",
            f"Opsets: {', '.join(imports)}",
            f"Nodes: {len(graph.node)}",
            f"Initializers: {len(graph.initializer)}",
            "Inputs:",
        ]
        report += [json.dumps(describe(item), sort_keys=True) for item in graph.input]
        report += ["Outputs:"]
        report += [json.dumps(describe(item), sort_keys=True) for item in graph.output]
        report += ["ONNX checker: PASS"]
    except Exception as exc:  # emit graph-specific diagnostics into CI evidence
        errors.append(f"{key} ({rel}): {type(exc).__name__}: {exc}")

report_path = pathlib.Path("dvitts-onnx-graph-audit.txt")
report_path.write_text("\n".join(report) + "\n", encoding="utf-8")
if errors:
    pathlib.Path("dvitts-onnx-graph-errors.txt").write_text(
        "\n".join(errors) + "\n", encoding="utf-8"
    )
    print("\n".join(errors), file=sys.stderr)
    raise SystemExit(1)

print("\n".join(report))
print("PASS: all five config-declared ONNX graphs passed ONNX checker validation.")

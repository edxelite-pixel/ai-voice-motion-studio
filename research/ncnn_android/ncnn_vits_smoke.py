# SPDX-License-Identifier: MIT
"""Research-only ESPnet VITS ONNX -> pnnx -> ncnn CPU parity smoke."""
from __future__ import annotations
import importlib.util
import subprocess
from pathlib import Path
import ncnn
import numpy as np
import onnxruntime as ort

ROOT = Path(__file__).resolve().parents[2]
EXPORT_SMOKE = ROOT / "research/torch_source_build/tests/vits_onnx_export_smoke.py"
_spec = importlib.util.spec_from_file_location("vits_onnx_export_smoke", EXPORT_SMOKE)
if _spec is None or _spec.loader is None:
    raise RuntimeError(f"Cannot load ONNX smoke fixture: {EXPORT_SMOKE}")
_export_module = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_export_module)
export_and_check_onnx = _export_module.main

MODEL = Path("tiny-vits.onnx")
DIAGNOSTIC = Path("tiny-vits-onnx-graph-diagnostic.txt")

def diagnose_onnx_graph() -> None:
    """Write a compact, reproducible graph inventory before invoking pnnx."""
    import onnx
    from collections import Counter

    model = onnx.load(str(MODEL))
    graph = model.graph
    counts = Counter(node.op_type for node in graph.node)
    lines = [
        f"IR version: {model.ir_version}",
        "Opsets: " + ", ".join(
            f"{item.domain or 'ai.onnx'}={item.version}"
            for item in model.opset_import
        ),
        "Graph inputs: " + ", ".join(
            f"{item.name}:{[d.dim_value or d.dim_param for d in item.type.tensor_type.shape.dim]}"
            for item in graph.input
        ),
        "Graph outputs: " + ", ".join(item.name for item in graph.output),
        "Operator counts: " + ", ".join(
            f"{name}={count}" for name, count in sorted(counts.items())
        ),
        "",
        "Node inventory (index | domain | op | name | inputs -> outputs):",
    ]
    focus_ops = {
        "Erf", "Expand", "Gather", "Slice", "ConstantOfShape",
        "RandomNormalLike", "CumSum", "GatherElements",
    }
    for index, node in enumerate(graph.node):
        if node.op_type in focus_ops:
            lines.append(
                f"{index} | {node.domain or 'ai.onnx'} | {node.op_type} | "
                f"{node.name or '<unnamed>'} | {list(node.input)} -> {list(node.output)}"
            )
    try:
        inferred = onnx.shape_inference.infer_shapes(model)
        inferred_path = Path("tiny-vits-inferred.onnx")
        onnx.save(inferred, str(inferred_path))
        lines.append(f"Shape inference: PASS; saved {inferred_path}")
    except Exception as exc:
        lines.append(f"Shape inference: FAIL; {type(exc).__name__}: {exc}")
    DIAGNOSTIC.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(DIAGNOSTIC.read_text(encoding="utf-8"))

def main() -> None:
    export_and_check_onnx()
    diagnose_onnx_graph()
    # Test real graph nodes independently before the full conversion. This is
    # diagnostic only: node-level results do not replace end-to-end parity.
    subprocess.run(
        ["python", str(ROOT / "research/ncnn_android/pnnx_real_node_probe.py")],
        check=True,
        timeout=1800,
    )
    # VITS text tokens are int64. Tell pnnx the real input dtype for both lengths.
    subprocess.run(
        ["pnnx", str(MODEL), "inputshape=[2]i64", "inputshape2=[6]i64"],
        check=True,
    )
    param = Path("tiny-vits.ncnn.param")
    weights = Path("tiny-vits.ncnn.bin")
    if not param.is_file() or not weights.is_file():
        raise RuntimeError("pnnx did not produce both ncnn model files")

    reference = ort.InferenceSession(str(MODEL), providers=["CPUExecutionProvider"])
    reference_names = [item.name for item in reference.get_outputs()]
    with ncnn.Net() as net:
        net.opt.use_vulkan_compute = False
        net.opt.num_threads = 1
        if net.load_param(str(param)) != 0 or net.load_model(str(weights)) != 0:
            raise RuntimeError("ncnn failed to load converted VITS model")
        input_names = list(net.input_names())
        output_names = list(net.output_names())
        if len(input_names) != 1:
            raise RuntimeError(f"Expected one text input, got {input_names}")
        if len(output_names) != len(reference_names):
            raise RuntimeError(
                f"Output count differs: ncnn={output_names}, ONNX={reference_names}"
            )
        for length in (2, 6):
            tokens = np.arange(1, length + 1, dtype=np.int32)
            expected_values = reference.run(
                None, {reference.get_inputs()[0].name: tokens.astype(np.int64)}
            )
            expected = dict(zip(reference_names, expected_values))
            with net.create_extractor() as extractor:
                input_mat = ncnn.Mat(tokens)
                if extractor.input(input_names[0], input_mat) != 0:
                    raise RuntimeError(f"ncnn input failed at text length {length}")
                actual = {}
                for name in output_names:
                    ret, output_mat = extractor.extract(name)
                    if ret != 0:
                        raise RuntimeError(
                            f"ncnn extraction failed for {name} at length {length}"
                        )
                    actual[name] = np.array(output_mat).copy()
                    del output_mat
            if set(actual) != set(expected):
                raise RuntimeError(
                    f"Output names differ: ncnn={sorted(actual)}, "
                    f"ONNX={sorted(expected)}"
                )
            for name in reference_names:
                got, want = actual[name], expected[name]
                if got.shape != want.shape:
                    raise RuntimeError(
                        f"{name} shape mismatch at {length}: "
                        f"ncnn={got.shape}, ONNX={want.shape}"
                    )
                if not np.isfinite(got).all():
                    raise RuntimeError(f"Non-finite ncnn output {name}")
                np.testing.assert_allclose(
                    got, want, rtol=4e-3, atol=4e-4,
                    err_msg=f"ncnn mismatch for {name} at text length {length}",
                )
            print(f"PASS: ncnn CPU output parity at text length {length}")
    print(
        "PASS: synthetic ESPnet VITS converted through pnnx and ran on ncnn CPU "
        "at token lengths 2 and 6; not a trained voice model or Android benchmark"
    )

if __name__ == "__main__":
    main()

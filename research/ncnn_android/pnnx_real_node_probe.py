# SPDX-License-Identifier: MIT
"""Probe real VITS graph nodes individually through PNNX (diagnostic only)."""
from __future__ import annotations

import subprocess
from collections import Counter
from pathlib import Path

import onnx
import numpy as np
from onnx import helper, numpy_helper

MODEL = Path("tiny-vits-inferred.onnx")
ROOT = Path("pnnx-real-node-probe")
FOCUS = {
    "Erf", "LayerNormalization", "Expand", "CumSum", "Gather",
    "GatherElements", "Slice", "RandomNormalLike", "ConstantOfShape",
}
MAX_NODES_PER_OP = 100


def concrete_shape(value_info):
    tensor_type = value_info.type.tensor_type
    if not tensor_type.HasField("shape"):
        return None
    dims = []
    for dim in tensor_type.shape.dim:
        dims.append(int(dim.dim_value) if dim.dim_value > 0 else 2)
    return dims


def pnnx_dtype(elem_type):
    mapping = {
        onnx.TensorProto.FLOAT: "f32",
        onnx.TensorProto.DOUBLE: "f64",
        onnx.TensorProto.FLOAT16: "f16",
        onnx.TensorProto.INT64: "i64",
        onnx.TensorProto.INT32: "i32",
        onnx.TensorProto.INT16: "i16",
        onnx.TensorProto.INT8: "i8",
        onnx.TensorProto.UINT8: "u8",
        onnx.TensorProto.BOOL: "bool",
    }
    return mapping.get(elem_type)


def main():
    model = onnx.load(str(MODEL))
    info = {}
    for value in [*model.graph.input, *model.graph.value_info, *model.graph.output]:
        info[value.name] = value
    initializers = {item.name: item for item in model.graph.initializer}
    counts = Counter(node.op_type for node in model.graph.node if node.op_type in FOCUS)
    report = [
        "PNNX real VITS node isolation probe",
        "Each selected node is wrapped as a one-node ONNX graph with inferred input shapes.",
        "Multi-input shapes are passed as one PNNX inputshape profile; inputshape2 is reserved for alternate profiles.",
        "For isolated probes only, ONNX BOOL tensor ports are represented as int32 because PNNX rejects BOOL elem_type=9; production ONNX is unchanged.",
        "For isolated GatherElements probes, the indices input is replaced with a zero-valued initializer to prevent PNNX/ORT from generating out-of-range random indices.",
        "A GatherElements PASS therefore proves only constant-index node conversion, not dynamic-index runtime parity.",
        "This diagnoses node-level conversion; it does not prove full graph compatibility.",
        "Selected node counts: " + ", ".join(f"{k}={v}" for k, v in sorted(counts.items())),
        "",
    ]
    ROOT.mkdir(exist_ok=True)
    index = 0

    for graph_index, node in enumerate(model.graph.node):
        if node.op_type not in FOCUS:
            continue
        if counts[node.op_type] > MAX_NODES_PER_OP:
            report.append(f"SKIP {graph_index} {node.op_type}: per-op limit exceeded")
            continue

        graph_inputs = []
        graph_outputs = []
        node_initializers = []
        input_shape_specs = []
        seen_inputs = set()
        unsupported_reason = None

        for input_name in node.input:
            if not input_name:
                continue
            # Handle GatherElements indices BEFORE the generic initializer
            # branch. In the previous order, constant indices were copied
            # unchanged, so ONNX Runtime could still receive out-of-range
            # values and the intended zero-index diagnostic never happened.
            if node.op_type == "GatherElements" and input_name == node.input[1]:
                if input_name in initializers:
                    source_indices = numpy_helper.to_array(initializers[input_name])
                    shape = list(source_indices.shape)
                    index_dtype = source_indices.dtype
                else:
                    value = info.get(input_name)
                    if value is None:
                        unsupported_reason = f"missing inferred index metadata: {input_name}"
                        break
                    shape = concrete_shape(value)
                    if shape is None:
                        unsupported_reason = f"unknown index shape: {input_name}"
                        break
                    elem_type = value.type.tensor_type.elem_type
                    if elem_type == onnx.TensorProto.INT64:
                        index_dtype = np.int64
                    elif elem_type == onnx.TensorProto.INT32:
                        index_dtype = np.int32
                    else:
                        unsupported_reason = f"unsupported GatherElements index dtype: {elem_type}"
                        break
                node_initializers.append(
                    numpy_helper.from_array(
                        np.zeros(shape, dtype=index_dtype), name=input_name
                    )
                )
                continue
            if input_name in initializers:
                node_initializers.append(initializers[input_name])
                continue
            if input_name in seen_inputs:
                continue
            seen_inputs.add(input_name)
            value = info.get(input_name)
            if value is None:
                unsupported_reason = f"missing inferred input metadata: {input_name}"
                break
            shape = concrete_shape(value)
            elem_type = value.type.tensor_type.elem_type
            # PNNX's ONNX reader rejects BOOL tensors (ONNX elem_type=9).
            # For isolated routing/slicing diagnostics only, BOOL values are
            # represented as int32; this does not alter the production model.
            probe_elem_type = (
                onnx.TensorProto.INT32
                if elem_type == onnx.TensorProto.BOOL else elem_type
            )
            dtype = pnnx_dtype(probe_elem_type)
            if shape is None or dtype is None:
                unsupported_reason = f"unknown input shape/type: {input_name}"
                break
            graph_inputs.append(
                helper.make_tensor_value_info(input_name, probe_elem_type, shape)
            )
            input_shape_specs.append(f"[{','.join(map(str, shape))}]{dtype}")

        if unsupported_reason is None:
            for output_name in node.output:
                if not output_name:
                    continue
                value = info.get(output_name)
                if value is None:
                    unsupported_reason = f"missing inferred output metadata: {output_name}"
                    break
                shape = concrete_shape(value)
                elem_type = value.type.tensor_type.elem_type
                probe_elem_type = (
                    onnx.TensorProto.INT32
                    if elem_type == onnx.TensorProto.BOOL else elem_type
                )
                if shape is None:
                    unsupported_reason = f"unknown output shape: {output_name}"
                    break
                graph_outputs.append(
                    helper.make_tensor_value_info(
                        output_name, probe_elem_type, shape
                    )
                )

        if unsupported_reason or not graph_outputs:
            report.append(f"SKIP {graph_index} {node.op_type}: {unsupported_reason or 'no outputs'}")
            continue

        index += 1
        case_dir = ROOT / f"{index:03d}-{node.op_type.lower()}"
        case_dir.mkdir(parents=True, exist_ok=True)
        graph = helper.make_graph(
            [node], f"vits_node_{graph_index}", graph_inputs, graph_outputs,
            initializer=node_initializers,
        )
        imports = [helper.make_opsetid(item.domain, item.version) for item in model.opset_import]
        mini = helper.make_model(graph, producer_name="vits-node-isolation", opset_imports=imports)
        mini.ir_version = min(model.ir_version, 9)
        model_path = case_dir / "node.onnx"
        onnx.save(mini, str(model_path))
        # PNNX uses inputshape2/inputshape3 for alternate shape profiles of
        # the same model inputs, NOT for additional input tensors. Multiple
        # tensors in one profile must be comma-separated in a single argument.
        shape_arg = "inputshape=" + ",".join(input_shape_specs)
        command = ["pnnx", str(model_path.resolve()), shape_arg]
        try:
            result = subprocess.run(
                command, cwd=case_dir, text=True, stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT, timeout=25, check=False,
            )
            output = result.stdout or ""
            (case_dir / "pnnx.log").write_text(output, encoding="utf-8")
            ok = (
                result.returncode == 0
                and (case_dir / "node.ncnn.param").is_file()
                and (case_dir / "node.ncnn.bin").is_file()
            )
            report.append(
                f"{'PASS' if ok else 'FAIL'} graph_node={graph_index} "
                f"op={node.op_type} name={node.name or '<unnamed>'} "
                f"exit={result.returncode} inputs={len(graph_inputs)} "
                f"outputs={len(graph_outputs)}"
            )
            if not ok:
                needles = ("not supported", "unsupported", "error", "exception", "stoi", "terminate called")
                interesting = [line.strip() for line in output.splitlines()
                               if any(term in line.lower() for term in needles)]
                report.extend(f"  diagnostic: {line}" for line in interesting[-5:])
        except subprocess.TimeoutExpired:
            report.append(
                f"TIMEOUT graph_node={graph_index} op={node.op_type} "
                f"name={node.name or '<unnamed>'}"
            )

    text = "\n".join(report) + "\n"
    (ROOT / "report.txt").write_text(text, encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()

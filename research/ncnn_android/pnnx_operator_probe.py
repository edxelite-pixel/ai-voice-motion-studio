# SPDX-License-Identifier: MIT
"""Isolate ONNX operators seen in the synthetic VITS graph and probe PNNX.

This is diagnostic only: unsupported operators are recorded per case and do not
hide the subsequent end-to-end VITS conversion result.
"""
from __future__ import annotations

import subprocess
from pathlib import Path

import onnx
from onnx import TensorProto, helper, numpy_helper
import numpy as np

ROOT = Path("pnnx-operator-probe")
OPSET = 18


def make_model(name: str, inputs, outputs, nodes, initializers=()):
    graph = helper.make_graph(
        nodes, name, inputs, outputs, initializer=list(initializers)
    )
    model = helper.make_model(
        graph,
        producer_name="ai-voice-motion-studio-pnnx-probe",
        opset_imports=[helper.make_opsetid("", OPSET)],
    )
    # Keep the probe at a conservative IR version while matching the VITS opset.
    model.ir_version = 9
    onnx.checker.check_model(model)
    return model


def tensor(name, dtype, shape):
    return helper.make_tensor_value_info(name, dtype, shape)


def cases():
    # Each case has only the inputs that must remain runtime inputs. Parameters
    # are initializers so PNNX sees realistic constant axes/slices/indices.
    yield "Erf", make_model(
        "erf_probe",
        [tensor("x", TensorProto.FLOAT, [2, 3])],
        [tensor("y", TensorProto.FLOAT, [2, 3])],
        [helper.make_node("Erf", ["x"], ["y"])],
    ), ["inputshape=[2,3]f32"]

    shape = numpy_helper.from_array(np.array([2, 3], dtype=np.int64), "shape")
    yield "Expand", make_model(
        "expand_probe",
        [tensor("x", TensorProto.FLOAT, [2, 1])],
        [tensor("y", TensorProto.FLOAT, [2, 3])],
        [helper.make_node("Expand", ["x", "shape"], ["y"])],
        [shape],
    ), ["inputshape=[2,1]f32"]

    axis = numpy_helper.from_array(np.array(0, dtype=np.int64), "axis")
    yield "CumSum", make_model(
        "cumsum_probe",
        [tensor("x", TensorProto.FLOAT, [4])],
        [tensor("y", TensorProto.FLOAT, [4])],
        [helper.make_node("CumSum", ["x", "axis"], ["y"])],
        [axis],
    ), ["inputshape=[4]f32"]

    indices = numpy_helper.from_array(
        np.array([[0, 1], [2, 0]], dtype=np.int64), "indices"
    )
    yield "GatherElements", make_model(
        "gather_elements_probe",
        [tensor("data", TensorProto.FLOAT, [3, 3])],
        [tensor("y", TensorProto.FLOAT, [2, 2])],
        [helper.make_node("GatherElements", ["data", "indices"], ["y"], axis=0)],
        [indices],
    ), ["inputshape=[3,3]f32"]

    gather_indices = numpy_helper.from_array(
        np.array([0, 2], dtype=np.int64), "indices"
    )
    yield "Gather", make_model(
        "gather_probe",
        [tensor("data", TensorProto.FLOAT, [3, 2])],
        [tensor("y", TensorProto.FLOAT, [2, 2])],
        [helper.make_node("Gather", ["data", "indices"], ["y"], axis=0)],
        [gather_indices],
    ), ["inputshape=[3,2]f32"]

    starts = numpy_helper.from_array(np.array([0, 1], dtype=np.int64), "starts")
    ends = numpy_helper.from_array(np.array([3, 4], dtype=np.int64), "ends")
    axes = numpy_helper.from_array(np.array([0, 1], dtype=np.int64), "axes")
    steps = numpy_helper.from_array(np.array([1, 1], dtype=np.int64), "steps")
    yield "Slice", make_model(
        "slice_probe",
        [tensor("data", TensorProto.FLOAT, [4, 4])],
        [tensor("y", TensorProto.FLOAT, [3, 3])],
        [helper.make_node(
            "Slice", ["data", "starts", "ends", "axes", "steps"], ["y"]
        )],
        [starts, ends, axes, steps],
    ), ["inputshape=[4,4]f32"]

    # LayerNormalization is present 11 times in the VITS graph and was not
    # included in the first isolated probe batch.
    scale = numpy_helper.from_array(np.ones((3,), dtype=np.float32), "scale")
    bias = numpy_helper.from_array(np.zeros((3,), dtype=np.float32), "bias")
    yield "LayerNormalization", make_model(
        "layer_norm_probe",
        [tensor("x", TensorProto.FLOAT, [2, 3])],
        [tensor("y", TensorProto.FLOAT, [2, 3])],
        [helper.make_node(
            "LayerNormalization", ["x", "scale", "bias"], ["y"],
            axis=-1, epsilon=1e-5
        )],
        [scale, bias],
    ), ["inputshape=[2,3]f32"]

    # Probe symbolic dimensions separately from operator support. PNNX gets
    # two concrete shapes so it must exercise its multi-shape specialization.
    yield "DynamicIdentity", make_model(
        "dynamic_identity_probe",
        [tensor("x", TensorProto.FLOAT, ["seq", 3])],
        [tensor("y", TensorProto.FLOAT, ["seq", 3])],
        [helper.make_node("Identity", ["x"], ["y"])],
    ), ["inputshape=[2,3]f32", "inputshape2=[6,3]f32"]

    yield "DynamicErf", make_model(
        "dynamic_erf_probe",
        [tensor("x", TensorProto.FLOAT, ["seq", 3])],
        [tensor("y", TensorProto.FLOAT, ["seq", 3])],
        [helper.make_node("Erf", ["x"], ["y"])],
    ), ["inputshape=[2,3]f32", "inputshape2=[6,3]f32"]

    yield "RandomNormalLike", make_model(
        "random_normal_like_probe",
        [tensor("x", TensorProto.FLOAT, [2, 3])],
        [tensor("y", TensorProto.FLOAT, [2, 3])],
        [helper.make_node("RandomNormalLike", ["x"], ["y"], dtype=TensorProto.FLOAT)],
    ), ["inputshape=[2,3]f32"]


def main():
    ROOT.mkdir(exist_ok=True)
    report = [
        "PNNX isolated ONNX operator probe",
        f"ONNX opset: {OPSET}",
        "Each case is independent; PASS means PNNX emitted both .param and .bin.",
        "",
    ]

    for name, model, shape_args in cases():
        case_dir = ROOT / name.lower()
        case_dir.mkdir(parents=True, exist_ok=True)
        model_path = case_dir / "probe.onnx"
        onnx.save(model, str(model_path))
        command = ["pnnx", str(model_path.resolve()), *shape_args]
        try:
            result = subprocess.run(
                command,
                cwd=case_dir,
                text=True,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                timeout=75,
                check=False,
            )
            output = result.stdout or ""
            (case_dir / "pnnx.log").write_text(output, encoding="utf-8")
            param_ok = (case_dir / "probe.ncnn.param").is_file()
            bin_ok = (case_dir / "probe.ncnn.bin").is_file()
            passed = result.returncode == 0 and param_ok and bin_ok
            status = "PASS" if passed else "FAIL"
            report.extend([
                f"{name}: {status}",
                f"  exit_code={result.returncode}; param={param_ok}; bin={bin_ok}",
                f"  log={case_dir / 'pnnx.log'}",
            ])
            if not passed:
                interesting = [
                    line.strip() for line in output.splitlines()
                    if any(token in line.lower() for token in (
                        "not supported", "unsupported", "error", "exception",
                        "invalid_argument", "what():", "terminate called",
                    ))
                ]
                report.extend(f"  diagnostic: {line}" for line in interesting[-8:])
        except subprocess.TimeoutExpired as exc:
            output = exc.stdout or ""
            if isinstance(output, bytes):
                output = output.decode("utf-8", errors="replace")
            (case_dir / "pnnx.log").write_text(
                output + "\nTIMEOUT after 75 seconds\n", encoding="utf-8"
            )
            report.extend([
                f"{name}: TIMEOUT",
                f"  log={case_dir / 'pnnx.log'}",
            ])

    report_text = "\n".join(report) + "\n"
    (ROOT / "report.txt").write_text(report_text, encoding="utf-8")
    print(report_text)


if __name__ == "__main__":
    main()

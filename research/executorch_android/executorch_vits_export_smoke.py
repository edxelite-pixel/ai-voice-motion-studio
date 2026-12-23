# SPDX-License-Identifier: MIT
"""Research-only synthetic ESPnet VITS export and host-runtime smoke test for ExecuTorch 1.6."""
from __future__ import annotations

import importlib.util
import os
import tempfile
from pathlib import Path
from unittest.mock import patch

import torch
from executorch.backends.xnnpack.partition.xnnpack_partitioner import XnnpackPartitioner
from executorch.backends.xnnpack.utils.configs import get_transform_passes
from executorch.exir import to_edge_transform_and_lower
from executorch.runtime import Runtime
from torch.export import Dim, export

ROOT = Path(__file__).resolve().parents[2]
ONNX_TEST = ROOT / "research/torch_source_build/tests/vits_onnx_export_smoke.py"


def load_test_module():
    spec = importlib.util.spec_from_file_location("vits_onnx_export_smoke", ONNX_TEST)
    if spec is None or spec.loader is None:
        raise RuntimeError("Could not load existing synthetic VITS fixture")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


class TupleOutputWrapper(torch.nn.Module):
    """Expose the VITS outputs as a stable ordered tuple for ExecuTorch."""

    def __init__(self, model):
        super().__init__()
        self.model = model

    def forward(self, text):
        # Keep the output sequence length symbolic and tied to the text length.
        # The stochastic duration predictor creates a data-dependent output size.
        # This smoke bypasses it to isolate dynamic text-shape export and runtime.
        durations = torch.ones(
            (1, 1, text.shape[0]), dtype=torch.float32, device=text.device
        )
        outputs = self.model(text, durations=durations)
        return outputs["wav"], outputs["att_w"], outputs["duration"]


def main():
    torch.set_num_threads(1)
    torch.manual_seed(20261223)
    fixture = load_test_module()
    OnnxVITSModel, _ = fixture.load_upstream_vits_exporter()
    model = fixture.build_model().eval()
    vits_wrapper = OnnxVITSModel(
        model,
        noise_scale=0.0,
        noise_scale_dur=0.0,
        max_seq_len=64,
        predict_duration=False,
    ).eval()
    wrapper = TupleOutputWrapper(vits_wrapper).eval()

    sample = (torch.tensor([1, 2], dtype=torch.long),)
    # The pinned ESPnet-ONNX wrapper always constructs randn_like(m_p), even
    # when noise_scale=0. At zero scale that random term contributes exactly
    # zero, so replace it with a traceable multiply-by-zero during this smoke.
    # This avoids both the random operator and a torch function-override conflict.
    def deterministic_zero_noise(reference):
        # A tensor multiply is traceable by Dynamo without installing a
        # torch function override (zeros_like triggers an override assertion).
        return reference * 0.0

    with patch.object(torch, "randn_like", deterministic_zero_noise):
        with torch.no_grad():
            eager = wrapper(*sample)
        if len(eager) != 3:
            raise RuntimeError(f"Unexpected VITS output count: {len(eager)}")

        exported = export(
            wrapper,
            sample,
            dynamic_shapes={"text": {0: Dim.DYNAMIC}},
            strict=False,
        )
        edge = to_edge_transform_and_lower(
            exported,
            partitioner=[XnnpackPartitioner()],
            transform_passes=get_transform_passes(),
        )
        program = edge.to_executorch()

        with tempfile.TemporaryDirectory() as temp:
            pte = Path(temp) / "synthetic-vits-xnnpack.pte"
            pte.write_bytes(program.buffer)
            runtime_program = Runtime.get().load_program(str(pte))
            method = runtime_program.load_method("forward")
            tested = []
            for length in (2, 6):
                tokens = torch.arange(1, length + 1, dtype=torch.long)
                with torch.no_grad():
                    expected = wrapper(tokens)
                actual = method.execute([tokens])
                if len(actual) != 3:
                    raise RuntimeError(f"Expected 3 outputs, got {len(actual)}")
                for index, (got, want) in enumerate(zip(actual, expected)):
                    torch.testing.assert_close(
                        got, want, rtol=3e-3, atol=3e-4,
                        msg=f"ExecuTorch output {index} mismatch at token length {length}",
                    )
                    if not torch.isfinite(got).all():
                        raise RuntimeError(f"Non-finite ExecuTorch output {index}")
                tested.append(length)
            out = Path(os.environ.get("GITHUB_WORKSPACE", ".")) / "synthetic-vits-xnnpack.pte"
            out.write_bytes(program.buffer)

    print(
        "PASS: synthetic ESPnet VITS exported to ExecuTorch XNNPACK and host "
        f"runtime parity passed at token lengths {tested}"
    )


if __name__ == "__main__":
    main()

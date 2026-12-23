# SPDX-License-Identifier: MIT
"""Export a tiny patched ESPnet VITS model through the pinned ESPnet-ONNX wrapper.

This is a graph/runtime compatibility smoke test, not a quality or Android benchmark.
"""
from __future__ import annotations

import importlib.util
import sys
import types
from pathlib import Path

import numpy as np
import onnx
import onnxruntime as ort
import torch


ROOT = Path(__file__).resolve().parents[3]
ONNX_SOURCE = ROOT / "espnet-onnx-source"


def _namespace(name: str, path: Path) -> None:
    module = types.ModuleType(name)
    module.__path__ = [str(path)]
    sys.modules[name] = module


def _load(name: str, path: Path):
    spec = importlib.util.spec_from_file_location(name, path)
    if spec is None or spec.loader is None:
        raise RuntimeError(f"Cannot load pinned ESPnet-ONNX module: {path}")
    module = importlib.util.module_from_spec(spec)
    sys.modules[name] = module
    spec.loader.exec_module(module)
    return module


def load_upstream_vits_exporter():
    """Load exact upstream wrapper modules without importing unrelated ASR APIs."""
    package_paths = {
        "espnet_onnx": ONNX_SOURCE / "espnet_onnx",
        "espnet_onnx.export": ONNX_SOURCE / "espnet_onnx" / "export",
        "espnet_onnx.export.asr": ONNX_SOURCE / "espnet_onnx" / "export" / "asr",
        "espnet_onnx.export.asr.models": ONNX_SOURCE / "espnet_onnx" / "export" / "asr" / "models",
        "espnet_onnx.export.asr.models.layers": ONNX_SOURCE / "espnet_onnx" / "export" / "asr" / "models" / "layers",
        "espnet_onnx.export.tts": ONNX_SOURCE / "espnet_onnx" / "export" / "tts",
        "espnet_onnx.export.tts.models": ONNX_SOURCE / "espnet_onnx" / "export" / "tts" / "models",
        "espnet_onnx.export.tts.models.tts_models": ONNX_SOURCE / "espnet_onnx" / "export" / "tts" / "models" / "tts_models",
        "espnet_onnx.utils": ONNX_SOURCE / "espnet_onnx" / "utils",
    }
    for name, path in package_paths.items():
        _namespace(name, path)

    base = ONNX_SOURCE / "espnet_onnx"
    _load(
        "espnet_onnx.export.asr.models.layers.subsampling",
        base / "export/asr/models/layers/subsampling.py",
    )
    _load(
        "espnet_onnx.export.asr.models.layers.embed",
        base / "export/asr/models/layers/embed.py",
    )
    _load("espnet_onnx.utils.torch_function", base / "utils/torch_function.py")
    _load(
        "espnet_onnx.export.tts.models.tts_models.vits_flow",
        base / "export/tts/models/tts_models/vits_flow.py",
    )

    # AbsExportModel is only an abstract marker here. Avoid loading unrelated
    # ASR tokenizer/config modules from espnet_onnx.utils.abs_model.
    abstract_module = types.ModuleType("espnet_onnx.utils.abs_model")

    class AbsExportModel:
        pass

    abstract_module.AbsExportModel = AbsExportModel
    sys.modules[abstract_module.__name__] = abstract_module

    vits_module = _load(
        "espnet_onnx.export.tts.models.tts_models.vits",
        base / "export/tts/models/tts_models/vits.py",
    )
    exporter_module = _load(
        "espnet_onnx.utils.onnx_export",
        base / "utils/onnx_export.py",
    )
    return vits_module.OnnxVITSModel, exporter_module.export_onnx


def build_model():
    from espnet2.gan_tts.vits.vits import VITS

    generator_params = {
        "hidden_channels": 32,
        "segment_size": 4,
        "text_encoder_attention_heads": 2,
        "text_encoder_ffn_expand": 2,
        "text_encoder_blocks": 1,
        "text_encoder_positionwise_layer_type": "conv1d",
        "text_encoder_positionwise_conv_kernel_size": 1,
        "text_encoder_positional_encoding_layer_type": "rel_pos",
        "text_encoder_self_attention_layer_type": "rel_selfattn",
        "text_encoder_activation_type": "swish",
        "text_encoder_dropout_rate": 0.0,
        "text_encoder_conformer_kernel_size": 3,
        "use_macaron_style_in_text_encoder": False,
        "use_conformer_conv_in_text_encoder": False,
        "decoder_kernel_size": 3,
        "decoder_channels": 32,
        "decoder_upsample_scales": [2, 2],
        "decoder_upsample_kernel_sizes": [4, 4],
        "decoder_resblock_kernel_sizes": [3],
        "decoder_resblock_dilations": [[1, 3, 5]],
        "use_weight_norm_in_decoder": False,
        "posterior_encoder_kernel_size": 3,
        "posterior_encoder_layers": 2,
        "posterior_encoder_stacks": 1,
        "posterior_encoder_base_dilation": 1,
        "use_weight_norm_in_posterior_encoder": False,
        "flow_flows": 2,
        "flow_kernel_size": 3,
        "flow_layers": 2,
        "use_weight_norm_in_flow": False,
        "use_only_mean_in_flow": True,
        "stochastic_duration_predictor_kernel_size": 3,
        "stochastic_duration_predictor_dropout_rate": 0.0,
        "stochastic_duration_predictor_flows": 2,
        "stochastic_duration_predictor_dds_conv_layers": 2,
    }
    discriminator_params = {
        "in_channels": 1,
        "out_channels": 1,
        "kernel_sizes": [3, 3, 3, 3],
        "channels": 4,
        "max_downsample_channels": 16,
        "downsample_scales": [1],
        "use_weight_norm": False,
        "use_spectral_norm": False,
    }
    return VITS(
        idim=64,
        odim=80,
        sampling_rate=16000,
        generator_params=generator_params,
        discriminator_type="hifigan_scale_discriminator",
        discriminator_params=discriminator_params,
        mel_loss_params={
            "fs": 16000,
            "n_fft": 16,
            "hop_length": 4,
            "win_length": 16,
            "n_mels": 8,
            "fmin": 0,
            "fmax": 8000,
            "log_base": 10.0,
        },
        lambda_adv=1.0,
        lambda_mel=1.0,
        lambda_feat_match=1.0,
        lambda_dur=1.0,
        lambda_kl=1.0,
        cache_generator_outputs=False,
    )


def _generate_path_without_pad(self, dur, mask):
    """Equivalent VITS monotonic path using cat instead of F.pad."""
    batch, _, target_frames, text_tokens = mask.shape
    cumulative = torch.cumsum(dur, -1).reshape(batch * text_tokens)
    frame_ids = torch.arange(
        target_frames, dtype=dur.dtype, device=dur.device
    )
    path = frame_ids.unsqueeze(0) < cumulative.unsqueeze(1)
    path = path.reshape(batch, text_tokens, target_frames).to(dtype=mask.dtype)
    previous = torch.cat(
        (torch.zeros_like(path[:, :1, :]), path[:, :-1, :]), dim=1
    )
    return (path - previous).unsqueeze(1).transpose(2, 3) * mask


def verify_generate_path_rewrite(generator) -> None:
    """Prove the rewrite matches the pinned upstream method before export."""
    original = generator._generate_path
    for durations in (
        torch.tensor([[[1, 1]]], dtype=torch.float32),
        torch.tensor([[[1, 2, 1, 3, 1, 2]]], dtype=torch.float32),
        torch.tensor([[[0, 2, 0, 1, 3, 1]]], dtype=torch.float32),
    ):
        frames = max(int(durations.sum().item()), 1)
        mask = torch.ones((1, 1, frames, durations.shape[-1]))
        expected = original(durations, mask)
        actual = _generate_path_without_pad(generator, durations, mask)
        torch.testing.assert_close(actual, expected, rtol=0, atol=0)
    generator._generate_path = types.MethodType(
        _generate_path_without_pad, generator
    )


def main() -> None:
    torch.set_num_threads(1)
    torch.manual_seed(20261223)
    np.random.seed(20261223)

    OnnxVITSModel, export_onnx = load_upstream_vits_exporter()
    source_model = build_model().eval()
    # PNNX currently emits an unimplemented NCNN GatherElements layer for
    # the upstream F.pad-based monotonic-path shift. Replace only that shift
    # with an exactly equivalent cat-based expression after eager parity checks.
    verify_generate_path_rewrite(source_model.generator)
    wrapper = OnnxVITSModel(
        source_model,
        noise_scale=0.0,
        noise_scale_dur=0.0,
        max_seq_len=64,
        predict_duration=True,
    ).eval()

    onnx_path = Path("tiny-vits.onnx")
    dummy_inputs = wrapper.get_dummy_inputs()
    export_onnx(wrapper, dummy_inputs, onnx_path, opset_version=18)
    graph = onnx.load(str(onnx_path))
    onnx.checker.check_model(graph, full_check=True)
    assert graph.opset_import[0].version == 18
    assert graph.graph.input, "ONNX graph has no inputs"
    assert graph.graph.output, "ONNX graph has no outputs"

    session = ort.InferenceSession(
        str(onnx_path), providers=["CPUExecutionProvider"]
    )
    assert session.get_providers()[0] == "CPUExecutionProvider"

    tested_lengths = []
    for length in (2, 6):
        text = torch.randint(1, 64, (length,), dtype=torch.long)
        with torch.no_grad():
            expected = wrapper(text)
        actual_values = session.run(
            None, {"text": text.cpu().numpy().astype(np.int64)}
        )
        actual = dict(zip(wrapper.get_output_names(), actual_values))
        expected_keys = {"wav": "wav", "att_w": "att_w", "dur": "duration"}
        for name, expected_key in expected_keys.items():
            expected_array = expected[expected_key].cpu().numpy()
            actual_array = actual[name]
            assert expected_array.shape == actual_array.shape, (
                name, expected_array.shape, actual_array.shape
            )
            assert np.isfinite(actual_array).all(), f"non-finite ONNX output: {name}"
            np.testing.assert_allclose(
                actual_array, expected_array, rtol=2e-3, atol=2e-4,
                err_msg=f"ONNX Runtime mismatch for {name} at text length {length}",
            )
        tested_lengths.append(length)

    print(
        "PASS: ESPnet VITS ONNX export, checker and CPU Runtime parity "
        f"(opset=18, text_lengths={tested_lengths})"
    )


if __name__ == "__main__":
    main()

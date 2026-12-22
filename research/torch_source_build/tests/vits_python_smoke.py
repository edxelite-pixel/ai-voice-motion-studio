# SPDX-License-Identifier: MIT
"""Tiny end-to-end forward/backward smoke test for the patched ESPnet VITS generator.

This is an operator/integration check only. It uses random synthetic tensors,
not a speech corpus, pretrained weights, or a quality/training benchmark.
"""
from __future__ import annotations

import torch

from espnet2.gan_tts.vits.generator import VITSGenerator
from espnet2.gan_tts.vits.loss import KLDivergenceLoss


def main() -> None:
    torch.set_num_threads(1)
    torch.manual_seed(20261222)

    generator = VITSGenerator(
        vocabs=64,
        aux_channels=80,
        hidden_channels=32,
        segment_size=4,
        text_encoder_attention_heads=2,
        text_encoder_ffn_expand=2,
        text_encoder_blocks=1,
        text_encoder_positionwise_layer_type="conv1d",
        text_encoder_positionwise_conv_kernel_size=1,
        text_encoder_positional_encoding_layer_type="rel_pos",
        text_encoder_self_attention_layer_type="rel_selfattn",
        text_encoder_activation_type="swish",
        text_encoder_dropout_rate=0.0,
        text_encoder_conformer_kernel_size=3,
        use_macaron_style_in_text_encoder=False,
        use_conformer_conv_in_text_encoder=False,
        decoder_kernel_size=3,
        decoder_channels=32,
        decoder_upsample_scales=[2, 2],
        decoder_upsample_kernel_sizes=[4, 4],
        decoder_resblock_kernel_sizes=[3],
        decoder_resblock_dilations=[[1, 3, 5]],
        use_weight_norm_in_decoder=False,
        posterior_encoder_kernel_size=3,
        posterior_encoder_layers=2,
        posterior_encoder_stacks=1,
        posterior_encoder_base_dilation=1,
        use_weight_norm_in_posterior_encoder=False,
        flow_flows=2,
        flow_kernel_size=3,
        flow_layers=2,
        use_weight_norm_in_flow=False,
        use_only_mean_in_flow=True,
        stochastic_duration_predictor_kernel_size=3,
        stochastic_duration_predictor_dropout_rate=0.0,
        stochastic_duration_predictor_flows=2,
        stochastic_duration_predictor_dds_conv_layers=2,
    )
    generator.train()

    batch = 1
    text_steps = 6
    feature_steps = 12
    text = torch.randint(1, 64, (batch, text_steps), dtype=torch.long)
    text_lengths = torch.tensor([text_steps], dtype=torch.long)
    feats = torch.randn(batch, 80, feature_steps, dtype=torch.float32)
    feats_lengths = torch.tensor([feature_steps], dtype=torch.long)

    (
        waveform,
        duration_nll,
        attention,
        _,
        _,
        y_mask,
        latents,
    ) = generator(
        text=text,
        text_lengths=text_lengths,
        feats=feats,
        feats_lengths=feats_lengths,
    )
    z, z_p, m_p, logs_p, m_q, logs_q = latents

    expected_samples = 4 * 2 * 2
    assert waveform.shape == (batch, 1, expected_samples), waveform.shape
    assert torch.isfinite(waveform).all(), "generated waveform contains non-finite values"
    assert torch.isfinite(duration_nll).all(), "duration loss contains non-finite values"
    assert attention.shape == (batch, 1, feature_steps, text_steps), attention.shape
    assert torch.allclose(
        attention.sum(dim=-1),
        torch.ones(batch, 1, feature_steps),
        atol=1.0e-5,
        rtol=1.0e-5,
    ), "monotonic alignment rows do not sum to one"

    # The text prior is trained by VITS' KL objective. Waveform reconstruction
    # alone follows the posterior-encoder/decoder path and cannot prove that
    # the text encoder receives gradients.
    kl_loss = KLDivergenceLoss()(z_p, logs_q, m_p, logs_p, y_mask)
    assert torch.isfinite(kl_loss), "KL loss is non-finite"
    loss = waveform.square().mean() + duration_nll.mean() + kl_loss
    assert torch.isfinite(loss), "combined smoke loss is non-finite"
    loss.backward()

    text_parameter = generator.text_encoder.emb.weight
    decoder_parameter = generator.decoder.input_conv.weight
    text_grad = text_parameter.grad
    decoder_grad = decoder_parameter.grad
    assert text_grad is not None and torch.isfinite(text_grad).all(), "text encoder gradient missing/non-finite"
    assert decoder_grad is not None and torch.isfinite(decoder_grad).all(), "decoder gradient missing/non-finite"

    # Exercise one real optimizer update on this synthetic mini-batch. This is
    # a training-pipeline smoke test, not a quality or convergence benchmark.
    text_before = text_parameter.detach().clone()
    decoder_before = decoder_parameter.detach().clone()
    optimizer = torch.optim.Adam(generator.parameters(), lr=1.0e-4)
    optimizer.step()
    assert torch.isfinite(text_parameter).all(), "text encoder parameter became non-finite"
    assert torch.isfinite(decoder_parameter).all(), "decoder parameter became non-finite"
    assert not torch.equal(text_before, text_parameter), "optimizer did not update text encoder"
    assert not torch.equal(decoder_before, decoder_parameter), "optimizer did not update decoder"

    print(
        "PASS: patched ESPnet VITS synthetic training step "
        f"(waveform={tuple(waveform.shape)}, loss={loss.item():.6f}, "
        f"kl={kl_loss.item():.6f})"
    )


if __name__ == "__main__":
    main()

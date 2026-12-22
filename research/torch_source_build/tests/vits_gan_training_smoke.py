# SPDX-License-Identifier: MIT
"""Tiny full ESPnet VITS generator/discriminator training-step smoke test.

Uses random synthetic tensors and deliberately tiny CPU-only modules. This
checks the upstream VITS GAN training contract, not speech quality,
convergence, a real corpus, or commercial readiness.
"""
from __future__ import annotations

import torch

from espnet2.gan_tts.vits.vits import VITS


def main() -> None:
    torch.set_num_threads(1)
    torch.manual_seed(20261223)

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
    model = VITS(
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
        cache_generator_outputs=True,
    )
    model.train()

    text_steps = 6
    feature_steps = 12
    speech_samples = 48
    text = torch.randint(1, 64, (1, text_steps), dtype=torch.long)
    text_lengths = torch.tensor([text_steps], dtype=torch.long)
    feats = torch.randn(1, feature_steps, 80)
    feats_lengths = torch.tensor([feature_steps], dtype=torch.long)
    speech = torch.randn(1, speech_samples)
    speech_lengths = torch.tensor([speech_samples], dtype=torch.long)

    generator_optimizer = torch.optim.Adam(model.generator.parameters(), lr=1.0e-4)
    discriminator_optimizer = torch.optim.Adam(model.discriminator.parameters(), lr=1.0e-4)

    generator_before = model.generator.text_encoder.emb.weight.detach().clone()
    discriminator_parameter = next(model.discriminator.parameters())
    discriminator_before = discriminator_parameter.detach().clone()

    generator_result = model(
        text=text,
        text_lengths=text_lengths,
        feats=feats,
        feats_lengths=feats_lengths,
        speech=speech,
        speech_lengths=speech_lengths,
        forward_generator=True,
    )
    generator_loss = generator_result["loss"]
    assert generator_result["optim_idx"] == 0
    assert torch.isfinite(generator_loss), "full VITS generator loss is non-finite"
    generator_optimizer.zero_grad(set_to_none=True)
    generator_loss.backward()
    generator_grad = model.generator.text_encoder.emb.weight.grad
    assert generator_grad is not None and torch.isfinite(generator_grad).all()
    generator_optimizer.step()

    discriminator_result = model(
        text=text,
        text_lengths=text_lengths,
        feats=feats,
        feats_lengths=feats_lengths,
        speech=speech,
        speech_lengths=speech_lengths,
        forward_generator=False,
    )
    discriminator_loss = discriminator_result["loss"]
    assert discriminator_result["optim_idx"] == 1
    assert torch.isfinite(discriminator_loss), "full VITS discriminator loss is non-finite"
    discriminator_optimizer.zero_grad(set_to_none=True)
    discriminator_loss.backward()
    discriminator_grad = discriminator_parameter.grad
    assert discriminator_grad is not None and torch.isfinite(discriminator_grad).all()
    discriminator_optimizer.step()

    assert torch.isfinite(model.generator.text_encoder.emb.weight).all()
    assert torch.isfinite(discriminator_parameter).all()
    assert not torch.equal(generator_before, model.generator.text_encoder.emb.weight)
    assert not torch.equal(discriminator_before, discriminator_parameter)
    assert model._cache is None, "generator output cache was not cleared after D step"

    model.eval()
    with torch.no_grad():
        inference = model.inference(
            text=text[0],
            noise_scale=0.0,
            noise_scale_dur=0.0,
            max_len=16,
        )
    waveform = inference["wav"]
    attention = inference["att_w"]
    durations = inference["duration"]
    assert waveform.ndim == 1 and waveform.numel() > 0, "VITS inference returned empty audio"
    assert torch.isfinite(waveform).all(), "VITS inference waveform is non-finite"
    assert attention.ndim == 2 and torch.isfinite(attention).all()
    assert durations.ndim == 1 and torch.isfinite(durations).all()

    print(
        "PASS: full ESPnet VITS synthetic GAN training step "
        f"(G={generator_loss.item():.6f}, D={discriminator_loss.item():.6f})"
    )
    print(
        "PASS: ESPnet VITS CPU inference "
        f"(samples={waveform.numel()}, attention={tuple(attention.shape)})"
    )


if __name__ == "__main__":
    main()

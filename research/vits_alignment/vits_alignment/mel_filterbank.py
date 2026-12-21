# SPDX-License-Identifier: MIT
"""Torch-only Slaney/HTK mel filterbank construction for VITS experiments.

This module deliberately does not import librosa or torchaudio.
"""
from __future__ import annotations

import math

import torch


def _hz_to_mel(freq: float, scale: str) -> float:
    if scale == "htk":
        return 2595.0 * math.log10(1.0 + freq / 700.0)
    f_sp = 200.0 / 3.0
    min_log_hz = 1000.0
    min_log_mel = min_log_hz / f_sp
    logstep = math.log(6.4) / 27.0
    mel = freq / f_sp
    if freq >= min_log_hz:
        mel = min_log_mel + math.log(freq / min_log_hz) / logstep
    return mel


def _mel_to_hz(mels: torch.Tensor, scale: str) -> torch.Tensor:
    if scale == "htk":
        return 700.0 * (10.0 ** (mels / 2595.0) - 1.0)
    f_sp = 200.0 / 3.0
    min_log_hz = 1000.0
    min_log_mel = min_log_hz / f_sp
    logstep = math.log(6.4) / 27.0
    freqs = f_sp * mels
    log_mask = mels >= min_log_mel
    freqs[log_mask] = min_log_hz * torch.exp(
        logstep * (mels[log_mask] - min_log_mel)
    )
    return freqs


def mel_filterbank(
    n_freqs: int,
    sample_rate: int,
    n_mels: int = 80,
    f_min: float = 0.0,
    f_max: float | None = None,
    mel_scale: str = "slaney",
) -> torch.Tensor:
    """Return a Slaney-area-normalized matrix shaped (n_freqs, n_mels).

    The output uses float32 CPU tensors, matching the feature frontend's
    registered-buffer use. Supported scales are Slaney and HTK.
    """
    if n_freqs < 2 or n_mels < 1 or sample_rate < 1:
        raise ValueError("n_freqs, n_mels and sample_rate must be positive")
    if mel_scale not in ("slaney", "htk"):
        raise ValueError("mel_scale must be 'slaney' or 'htk'")
    if f_max is None:
        f_max = sample_rate / 2.0
    if f_min < 0 or f_max <= f_min or f_max > sample_rate / 2.0:
        raise ValueError("frequency range must satisfy 0 <= f_min < f_max <= Nyquist")

    all_freqs = torch.linspace(0.0, sample_rate // 2, n_freqs)
    mel_min = _hz_to_mel(float(f_min), mel_scale)
    mel_max = _hz_to_mel(float(f_max), mel_scale)
    mel_points = torch.linspace(mel_min, mel_max, n_mels + 2)
    hz_points = _mel_to_hz(mel_points, mel_scale)

    hz_diffs = hz_points[1:] - hz_points[:-1]
    slopes = hz_points.unsqueeze(0) - all_freqs.unsqueeze(1)
    down_slopes = -slopes[:, :-2] / hz_diffs[:-1]
    up_slopes = slopes[:, 2:] / hz_diffs[1:]
    filters = torch.maximum(
        torch.zeros(1),
        torch.minimum(down_slopes, up_slopes),
    )

    # Slaney area normalization: approximately constant energy per band.
    normalization = 2.0 / (hz_points[2:] - hz_points[:-2])
    filters *= normalization.unsqueeze(0)
    return filters

# SPDX-License-Identifier: MIT
"""Torch-only log-mel frontend for the pinned ESPnet VITS configuration.

This is a narrow first-party replacement for ESPnet's LogMelFbank -> Stft ->
LogMel path. It intentionally supports mono batched waveforms used by VITS
training and does not import librosa, torchaudio, torch_complex, typeguard,
humanfriendly, or ESPnet's broad mask helpers.
"""
from __future__ import annotations

import math
from typing import Optional, Tuple

import torch
import torch.nn.functional as F

from .mel_filterbank import mel_filterbank


class LogMelFbank(torch.nn.Module):
    """Convert mono batched waveforms to log-mel features."""

    def __init__(
        self,
        fs: int = 16000,
        n_fft: int = 1024,
        win_length: Optional[int] = None,
        hop_length: int = 256,
        window: Optional[str] = "hann",
        center: bool = True,
        normalized: bool = False,
        onesided: bool = True,
        n_mels: int = 80,
        fmin: Optional[float] = 80,
        fmax: Optional[float] = 7600,
        htk: bool = False,
        log_base: Optional[float] = 10.0,
    ):
        super().__init__()
        if fs <= 0 or n_fft <= 0 or hop_length <= 0:
            raise ValueError("sample rate, FFT size and hop length must be positive")
        self.fs = fs
        self.n_fft = n_fft
        self.win_length = n_fft if win_length is None else win_length
        self.hop_length = hop_length
        self.window = window
        self.center = center
        self.normalized = normalized
        self.onesided = onesided
        self.log_base = log_base

        fmin = 0.0 if fmin is None else float(fmin)
        fmax = fs / 2.0 if fmax is None else float(fmax)
        self.mel_options = {
            "sr": fs,
            "n_fft": n_fft,
            "n_mels": n_mels,
            "fmin": fmin,
            "fmax": fmax,
            "htk": htk,
        }
        matrix = mel_filterbank(
            n_freqs=n_fft // 2 + 1,
            sample_rate=fs,
            n_mels=n_mels,
            f_min=fmin,
            f_max=fmax,
            mel_scale="htk" if htk else "slaney",
        )
        self.register_buffer("melmat", matrix)

    def _stft(
        self,
        waveforms: torch.Tensor,
        input_lengths: Optional[torch.Tensor] = None,
    ) -> Tuple[torch.Tensor, Optional[torch.Tensor]]:
        if waveforms.ndim != 2:
            raise ValueError("VITS log-mel input must have shape [batch, samples]")

        window = (
            getattr(torch, f"{self.window}_window")(
                self.win_length,
                dtype=waveforms.dtype,
                device=waveforms.device,
            )
            if self.window is not None
            else None
        )
        stft_kwargs = {
            "n_fft": self.n_fft,
            "win_length": self.win_length,
            "hop_length": self.hop_length,
            "center": self.center,
            "window": window,
            "normalized": self.normalized,
            "onesided": self.onesided,
            "return_complex": True,
        }

        # Match the pinned ESPnet STFT path, including its per-utterance
        # reflection handling for padded batches.
        x = waveforms.float()
        if self.center and input_lengths is not None and self.n_fft > 1:
            pad = self.n_fft // 2
            width = x.size(1)
            lengths = input_lengths.to(device=x.device, dtype=torch.long)
            boundaries = torch.where(
                (lengths > pad) & (lengths < width),
                lengths,
                width,
            )
            offsets = torch.arange(pad, device=x.device)
            padded = F.pad(x, (pad, pad), mode="reflect")
            reflection = x.gather(1, boundaries[:, None] - 2 - offsets)
            x = padded.scatter_(
                1,
                pad + boundaries[:, None] + offsets,
                reflection,
            )
            stft_kwargs["center"] = False

        spectrum = torch.stft(x, **stft_kwargs)
        spectrum = torch.view_as_real(spectrum).type(waveforms.dtype)
        spectrum = spectrum.transpose(1, 2)

        if input_lengths is None:
            output_lengths = None
        else:
            lengths = input_lengths
            if self.center:
                lengths = lengths + 2 * (self.n_fft // 2)
            output_lengths = (
                torch.div(
                    lengths - self.n_fft,
                    self.hop_length,
                    rounding_mode="trunc",
                )
                + 1
            )
            frames = torch.arange(spectrum.size(1), device=spectrum.device)
            padding = frames.unsqueeze(0) >= output_lengths.to(
                spectrum.device
            ).long().unsqueeze(-1)
            spectrum.masked_fill_(
                padding.unsqueeze(-1).unsqueeze(-1),
                0.0,
            )

        return spectrum, output_lengths

    def logmel(
        self,
        magnitude: torch.Tensor,
        input_lengths: Optional[torch.Tensor] = None,
    ) -> Tuple[torch.Tensor, torch.Tensor]:
        mel = torch.matmul(
            magnitude,
            self.melmat.to(device=magnitude.device, dtype=magnitude.dtype),
        )
        mel = torch.clamp(mel, min=1.0e-10)

        if self.log_base is None:
            logmel = mel.log()
        elif self.log_base == 2.0:
            logmel = mel.log2()
        elif self.log_base == 10.0:
            logmel = mel.log10()
        else:
            logmel = mel.log() / math.log(self.log_base)

        if input_lengths is not None:
            frames = torch.arange(logmel.size(1), device=logmel.device)
            padding = frames.unsqueeze(0) >= input_lengths.to(
                logmel.device
            ).long().unsqueeze(-1)
            logmel = logmel.masked_fill(padding.unsqueeze(-1), 0.0)
        else:
            input_lengths = torch.full(
                (magnitude.size(0),),
                fill_value=magnitude.size(1),
                dtype=torch.long,
                device=magnitude.device,
            )

        return logmel, input_lengths

    def forward(
        self,
        input: torch.Tensor,
        input_lengths: Optional[torch.Tensor] = None,
    ) -> Tuple[torch.Tensor, torch.Tensor]:
        spectrum, feature_lengths = self._stft(input, input_lengths)
        power = spectrum[..., 0] ** 2 + spectrum[..., 1] ** 2
        amplitude = torch.sqrt(torch.clamp(power, min=1.0e-10))
        features, feature_lengths = self.logmel(amplitude, feature_lengths)
        return features, feature_lengths

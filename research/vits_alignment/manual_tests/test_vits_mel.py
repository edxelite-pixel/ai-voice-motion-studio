# SPDX-License-Identifier: MIT
"""Optional parity checks; run with PyTorch and librosa installed locally.

These checks are deliberately outside the minimal cross-platform Cython CI
because the research environment's PyTorch wheel has not passed its artifact
licence audit yet.
"""
import unittest

import librosa
import torch

from vits_alignment.vits_mel import LogMelFbank


def reference_logmel(waveforms, lengths, fs, n_fft, hop, n_mels, fmin, fmax, htk):
    pad = n_fft // 2
    x = waveforms.float()
    width = x.size(1)
    boundaries = torch.where((lengths > pad) & (lengths < width), lengths, width)
    offsets = torch.arange(pad, device=x.device)
    padded = torch.nn.functional.pad(x, (pad, pad), mode="reflect")
    reflection = x.gather(1, boundaries[:, None] - 2 - offsets)
    x = padded.scatter_(1, pad + boundaries[:, None] + offsets, reflection)

    spectrum = torch.stft(
        x,
        n_fft=n_fft,
        win_length=n_fft,
        hop_length=hop,
        center=False,
        window=torch.hann_window(n_fft, device=x.device),
        normalized=False,
        onesided=True,
        return_complex=True,
    )
    spectrum = torch.view_as_real(spectrum).transpose(1, 2)
    output_lengths = torch.div(
        lengths + 2 * pad - n_fft,
        hop,
        rounding_mode="trunc",
    ) + 1
    frames = torch.arange(spectrum.size(1), device=spectrum.device)
    padding = frames.unsqueeze(0) >= output_lengths.unsqueeze(-1)
    spectrum = spectrum.masked_fill(
        padding.unsqueeze(-1).unsqueeze(-1),
        0.0,
    )

    amplitude = torch.sqrt(
        torch.clamp(
            spectrum[..., 0] ** 2 + spectrum[..., 1] ** 2,
            min=1.0e-10,
        )
    )
    matrix = torch.from_numpy(
        librosa.filters.mel(
            sr=fs,
            n_fft=n_fft,
            n_mels=n_mels,
            fmin=fmin,
            fmax=fs / 2 if fmax is None else fmax,
            htk=htk,
        ).T.copy()
    ).float()
    mel = torch.matmul(amplitude, matrix).clamp(min=1.0e-10).log10()
    mel = mel.masked_fill(padding, 0.0)
    return mel, output_lengths


class VitsMelParityTest(unittest.TestCase):
    def test_waveform_features_and_gradients_match_librosa_reference(self):
        configs = [
            (22050, 1024, 256, 80, 0, None, False),
            (16000, 512, 160, 80, 0, None, False),
            (22050, 1024, 256, 80, 0, None, True),
            (24000, 1024, 256, 100, 20, 12000, False),
        ]
        for fs, n_fft, hop, n_mels, fmin, fmax, htk in configs:
            with self.subTest(fs=fs, htk=htk, n_mels=n_mels):
                torch.manual_seed(20261221)
                waveform = torch.randn(3, fs, requires_grad=True)
                lengths = torch.tensor([fs, fs - 111, fs - 555])
                frontend = LogMelFbank(
                    fs=fs,
                    n_fft=n_fft,
                    hop_length=hop,
                    n_mels=n_mels,
                    fmin=fmin,
                    fmax=fmax,
                    htk=htk,
                )
                actual, actual_lengths = frontend(waveform, lengths)
                expected, expected_lengths = reference_logmel(
                    waveform, lengths, fs, n_fft, hop, n_mels, fmin, fmax, htk
                )
                self.assertTrue(torch.equal(actual_lengths, expected_lengths))
                self.assertLess((actual - expected).abs().max().item(), 1.0e-5)

                actual_loss = actual.abs().mean()
                expected_loss = expected.abs().mean()
                actual_grad = torch.autograd.grad(
                    actual_loss, waveform, retain_graph=True
                )[0]
                expected_grad = torch.autograd.grad(expected_loss, waveform)[0]
                self.assertLess(abs(actual_loss.item() - expected_loss.item()), 1.0e-6)
                self.assertLess((actual_grad - expected_grad).abs().max().item(), 1.0e-7)


if __name__ == "__main__":
    unittest.main()

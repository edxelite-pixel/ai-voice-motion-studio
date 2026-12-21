# SPDX-License-Identifier: MIT
"""Small Torch/Python helpers needed by the pinned VITS import closure.

These helpers intentionally avoid ESPnet's broad NumPy-importing nets_utils
and device_funcs modules. They cover the VITS-selected call patterns.
"""
from __future__ import annotations

import warnings

import torch


def make_pad_mask(lengths, xs=None, length_dim: int = -1) -> torch.Tensor:
    """Build a boolean padding mask, optionally expanded to a reference tensor."""
    if not isinstance(lengths, torch.Tensor):
        lengths = torch.tensor(lengths, dtype=torch.long)
    if lengths.ndim != 1:
        raise ValueError("lengths must be a one-dimensional batch tensor")

    if xs is None:
        maxlen = int(lengths.max().item()) if lengths.numel() else 0
        positions = torch.arange(maxlen, dtype=torch.int64, device=lengths.device)
        return positions.unsqueeze(0) >= lengths.long().unsqueeze(-1)

    maxlen = xs.size(length_dim)
    if length_dim < 0:
        length_dim = xs.dim() + length_dim
    if xs.size(0) != lengths.size(0):
        raise ValueError("reference tensor batch size must match lengths")

    positions = torch.arange(maxlen, dtype=torch.int64, device=xs.device)
    mask = positions.unsqueeze(0) >= lengths.to(xs.device).long().unsqueeze(-1)
    index = tuple(
        slice(None) if dimension in (0, length_dim) else None
        for dimension in range(xs.dim())
    )
    return mask[index].expand_as(xs)


def make_non_pad_mask(lengths, xs=None, length_dim: int = -1) -> torch.Tensor:
    """Build the complement of make_pad_mask."""
    return ~make_pad_mask(lengths, xs=xs, length_dim=length_dim)


class _Swish(torch.nn.Module):
    def forward(self, x: torch.Tensor) -> torch.Tensor:
        return x * torch.sigmoid(x)


def get_activation(name: str) -> torch.nn.Module:
    """Return the activation modules used by the pinned legacy Conformer."""
    activation_types = {
        "hardtanh": torch.nn.Hardtanh,
        "tanh": torch.nn.Tanh,
        "relu": torch.nn.ReLU,
        "selu": torch.nn.SELU,
        "swish": _Swish,
    }
    try:
        return activation_types[name]()
    except KeyError as exc:
        raise KeyError(f"unsupported activation: {name}") from exc


def force_gatherable(data, device):
    """Torch/Python-only equivalent for VITS loss/stats return structures."""
    if isinstance(data, dict):
        return {key: force_gatherable(value, device) for key, value in data.items()}
    if isinstance(data, tuple) and type(data) is not tuple:
        return type(data)(*[force_gatherable(value, device) for value in data])
    if isinstance(data, (list, tuple, set)):
        return type(data)(force_gatherable(value, device) for value in data)
    if isinstance(data, torch.Tensor):
        if data.dim() == 0:
            data = data[None]
        return data.to(device)
    if isinstance(data, float):
        return torch.tensor([data], dtype=torch.float, device=device)
    if isinstance(data, int):
        return torch.tensor([data], dtype=torch.long, device=device)
    if data is None:
        return None
    warnings.warn(f"{type(data)} may not be gatherable by DataParallel")
    return data

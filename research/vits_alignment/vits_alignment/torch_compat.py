# SPDX-License-Identifier: MIT
"""Small Torch/Python helpers needed by the pinned VITS import closure.

These helpers intentionally avoid ESPnet's broad NumPy-importing nets_utils
and device_funcs modules. They cover the VITS-selected call patterns.
"""
from __future__ import annotations

import warnings

import torch


def make_pad_mask(lengths, xs=None, length_dim: int = -1, maxlen=None) -> torch.Tensor:
    """Build a boolean padding mask, optionally expanded to a reference tensor.

    Mirrors the pinned ESPnet helper for the selected VITS paths, including
    explicit maxlen handling and rejection of length_dim=0.
    """
    if length_dim == 0:
        raise ValueError("length_dim cannot be 0: 0")

    if isinstance(lengths, list):
        lengths_tensor = torch.tensor(lengths, dtype=torch.long)
    elif isinstance(lengths, torch.Tensor):
        lengths_tensor = lengths
    else:
        lengths_tensor = torch.tensor(lengths, dtype=torch.long)

    if lengths_tensor.ndim != 1:
        raise ValueError("lengths must be a one-dimensional batch tensor")

    if maxlen is not None:
        if xs is not None:
            raise AssertionError("When maxlen is specified, xs must not be specified.")
        max_length = int(maxlen)
        if lengths_tensor.numel() and max_length < int(lengths_tensor.max().item()):
            raise AssertionError(
                f"maxlen {max_length} must be >= max(lengths) {int(lengths_tensor.max().item())}"
            )
    elif xs is None:
        max_length = int(lengths_tensor.max().item()) if lengths_tensor.numel() else 0
    else:
        max_length = xs.size(length_dim)

    positions = torch.arange(max_length, dtype=torch.int64, device=lengths_tensor.device)
    mask = positions.unsqueeze(0) >= lengths_tensor.long().unsqueeze(-1)

    if xs is not None:
        if length_dim < 0:
            length_dim = xs.dim() + length_dim
        if xs.size(0) != lengths_tensor.size(0):
            raise ValueError("reference tensor batch size must match lengths")
        positions = torch.arange(max_length, dtype=torch.int64, device=xs.device)
        mask = positions.unsqueeze(0) >= lengths_tensor.to(xs.device).long().unsqueeze(-1)
        index = tuple(
            slice(None) if dimension in (0, length_dim) else None
            for dimension in range(xs.dim())
        )
        return mask[index].expand_as(xs)

    return mask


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
    """Torch/Python-only equivalent for VITS loss/stats return structures.

    NumPy arrays are intentionally unsupported: the narrow VITS training loop
    must pass tensors and Python scalar values rather than importing NumPy.
    """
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

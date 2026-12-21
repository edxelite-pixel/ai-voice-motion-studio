# SPDX-License-Identifier: MIT
"""Torch wrapper for the experimental Cython monotonic-alignment kernel."""
from __future__ import annotations

import torch

from . import _maximum_path


def maximum_path(neg_x_ent: torch.Tensor, attn_mask: torch.Tensor) -> torch.Tensor:
    """Compute a VITS monotonic path using a CPU Cython kernel.

    Scores and mask have shape (batch, feature_frames, text_tokens). The
    returned path has the same shape, device and dtype as neg_x_ent. As in
    upstream VITS, this operation is non-differentiable and runs on CPU.
    """
    if neg_x_ent.ndim != 3 or attn_mask.shape != neg_x_ent.shape:
        raise ValueError("neg_x_ent and attn_mask must have matching [B, T_feats, T_text] shapes")
    if not neg_x_ent.is_floating_point():
        raise TypeError("neg_x_ent must be a floating-point tensor")

    device, output_dtype = neg_x_ent.device, neg_x_ent.dtype
    batch, max_ty, max_tx = neg_x_ent.shape
    if batch == 0 or max_ty == 0 or max_tx == 0:
        return torch.zeros_like(neg_x_ent)

    values = neg_x_ent.detach().to(device="cpu", dtype=torch.float32).contiguous().clone()
    paths = torch.zeros((batch, max_ty, max_tx), dtype=torch.int32, device="cpu")
    mask = attn_mask.detach()
    t_ys = mask[:, :, 0].sum(1).to(device="cpu", dtype=torch.int32).contiguous()
    t_xs = mask[:, 0, :].sum(1).to(device="cpu", dtype=torch.int32).contiguous()

    for ty, tx in zip(t_ys.tolist(), t_xs.tolist()):
        if ty < 0 or ty > max_ty or tx < 0 or tx > max_tx:
            raise ValueError("attention mask lengths are outside the tensor dimensions")
        if (ty == 0) != (tx == 0):
            raise ValueError("feature and text lengths must both be zero or both be positive")
        if ty > 0 and ty < tx:
            raise ValueError("valid feature length must be >= valid text length")

    _maximum_path.maximum_path_ptr(
        values.data_ptr(),
        paths.data_ptr(),
        t_ys.data_ptr(),
        t_xs.data_ptr(),
        batch,
        max_ty,
        max_tx,
    )
    return paths.to(device=device, dtype=output_dtype)

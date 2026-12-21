# SPDX-License-Identifier: MIT
"""Local Torch-only parity checks; run with Python + PyTorch installed."""
import random
import unittest

import torch

from vits_alignment.torch_compat import (
    force_gatherable,
    get_activation,
    make_non_pad_mask,
    make_pad_mask,
)


def reference_pad_mask(lengths, xs=None, length_dim=-1):
    lengths = lengths.long()
    if xs is None:
        maxlen = int(lengths.max().item()) if lengths.numel() else 0
    else:
        maxlen = xs.size(length_dim)
    positions = torch.arange(maxlen, dtype=torch.int64)
    mask = positions.unsqueeze(0).expand(lengths.size(0), maxlen)
    mask = mask >= mask.new_tensor(lengths).unsqueeze(-1)
    if xs is not None:
        if length_dim < 0:
            length_dim = xs.dim() + length_dim
        index = tuple(
            slice(None) if dimension in (0, length_dim) else None
            for dimension in range(xs.dim())
        )
        mask = mask[index].expand_as(xs).to(xs.device)
    return mask


class TorchCompatTest(unittest.TestCase):
    def test_mask_parity_randomized_shapes(self):
        rng = random.Random(20261221)
        count = 0
        for batch in range(1, 5):
            for time in range(1, 10):
                lengths = torch.tensor([rng.randint(0, time) for _ in range(batch)])
                for shape, length_dim in [
                    ((batch, time), 1),
                    ((batch, 3, time), 2),
                    ((batch, time, 3), 1),
                    ((batch, 2, time, 3), 2),
                ]:
                    xs = torch.zeros(shape)
                    actual = make_pad_mask(lengths, xs, length_dim)
                    expected = reference_pad_mask(lengths, xs, length_dim)
                    self.assertTrue(torch.equal(actual, expected))
                    self.assertTrue(torch.equal(make_non_pad_mask(lengths, xs, length_dim), ~expected))
                    count += 1
        self.assertEqual(count, 4 * 9 * 4)

    def test_lengths_only_masks(self):
        lengths = torch.tensor([5, 3, 0, 2])
        expected = torch.tensor([
            [False, False, False, False, False],
            [False, False, False, True, True],
            [True, True, True, True, True],
            [False, False, True, True, True],
        ])
        self.assertTrue(torch.equal(make_pad_mask(lengths), expected))
        self.assertTrue(torch.equal(make_non_pad_mask(lengths), ~expected))

    def test_list_lengths_and_explicit_maxlen(self):
        expected = torch.tensor([
            [False, False, False, False, False, False],
            [False, False, True, True, True, True],
            [False, True, True, True, True, True],
        ])
        self.assertTrue(torch.equal(make_pad_mask([6, 2, 1], maxlen=6), expected))

    def test_invalid_length_dimension_and_maxlen_combinations(self):
        lengths = torch.tensor([2, 1])
        xs = torch.zeros((2, 3, 4))
        with self.assertRaises(ValueError):
            make_pad_mask(lengths, xs, length_dim=0)
        with self.assertRaises(AssertionError):
            make_pad_mask(lengths, xs, maxlen=4)
        with self.assertRaises(AssertionError):
            make_pad_mask(lengths, maxlen=0)

    def test_reference_tensor_batch_mismatch(self):
        lengths = torch.tensor([2, 1])
        xs = torch.zeros((3, 4))
        with self.assertRaises(ValueError):
            make_pad_mask(lengths, xs)

    def test_activation_matches_swish_formula(self):
        x = torch.randn(4, 12, requires_grad=True)
        actual = get_activation("swish")(x)
        expected = x * torch.sigmoid(x)
        self.assertTrue(torch.equal(actual, expected))

    def test_force_gatherable_nested_values(self):
        source = {
            "loss": torch.tensor(2.5),
            "stats": {"score": 1.25, "count": 4, "optional": None},
            "items": [torch.tensor([1, 2]), "label"],
        }
        result = force_gatherable(source, "cpu")
        self.assertEqual(tuple(result["loss"].shape), (1,))
        self.assertEqual(result["stats"]["score"].dtype, torch.float32)
        self.assertEqual(result["stats"]["count"].dtype, torch.long)
        self.assertIsNone(result["stats"]["optional"])
        self.assertTrue(torch.equal(result["items"][0], torch.tensor([1, 2])))


if __name__ == "__main__":
    unittest.main()

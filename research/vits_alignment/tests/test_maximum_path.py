# SPDX-License-Identifier: MIT
"""Standard-library tests for the experimental Cython alignment kernel."""
import ctypes
import random
import unittest

from vits_alignment import _maximum_path


def reference_path(values, ty, tx, max_ty, max_tx):
    path = [0] * (max_ty * max_tx)
    if ty == 0 or tx == 0:
        return path
    dp = [[0.0] * tx for _ in range(ty)]
    for y in range(ty):
        lo = max(0, tx + y - ty)
        hi = min(tx, y + 1)
        for x in range(lo, hi):
            cur = float("-inf") if x == y else (dp[y - 1][x] if y else float("-inf"))
            if x == 0:
                prev = 0.0 if y == 0 else float("-inf")
            else:
                prev = dp[y - 1][x - 1]
            dp[y][x] = values[y * max_tx + x] + max(prev, cur)
    index = tx - 1
    for y in range(ty - 1, -1, -1):
        path[y * max_tx + index] = 1
        if index != 0 and (
            index == y or dp[y - 1][index] < dp[y - 1][index - 1]
        ):
            index -= 1
    return path


def run_kernel(scores, lengths, max_ty, max_tx):
    batch = len(lengths)
    total = batch * max_ty * max_tx
    values = (ctypes.c_float * total)(*scores)
    paths = (ctypes.c_int * total)()
    t_ys = (ctypes.c_int * batch)(*(ty for ty, _ in lengths))
    t_xs = (ctypes.c_int * batch)(*(tx for _, tx in lengths))

    expected = []
    for b, (ty, tx) in enumerate(lengths):
        start = b * max_ty * max_tx
        expected.extend(
            reference_path(
                list(values[start : start + max_ty * max_tx]),
                ty,
                tx,
                max_ty,
                max_tx,
            )
        )

    _maximum_path.maximum_path_ptr(
        ctypes.addressof(values),
        ctypes.addressof(paths),
        ctypes.addressof(t_ys),
        ctypes.addressof(t_xs),
        batch,
        max_ty,
        max_tx,
    )
    return list(paths), expected


class MaximumPathKernelTest(unittest.TestCase):
    def test_randomized_batched_exact_parity(self):
        rng = random.Random(20261221)
        for _ in range(300):
            batch = rng.randint(1, 5)
            max_ty = rng.randint(1, 45)
            max_tx = rng.randint(1, min(max_ty, 16))
            lengths = []
            for _ in range(batch):
                ty = rng.randint(1, max_ty)
                tx = rng.randint(1, min(max_tx, ty))
                lengths.append((ty, tx))
            scores = [
                rng.choice([-2.0, -1.0, 0.0, 1.0, 2.0])
                if rng.random() < 0.35
                else rng.uniform(-10.0, 10.0)
                for _ in range(batch * max_ty * max_tx)
            ]
            actual, expected = run_kernel(scores, lengths, max_ty, max_tx)
            self.assertEqual(actual, expected)

    def test_zero_length_batch_rows(self):
        scores = [0.25] * (3 * 12 * 5)
        lengths = [(12, 5), (0, 0), (7, 3)]
        actual, expected = run_kernel(scores, lengths, 12, 5)
        self.assertEqual(actual, expected)

    def test_extreme_negative_values_use_negative_infinity_sentinel(self):
        scores = [-1.2e9, -1.3e9, -1.4e9, -1.5e9, -1.6e9, -1.7e9]
        actual, expected = run_kernel(scores, [(3, 2)], 3, 2)
        self.assertEqual(actual, expected)

    def test_path_invariants(self):
        rng = random.Random(7)
        for _ in range(100):
            ty = rng.randint(1, 35)
            tx = rng.randint(1, ty)
            scores = [rng.uniform(-4, 4) for _ in range(ty * tx)]
            actual, _ = run_kernel(scores, [(ty, tx)], ty, tx)
            self.assertEqual(sum(actual), ty)
            selected = []
            for y in range(ty):
                row = actual[y * tx : (y + 1) * tx]
                self.assertEqual(sum(row), 1)
                selected.append(row.index(1))
            self.assertEqual(selected[0], 0)
            self.assertEqual(selected[-1], tx - 1)
            self.assertTrue(all(b - a in (0, 1) for a, b in zip(selected, selected[1:])))


if __name__ == "__main__":
    unittest.main()

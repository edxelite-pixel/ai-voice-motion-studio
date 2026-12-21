# SPDX-License-Identifier: MIT
"""Apply the narrow-import compatibility edits to an exact ESPnet source checkout.

This script edits only a local ESPnet clone. It does not download code, install
packages, build PyTorch, or run training. Run without --apply for a dry-run.
"""
from __future__ import annotations

import argparse
import difflib
import subprocess
from pathlib import Path

EXPECTED_ESPnet_COMMIT = "15aec4e0a7f64609f16198e93c31345346e4c06c"

# Each replacement is deliberately exact and must occur once. If upstream
# source differs, stop instead of silently applying a fuzzy patch.
PATCHES = {
    "espnet2/gan_tts/hifigan/loss.py": [
        (
            "from espnet2.tts.feats_extract.log_mel_fbank import LogMelFbank",
            "from vits_alignment.vits_mel import LogMelFbank",
        ),
    ],
    "espnet2/gan_tts/vits/text_encoder.py": [
        (
            "from espnet2.legacy.nets.pytorch_backend.nets_utils import make_non_pad_mask",
            "from vits_alignment.torch_compat import make_non_pad_mask",
        ),
    ],
    "espnet2/gan_tts/vits/posterior_encoder.py": [
        (
            "from espnet2.legacy.nets.pytorch_backend.nets_utils import make_non_pad_mask",
            "from vits_alignment.torch_compat import make_non_pad_mask",
        ),
    ],
    "espnet2/gan_tts/vits/generator.py": [
        ("import numpy as np\n", ""),
        (
            "from espnet2.legacy.nets.pytorch_backend.nets_utils import make_non_pad_mask",
            "from vits_alignment.torch_compat import make_non_pad_mask",
        ),
        (
            "int(np.prod(decoder_upsample_scales))",
            "math.prod(decoder_upsample_scales)",
        ),
        (
            "from espnet2.gan_tts.vits.monotonic_align import maximum_path",
            "from vits_alignment.maximum_path import maximum_path",
        ),
    ],
    "espnet2/gan_tts/vits/vits.py": [
        (
            "from espnet2.torch_utils.device_funcs import force_gatherable",
            "from vits_alignment.torch_compat import force_gatherable",
        ),
    ],
    "espnet2/legacy/nets/pytorch_backend/conformer/encoder.py": [
        (
            "from espnet2.legacy.nets.pytorch_backend.nets_utils import get_activation",
            "from vits_alignment.torch_compat import get_activation",
        ),
    ],
    "espnet2/gan_tts/hifigan/hifigan.py": [
        ("import copy\nimport logging\n", "import copy\nimport logging\nimport math\n"),
        ("import numpy as np\n", ""),
        (
            "int(np.prod(upsample_scales) * out_channels)",
            "int(math.prod(upsample_scales) * out_channels)",
        ),
    ],
    "espnet2/gan_tts/vits/transform.py": [
        ("import numpy as np", "import math"),
        (
            "np.log(np.exp(1 - min_derivative) - 1)",
            "math.log(math.expm1(1 - min_derivative))",
        ),
    ],
    "espnet2/legacy/nets/pytorch_backend/transformer/attention.py": [
        ("import logging\nimport math\nimport sys\n\nimport torch", "import logging\nimport math\n\nimport torch"),
        (
            """try:
    from flash_attn import flash_attn_func, flash_attn_varlen_func
    from flash_attn.bert_padding import pad_input, unpad_input
except Exception as e:
    print(
        f"Failed to import Flash Attention, using ESPnet default: {e}", file=sys.stderr
    )""",
            """flash_attn_func = None
flash_attn_varlen_func = None
pad_input = None
unpad_input = None""",
        ),
    ],
}


def git_commit(root: Path) -> str:
    return subprocess.check_output(
        ["git", "-C", str(root), "rev-parse", "HEAD"],
        text=True,
    ).strip()


def prepare_changes(root: Path) -> dict[Path, tuple[str, str]]:
    changes = {}
    errors = []
    for relative_path, replacements in PATCHES.items():
        path = root / relative_path
        if not path.is_file():
            errors.append(f"missing file: {relative_path}")
            continue
        original = path.read_text(encoding="utf-8")
        updated = original
        for old, new in replacements:
            count = updated.count(old)
            if count != 1:
                errors.append(
                    f"{relative_path}: expected one occurrence of {old!r}; found {count}"
                )
                continue
            updated = updated.replace(old, new, 1)
        if updated != original:
            changes[path] = (original, updated)

    if errors:
        raise RuntimeError("Patch validation failed:\n- " + "\n- ".join(errors))
    return changes


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("espnet_root", type=Path)
    parser.add_argument(
        "--apply",
        action="store_true",
        help="write changes; without this flag only print the proposed diff",
    )
    args = parser.parse_args()

    root = args.espnet_root.resolve()
    actual_commit = git_commit(root)
    if actual_commit != EXPECTED_ESPnet_COMMIT:
        raise SystemExit(
            f"Refusing to patch ESPnet {actual_commit}; expected {EXPECTED_ESPnet_COMMIT}"
        )

    changes = prepare_changes(root)
    if not changes:
        print("No changes required.")
        return

    for path, (original, updated) in changes.items():
        diff = difflib.unified_diff(
            original.splitlines(True),
            updated.splitlines(True),
            fromfile=str(path),
            tofile=str(path),
        )
        print("".join(diff), end="")

    if args.apply:
        # All files were validated before any write, preventing partial edits
        # caused by an upstream source mismatch.
        for path, (_, updated) in changes.items():
            path.write_text(updated, encoding="utf-8", newline="")
        print(f"\nApplied {len(changes)} file patches.")
    else:
        print(f"\nDry run only: {len(changes)} files would change. Pass --apply to write.")


if __name__ == "__main__":
    main()

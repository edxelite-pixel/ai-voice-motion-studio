# ESPnet VITS dependency licence triage — 2026-12-20

## Decision

**ESPnet VITS remains blocked from installation/training until the dependency closure is narrowed and audited.** This review found two direct-dependency licence mismatches against the project's strict MIT / Apache-2.0 / BSD-only policy:

1. `librosa` declares ISC. It is imported at module scope by ESPnet's `espnet2/layers/log_mel.py`, and VITS constructs `MelSpectrogramLoss`, which uses this LogMel implementation. The stock VITS training path therefore reaches librosa; simply omitting optional `[tts]` extras does not remove it.
2. `tqdm` currently declares `MPL-2.0 AND MIT`. It is a direct ESPnet dependency and also appears in the ESPnet Model Zoo dependency set. Under the project's exact allowlist, do not treat this expression as MIT-only. It may be avoidable in a minimal ESPnet2 training subset, but only an import trace can prove that.

This is a first-pass direct-dependency triage, not a complete SBOM. Do not install packages, train, export or integrate on the basis of this document alone.

## Release/source pin reconciliation

- PyPI's ESPnet `202612.post1` release page records a trusted-publishing attestation to upstream commit `15aec4e0a7f64609f16198e93c31345346e4c06c`, with wheel SHA-256 `98b4146929c967d6db80db1a11b4981c33a5bc54c4c32a10ec1ce4d2b8ec63c`.
- The earlier static audit used commit `1f9fddf3563da16169b051287cfad3922cfb8e4d`. The dependency and optional-extra sections of `pyproject.toml` were fetched from both commits and match in the portions reviewed.
- For package identity and future lock/SBOM work, use the attested release commit `15aec4e0a7f64609f16198e93c31345346e4c06c` as the canonical source pin. Existing source-path conclusions must still be rechecked against that pin before relying on them.

## Evidence and component decisions

| Component | Evidence / observed role | Licence finding | Current decision |
|---|---|---|---|
| ESPnet `202612.post1` | PyPI metadata and upstream release | Apache-2.0; PyPI attestation ties wheel to commit `15aec4e...` | Code licence passes preliminarily; dependencies do not |
| `librosa` | ESPnet core metadata requires `librosa>=0.10.2`; `espnet2/layers/log_mel.py` imports it and calls `librosa.filters.mel`; VITS mel loss uses this path | ISC | **Blocked** under current allowlist unless removed/replaced in a narrowly maintained ESPnet subset |
| `tqdm` | ESPnet core metadata requires `tqdm>=4.64`; Model Zoo also depends on it | MPL-2.0 AND MIT in current PyPI metadata | **Blocked if present** under exact allowlist; may be removable only after import trace |
| `espnet-model-zoo` | ESPnet core metadata requires it; its documented purpose is fetching/loading pretrained ESPnet models | Apache-2.0 | Not needed conceptually for random-initialized VITS; test whether it can be omitted from the minimal training install |
| `torch-complex` | ESPnet core dependency | Apache-2.0 | Preliminary pass; exact source notice/hash still required |
| `omniio` | ESPnet's replacement for redistribution-restricted `kaldiio` | MIT | Preliminary pass |
| `hydra-core` | ESPnet core metadata | MIT | Preliminary pass |
| `omegaconf` | ESPnet core metadata | BSD-3-Clause | Preliminary pass |
| `dask` / `distributed` | Present in ESPnet `[train]` extra for ESPnet3 parallel/data workflows | BSD-3-Clause | Licence family passes; likely unnecessary for the ESPnet2 VITS recipe |
| Remaining core and `[train]` packages | Exact package set listed in the pinned ESPnet `pyproject.toml` | Not yet source-verified package-by-package, including transitive/native/build dependencies | **Unreviewed; no install approval** |

PyPI metadata is useful evidence, not a substitute for inspecting the exact release's licence text, source files and transitive packages. The inventory above deliberately does not label the complete environment as cleared.

## Potential librosa removal: numerical feasibility check

ESPnet's LogMel layer uses librosa only to construct a mel filter matrix. Torchaudio already provides `torchaudio.functional.melscale_fbanks`, with Slaney scale and area-normalization options.

A local numerical comparison was run in the pre-existing analysis environment (no packages installed or changed):

- PyTorch / torchaudio: `2.10.0+cpu`
- librosa: `0.11.0`
- Sample rate: 22,050 Hz
- FFT: 1,024
- Mel bins: 80
- Range: 0–11,025 Hz
- librosa: `htk=False, norm="slaney"`
- torchaudio: `mel_scale="slaney", norm="slaney"`
- Maximum absolute coefficient difference: `7.264316e-08`
- Mean squared difference: `3.4635128e-18`

This is strong evidence that a torchaudio-based replacement can reproduce the selected mel matrix numerically for this configuration. It is **not** yet a patch or training validation. The comparison must be repeated on the exact supported ESPnet PyTorch/torchaudio pair (2.11.0 / 2.11.0 and, if selected, 2.13/2.14 with torchaudio 2.11.0) and across all VITS mel configurations we intend to use. Any replacement must be independently authored, tested and documented; do not copy librosa implementation code.

Torchaudio API reference: https://docs.pytorch.org/audio/2.7.0/generated/torchaudio.functional.melscale_fbanks.html

## Trimming the ESPnet training extra

The selected recipe uses ESPnet2 `gan_tts_train.py` and `GANTrainer`, not the ESPnet3/Lightning training route.

Static source review at the attested release commit found:
- TensorBoard is imported only when `use_tensorboard` is true.
- W&B is imported only on the W&B logging path when `use_wandb` is true.
- Matplotlib is imported in plotting paths; disable attention/prediction plots and `use_matplotlib`.
- The VITS reference configuration sets `plot_pred_mos=false`; retain that setting to avoid model downloads.
- Native `torch.optim.AdamW` can be selected instead of ESPnet's optional `torch_optimizer` path.
- The `[train]` extra also contains Lightning, NLTK, editdistance, Hugging Face datasets, Dask, dask-jobqueue and DuckDB. These are not automatically justified by an ESPnet2 single-speaker VITS recipe. Each must be either excluded with a proven import trace or retained with an exact licence audit.

This suggests a trimmed environment may be much smaller than `espnet[train]`, but **no package has yet been proven safe to omit at runtime**. Do not use `pip install espnet[all]` or install the complete `[train]` group as a shortcut.

## Next engineering gate

1. Re-audit the exact ESPnet2 VITS import closure at the attested commit, including JETS/JointText2Wav eager imports and all transitive imports.
2. Determine whether a minimal ESPnet2-only source subset can omit `librosa`, `tqdm`, `espnet-model-zoo`, Lightning, plotting, W&B, TensorBoard, datasets and Dask without altering model/training semantics.
3. If librosa is replaced, add parity tests against the upstream mel matrix over the exact intended parameter set; do not proceed on one sample alone.
4. Complete exact-version, hash and licence-text review for every retained direct, transitive, native and build dependency. Generate SPDX or CycloneDX SBOM.
5. Only after the above passes, create a disposable isolated environment and run import tracing. Then run a tiny data-loader + forward/backward smoke test.
6. Training data, model quality, GPU cost, export and Android runtime remain separate gates. No public dataset or pretrained checkpoint is authorised for this clean-room test.

## Sources

- ESPnet PyPI release and provenance: https://pypi.org/project/espnet/202612.post1/
- Attested ESPnet release commit: https://github.com/espnet/espnet/tree/15aec4e0a7f64609f16198e93c31345346e4c06c
- ESPnet dependency metadata: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/pyproject.toml
- ESPnet LogMel source: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/layers/log_mel.py
- ESPnet VITS source: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/gan_tts/vits/vits.py
- ESPnet GAN trainer: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/train/gan_trainer.py
- ESPnet trainer: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/train/trainer.py
- librosa PyPI licence: https://pypi.org/project/librosa/1.1.0/
- tqdm PyPI licence: https://pypi.org/project/tqdm/
- ESPnet Model Zoo PyPI licence: https://pypi.org/project/espnet-model-zoo/0.1.13/
- torch-complex PyPI licence: https://pypi.org/project/torch-complex/0.4.4/
- Dask PyPI licence: https://pypi.org/project/dask/
- Torchaudio mel filter-bank API: https://docs.pytorch.org/audio/2.7.0/generated/torchaudio.functional.melscale_fbanks.html

## Work performed in this pass

- No dependency installed.
- No training environment created.
- No model trained or exported.
- No source code vendored or patched.
- No Android application code changed.
- No APK build was needed.

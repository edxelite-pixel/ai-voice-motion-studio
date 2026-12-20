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


## Import-path narrowing follow-up

A pinned GitHub code search and source inspection at the attested commit `15aec4e0a7f64609f16198e93c31345346e4c06c` refined the two blockers:

- Searching the ESPnet2 tree for `tqdm` imports found uses in enhancement inference and `lightning_train.py`, but no hits under `espnet2/train`, `espnet2/tasks`, or `espnet2/gan_tts`. This strongly suggests `tqdm` can be omitted from a VITS-only GAN training subset. This is static evidence only; the import trace remains the final test.
- `espnet2/utils/pretrained.py` imports `ModelDownloader` from `espnet_model_zoo` inside the download helper function, not at module import. `espnet2/tasks/abs_task.py` imports ESPnet's local `load_pretrained_model` helper instead. This suggests the Model Zoo can also be omitted for random-initialized training, subject to the full import trace.
- The other ESPnet2 `librosa` references found are in optional augmentation and batch-wave augmentation paths. The VITS LogMel module is the confirmed active use that must be replaced or retained. Do not enable the librosa-based augmentation path in the minimal recipe.
- The standard GAN trainer source uses the base trainer and conditionally imports TensorBoard, W&B and Matplotlib only on their respective enabled paths. The VITS recipe should disable those paths and avoid Lightning.

The mel-filterbank comparison was expanded to eight parameter combinations covering 16 kHz, 22.05 kHz and 24 kHz; FFT sizes 512, 1024 and 2048; 80 and 100 mel bins; HTK and Slaney scales; and Slaney normalization. Across these tests, maximum absolute coefficient difference ranged from approximately `6.4e-08` to `1.25e-07`, with mean squared error below `1e-17`. Tests used the pre-existing PyTorch/torchaudio 2.10.0 CPU environment, not the exact ESPnet-supported production pair. This strengthens the replacement hypothesis but does not replace exact-version parity tests.

### Revised minimal-subset hypothesis

A small ESPnet2 VITS-only source subset may be able to omit:
- `librosa` after replacing only the active LogMel filterbank construction with Torchaudio's API and adding parity tests;
- `tqdm`, if the selected import closure remains free of enhancement and Lightning entry points;
- `espnet_model_zoo` and its download-only support dependencies, because this experiment starts from random initialization and does not load public checkpoints;
- optional `[train]` dependencies for Lightning, TensorBoard, W&B, Matplotlib, NLTK, Dask, datasets, dask-jobqueue, DuckDB and torch_optimizer, if the chosen GANTrainer path and flags are confirmed not to import them.

This is now the preferred research direction over installing ESPnet's published dependency groups. It requires a deliberately maintained minimal source/package subset, exact source notices, and an import-closure test. No subset has been created yet.


## Eager GAN task import review

The attested-release source for `espnet2/tasks/gan_tts.py` confirms that the stock task eagerly imports JETS and JointText2Wav in addition to VITS. Their top-level import blocks were inspected:

- JETS imports PyTorch and ESPnet-local GAN/HiFi-GAN modules.
- JointText2Wav imports PyTorch and ESPnet-local GAN/vocoder/TTS model modules.
- Neither top-level block directly imports `librosa`, `tqdm`, `vocos`, eSpeak or a G2P package. This is not a recursive import proof; downstream local modules still need tracing.
- The task itself imports the DIO and Energy extractor classes. The earlier source audit found `pyworld` is imported only when DIO is instantiated; the VITS config must continue to set `pitch_extract=null` and `energy_extract=null`.
- The task imports `LogMelFbank`; its implementation reaches ESPnet's LogMel layer, which imports librosa at module scope. This remains the confirmed mandatory patch point for the selected VITS route.

This narrows the reason for a custom task wrapper: it may not be needed just to avoid a new third-party package, because JETS/Joint's reviewed top-level imports are ESPnet-local. It may still be useful to reduce internal module imports, but do not create one unless the recursive trace exposes a concrete dependency or licence blocker.

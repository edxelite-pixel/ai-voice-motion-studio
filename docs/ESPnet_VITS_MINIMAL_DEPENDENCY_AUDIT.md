# ESPnet VITS minimal dependency audit

Reviewed: 2026-12-20  
Upstream repository: https://github.com/espnet/espnet  
Pinned source snapshot: `1f9fddf3563da16169b051287cfad3922cfb8e4d`  
Upstream `version.txt`: `202612.post1`

## Decision

**Conditional research route only. Not licence-cleared; do not install, train, export, or integrate yet.**

A VITS-only experiment using character tokens, no cleaner, no G2P, linear spectrogram features, and no pitch/energy extractors appears capable of avoiding the GPL eSpeak frontend and most of ESPnet's optional TTS extras. This is based on static source inspection at the pinned commit. It is not yet a clean-environment import trace, resolved lockfile, SBOM, or successful training run.

## What the pinned source establishes

### Text path

- `GANTTSTSTask` accepts `token_type=char`; `g2p` is only meaningful for `token_type=phn`.
- `build_tokenizer()` returns `CharTokenizer` for `token_type=char`; it does not instantiate `PhonemeTokenizer`.
- `CharTokenizer` is implemented using Python string iteration and has no G2P runtime dependency.
- `phoneme_tokenizer.py` is imported by the task to populate the G2P choices, but its `g2p_en` and `jamo` imports are guarded by `try/except ImportError`. The selected character-token path does not call those G2P functions.
- `cleaner: null` means `TextCleaner` has no cleaner operation to execute. Its optional cleaner imports are guarded.
- No eSpeak invocation is required by this selected configuration.

Important language-quality limitation: the upstream `CharTokenizer` iterates Unicode code points, not user-perceived grapheme clusters. A project-owned Hindi/English text-normalization and tokenization policy is still required. It must be identical during training and inference and be tested on Devanagari matras, nukta, virama/conjuncts, ZWJ/ZWNJ, punctuation, Latin text, numbers and mixed-script text. Human pronunciation review is mandatory.

### Audio/model path

The official LJSpeech VITS config at this snapshot selects:
- `tts: vits`
- `feats_extract: linear_spectrogram`
- `pitch_extract: null`
- `energy_extract: null`
- VITS generator + HiFi-GAN discriminator
- `plot_pred_mos: false`

The `Dio` feature extractor imports `pyworld` only when its constructor is called. With `pitch_extract: null`, that optional pitch dependency should not be instantiated. VITS uses the linear spectrogram extractor; its HiFi-GAN mel loss imports ESPnet's `LogMelFbank`, which uses the base `librosa` dependency.

### Optional package exclusions to verify

Static search of this exact source snapshot found:
- `espnet_tts_frontend`: declared in the `[tts]` extra, but no Python source import in the reviewed repository snapshot.
- `vocos`: source usage found in ESPnet3 F5-TTS, not in the ESPnet2 VITS route inspected.
- `pyworld`: imported inside `Dio.__init__`; avoid by leaving pitch extraction disabled.
- `pypinyin`: imported inside phoneme-G2P functions, not the character-token path.
- `rjieba`: used by ESPnet3 F5-TTS pinyin preprocessing, not the ESPnet2 VITS character-token path.
- `espnet-g2p-en` / `g2p_en` and `jamo`: optional guarded imports in the phoneme tokenizer; not used by `CharTokenizer`.

These are source-path findings, not a statement that every package can safely be removed from every ESPnet installation.

## Training-entry-point caveats

- The official entry point is `espnet2/bin/gan_tts_train.py`, which imports `GANTTSTask`.
- `GANTTSTask` currently imports `JETS` and `JointText2Wav` unconditionally as well as VITS. This widens the module import surface beyond the model selected in the YAML config. The static source scan did not find direct imports of `espnet_tts_frontend` or `vocos` in the inspected ESPnet2 files, but only a real import trace can prove the active closure.
- If the default task entry point forces unrelated optional dependencies, the next design to test is a small VITS-only task wrapper/fork that registers only VITS, linear spectrogram, the required collate/preprocessor, and `GANTrainer`. Do not patch upstream or create that wrapper until the minimal import trace identifies a concrete blocker.

## Training extras and safe flags to test

ESPnet's `[train]` extra includes Lightning, TensorBoard, torch_optimizer, matplotlib, NLTK, W&B, editdistance, datasets and Dask packages. The standard `GANTrainer` path does not inherently require Lightning.

The generic task defaults `use_matplotlib=true` and `use_tensorboard=true`, which can pull optional logging packages. A minimal experiment should explicitly set:
- `use_matplotlib=false`
- `use_tensorboard=false`
- `use_wandb=false`
- `num_att_plot=0`
- `use_adapter=false`
- `sharded_ddp=false`
- `pitch_extract=null`
- `energy_extract=null`
- `plot_pred_mos=false`
- both optimizers to PyTorch `adamw`

This is a candidate flag set to validate, not a ready-to-run install command. The official VITS recipe itself documents a reference test on 4× V100 32 GB GPUs taking around two weeks; it does not define a minimum hardware requirement.

## Declared base dependency inventory still required

At the pinned commit, ESPnet's base project metadata declares setuptools, configargparse, packaging, typeguard, humanfriendly, scipy, numpy, PyYAML, soundfile, omniio, filelock, sentencepiece, librosa, torch_complex, einops, tqdm, espnet_model_zoo, hydra-core, omegaconf, torch, torchaudio and huggingface_hub.

ESPnet's packaging notes say `omniio` replaced `kaldiio` because of redistribution restrictions; `omniio` is declared MIT. This removes that previously identified blocker, but does not clear the remaining dependency tree.

Still required before any environment install:
1. Resolve and pin every direct and transitive package for the selected Python / CUDA / PyTorch platform.
2. Generate an SPDX or CycloneDX SBOM including wheels, sdists, native libraries and build-time dependencies.
3. Verify every licence against the project's MIT / Apache-2.0 / BSD-only policy.
4. Record package source URLs, exact versions and hashes; inspect any bundled native code.
5. Run an import trace with the optional extras deliberately absent and the proposed flags.
6. Run a tiny data-loader + forward/backward smoke test only after steps 1–5 pass.

## Source files inspected

All source links below are pinned to the same commit:
- [pyproject.toml](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/pyproject.toml)
- [version.txt](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/version.txt)
- [GAN TTS task](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/tasks/gan_tts.py)
- [GAN TTS training entry point](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/bin/gan_tts_train.py)
- [VITS implementation](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/gan_tts/vits/vits.py)
- [VITS training config](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/egs2/ljspeech/tts1/conf/tuning/train_vits.yaml)
- [Character tokenizer](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/char_tokenizer.py)
- [Tokenizer factory](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/build_tokenizer.py)
- [Phoneme tokenizer](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/phoneme_tokenizer.py)
- [Common preprocessor](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/train/preprocessor.py)
- [GAN trainer](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/train/gan_trainer.py)
- [DIO pitch extractor](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/tts/feats_extract/dio.py)
- [Log-mel loss frontend](https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/layers/log_mel.py)

## Next gate

Build the package lock + SBOM from this pinned source snapshot and run a minimal import trace without the `[tts]` and `[train]` extras. If the import trace fails due to the unconditional non-VITS task imports, isolate the VITS task instead of installing broad extras. No dataset purchase, training run, Android code change or APK build is authorised by this audit.


## ONNX export feasibility update

- The official ESPnet-ONNX repository explicitly lists VITS as a supported TTS architecture and contains a dedicated `OnnxVITSModel` exporter adapter.
- `TTSModelExport.export()` accepts an ESPnet `Text2Speech` inference object; its model dispatch checks for the ESPnet VITS class and constructs the ONNX VITS adapter. The upstream README demonstrates a VITS export/inference flow, and the demo uses an LJSpeech VITS model.
- The exporter repository declares MIT in its README. This is a positive licence finding for that exporter source only; its pinned transitive dependency closure still needs an SBOM.
- The documented VITS export config has a default maximum sequence length of 512. We must test longer-text handling and chunking for this app.
- This closes the earlier question of whether ESPnet-ONNX has a VITS exporter at all. It does **not** prove that our future Hindi/English model exports cleanly, that its graph uses only Android-supported operators, or that inference meets target-phone memory/latency/thermal limits.
- Exact upstream exporter snapshot inspected: `espnet/espnet_onnx` commit `3c2cb0dafd885746073831ef4dd97d13aa8d61e1` (README identifies MIT; repository reports PyPI version 0.2.1).
- References: https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/README.md ; https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/export_tts.py ; https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/models/tts_models/vits.py ; https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/docs/TTSModelDetail.md


## Exporter installation dependency warning

The VITS exporter itself has an MIT licence and an explicit VITS adapter, but its inspected `setup.py` (commit `3c2cb0dafd885746073831ef4dd97d13aa8d61e1`) declares mandatory install requirements including `g2p-en`, `jamo`, and `espnet_tts_frontend`, even though the selected character-token export path does not need those G2P packages at runtime. It also pins `typeguard==2.13.0`. The README badge says 0.2.1 while that source's setup.py declares 0.2.2; pin the source commit and do not rely on the badge.

The PyPI 0.0.4 metadata for `espnet-tts-frontend` now advertises Apache-2.0 and has a PyPI publishing attestation, but the corresponding GitHub source snapshot has no LICENSE file. A June 2026 upstream discussion also recorded the missing licence; a package classifier alone does not settle the rights of the bundled cleaner code and its upstream-derived components. Since the char-token route does not need this frontend at runtime, do not install it merely to satisfy exporter package metadata. Prefer a controlled `--no-deps` exporter install or a narrowly vendored MIT exporter subset only after the actual import trace proves the exact requirements; preserve notices and audit all selected modules.

References: https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/setup.py ; https://github.com/espnet/espnet_tts_frontend/tree/ad36ee0f6c9772a7ddf1da54bb5711e5c7ed6ecf ; https://github.com/espnet/espnet/discussions/6478 ; https://pypi.org/project/espnet-tts-frontend/


## Exporter Python import-surface finding (static; runtime trace still pending)

The earlier suggestion that `pip install --no-deps espnet_onnx` might be enough is too optimistic as a complete integration plan:

- The package root `espnet_onnx/__init__.py` eagerly imports both ASR classes and TTS. The exporter package initializer eagerly imports both ASR and TTS exporters. A normal submodule import first executes these package initializers.
- `espnet_onnx/export/tts/models/__init__.py` eagerly imports JETS, JointText2Wav, FastSpeech2, Tacotron2 and several vocoders alongside VITS. This broadens the Python import surface for a VITS-only export.
- `export/tts/get_config.py` imports `PhonemeTokenizer` even for character-token models. ESPnet's phoneme tokenizer itself handles missing `g2p_en` and `jamo` with guarded imports, so these packages are not inherently required for the char path. However, a true import trace must prove no other transitive import requires them.
- The exporter uses ONNX opset 18 and PyTorch's `torch.onnx.export(..., dynamo=True)`; this is a graph export path, not evidence that every resulting operator is supported by Android ONNX Runtime. Export, graph validation, Android CPU execution and target-device performance remain separate gates.

**Revised engineering approach:** do not assume `--no-deps` alone solves the exporter. First run a clean import trace with all optional G2P/frontend packages absent. If package initializers or unrelated model imports force broad dependencies, create a minimal VITS-only adapter by vendoring only the required MIT-licensed exporter modules, retaining copyright/license notices and auditing every copied module. Do not modify upstream or install the full optional stack before this trace.

Pinned source files:
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/__init__.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/__init__.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/models/__init__.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/get_config.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/utils/onnx_export.py


## Follow-up static import-surface audit — task and exporter (2026-12-20)

The exact pinned sources were fetched again. This narrows the next engineering decision:

### ESPnet training task

- `espnet2/bin/gan_tts_train.py` imports `GANTTSTask` directly.
- At pinned ESPnet commit `1f9fddf3563da16169b051287cfad3922cfb8e4d`, `espnet2/tasks/gan_tts.py` imports `JETS` and `JointText2Wav` at module import time in addition to `VITS`; its class-choice registry exposes all three. Therefore selecting `tts=vits` in YAML does not prevent those modules from being imported.
- A minimal VITS-only task wrapper could remove those two imports and register only VITS, but this is not yet justified: the transitive imports of the two unwanted model modules and the rest of the task's import graph have not been executed in a clean environment. Do not create a fork/wrapper until a real import trace or exact missing dependency proves the need.

### ESPnet-ONNX exporter

- At pinned exporter commit `3c2cb0dafd885746073831ef4dd97d13aa8d61e1`, `espnet_onnx/__init__.py` imports ASR and TTS public APIs; `espnet_onnx/export/__init__.py` imports both ASR and TTS exporters.
- The TTS model registry imports JETS, JointText2Wav, FastSpeech2, Tacotron2 and HiFiGAN/MelGAN/ParallelWaveGAN/StyleMelGAN vocoders alongside VITS. A normal import of the VITS adapter through the package hierarchy therefore executes unrelated model imports.
- The VITS adapter itself imports `get_pos_emb` from the ASR exporter layer package. This is another cross-subsystem edge that must be traced before deciding whether a minimal exporter subset is small and clean enough to vendor.
- The adapter's ONNX graph uses PyTorch operations including `torch._check`, and the export code targets opset 18 with dynamo export. This remains a graph-compatibility risk for the selected Android ONNX Runtime version; no graph has been generated or run on Android.

### Revised decision

The route remains conditional research only. Both training and export currently have eager-import surfaces wider than the VITS-only configuration. The next honest gate is a disposable, clean Python environment with optional G2P/frontend packages absent, followed by import tracing for (a) ESPnet VITS training and (b) ESPnet VITS ONNX export. Since no environment is being installed until the complete dependency licence inventory is planned, this audit stops at static evidence. No dependencies were installed, no code was vendored, no training was run, and no Android files changed.

Pinned source references:
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/tasks/gan_tts.py
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/bin/gan_tts_train.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/__init__.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/__init__.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/models/__init__.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/models/tts_models/vits.py


## Character-token path and revised dependency decision — 2026-12-20

A further static audit of the pinned training and exporter code materially improves the feasibility picture.

### Training: G2P and TTS frontend can likely be omitted

- `espnet2/tasks/gan_tts.py` imports `g2p_choices`, but `espnet2/text/phoneme_tokenizer.py` imports `g2p_en` and `jamo` under independent `try/except ImportError` guards. Missing optional G2P modules do not prevent importing the tokenizer module.
- `build_tokenizer(token_type="char")` instantiates `CharTokenizer` directly; it does not instantiate `PhonemeTokenizer` or invoke any G2P backend.
- `TextCleaner(None)` produces an empty cleaner list. The optional `tacotron_cleaner`, `jaconv`, and Vietnamese cleaner imports are guarded, and no cleaner backend is called when cleaner config is null.
- Therefore the proposed VITS recipe can use `token_type=char`, `cleaner=null`, `g2p=null`, with pitch/energy extraction disabled. This is source-supported as a way to avoid eSpeak/G2P and `espnet_tts_frontend` at training runtime. It does not yet prove that the entire Python import/dependency closure is clean.
- Use ESPnet core + the dedicated `[train]` extra as the candidate base, not `[all]` or `[tts]`. Still require a pinned lock, SBOM, and clean import trace before installation/training.

### Exporter: avoid broad setup dependencies, but import closure remains open

- `espnet_onnx/export/tts/get_config.py` imports all tokenizer classes, including `PhonemeTokenizer`, but the phoneme module's G2P imports are guarded. Its config serializer recognizes `CharTokenizer` without G2P.
- `TTSModelExport` imports the VITS model registry and its broad package initializer. The registry still eagerly imports other TTS/vocoder models and the package initializer imports ASR APIs. The normal exporter setup also declares `g2p-en`, `jamo`, and `espnet_tts_frontend` as unconditional install requirements.
- A possible route is install the exporter source with dependencies disabled and explicitly supply only dependencies proven by a clean import trace. Do not do this yet: a static read does not establish the full ASR/TTS package import closure, and a missing dependency may only surface at runtime.
- Exporter is MIT-classified in its setup metadata, but every module proposed for reuse/vendoring still needs a source-header and licence-notice audit.

### TTS frontend licence metadata update

- The `espnet-tts-frontend` PyPI 0.0.4 release (2026-09-02) now declares the Apache Software License classifier and has PyPI publishing provenance tied to upstream GitHub commit `ad36ee0f6c9772a7ddf1da54bb5711e5c7ed6ecf` (artifact SHA-256 `76fc9e8a1d13e699f727b533d4d7587e2631ece76c14e99cce5354872f5dea10`). This supersedes older 2026-06 reports of `License: UNKNOWN` metadata.
- However, the corresponding GitHub source tree still has no standalone LICENSE file. Treat the Apache claim as improved metadata, not a fully audited legal grant. More importantly, the char-token/no-cleaner path appears not to need this package at runtime, so the preferred route is to omit it rather than depend on ambiguous frontend provenance.

### Gate / decision

The VITS route is now a more credible conditional experiment: training-time G2P/eSpeak and the optional frontend appear avoidable through character tokens and no cleaner. The next required work is a source-level import closure and licence inventory for ESPnet core + `[train]`, then a disposable clean-environment import trace. Exporter closure remains the larger unresolved blocker. No package was installed, no environment was created, no model was trained, no code was vendored, and no Android files changed.

Pinned source references:
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/tasks/gan_tts.py
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/phoneme_tokenizer.py
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/build_tokenizer.py
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/char_tokenizer.py
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/text/cleaner.py
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/espnet2/train/preprocessor.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/get_config.py
- https://github.com/espnet/espnet_onnx/blob/3c2cb0dafd885746073831ef4dd97d13aa8d61e1/espnet_onnx/export/tts/export_tts.py
- https://pypi.org/project/espnet-tts-frontend/0.0.4/
- https://github.com/espnet/espnet_tts_frontend/tree/ad36ee0f6c9772a7ddf1da54bb5711e5c7ed6ecf


## Pinned ESPnet package metadata baseline — 2026-12-20

The pinned ESPnet `pyproject.toml` was inspected directly. This is a dependency inventory baseline, not a completed SBOM/licence approval.

### Core runtime requirements declared by ESPnet

`setuptools>=77.0.3,<82`, `configargparse>=1.2.1`, `packaging`, `typeguard`, `humanfriendly`, `scipy>=1.4.1`, `numpy>=2.0.0`, `PyYAML>=5.1.2`, `soundfile>=0.10.2`, `omniio>=0.1.2`, `filelock`, `sentencepiece==0.2.1`, `librosa>=0.10.2`, `torch_complex`, `einops`, `tqdm>=4.64`, `espnet_model_zoo>=0.1.13`, `hydra-core>=1.3,<1.4`, `omegaconf>=2.3,<2.4`, `torch>=2.11.0,!=2.12.0,!=2.12.1,<2.15`, `torchaudio>=2.11.0,<2.12`, and `huggingface_hub`.

The project explicitly says Torch/Torchaudio versions must be selected from its supported set (Torch 2.11.0, 2.13.0, 2.14.0; Torchaudio 2.11.0) and notes the deliberate switch from `kaldiio` to `omniio` because `kaldiio` had redistribution restrictions. This is a positive signal, but `omniio` and every transitive package still need their own licence and provenance checks.

### `[train]` extra adds

`lightning`, `tensorboard>=1.14`, `torch_optimizer`, `matplotlib`, `nltk>=3.4.5`, `wandb`, `editdistance`, `datasets`, `dask[distributed]`, `dask_jobqueue`, and `duckdb>=1.1`.

For this VITS-only experiment, do not add `[tts]`, `[all]`, `[mcp]`, `[egs2]`, or unrelated task extras. ESPnet documents the `[train]` extra as the training stack; it is still broader than the VITS-only import graph may require, so a future minimal pinned environment should trim only after an import trace proves which packages are necessary.

### Preliminary licence notes (not a clearance)

- ESPnet declares Apache-2.0 in its project metadata.
- Hydra declares MIT; OmegaConf declares BSD-3-Clause. These match the allowed licence families.
- ESPnet's own comment documents the `kaldiio` -> `omniio` replacement specifically to avoid a redistribution-restricted dependency. This still requires checking the exact resolved `omniio` release and dependency closure.
- The PyPI package page and project metadata are not substitutes for inspecting every wheel's licence files, notices, and transitive dependencies. No blanket statement that the full closure is clean is made.

### Current decision

A viable recipe shape is now defined: VITS, character tokens, no text cleaner, no G2P, no pitch/energy extractors; candidate package set ESPnet core + `[train]` trimmed to proven imports. Next gate: produce a pinned dependency lock and machine-readable SBOM with SPDX identifiers, source URLs, hashes, and unresolved items, then inspect all non-allowlisted licences. Only after that should a disposable import test be created. No packages installed and no training started.

Pinned metadata source:
- https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/pyproject.toml
- https://pypi.org/project/espnet/202612.post1/
- https://pypi.org/project/hydra-core/
- https://pypi.org/project/omegaconf/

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


## WAV-only dataset pipeline: additional licence blockers

A deeper import search at the attested ESPnet commit found that `soundfile` is not just an optional inference convenience:

- `espnet2/fileio/sound_scp.py` imports `soundfile` at module scope. The active `SoundScpReader` path uses `soundfile.SoundFile` to read input and `soundfile.write` for output.
- `espnet2/train/preprocessor.py` imports both `librosa` and `soundfile` at module scope. The calls are used by noise/reverberation and audio augmentation branches, which can be disabled for the initial single-speaker VITS experiment, but the imports still need to become lazy or be removed from the minimal fork.
- `espnet2/train/collate_fn.py` imports `soundfile` at module scope; inspected call sites read noise/RIR audio. Disable those augmentation paths and move the import behind the relevant branch.
- `espnet2/train/iterable_dataset.py` imports both `soundfile` and `omniio` at module scope. `abs_task.py` imports iterable-dataset helpers, so the module may enter the closure even if the chosen recipe uses the ordinary map-style dataset. A minimal task/fork must either prove this module is not imported or make those imports lazy.
- `espnet2/train/dataset.py` imports `omniio.kaldi` at module scope, although its Kaldi archive/Omni-IO loaders are only used for those data types. The single-speaker LJSpeech-style recipe uses ordinary WAV `sound.scp` paths, so a lazy import or narrow WAV-only dataset reader may avoid Omni-IO.
- `espnet2/fileio/omniio_audio.py` defers its `soundfile`, `omniio` and `pyarrow` imports inside the relevant reader/writer functions. It need not be part of the WAV-only path if Omni-IO data types are excluded.

### Why the SoundFile wheel is not cleared

The Python `soundfile` wrapper is BSD-3-Clause, but its own project documentation says it relies on `libsndfile` (LGPL) and that platform wheels may bundle that library. The project also documents optional/bundled codecs; some wheel variants have GPL-licensed codec libraries. Therefore the package-level BSD label is insufficient for this project's exact allowlist. Do not install a binary wheel or bundle it in the app on the strength of the wrapper licence alone.

For a training-only WAV pipeline, the preferred clean-room experiment is to replace the active reader/writer with a small project-authored adapter based on `scipy.io.wavfile` (SciPy is BSD-3-Clause), explicitly accepting only PCM WAV formats that the dataset-preparation step normalizes to. Test PCM16, PCM24, PCM32 and float WAV handling, channel order, scaling, clipping and sample-rate preservation. Do not copy SoundFile/librosa source. This adapter would deliberately not support FLAC/OGG/MP3; normalize all input recordings to the approved WAV format before training.

### Omni-IO transitive dependency finding

`omniio` declares MIT, but its published feature surface depends on PyAV, SoundFile, requests, zstandard and PyArrow. That is unnecessary overhead for a recipe using ordinary WAV file paths and no Kaldi archive/Omni-IO data type. Prefer excluding Omni-IO from the minimal source subset by making archive readers lazy, rather than auditing and installing the entire codec/columnar-data stack.

### Current minimal-fork scope (revised)

The clean-room candidate is now a **WAV-only ESPnet2 VITS training subset**, not an ordinary `pip install espnet[train]`:

1. Replace the VITS LogMel filterbank construction with Torchaudio's Slaney filterbank API and parity-test the exact supported Torch/TorchAudio versions.
2. Replace the active `SoundScpReader` WAV path with a project-authored SciPy WAV adapter; move augmentation-only SoundFile/librosa imports behind disabled branches.
3. Make Omni-IO/Kaldi archive imports lazy or exclude their reader paths; use only ordinary WAV `sound.scp` data.
4. Avoid iterable-dataset and pretrained-model downloader modules if the chosen recipe does not require them; if `abs_task.py` forces them, narrow its import surface with a small VITS-only task wrapper.
5. Keep the character-token, no-cleaner, no-G2P, no-pitch/no-energy recipe; disable RIR/noise/spec augmentation, TensorBoard, W&B, Matplotlib and model-zoo downloads for the first smoke test.
6. Keep all input/output training data in PCM WAV; verify the recipe does not silently call external audio codecs or shell tools.

This source patch set is materially larger than a simple dependency pin. It must be implemented in an isolated research fork with upstream Apache notices preserved, unit tests, and an exact import/SBOM audit. Do not patch the Android app or the production branch as part of this research.

## Additional direct-dependency licence triage (package-level, not full wheel/SBOM clearance)

| Package | Reported licence | Initial status | Caveat |
|---|---|---|---|
| `setuptools` | MIT | Pass | Build-backend dependencies still need pins/hashes |
| `configargparse` | MIT | Pass | Exact resolved release still to pin |
| `packaging` | MIT | Pass | Exact resolved release still to pin |
| `typeguard` | MIT | Pass | ESPnet source uses APIs; version pin must be compatible |
| `humanfriendly` | MIT | Pass | Exact resolved release still to pin |
| `scipy` | BSD-3-Clause | Pass at package level | Binary wheel/native BLAS and compiler runtime closure needs review |
| `numpy` | BSD-3-Clause core | Conditional | PyPI wheels may include `libgfortran` under GPL-3.0-with-GCC-exception; wheel-specific audit/build strategy required |
| `PyYAML` | MIT | Pass | C extension build and libyaml notices still to verify for selected artifact |
| `soundfile` | BSD-3-Clause wrapper | **Blocked for default wheels** | Bundled `libsndfile` is LGPL; some platform wheels include GPL codec libraries |
| `omniio` | MIT | Avoid in WAV-only route | Declared dependency closure includes PyAV, SoundFile, requests, zstandard and PyArrow |
| `filelock` | MIT | Pass | Direct ESPnet core dependency appears tied to ASR encoder paths; likely removable after import trace |
| `sentencepiece==0.2.1` | Apache-2.0 | Conditional | Likely not needed for `token_type=char`; omit if import trace proves it |
| `librosa` | ISC | **Blocked** | Replace active LogMel path; no augmentation path in first recipe |
| `torch-complex` | Apache-2.0 | Conditional | May be unrelated to VITS; verify import closure |
| `einops` | MIT | Conditional | Verify VITS/JETS/Joint imports |
| `tqdm` | MPL-2.0 AND MIT | **Blocked if retained** | Static search found no VITS training import; omit only after trace |
| `espnet-model-zoo` | Apache-2.0 | Avoid in random-init route | Lazy downloader import; not required if no pretrained checkpoint |
| `hydra-core` | MIT | Conditional | ESPnet3 configuration dependency; may be removable from ESPnet2-only route |
| `omegaconf` | BSD-3-Clause | Conditional | Same as Hydra |
| `torch` | BSD-3-Clause project licence | Conditional | GPU/CUDA wheel and bundled third-party runtime closure must be checked by exact artifact |
| `torchaudio` | BSD-2-Clause | Conditional | 2.11.0 supports Torch 2.11/2.13/2.14; do not use `torchaudio.load/save` in the WAV adapter because 2.11 delegates those to TorchCodec |
| `huggingface-hub` | Apache-2.0 | Conditional | Not needed for a local-data, random-initialized experiment unless another import path proves otherwise |

Package-level licence data is not a complete binary distribution audit. NumPy's own licence documentation explicitly notes that PyPI wheels may bundle OpenBLAS and `libgfortran`; the latter is GPL-3.0-with-GCC-exception. The project policy is an exact MIT/Apache/BSD allowlist, so do not silently treat the GCC exception as an allowed licence. A training-only environment is not the Android shipped runtime; nevertheless, keep its artifact SBOM separate and do not redistribute its wheels/binaries with the app. Whether training-only tools outside the allowlist are acceptable requires a conscious policy decision; this document does not grant one.

## Sources added

- SoundFile project documentation (wrapper BSD; libsndfile LGPL; bundled platform libraries): https://pypi.org/project/soundfile/0.14.0/
- SoundFile wheel/package description and dependency details: https://pypi.org/project/soundfile/
- Omni-IO 0.1.2 package description and MIT licence: https://pypi.org/project/omniio/0.1.2/
- ESPnet pinned `sound_scp.py`: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/fileio/sound_scp.py
- ESPnet pinned `preprocessor.py`: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/train/preprocessor.py
- ESPnet pinned `collate_fn.py`: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/train/collate_fn.py
- ESPnet pinned `iterable_dataset.py`: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/train/iterable_dataset.py
- ESPnet pinned `dataset.py`: https://github.com/espnet/espnet/blob/15aec4e0a7f64609f16198e93c31345346e4c06c/espnet2/train/dataset.py
- NumPy licence and bundled-wheel caveats: https://numpy.org/doc/stable/license.html
- NumPy wheel bundled-library metadata: https://github.com/numpy/numpy/blob/main/pyproject.toml
- Torchaudio 2.11 API/dependency notes: https://docs.pytorch.org/audio/stable/installation.html
- PyPI metadata licence-field limitations: https://docs.pypi.org/project_metadata/



## Active VITS import closure: additional optional-package narrowing

A pinned code search across `espnet2` and inspection of the relevant source files found:

- `torch_complex` is imported by `espnet2/layers/stft.py`, which is used by `LogMelFbank`; retain it for the current stock VITS spectral-loss path. Its PyPI metadata reports Apache-2.0.
- `sentencepiece` is imported at module scope by `espnet2/text/sentencepiece_tokenizer.py`; `build_tokenizer.py` imports that module even when the selected token type is `char`. A small lazy-import change in `build_tokenizer.py` can likely omit SentencePiece from the character-token route. SentencePiece 0.2.1 reports Apache-2.0, so keeping it is also policy-compatible if the import refactor is not worth the maintenance burden.
- `einops` code-search hits in ESPnet2 were in Beats and GAN codec modules, not the GAN-TTS/VITS route reviewed. Likely removable after recursive import trace.
- `filelock` hits were in ASR encoders and inference entry points, not the VITS GAN training path. Likely removable after recursive import trace.
- `huggingface_hub` hits in ESPnet2 were in speech-language-model/untrusted-bundle areas, not the reviewed VITS route. The Model Zoo downloader is also lazy. Likely removable if no bundle/model-download helper is imported.
- `hydra` / `omegaconf` hits were in state-space models and optional augmentation configuration handling. The VITS recipe uses a plain YAML config and can disable augmentation; likely removable if the selected task does not invoke those paths.
- `torch_complex` remains the one confirmed direct third-party package among this group for the current LogMel/STFT route. `sentencepiece` is a low-risk Apache-licensed dependency that can be retained or made lazy.

### Candidate minimal runtime/training dependency set (not yet resolved)

This is an import-informed hypothesis, not a lockfile or install instruction:

**Core candidates to retain**
- Python 3.12 or 3.13.
- PyTorch from ESPnet's supported set: 2.11.0, 2.13.0 or 2.14.0.
- Torchaudio 2.11.0 (stable ABI pairing; BSD-2-Clause).
- NumPy 2.x and SciPy (BSD-3-Clause package licences; wheel-native-library review still required).
- PyYAML (MIT), typeguard (MIT), humanfriendly (MIT), packaging (MIT), configargparse (MIT).
- `torch-complex` (Apache-2.0).
- `sentencepiece==0.2.1` (Apache-2.0) unless the char-token lazy-import patch is adopted.
- Build-only: setuptools (MIT), wheel (MIT), setuptools-scm (MIT; exact release still to verify).

**Candidate exclusions requiring the import trace**
- `librosa`, `soundfile`, `omniio`, `tqdm`, `espnet-model-zoo`, `huggingface-hub`, `filelock`, `einops`, `hydra-core`, `omegaconf`, Lightning, TensorBoard, W&B, Matplotlib, NLTK, Dask, datasets, DuckDB and `torch_optimizer`.
- `pyworld`, eSpeak/G2P, `espnet_tts_frontend`, Vocos and other `[tts]` extras remain excluded from the char-token/no-pitch/no-energy experiment.

The selected PyTorch/TorchAudio wheels still require an exact binary SBOM. PyTorch's own licence is BSD-3-Clause and TorchAudio's is BSD-2-Clause, but do not infer that every binary bundled in a CUDA/CPU wheel shares those licences. Likewise, the NumPy wheel's platform-specific BLAS/compiler runtime closure must be recorded. The first clean-room experiment should keep these training wheels in an isolated workstation environment and must not copy them into the Android application.

Torchaudio 2.11 also changed audio I/O: `torchaudio.load()` and `torchaudio.save()` are thin wrappers around TorchCodec. Avoid those APIs in the WAV-only reader/writer; use the separately audited SciPy WAV adapter instead.


## SciPy WAV adapter feasibility smoke test

A local no-install prototype check was run with the pre-existing SciPy 1.17.0 environment (not the future pinned training environment):

- PCM16 WAV: exact integer round-trip and 22,050 Hz sample-rate preservation.
- IEEE float32 WAV: exact float round-trip and sample-rate preservation.
- PCM24 WAV: SciPy returns signed int32 samples left-aligned in 32 bits; conversion to float32 must divide by (2^{31}), not (2^{23}).
- SciPy's writer supports PCM integer types and IEEE float types; the clean-room adapter can standardize training files to PCM16 or float32 WAV and reject unsupported encodings explicitly.

This confirms a simple WAV-only adapter is technically practical for the initial experiment. It does not yet cover all ESPnet reader semantics (multi-column concatenation, seeking, subtype reporting, missing-audio sentinel, output writing, and edge-case clipping). Those behaviours need focused unit tests before replacing the upstream reader. The adapter must preserve sample rate, channel layout and normalized amplitude; it must reject compressed/unsupported formats rather than silently decode through an unreviewed codec.

Recommended first-version scope:
- Accept local PCM16, PCM24, PCM32 and IEEE float32 WAV input.
- Convert all inputs to float32 in ([-1,1]), with exact signed-integer scaling and clipping checks.
- Support mono and interleaved multi-channel arrays.
- Support start/end sample slicing and concatenation only if the selected recipe requires them.
- Write only PCM16 or IEEE float32 WAV.
- No FLAC/OGG/MP3, no pipe commands, no SoundFile fallback.


## PyTorch / NumPy strict-allowlist gate — 2026-12-20

This pass checked the pinned PyTorch 2.11.0 source metadata and current package licence evidence. It found that the previously proposed minimal training stack is **not yet compatible with the exact MIT / Apache-2.0 / BSD-only policy**. This is a material blocker, not a reason to relax the policy silently.

### PyTorch runtime dependency closure

The PyTorch v2.11.0 source `setup.py` declares these runtime requirements: `filelock`, `typing-extensions>=4.10.0`, `sympy>=1.13.3`, `networkx>=2.5.1`, `jinja2`, `fsspec>=0.8.5`, plus `setuptools` on Python 3.12+. This is independent of ESPnet's own declared requirements.

| Component | Evidence checked | Licence / status against project rule |
|---|---|---|
| `typing-extensions` | PyPI metadata | PSF-2.0; **outside the allowlist**. PyTorch requires it at runtime. |
| `filelock` | PyPI 3.18.0 metadata | Unlicense; **outside the allowlist**. PyTorch requires it at runtime. Do not repeat the older preliminary MIT label for this release. |
| `sympy` | PyPI 1.14.0 metadata | BSD; family appears allowed, but exact resolved release and included notices still need pinning. |
| `networkx` | PyPI metadata | BSD-3-Clause; family appears allowed, exact pin still needed. |
| `Jinja2` | PyPI metadata | BSD; family appears allowed; `MarkupSafe` transitive dependency still needs exact pin/audit. |
| `fsspec` | PyPI metadata | BSD-3-Clause; family appears allowed, exact pin still needed. |
| `setuptools` | PyPI metadata | MIT; Python 3.12+ runtime metadata constraint still needs exact pin. |

The first two packages are enough to stop a normal dependency-resolved PyTorch install under the current exact policy. A `--no-deps` install is not a clearance workaround: it would leave required runtime modules absent or unreviewed. Any proposal to replace, vendor or patch them requires a source-level usage audit, separate licence review, tests and an explicitly documented maintenance fork. No such patch has been made.

### PyTorch package and native-wheel boundary

The pinned v2.11.0 `pyproject.toml` describes the main PyTorch project licence as BSD-3-Clause. That does **not** prove that a selected CPU/CUDA wheel's full contents are only BSD-3-Clause. The wheel's bundled native libraries, generated code, CUDA/cuDNN/NCCL components (where applicable), and their notices must be inventoried for the exact workstation platform and wheel hash. The source tree's development requirements are not a substitute for the wheel's runtime SBOM.

For this reason, no PyTorch wheel has been selected or approved. Do not copy any training environment binary into the Android app.

### NumPy wheel and source-package boundary

NumPy's current official licensing documentation says most PyPI wheels bundle OpenBLAS (BSD-3-Clause plus BSD-3-Clause-Attribution) and libgfortran (GPL-3.0-with-GCC-exception), with platform-specific exceptions. Its source project metadata also lists bundled source components under 0BSD, MIT and CC0-1.0 in addition to BSD-3-Clause. Therefore:

- A generic PyPI NumPy wheel is **not approved** for this strict policy without inspecting the exact artifact and its bundled notices.
- A source build may avoid the wheel's bundled BLAS/compiler runtimes, but does not automatically remove every non-allowlisted source component or build-time dependency.
- The exact target platform and build recipe must be selected before a meaningful NumPy/SciPy binary SBOM can be completed.

SciPy has the same artifact-level issue: its source package's BSD label does not establish the licence of every native BLAS/LAPACK/compiler runtime in a built wheel. Audit the exact wheel or define a reproducible source-build toolchain before approval.

### Updated decision

1. The earlier candidate list (Torch + Torchaudio + NumPy + SciPy) is a **technical shortlist only**, not a licence-cleared environment.
2. PyTorch's normal runtime dependency chain currently exposes at least two non-allowlisted package licences: PSF-2.0 and Unlicense.
3. NumPy PyPI wheels have a documented GPL-3.0-with-GCC-exception runtime component on most platforms; NumPy source metadata also includes CC0-1.0 content.
4. The strict policy remains unchanged. Do not install, train or export until an exact artifact strategy is demonstrated to satisfy it.
5. Next research step is to map whether a project-maintained, narrowly scoped PyTorch source build can remove the non-allowlisted runtime dependencies without breaking VITS training, and whether an acceptable NumPy/SciPy build can be produced. If not, ESPnet VITS training is rejected under the current policy and we should evaluate a different training stack rather than weakening the licence rule.

### Sources checked in this pass

- PyTorch v2.11.0 setup metadata: https://raw.githubusercontent.com/pytorch/pytorch/v2.11.0/setup.py
- PyTorch v2.11.0 project metadata: https://raw.githubusercontent.com/pytorch/pytorch/v2.11.0/pyproject.toml
- PyTorch v2.11.0 main licence: https://raw.githubusercontent.com/pytorch/pytorch/v2.11.0/LICENSE
- PyTorch 2.11.0 package metadata example: https://wheels.developerfirst.ibm.com/ppc64le/linux/torch/2.11.0
- typing-extensions licence metadata: https://pypi.org/project/typing-extensions/
- filelock 3.18.0 licence metadata: https://pypi.org/project/filelock/3.18.0/
- SymPy 1.14.0 licence metadata: https://pypi.org/project/sympy/1.14.0/
- NetworkX licence metadata: https://pypi.org/project/networkx/
- Jinja2 licence metadata: https://pypi.org/project/Jinja2/
- fsspec licence metadata: https://pypi.org/project/fsspec/
- NumPy official binary-wheel licence notes: https://github.com/numpy/numpy/blob/main/doc/source/license.rst
- NumPy current build/licence metadata: https://github.com/numpy/numpy/blob/main/pyproject.toml
- SciPy redistributable binary guidance: https://docs.scipy.org/doc/scipy-1.16.1/building/redistributable_binaries.html

### Work performed in this pass

- No packages installed and no environment created.
- No source fork, dependency patch or lockfile created.
- No model trained or exported.
- No Android application code changed and no APK build was needed.


### PyTorch typing dependency: source-level confirmation

A direct read of the pinned PyTorch v2.11.0 `torch/__init__.py` confirms that it imports `deprecated`, `ParamSpec` and `TypeIs` from `typing_extensions` at module import time. This is not merely an optional package-metadata edge: a normal `import torch` reaches the PSF-2.0 dependency immediately. Removing it would require a project-authored compatibility shim or a maintained PyTorch patch, followed by a full source search for all typing-extension symbols and CPU/CUDA import + training regression tests. A `--no-deps` install alone will not work.

Pinned source inspected: https://raw.githubusercontent.com/pytorch/pytorch/v2.11.0/torch/__init__.py

The source-level finding makes the PSF-2.0 mismatch a confirmed runtime blocker for the unmodified PyTorch 2.11.0 package. No shim or PyTorch patch has been attempted.


## Reassessment: Python 3.13 compatibility shim and MIT FileLock pin — 2026-12-20

This pass found a practical way to revisit two previously flagged PyTorch dependencies. It improves the conditional research route, but does not clear the full training stack.

### Correction: FileLock does not have to be Unlicense

The earlier note correctly identified FileLock 3.18.0 as Unlicense, but incorrectly treated that as a blocker for every possible PyTorch-compatible FileLock release. PyTorch 2.11.0's setup.py declares `filelock` without a version constraint. FileLock 4.0.9 is a later release whose pinned source `LICENSE` and `pyproject.toml` both state MIT; its project metadata requires Python >=3.10 and declares no runtime third-party dependencies.

Static API compatibility check against PyTorch 2.11.0:
- FileLock 4.0.9 exports `FileLock`, `BaseFileLock`, and `Timeout`, which cover the symbols used in the inspected PyTorch paths.
- Its `BaseFileLock.__enter__` returns the lock object and `__exit__` has the context-manager signature expected by PyTorch's `torch.utils._filelock.FileLock` subclass.
- Its `BaseFileLock` API is the base class used by the PyTorch Inductor cache modules inspected.

**Candidate resolution:** pin FileLock 4.0.9 (MIT), not 3.18.0 (Unlicense), subject to exact PyPI artifact/hash and runtime regression verification. FileLock is no longer considered a fundamental licence blocker if this pin passes those checks.

Pinned source evidence:
- https://github.com/tox-dev/filelock/blob/4.0.9/LICENSE
- https://github.com/tox-dev/filelock/blob/4.0.9/pyproject.toml
- https://github.com/tox-dev/filelock/blob/4.0.9/src/filelock/__init__.py
- https://github.com/tox-dev/filelock/blob/4.0.9/src/filelock/_api.py
- https://github.com/pytorch/pytorch/blob/v2.11.0/setup.py
- https://github.com/pytorch/pytorch/blob/v2.11.0/torch/utils/_filelock.py
- https://github.com/pytorch/pytorch/blob/v2.11.0/torch/_inductor/runtime/caching/exceptions.py

### Python 3.13 may remove the separate typing-extensions package from the selected runtime path

The pinned PyTorch 2.11.0 source imports `deprecated`, `ParamSpec`, and `TypeIs` from `typing_extensions` at the top level. The same release's `torch/_utils_internal.py` uses `typing_extensions.deprecated` and `ParamSpec`. Its `torch/utils/_filelock.py` imports `Self`; Inductor cache code also uses `assert_never`, `override`, and `Self`.

Python 3.13's standard library provides `typing.ParamSpec`, `typing.TypeIs`, `typing.Self`, `typing.assert_never`, and `typing.override`; Python 3.13's `warnings.deprecated` supports the same `category` and `stacklevel` arguments used in the inspected PyTorch source. `Buffer`, used by the TorchDynamo polyfill path in the installed comparison version, is available from `collections.abc`.

A no-install proof-of-concept was run in the pre-existing container environment:
- Python 3.13.5
- PyTorch 2.10.0+cpu and TorchAudio 2.10.0+cpu (not the pinned 2.11.0 release)
- An ephemeral in-memory compatibility module mapped standard-library typing names and `warnings.deprecated`; it did not copy or import the PSF-licensed `typing_extensions` implementation.
- FileLock imports were deliberately blocked during the test.
- With `TORCHDYNAMO_DISABLE=1`, a small neural network completed forward pass, backward pass, and an AdamW optimizer step; TorchAudio also generated a MelSpectrogram.
- Result: pass for this narrow PyTorch 2.10 CPU smoke test.

The environment variable is an upstream-supported TorchDynamo disable switch; this experiment deliberately uses eager training and gives up `torch.compile` acceleration. This is suitable for a first VITS feasibility test if the exact 2.11.0 path behaves the same.

**Limits:** this does not yet prove PyTorch 2.11.0 works with the shim, that every ESPnet VITS import path needs no additional typing-extensions symbols, or that full training/export works. A maintained first-party shim/patch must be source-audited and tested against the exact pinned 2.11.0 release before any environment is approved. Do not bundle the PSF-licensed third-party package as a fallback.

Python documentation:
- https://docs.python.org/3.13/library/typing.html
- https://docs.python.org/3.13/library/warnings.html
- https://docs.python.org/3.13/library/collections.abc.html
- PyTorch Dynamo disable implementation / environment behaviour: https://github.com/pytorch/pytorch/blob/v2.11.0/torch/_dynamo/eval_frame.py

### Revised dependency decision

- `filelock`: conditional pass using exact FileLock 4.0.9 MIT pin; 3.18.0 remains excluded.
- `typing-extensions`: potential removal from the selected Python 3.13 training environment via a project-authored compatibility shim/patch; not yet approved.
- `TORCHDYNAMO_DISABLE=1`: candidate training setting to avoid compiler-only import paths during the first VITS experiment; benchmark eager training and confirm no recipe code enables compile separately.
- `numpy` / `scipy` native wheel licensing remains unresolved and may still block the stack. No approval to install or train.
- PyTorch/TorchAudio binary wheel SBOM and the complete exact VITS import closure remain mandatory.

### Work performed

- Ran a no-install Python 3.13.5 smoke test using the existing PyTorch/TorchAudio 2.10 CPU environment; forward/backward, AdamW step and MelSpectrogram passed with the temporary stdlib shim, FileLock blocked and TorchDynamo disabled.
- No packages installed, no environment created, no source patch or compatibility shim committed, no training run performed, no Android app changes, and no APK build.


## NumPy/SciPy-free VITS core feasibility — 2026-12-20

A source-level audit of the attested ESPnet release commit `15aec4e0a7f64609f16198e93c31345346e4c06c` found a narrower route than installing the full ESPnet training stack: retain the Apache-licensed VITS model components, but supply a small project-maintained Torch-only training harness and WAV-only data path. This could avoid NumPy, SciPy, SoundFile, librosa, Numba and the generic ESPnet dataset/preprocessor stack entirely. It is a feasibility direction, not yet a fork or approved implementation.

### VITS model-core import findings

Inspected model modules include VITS, HiFi-GAN generator/discriminators/losses, WaveNet, VITS flow, duration predictor, posterior encoder, residual coupling, text encoder, conformer encoder, STFT and complex conversion.

The direct NumPy use in the model path appears narrow:
- `hifigan/hifigan.py`: `np.prod(upsample_scales)` only; replace with `math.prod`.
- `vits/generator.py`: `np.prod(decoder_upsample_scales)` only; replace with `math.prod`.
- `vits/transform.py`: one `np.log(np.exp(x) - 1)` constant; replace with the mathematically equivalent stable `math.log(math.expm1(x))` and test numerically.
- `vits/monotonic_align/__init__.py`: uses NumPy conversion/arrays plus Numba for the dynamic-programming maximum path. This is the main model-core NumPy/Numba blocker.
- `legacy/nets/pytorch_backend/nets_utils.py`: imports NumPy at module scope, but the VITS/conformer path uses Torch mask/activation helpers from this broad utility module. A minimal local helper module or lazy NumPy imports can avoid unrelated array utilities.
- `torch_utils/device_funcs.py`: NumPy is used only for ndarray conversion branches. A custom loader can emit Torch tensors directly and avoid those branches.

The active LogMel loss imports ESPnet's LogMel layer, which currently imports librosa. The earlier Torchaudio Slaney-filterbank parity work provides a candidate replacement; exact PyTorch/TorchAudio 2.11.0 parity tests remain required.

### Pure-Python monotonic-alignment proof of concept

The VITS maximum-path recurrence was re-expressed using Python lists and scalar arithmetic, without NumPy or Numba in the runtime implementation. It was checked against a NumPy reference implementation of the upstream recurrence:
- 7,800 random combinations of frame/text lengths (1–39 frames, every valid text length) matched exactly.
- A Torch wrapper was then tested on a batch of five examples with different valid lengths; every alignment matched the reference exactly, every frame received one token, and every token received at least one frame.
- CPU timing in the existing analysis environment: approximately 2 ms for 200×40, 12 ms for 500×100, and 35 ms for 1000×150 per sample. These are local prototype timings, not a production benchmark.

The wrapper moves alignment scores to CPU and returns the path to the original device/dtype, matching the broad behavior of the existing implementation. It has not been tested inside full VITS forward/backward, on CUDA, or on long-batch workloads. It is not committed to the repository.

### Data path required to avoid NumPy/SciPy

The generic ESPnet modules are not suitable for this narrow route without changes:
- `train/preprocessor.py` imports NumPy, SciPy, SoundFile and librosa and implements many unrelated augmentation/array paths.
- `train/collate_fn.py` imports NumPy, SciPy and SoundFile for general-purpose mixing/augmentation.
- `train/dataset.py` imports NumPy and Omni-IO/Kaldi readers.

Instead, use a small project-authored Dataset/collator that:
1. reads only local PCM WAV using the standard-library WAV reader or the already scoped WAV-only adapter;
2. normalizes samples to Torch tensors with explicit sample-rate/channel checks;
3. reads text/transcript and speaker/language IDs from a simple manifest;
4. performs padding, batching and random crop operations using Torch only;
5. disables RIR, noise, codec, FLAC/OGG/MP3 and all external augmentation paths.

The model-side mask helpers should accept Torch lengths/tensors only. Do not import the generic ESPnet Dataset, preprocessor or collate modules into this custom path.

### Current assessment

This is a stronger option than trying to clear generic ESPnet's full NumPy/SciPy dependency tree. A custom Torch-only data path plus the narrow model changes may leave a compact VITS core with PyTorch, TorchAudio, torch-complex and the already triaged MIT/Apache/BSD utilities. It does **not** solve PyTorch wheel/native-library licensing, the exact 2.11.0 typing shim, or training-data rights. It also increases maintenance burden because the custom harness must track upstream VITS semantics and tests.

### Next gate

1. Build a complete import graph for the exact VITS model files and every imported helper; check all transitive modules for hidden NumPy/SciPy/SoundFile/librosa/Numba imports.
2. Write unit tests for the Torch-only maximum-path implementation, including empty/invalid lengths, masks, ties, CPU/CUDA and long sequences; compare against the upstream implementation.
3. Test the `math.prod` and stable `math.log(math.expm1())` replacements against upstream values.
4. Design a minimal WAV manifest + Torch Dataset/collator and test it with a tiny multi-speaker Hindi/English sample fixture with cleared rights.
5. Only after PyTorch 2.11.0 typing shim, wheel SBOM and retained dependency licences pass, create an isolated environment and run an actual VITS forward/backward/optimizer smoke test.

No package was installed, no environment created, no model trained/exported, no source patch committed, and no Android app code changed in this pass.


## Narrow VITS import and training-harness audit — 2026-12-20

See `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`. The key architectural result is that the generic GAN-TTS task registry and recipe/trainer/data stack can be bypassed: use the VITS model blocks with a first-party compact training loop and WAV-only Torch Dataset/collator. This does not yet clear direct model imports: monotonic alignment (NumPy/Numba), HiFi-GAN MelSpectrogramLoss, Conformer/legacy helpers and device helpers still need exact pinned-commit tracing and replacement/parity tests. Current upstream source pages were used to map structure; pinned-release verification remains a gate. No package install, environment, training, Android change or APK build occurred.

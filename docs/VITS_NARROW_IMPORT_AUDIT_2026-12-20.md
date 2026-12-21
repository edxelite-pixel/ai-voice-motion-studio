# VITS narrow-import and training-harness audit — 2026-12-20

## Scope and confidence

This is a source-structure audit of the ESPnet VITS implementation and its public upstream module layout. The candidate source pin remains ESPnet release commit `15aec4e0a7f64609f16198e93c31345346e4c06c`. Public source pages inspected during this pass resolve to the current upstream branch; every finding below that depends on a changed upstream file must be rechecked against the pinned commit before code is copied or patched. This is an architectural dependency map, not a completed executable import trace or licence approval.

## Positive finding: bypass the generic task framework

The VITS model implementation directly composes:
- the abstract GAN-TTS model;
- HiFi-GAN generator/discriminator classes and adversarial/feature/mel losses;
- VITS generator and KL loss;
- waveform segment helper and a small device utility.

The generic `espnet2.tasks.gan_tts` entry point is much broader: it registers JETS and JointText2Wav, multiple feature extractors, generic collators/preprocessors, trainer classes, and other task utilities. The standard TTS task/inference entry points also import unrelated model families and broad data/file-I/O utilities.

**Decision:** do not import ESPnet task registration, recipe runner, generic trainer, generic dataset, generic preprocessor, generic collator, or inference CLI in the minimal experiment. Build a small first-party training loop around the VITS generator/discriminator and explicitly selected losses. This is the clearest way to avoid importing unrelated optional dependency trees.

## Remaining direct model import hotspots

1. **Monotonic alignment:** upstream VITS alignment module imports NumPy and Numba at module scope, converts tensors through CPU NumPy arrays, and selects a Cython or Numba implementation. The previously tested pure-Python/Torch replacement is promising but not integrated. Replace only after automated equivalence tests and edge-case review.
2. **HiFi-GAN mel loss:** the current upstream `hifigan/loss.py` imports `LogMelFbank`; that imports `LogMel`, which imports `librosa` at module scope and constructs the mel matrix with `librosa.filters.mel`. `LogMel` also imports `make_pad_mask` from legacy `nets_utils`. This is a very narrow blocker: a TorchAudio Slaney mel matrix plus a small Torch-only padding-mask helper could remove librosa and this helper import from the mel-loss path. Exact matrix orientation, normalization, HTK/Slaney settings, log floor/base, dtype/device and gradient parity still need tests.
3. **VITS text encoder:** the current upstream VITS `text_encoder.py` imports `espnet2.legacy.nets.pytorch_backend.conformer.encoder.Encoder` and `make_non_pad_mask` from the broad legacy `nets_utils`; it does not use the newer ASR `ConformerEncoder` class. The legacy `Encoder` itself imports `VGG2L` at module scope even though VITS passes `input_layer=None`, and it imports `get_activation` from `nets_utils`. This is an avoidable import-closure trap: a narrow first-party encoder implementation or carefully lazy legacy imports may be needed. Keep the same relative-position attention, Conformer blocks and macaron/conv settings; do not silently substitute a plain Transformer.
4. **STFT / complex path:** posterior encoder and spectral loss helpers use STFT and complex tensor operations. Keep `torch-complex` only if the pinned import/runtime trace confirms it is actually required; its Apache-2.0 licence is compatible with the project's allowlist.
5. **Device helpers:** `force_gatherable` and related helpers must be checked for module-scope NumPy imports. A narrow local implementation may be safer than importing a broad helper module.
6. **GAN discriminator and generator blocks:** retain only the HiFi-GAN modules actually instantiated by the selected VITS configuration. Avoid importing the whole GAN-TTS registry.

## Proposed narrow architecture

- **Model:** VITS generator, HiFi-GAN discriminator/generator blocks, KL/adversarial/feature/mel losses, Conformer text encoder, posterior encoder, flow and duration predictor.
- **Text:** character-token IDs initially; no G2P, eSpeak, phonemizer or SentencePiece in the first clean-room experiment. Hindi/English normalization/tokenization is a separately tested layer.
- **Audio:** WAV-only local reader; PCM16/PCM24/PCM32/float32 parsing with explicit scaling, sample-rate/channel checks, no SoundFile/FLAC/OGG/MP3 fallback.
- **Dataset:** small manifest containing audio path, transcript, speaker ID and language ID. Project-owned Torch Dataset and collator; Torch-only padding, crop and masks.
- **Training:** first-party compact GAN loop with explicit generator/discriminator optimizer steps, checkpointing and deterministic seed handling. No generic ESPnet task runner or augmentation stack.
- **Mel loss:** Torchaudio Slaney filterbank candidate; exact version parity tests and gradient checks required.
- **Alignment:** Torch/Python implementation; reference comparison, tie-breaking, invalid-length and long-sequence tests required.

## What this does and does not establish

Established architecturally:
- generic ESPnet task registration and recipe machinery can be bypassed;
- in current upstream source, the HiFi-GAN mel-loss `librosa` dependency is isolated behind `LogMelFbank -> LogMel`; this gives a concrete TorchAudio replacement target;
- VITS text encoder's actual import is the legacy Conformer `Encoder`, not the newer ASR `ConformerEncoder`;
- a custom WAV-only Dataset/collator can avoid the generic data stack;
- the model's remaining hotspots are identifiable and narrow enough to audit individually.

Not established:
- exact pinned-commit import closure;
- exact PyTorch/TorchAudio 2.11.0 runtime compatibility;
- exact wheel/native-library SBOM;
- full VITS forward/backward/optimizer run;
- Android export/runtime compatibility;
- training corpus, speaker consent or model-weight redistribution rights.

No package was installed, no virtual environment was created, no training was run, no Android code changed, and no APK build was triggered in this pass.

## Next gates

1. Fetch and hash the exact pinned source files and create a machine-readable import manifest; current web inspection is upstream `master`, not yet a verified substitute for the pinned release.
2. Implement and test a TorchAudio-based mel filterbank replacement against librosa's Slaney and HTK modes; verify the exact VITS defaults.
3. Audit the legacy Conformer Encoder closure, especially module-scope `VGG2L`, `nets_utils`, attention, embedding and convolution imports; preserve VITS's architecture.
4. Write the Torch-only alignment tests and math-replacement parity tests.
5. Trace the selected STFT/HiFi-GAN imports and remove or replace module-scope NumPy/SciPy/SoundFile/librosa/Numba dependencies.
4. Finish the WAV reader/collator test suite.
5. Resolve exact Torch/TorchAudio binary artifact licences and the Python 3.13 compatibility shim before installing anything.
6. Only then create an isolated environment and run a tiny synthetic/rights-cleared forward-backward training smoke test.


## Follow-up: exact mel-loss and text-encoder import paths (2026-12-21)

Public upstream source inspection gives a more precise dependency chain (these pages are current upstream branch, not a verified copy of the pinned release):

- `vits.py` imports `MelSpectrogramLoss` from `hifigan.loss`.
- `hifigan.loss` imports `LogMelFbank` from `tts.feats_extract.log_mel_fbank`.
- `LogMelFbank` imports `LogMel` and `Stft`.
- `layers.log_mel.LogMel` imports `librosa` at module scope and calls `librosa.filters.mel(...)` to build its matrix; it also imports legacy `make_pad_mask`.
- This means the mel-loss blocker is narrower than a broad librosa dependency: replace the mel-matrix construction with a tested TorchAudio equivalent and use a local Torch padding mask. Confirm exact `htk`, Slaney normalization, matrix transpose, log base and clamp behavior against the pinned code.

Text-encoder clarification:
- VITS `text_encoder.py` imports `Encoder` from `legacy/.../conformer/encoder.py` and `make_non_pad_mask` from `nets_utils`.
- The legacy `Encoder` imports `VGG2L` at module scope even though VITS config passes `input_layer=None`; it also imports `get_activation` from `nets_utils` and a set of attention, positional embedding, convolution and encoder-layer helpers.
- Do not confuse this with `espnet2.asr.encoder.conformer_encoder.ConformerEncoder`; that newer module has a broader, different dependency closure and is not the direct VITS text encoder import.
- A custom mask helper is easy; avoiding the eager `VGG2L` import likely requires either a small fork/lazy import upstream change or a minimal first-party implementation of the VITS-required legacy Conformer blocks. Preserve relative positional attention, macaron style and convolution module configuration.

This is a stronger and more actionable map, but still not a pinned-commit executable import trace. No package installation, environment creation, training, Android code change or APK build occurred.


## Exact pinned-source verification and mel parity experiment — 2026-12-21

### Exact source pin verified

The following raw source files were fetched successfully from ESPnet commit
`15aec4e0a7f64609f16198e93c31345346e4c06c` (the release-attested source pin):

- `espnet2/gan_tts/vits/vits.py`
- `espnet2/gan_tts/vits/generator.py`
- `espnet2/gan_tts/vits/text_encoder.py`
- `espnet2/gan_tts/hifigan/loss.py`
- `espnet2/tts/feats_extract/log_mel_fbank.py`
- `espnet2/layers/log_mel.py`
- `espnet2/layers/stft.py`
- `espnet2/legacy/nets/pytorch_backend/conformer/encoder.py`
- `espnet2/legacy/nets/pytorch_backend/conformer/encoder_layer.py`
- `espnet2/legacy/nets/pytorch_backend/conformer/convolution.py`
- `espnet2/legacy/nets/pytorch_backend/nets_utils.py`
- legacy transformer attention, embedding, layer_norm, multi_layer_conv,
  positionwise_feed_forward and repeat modules.

This closes the previous source-retrieval gap for these paths. It is still a
static source audit, not an executable import trace of the complete model.

### Confirmed mel-loss chain at the exact pin

`VITS` imports `MelSpectrogramLoss` from `hifigan/loss.py`.
That class constructs `LogMelFbank`, which constructs `Stft` and `LogMel`.
The pinned `layers/log_mel.py` imports `librosa` at module scope and builds:

```python
librosa.filters.mel(
    sr=fs, n_fft=n_fft, n_mels=n_mels,
    fmin=fmin, fmax=fmax, htk=htk
).T
```

It then multiplies magnitude features by the transposed matrix, clamps to
`1e-10`, and applies natural log, log2, log10, or a general logarithm base.
The mel matrix uses librosa's default Slaney normalization. The pinned
`Stft` also imports `make_pad_mask` from the broad legacy `nets_utils`
module. Thus one small Torch-only mask implementation can serve both the
LogMel and STFT paths; the replacement must preserve mask shapes, bool dtype,
device placement and length-dimension behavior used by these two call sites.

### TorchAudio parity experiment

A no-install local experiment compared the pinned librosa matrix construction
with:

```python
torchaudio.functional.melscale_fbanks(
    n_freqs=n_fft // 2 + 1,
    f_min=fmin,
    f_max=fmax,
    n_mels=n_mels,
    sample_rate=fs,
    norm="slaney",
    mel_scale="slaney" if not htk else "htk",
)
```

Six configurations were tested, including the VITS MelSpectrogramLoss defaults
(22,050 Hz, FFT 1,024, 80 bands, 0 Hz to Nyquist, Slaney scale), a non-default
80–7,600 Hz range, HTK mode, 16 kHz and 24 kHz configurations.

| Test | Maximum absolute matrix difference |
|---|---:|
| VITS defaults, 22.05 kHz / FFT 1024 / 80 mel | 7.27e-8 |
| 22.05 kHz / FFT 1024 / 80 mel / 80–7600 Hz | 8.38e-8 |
| 22.05 kHz / FFT 1024 / HTK | 7.45e-8 |
| 16 kHz / FFT 512 / 80 mel | 6.89e-8 |
| 16 kHz / FFT 1024 / 80–7600 Hz | 9.31e-8 |
| 24 kHz / FFT 1024 / 100 mel | 1.25e-7 |

For a random differentiable feature tensor using the VITS default matrix,
maximum absolute difference after matrix multiplication, clamp and log10 was
2.63e-6; absolute L1-loss difference was 2.98e-8; maximum absolute input
gradient difference was 3.32e-9.

**Environment limitation:** this experiment used the pre-existing local
PyTorch 2.10.0+cpu and TorchAudio 2.10.0+cpu environment with librosa 0.11.0.
It did not install or modify packages. It is not yet the required exact
PyTorch/TorchAudio 2.11.0 parity test, nor a full waveform/STFT gradient test.
The result is strong evidence that the matrix substitution is viable, not
permission to patch the training stack yet.

### Corrected text-encoder dependency finding

At the exact pin, VITS TextEncoder imports the legacy Conformer `Encoder`
and `make_non_pad_mask` from `nets_utils`. The legacy Encoder imports
`get_activation` from the same broad helper module and imports `VGG2L`
at module scope, but only constructs VGG2L when `input_layer == "vgg2l"`;
VITS passes `input_layer=None`. The fetched VGG2L module itself is Torch-only.
The legacy transformer embedding module imports `dim_1_layer_norm` from
`espnet2.asr.frontend.cnn`; that module's inspected imports are Torch and
the abstract Torch frontend only.

The practical narrow patch target is therefore smaller than replacing the
whole Conformer: remove the broad `nets_utils` import from the selected
Conformer/TextEncoder/STFT paths by supplying tested local implementations of
`get_activation`, `make_non_pad_mask` and `make_pad_mask`. Keep the legacy
Conformer math unchanged initially. Audit any additional imports reached by
the full selected module closure before deciding whether a first-party fork is
needed.

### Next tests

1. Port the matrix and log-mel parity test to the exact supported
   PyTorch/TorchAudio 2.11.0 combination once the artifact licence gate is
   cleared; include full random-waveform STFT-to-logmel forward and backward.
2. Add mask parity tests for all selected call patterns: `xs=None`,
   2D/3D reference tensors, `length_dim=1`, device placement, zero/full
   lengths and padded batch rows.
3. Verify VITS defaults at construction, including the loss's exact
   `fs/n_fft/hop_length/window/n_mels/fmin/fmax/htk/log_base` values.
4. Continue the pinned import closure through generator, posterior encoder,
   flow, duration predictor, HiFi-GAN generator/discriminators and device
   helpers; record all direct NumPy/Numba/SciPy/SoundFile/librosa imports.
5. Do not install dependencies, train, or change Android code until the
   source closure and exact binary-wheel/native-library licence review pass.


## Follow-up: VITS core import closure refinement and mask parity — 2026-12-21

### Exact pinned files inspected
Additional source files fetched from ESPnet release-attested commit `15aec4e0a7f64609f16198e93c31345346e4c06c`:
- VITS: `generator.py`, `flow.py`, `duration_predictor.py`, `posterior_encoder.py`, `residual_coupling.py`, `loss.py`, `transform.py`, `monotonic_align/__init__.py`.
- HiFi-GAN: `hifigan.py`, `residual_block.py`, `loss.py`, `__init__.py`.
- WaveNet: `wavenet.py`, `residual_block.py`, `__init__.py`.
- Helpers/base classes: `gan_tts/utils/get_random_segments.py`, `gan_tts/utils/__init__.py`, `gan_tts/abs_gan_tts.py`, `tts/abs_tts.py`, `torch_utils/initialize.py`, `torch_utils/device_funcs.py`.

### Refined dependency findings
- VITS generator, flow, duration predictor, posterior encoder, residual coupling, WaveNet blocks, HiFi-GAN residual blocks and random-segment helpers are Torch-only at their direct import level.
- `gan_tts/utils/get_random_segments.py` imports only Torch; it does not pull in dataset or audio-I/O packages.
- HiFi-GAN `hifigan.py` imports NumPy at module scope, but the inspected use is only `np.prod(upsample_scales)`; candidate replacement is `math.prod`.
- VITS `generator.py` likewise uses NumPy only for `np.prod(decoder_upsample_scales)`; candidate replacement is `math.prod`.
- VITS `transform.py` has a scalar NumPy softplus-inverse expression; candidate is stable `math.log(math.expm1(x))`, pending numeric edge-case parity tests.
- VITS monotonic alignment is the main remaining model-core NumPy/Numba dependency: it converts tensors to NumPy arrays and calls Numba dynamic programming. The previously tested pure-Python/Torch replacement remains a candidate; it has not been integrated into a VITS run.
- `torch_utils/device_funcs.py` imports NumPy at module scope for ndarray conversion branches. A narrow first-party training loop can avoid these generic conversion/gather helpers and pass Torch tensors directly.
- Broad legacy `nets_utils.py` imports NumPy at module scope. Selected VITS call sites need `make_pad_mask`, `make_non_pad_mask`, and Conformer `get_activation`. Replacing those selected helpers locally can avoid importing the broad module while preserving legacy Conformer blocks; do not remove the import until all call sites are covered by tests.
- `AbsGANTTS` -> `AbsTTS` and random-segment helpers inspected add only Python standard library and Torch imports.
- HiFi-GAN mel loss remains an active path through LogMelFbank/LogMel, so the librosa replacement is still required.

These are direct-source findings, not a complete runtime import trace. The exact selected Conformer dependencies and full VITS construction path still need a clean isolated import test once binary licence gates are resolved.

### Torch mask helper parity test
The exact pinned `nets_utils.py` traceable implementation was compared with a candidate first-party Torch-only helper for:
- lengths only;
- 2D reference tensor;
- 3D reference tensor with last-axis lengths;
- 3D reference tensor with `length_dim=1`;
- 3D reference tensor with `length_dim=2`;
- zero lengths, full lengths and padded rows.

Across 720 generated shape/length combinations, padding and non-padding masks were exactly equal in values and shape. Tests used the existing local PyTorch 2.10 CPU environment and did not install packages. This does not yet establish Torch 2.11, accelerator, tracing/ONNX or full Conformer compatibility.

### Current conclusion
The VITS neural core looks more amenable to a narrowly maintained Torch-only fork than the earlier broad dependency map suggested. The largest remaining core blocker is monotonic alignment; the largest active loss-path blocker is librosa, for which TorchAudio matrix parity evidence is already strong. Exact PyTorch/TorchAudio wheel and native-library licence review remains an independent unresolved gate. No dependencies were installed, no model was trained, no Android code changed, and no APK build was triggered.


### Scalar NumPy-to-math replacement check
The exact pinned VITS transform uses `np.log(np.exp(1 - min_derivative) - 1)` to compute a scalar constant. A no-install local comparison of that expression with `math.log(math.expm1(x))` over seven values of `x` from 0.9 through 0.9999999999 showed maximum absolute difference `2.22e-16` (double precision). This supports the scalar replacement for the tested range; it is not a full VITS flow test.


## Follow-up: compiled NumPy/Numba-free monotonic alignment candidate — 2026-12-21

### Finding
The exact pinned ESPnet VITS source contains an optional Cython implementation at
`espnet2/gan_tts/vits/monotonic_align/core.pyx`. Its current build script imports
NumPy only to obtain include directories; the Cython kernel itself uses typed
memoryviews and does not `cimport numpy`. The alternative Python module imports
NumPy and Numba eagerly even when the Cython implementation is present, so the
upstream package still has a NumPy/Numba import gate.

### Independent Torch-pointer Cython prototype
A separate minimal Cython kernel was prototyped from the monotonic-path recurrence.
It accepts raw data pointers from contiguous CPU Torch tensors (float32 scores,
int32 output and int32 length arrays), rather than NumPy arrays. The Python wrapper
can perform the same CPU conversion/length extraction using Torch and then move
the result back to the original device/dtype.

- Built a Cython 3.2.4 extension with setuptools and the system C compiler.
- Build used no NumPy headers or NumPy build include path.
- The extension imports and runs with NumPy imports deliberately blocked; a
  separate Python process imported Torch and the compiled extension, executed
  the kernel, and passed its output-shape/path-length smoke assertions.
- Compared against the exact upstream Numba recurrence on 900 randomized
  batched cases across float16, float32 and float64 input tensors, including
  tie-rich inputs and values below -1e9. Every output matched exactly.
- A zero-length padded batch case returned an all-zero path.
- The Cython kernel uses negative infinity (matching the Numba reference),
  rather than the upstream Cython file's finite -1e9 sentinel.

### CPU microbenchmark (local environment only)
Python 3.13.5, PyTorch 2.10.0+cpu, one batch, warm runs, includes wrapper
conversion/allocation. Approximate mean milliseconds per call:

| Shape (T_feats x T_text) | Torch-pointer Cython | Numba reference | Pure-Python list DP |
|---|---:|---:|---:|
| 200 x 40 | 0.039 ms | 0.114 ms | 2.045 ms |
| 500 x 100 | 0.123 ms | 0.202 ms | 12.185 ms |
| 1000 x 150 | 0.457 ms | 0.389 ms | 50.283 ms |
| 1500 x 200 | 0.514 ms | 0.563 ms | 86.727 ms |

These are small CPU microbenchmarks, not full-batch training or GPU results.
Cython and Numba were broadly comparable; pure Python was substantially slower.
No OpenMP was enabled, so this prototype is serial across batch items.

### Licensing/build assessment
Cython is Apache-2.0 according to its official project license. Its official FAQ
states generated C output can be used and licensed by the user. The prototype's
kernel is independently written; it does not copy the upstream Cython file.
The build-time Cython dependency is therefore a candidate compatible with the
project's Apache/MIT/BSD-only policy, subject to pinning and artifact/notices
review. Setuptools, compiler toolchain and platform-specific build outputs still
need inclusion in the training build SBOM.

### Decision
This is now the preferred monotonic-alignment candidate over pure Python and
over retaining Numba. It removes NumPy from the alignment kernel's runtime
interface and avoids Numba/llvmlite. It is not integrated into ESPnet or a
training harness yet. Next validation: Windows/MSVC and Linux build reproducibility,
pointer-wrapper input validation, multi-batch stress, and exact Torch 2.11
compatibility. No dependency was installed, no training was run, no Android
code changed, and no APK build was triggered.


### Reproducible research package and cross-platform CI — 2026-12-21

The independent pointer kernel and Torch wrapper are now committed under
`research/vits_alignment/` (kept separate from the Android app and not imported
by production code). The package contains:
- Cython source for the CPU recurrence;
- a Torch wrapper that converts score/mask tensors to contiguous CPU buffers,
  calls the extension by data pointer, then restores original device/dtype;
- a build script and pinned build-only requirements;
- standard-library tests using `ctypes`, without importing Torch or NumPy.

GitHub Actions run `50708575061` passed on both:
- Windows Server runner, Python 3.13: compile and all tests passed.
- Ubuntu runner, Python 3.13: compile and all tests passed.

The test suite covers randomized batched exact recurrence parity, tie-rich
scores, zero-length padded rows, extreme negative values and monotonic-path
invariants. The local Torch wrapper was also smoke-tested with NumPy imports
blocked. The research workflow is separate from the Android APK build.

This raises confidence in the alignment solution substantially, but does not
prove CUDA execution (the kernel intentionally runs on CPU), integration with
the full ESPnet VITS forward/backward path, or the exact PyTorch 2.11 runtime.
Windows/Linux extension build compatibility is now verified for the tested
Python 3.13 toolchain. The candidate remains experimental until the full model
and build-SBOM gates pass.


## Follow-up: full waveform STFT-to-logmel forward/backward parity — 2026-12-21

The earlier matrix-only test was extended through a complete random-waveform
STFT -> magnitude -> mel projection -> clamp -> log10 path. The STFT settings
match the pinned ESPnet implementation (Torch Hann window, centered
`torch.stft`, unnormalized, one-sided). Only the mel matrix implementation
differs: librosa reference versus TorchAudio Slaney/HTK candidate.

| Configuration | Max log-mel feature difference | Absolute loss difference | Max waveform-gradient difference |
|---|---:|---:|---:|
| 22.05 kHz, FFT 1024, hop 256, 80 mel, Slaney / VITS defaults | 2.65e-6 | 0 | 5.46e-11 |
| 16 kHz, FFT 512, hop 160, 80 mel, Slaney | 7.51e-6 | 0 | 1.63e-9 |
| 16 kHz, FFT 1024, hop 256, 80 mel, 80–7600 Hz, Slaney | 1.84e-6 | 3.73e-9 | 4.66e-10 |
| 22.05 kHz, FFT 1024, hop 256, 80 mel, HTK | 2.44e-6 | 7.45e-9 | 6.00e-10 |
| 24 kHz, FFT 1024, hop 256, 100 mel, 20–12000 Hz, Slaney | 6.20e-6 | 0 | 4.87e-10 |

Environment: existing Python 3.13.5, PyTorch/TorchAudio 2.10.0 CPU, librosa
0.11.0. No package installation. All tests used random waveform tensors and
differentiable loss; the mel filterbank replacement produced extremely small
loss/gradient differences in these configurations.

This closes the earlier gap between matrix-only and full-waveform feature
testing for the local 2.10 environment. It still does not prove the exact
supported PyTorch/TorchAudio 2.11.0 combination, variable-length batch padding
parity, mixed precision training, or end-to-end VITS GAN loss behavior.


## Follow-up: remove eager torch-complex/NumPy from the VITS STFT path — 2026-12-21

### Exact import-chain finding
The pinned `espnet2/layers/stft.py` imports `to_complex` from
`espnet2.enh.layers.complex_utils`. That module eagerly imports
`torch_complex.functional` and `torch_complex.tensor.ComplexTensor`.
The package's `tensor.py` imports NumPy at module scope; the PyPI 0.4.4
package metadata also lists NumPy and Packaging as dependencies. Thus the
VITS STFT path can pull NumPy in through a compatibility layer even though
the selected VITS loss path uses Torch's native complex tensors.

### Narrow replacement candidate
For the VITS-selected STFT path, `Stft.forward` returns a real/imaginary
Torch tensor whose last dimension has size 2. `Stft.inverse` only calls
`to_complex` before `torch.istft`. A local implementation can preserve
the tensor path with:
- pass through an already-native complex Torch tensor;
- otherwise use `torch.view_as_complex(real_imag_tensor)`.

The current `complex_utils.to_complex` already uses exactly
`torch.view_as_complex` for ordinary Torch tensor input. A random waveform
round-trip test using the pinned STFT parameters confirmed the local native
complex path and the old tensor branch produce exactly identical inverse
waveforms (max difference 0); reconstruction error was 7.15e-7. This does
not preserve the legacy custom ComplexTensor object API, but the VITS STFT
forward/inverse tensor path does not require that class.

### Narrow force_gatherable replacement
Pinned `vits.py` imports `force_gatherable` from
`torch_utils/device_funcs.py`. That broad module imports NumPy at module
scope, but VITS uses `force_gatherable` only at two return sites to process
the loss, stats and batch-size tuple. A small Torch/Python-only recursive
helper covering tensors, scalar float/int, None, dict, tuple/list/set can
handle this selected contract without importing the broad module or its
NumPy ndarray branch. A local nested-structure smoke test passed. Full
forward-return parity remains to be tested when the patched VITS harness is
assembled.

### Dependency decision
These findings support removing `torch_complex` and the broad
`device_funcs` module from the selected VITS import closure, rather than
adding more dependencies. They are proposed clean-room compatibility
patches only; no upstream source has been modified or integrated yet.


## Follow-up: Torch-only mel matrix and selected Conformer closure — 2026-12-21

### Remove Torchaudio as a training dependency too
The TorchAudio mel-bank formula was reimplemented independently in
`research/vits_alignment/vits_alignment/mel_filterbank.py` using only Python
`math` and PyTorch tensor operations. The implementation supports Slaney and
HTK mel scales with Slaney area normalization, and does not import librosa or
torchaudio.

Across the same six configurations previously tested, the new matrix was
bit-for-bit identical to TorchAudio's matrix (max difference 0.0). Against
librosa, max matrix differences ranged from 6.89e-8 to 1.25e-7. This means
the earlier full-waveform STFT/logmel loss and gradient parity results transfer
to the new matrix at the matrix level; a direct full-waveform test through the
committed function is still a separate final check. Avoiding torchaudio removes
another package and its binary-wheel/native-library review from the proposed
training closure.

### Exact selected legacy Conformer closure
Additional pinned files were inspected at ESPnet commit
`15aec4e0a7f64609f16198e93c31345346e4c06c`:
- transformer subsampling, attention, embedding, positionwise feed-forward,
  layer norm, repeat and multi-layer convolution;
- legacy Conformer encoder, encoder layer and convolution;
- transducer VGG2L;
- ASR frontend CNN used by transformer embedding.

All these selected modules have Torch/Python-only direct imports. The only
selected legacy `nets_utils` dependency in this Conformer closure is
`get_activation`; VITS TextEncoder additionally needs `make_non_pad_mask`,
and STFT/LogMel need `make_pad_mask`. The Conformer also eagerly imports
VGG2L, but VITS passes `input_layer=None`; VGG2L itself is Torch-only.

### First-party helper prototype
Added `research/vits_alignment/vits_alignment/torch_compat.py` with
Torch/Python-only implementations for:
- selected `make_pad_mask` / `make_non_pad_mask` call patterns;
- Conformer activation mapping including the exact Swish formula;
- the selected `force_gatherable` return-structure conversion.

Local helper parity covered 144 generated shape/dimension combinations,
including 2D, 3D and 4D reference tensors, plus lengths-only masks. The
nested loss/stats/batch-size structure smoke test passed. These helpers are
research candidates; full patched ESPnet VITS import and forward tests remain
open.


## Follow-up: exact PyTorch 2.11.0 source metadata correction — 2026-12-21

The release-tagged PyTorch `v2.11.0` source was inspected directly, rather than
using current `main` metadata:
- `pyproject.toml` declares the package license text as BSD-3-Clause.
- `setup.py` runtime requirements are `filelock`, `typing-extensions>=4.10.0`,
  `setuptools<82`, `sympy>=1.13.3`, `networkx>=2.5.1`, `jinja2` and
  `fsspec>=0.8.5`.
- `requirements.txt` additionally lists `optree>=0.13.0`; the release
  `pyproject.toml` exposes optree as an optional extra.
- Build-system requirements include CMake, Ninja, NumPy, Packaging, PyYAML,
  Requests, Six and typing-extensions.
- The source build exposes `USE_NUMPY=0`, `USE_CUDA=0` and
  `USE_MKLDNN=0` switches, among others. This makes a reduced CPU build worth
  evaluating if the binary-wheel closure fails the policy.

Important correction: a newer PyTorch `main` branch declares a composite SPDX
license expression that is not the release-tagged v2.11.0 metadata. Do not
apply that newer metadata to 2.11.0. Conversely, the BSD-3-Clause package
metadata alone is not a complete binary SBOM: bundled native libraries,
compiler runtimes and the exact CPU/CUDA wheel contents still need inspection.
No PyTorch 2.11 package was installed and no build was started.


## Follow-up: selected VITS helper call sites and PyTorch 2.11 wheel gate — 2026-12-21

### Exact helper call sites checked at the ESPnet release pin

The following call sites were fetched from ESPnet commit `15aec4e0a7f64609f16198e93c31345346e4c06c`:

- `VITS TextEncoder` calls `make_non_pad_mask(x_lengths)`, then moves the result to the text tensor's device and dtype.
- `VITS PosteriorEncoder` calls `make_non_pad_mask(x_lengths)`, unsqueezes it, and moves it to the feature tensor's device/dtype.
- `Stft.forward` calls `make_pad_mask(olens, output, 1)` to zero padded STFT frames.
- `VITS.forward_generator` and `VITS.forward_discriminator` call `force_gatherable((loss, stats, batch_size), loss.device)`. The narrow custom training loop must keep these structures to Torch tensors and Python scalar values; it must not pass NumPy arrays.
- The pinned legacy Conformer `get_activation` maps `hardtanh`, `tanh`, `relu`, `selu` and `swish`. The custom helper's Swish formula is `x * sigmoid(x)`, matching the expected activation formula.

The research helper `torch_compat.py` was updated to add the pinned `make_pad_mask` edge behavior needed by this import subset: reject `length_dim=0`, support explicit `maxlen`, reject simultaneous `xs` and `maxlen`, and validate the reference batch dimension. Additional local Torch tests were added for those cases. These tests have **not yet been executed** in the current checkpoint; the normal research CI only compiles this module and runs the Cython kernel suite, not the optional PyTorch test file.

### PyTorch 2.11 binary-selection gate

Official PyTorch release notes state that starting with 2.11, the default PyPI Linux `pip install torch` wheel uses CUDA 13.0. Official installation instructions separately list a CPU-only wheel index. CUDA 13.0 and cuDNN are distributed under NVIDIA SDK/software licence agreements, not the project's MIT/Apache/BSD allowlist.

**Decision:** do not use the default Linux PyPI wheel or any CUDA/cuDNN wheel in the strict-policy training environment. The CPU-only wheel is the only current binary candidate worth examining next, but it is **not approved** until its exact artifact contents, bundled native libraries, notices and runtime dependency closure are inventoried. The PyTorch source/package BSD-3-Clause metadata alone is not a wheel-level SBOM.

Sources:
- PyTorch 2.11 release notes: https://github.com/pytorch/pytorch/releases
- Official previous-version installation matrix (includes CPU-only 2.11 wheels): https://pytorch.org/get-started/previous-versions/
- NVIDIA CUDA 13.1 SDK EULA: https://docs.nvidia.com/cuda/archive/13.1.1/eula/index.html
- NVIDIA cuDNN EULA: https://docs.nvidia.com/cudnn/latest/reference/eula/

No package was installed, no environment was created, no training was run, and no Android code or APK was changed in this follow-up.


## Follow-up: first-party Torch-only VITS log-mel frontend — 2026-12-21

### Implementation

Added `research/vits_alignment/vits_alignment/vits_mel.py` with a narrow `LogMelFbank` replacement for the mono batched-waveform call pattern used by VITS. It composes the Torch-only `mel_filterbank.py` with `torch.stft`, real/imag magnitude calculation, log-mel projection, and frame masking. The STFT length-aware reflection padding follows the selected behavior in the pinned ESPnet `Stft.forward` path.

A future minimal ESPnet fork can change only the `LogMelFbank` import in `espnet2/gan_tts/hifigan/loss.py` to this class. That lets the original adversarial/feature-match loss implementations remain in place while removing the eager chain `LogMelFbank -> Stft -> torch_complex / broad nets_utils` and `LogMel -> librosa`. The replacement is deliberately mono-only; that is the VITS waveform path being audited, not a general-purpose ESPnet frontend replacement.

### Local parity experiment

Using the existing local Python 3.13.5 / PyTorch 2.10.0 CPU / librosa 0.11 environment, the first-party implementation was compared against an independently constructed reference using librosa's mel matrix and the pinned length-aware STFT padding behavior:

| Configuration | Max log-mel feature difference | Max input-gradient difference |
|---|---:|---:|
| 22,050 Hz / FFT 1024 / hop 256 / 80 mel / Slaney | 1.76e-6 | 7.23e-11 |
| 16,000 Hz / FFT 512 / hop 160 / 80 mel / Slaney | 5.30e-6 | 1.13e-10 |
| 22,050 Hz / FFT 1024 / hop 256 / 80 mel / HTK | 3.14e-6 | 1.04e-10 |
| 24,000 Hz / FFT 1024 / hop 256 / 100 mel / 20–12,000 Hz | 4.65e-6 | 9.73e-11 |

Feature lengths matched exactly in all four configurations. This is a local prototype experiment on Torch 2.10 CPU, not the pinned Torch 2.11 runtime. A repeatable manual parity test was added at `manual_tests/test_vits_mel.py`; it is not part of the dependency-light Cython CI because that CI intentionally does not install PyTorch or librosa.

### Current boundary

- The new frontend and parity test are committed; CI syntax-checks the frontend.
- The manual PyTorch/librosa test has not yet been run from the committed repository checkout.
- The custom VITS import patch has not yet been applied to an ESPnet fork.
- No full VITS constructor, forward/backward, optimizer step, dataset reader, or training run has been executed.
- PyTorch 2.11 CPU wheel artifact SBOM remains open; no package was installed.
- No Android code or APK was changed.


### Exact CPU wheel availability and bundled-notice mechanism

The official PyTorch wheel index lists Python 3.13 CPU artifacts for both Windows x64 (`torch-2.11.0+cpu-cp313-cp313-win_amd64.whl`) and Linux x86_64 (`torch-2.11.0+cpu-cp313-cp313-manylinux_2_28_x86_64.whl`). This confirms a CPU-only wheel exists for the Windows workstation path described in the historical brief as well as Linux. The wheel itself has not been downloaded.

The exact PyTorch `v2.11.0` `setup.py` defines a wheel-build step that concatenates the main `LICENSE` with `third_party/LICENSES_BUNDLED.txt`, generating a combined wheel `LICENSE.txt` from the populated third-party source tree. The checked-in release-tagged `third_party/LICENSES_BUNDLED.txt` currently lists only miniz-3.0.2 (MIT), which is not sufficient evidence for the final wheel because the wheel build regenerates the bundle. Therefore the next artifact gate must inspect the actual CPU wheel's generated licence bundle, `RECORD`, binary libraries and transitive Python requirements, then calculate and pin the exact SHA256 locally. A source-tree licence file or PyTorch's BSD-3-Clause package metadata cannot substitute for that artifact inspection.

Official wheel index: https://download.pytorch.org/whl/torch/


### Research CI checkpoint

- Research workflow run #12 (`50710209784`) passed on Ubuntu and Windows after adding the Torch-only log-mel frontend.
- Research workflow run #13 (`50710309337`) passed on Ubuntu and Windows after adding syntax checks for both optional parity test files.
- These CI runs compile the Cython extension, run the alignment-kernel unit tests and syntax-check the Torch modules/manual tests. They do not import PyTorch/librosa or execute the optional numerical parity tests.


## Follow-up: reproducible ESPnet narrow-import patch set — 2026-12-21

Added `research/vits_alignment/apply_espnet_narrow_patches.py`. It targets only ESPnet commit `15aec4e0a7f64609f16198e93c31345346e4c06c`, refuses any other checkout, validates every expected source snippet exactly once before writing any file, and defaults to a dry-run. With `--apply`, it changes nine pinned files:

- HiFi-GAN loss: use the first-party Torch-only `vits_mel.LogMelFbank`.
- VITS TextEncoder, PosteriorEncoder and Generator: use the narrow `torch_compat.make_non_pad_mask`.
- VITS model: use `torch_compat.force_gatherable`.
- Legacy Conformer encoder: use `torch_compat.get_activation`.
- VITS Generator: replace its only NumPy use (`np.prod`) with `math.prod`, and route delayed monotonic alignment to the Cython-backed `vits_alignment.maximum_path`.
- HiFi-GAN generator: replace its only NumPy use (`np.prod`) with `math.prod`.
- VITS spline transform: replace its scalar NumPy logarithm with `math.log(math.expm1(...))`.

The selected import audit also checked VGG2L and the VITS WaveNet/flow/duration modules: their inspected direct imports are Torch/Python-only. This is still a narrow source patch proposal, not proof that every transitive import has been eliminated. The script and its synthetic source-replacement tests were added to the cross-platform research CI; the current workflow run is pending at this checkpoint. No ESPnet checkout has been patched, no packages installed, and no model trained.


### Reproducible patch-helper test result

Research workflow run #15 (`50710510652`) passed on Ubuntu and Windows. It compiled the Cython extension, syntax-checked the patch helper and optional parity tests, and ran the synthetic patch-preparation unit tests. The tests validate that all eight source files have exactly one expected replacement and that a mismatch aborts before any writes. This validates patch preparation only; the script has not been applied to an actual ESPnet checkout.

## Follow-up: complete first-party helper import traversal and cross-platform audit — 2026-12-21

### FlashAttention optional dependency removed

The exact pinned Conformer attention module attempted to import optional `flash_attn` at module scope even when VITS uses the default PyTorch attention path. The pinned patch set now removes that eager import and leaves the optional function handles unset. If a future config explicitly requests FlashAttention, the existing guarded fallback path returns to standard attention. This keeps FlashAttention out of the VITS training dependency closure.

The pinned patch script now validates and applies nine source-file edits, including this attention change. It refuses a different ESPnet commit and validates every expected source fragment before writing.

### Full selected Python import closure

The AST scanner was corrected to follow absolute imports, package-relative imports and the first-party `vits_alignment` helper package. On the exact ESPnet release pin, it traversed 38 Python modules starting from `espnet2.gan_tts.vits.vits`, including:
- VITS model, generator, flow, posterior/text encoders and duration predictor;
- HiFi-GAN loss/generator/residual blocks;
- Conformer, transformer attention/subsampling and VGG2L;
- first-party `torch_compat`, `maximum_path`, `vits_mel` and `mel_filterbank` helpers.

Result: **zero forbidden imports** and zero unresolved ESPnet imports. The external roots were Python standard-library modules, `torch`, `typeguard`, and the first-party helper package. `flash_attn`, NumPy, librosa, torchaudio, SoundFile, omniio, Numba, torch_complex, ESPnet model-zoo, tqdm, and eSpeak/G2P were not in the traversed closure.

Scope caveat: this is an AST-based static import audit, not an executed Python import. Dynamic imports are not covered, and the compiled Cython extension is not traversed as Python source. The Cython extension is separately built and tested on Windows and Ubuntu.

### Latest combined CI

Research workflow run #49 (`50712520005`) passed all five jobs:
- Ubuntu Cython compile, syntax checks and alignment tests;
- Windows Cython compile, syntax checks and alignment tests;
- exact ESPnet source checkout, nine-file patch application, 38-module import closure and syntax compilation;
- Linux PyTorch CPU wheel artifact inspection;
- Windows PyTorch CPU wheel artifact inspection.

See `docs/PYTORCH_CPU_WHEEL_AUDIT_2026-12-21.md` for the wheel decision. Neither wheel is approved under the current licence policy.

No PyTorch package was installed, no VITS model constructor/forward/backward or training step was run, and no Android app code or APK was changed.

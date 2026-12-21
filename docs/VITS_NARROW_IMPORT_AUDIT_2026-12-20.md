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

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
2. **HiFi-GAN mel loss:** the VITS wrapper imports `MelSpectrogramLoss` from the HiFi-GAN loss module. The mel-filter implementation must be inspected at the pinned commit and tested against the current Torchaudio Slaney-filterbank candidate. Do not assume that replacing ESPnet's separate LogMel layer alone clears this import.
3. **Conformer encoder:** VITS text encoder uses ESPnet's Conformer encoder, which imports legacy transformer/conformer helpers including the broad `nets_utils` module. That helper has module-level NumPy usage even though VITS primarily needs Torch mask/activation helpers. Prefer a small project-authored helper subset or lazy import changes; preserve the upstream math and test against reference outputs.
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

1. Fetch and hash the exact pinned source files and create a machine-readable import manifest.
2. Write the Torch-only alignment tests and math-replacement parity tests.
3. Trace the selected Conformer/STFT/HiFi-GAN imports and remove or replace module-scope NumPy/librosa/SoundFile/Numba dependencies.
4. Finish the WAV reader/collator test suite.
5. Resolve exact Torch/TorchAudio binary artifact licences and the Python 3.13 compatibility shim before installing anything.
6. Only then create an isolated environment and run a tiny synthetic/rights-cleared forward-backward training smoke test.

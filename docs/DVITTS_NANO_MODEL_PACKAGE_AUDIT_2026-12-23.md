# DviTTS-Nano model package audit — 2026-12-23

## Candidate package

- Official release: https://github.com/codeprakhar25/dvitts-nano/releases/tag/v1.0
- Model package: `dvitts-nano-v1.0.zip`, exact size 350,921,787 bytes.
- Model package SHA-256: `ccda7ff6ca30968f5b85705cafae59b9aab71c9cd7b577b19d5545d35113d59f`.
- Model card: https://huggingface.co/prakharkhatri/dvitts-nano
- Upstream Android source is pinned separately at `b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087`.
- Release tag v1.0 resolves to commit `32081fbe6e92f442d05e6d6d910fdaebeb943fde`; comparing it to the Android source pin shows one commit ahead, with only README.md changed.

## Automated package integrity result

**PASS — GitHub Actions run 51271109561.**

- Archive entries: 35.
- Manifest entries checked: 32.
- Missing required files: 0.
- MD5 mismatches: 0.
- Unsafe ZIP paths: 0.
- Config identifies DviTTS-Nano v1.0, 24 kHz output, and the required ONNX graphs.
- Package contains 18 preset voice embedding files and `voices/index.json`.
- Evidence: https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/runs/51271109561
- Evidence artifact: `dvitts-nano-model-package-audit`.

This verifies package integrity against the publisher-provided manifest; it is not an independent proof of model quality or legal provenance.

## Licence and attribution inventory

- Package `LICENSE`: Apache License 2.0.
- `THIRD_PARTY_LICENSES` includes MIT notices for AudioSeal watermark graphs, Silero VAD, and AI4Bharat `indic-numtowords` data.
- `voices/index.json` records all 18 preset voices and identifies source datasets as LibriTTS-R, Rasa, or IndicVoices-R, marked CC BY 4.0. It includes voice labels, language, gender, source, and source clip IDs.
- The model card separately identifies training corpora under CC BY 4.0 and the Python frontend's `num2words` dependency as LGPL-2.1.
- The model ZIP contains Python frontend/reference files, but the Android Kotlin library's resolved runtime graph does not include Python `num2words`. Do not execute or package the Python frontend as an Android dependency.
- The model card and voice index provide attribution starting points. Before public distribution, preserve the required dataset/voice attribution, Apache-2.0 notices, MIT notices, and watermark disclosure. The exact underlying dataset terms still need a final provenance check.

## ONNX Runtime and ABI caveat

The built demo APK contains ONNX Runtime native libraries only under `lib/arm64-v8a/`. ELF inspection shows the runtime library dynamically depends on Android system libraries, but this does not reveal all statically linked components. The complete native SBOM and MPL-2.0 source-availability mapping remain open. Do not treat the runtime as production-cleared.

## Remaining approval gates

- Complete ONNX Runtime native-binary component/SBOM and MPL-2.0 source-availability review for the exact ABI files.
- Test the actual model on the target Android phone: Hindi and English synthesis, audio quality, memory, first-audio latency, real-time factor, and repeatability.
- Confirm device compatibility and decide whether 32-bit ABIs are required.
- Keep DviTTS-Nano out of the production app until both technical and licence gates are cleared.

This is an engineering diligence record, not legal advice.

# DviTTS-Nano model package audit — 2026-12-23

## Candidate package

- Official release: https://github.com/codeprakhar25/dvitts-nano/releases/tag/v1.0
- Model package: `dvitts-nano-v1.0.zip` (release asset reported as 350,921,787 bytes)
- Model card: https://huggingface.co/prakharkhatri/dvitts-nano
- Upstream Android source is pinned separately at `b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087`.
- Release tag v1.0 resolves to commit `32081fbe6e92f442d05e6d6d910fdaebeb943fde`; comparing it to the Android source pin shows one commit ahead, with only README.md changed.

## Publicly disclosed licence/provenance facts

The model card declares the DviTTS-Nano package Apache-2.0. It identifies Fun-CosyVoice3-0.5B-2512 and Qwen2 tokenizer as the base/tokenizer family, AudioSeal (MIT) as watermark, Silero VAD (MIT), and indic-numtowords (MIT). It separately discloses training corpora and preset speakers under CC BY 4.0 and identifies the Python text frontend's `num2words` as LGPL-2.1.

The Android release source uses a Kotlin frontend; the built Android library runtime dependency graph did not resolve the Python `num2words` package. Do not include the Python frontend in the Android app.

The model card says preset speakers are credited in `voices/index.json`, that their recordings are from public datasets, and that the outputs carry an AudioSeal watermark by default. The attribution requirements and exact package contents still need to be verified from the downloaded archive and its bundled notices.

## Automated package checks

The accompanying workflow downloads the exact v1.0 release asset, records its SHA-256, rejects unsafe ZIP paths, reads `manifest.json`, checks every required file against its declared MD5, extracts `config.json`, and records all licence/notice filenames and archive paths. It uploads the evidence report without redistributing the 350 MB model package.

Workflow: https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/workflows/dvitts-nano-model-package-audit.yml

## Remaining approval gates

- Review the generated archive inventory and every file under `THIRD_PARTY_LICENSES`.
- Verify the exact model weights, tokenizer, preset voice files, and attribution records against the model card and underlying upstream licences.
- Confirm the ONNX Runtime native-binary component/SBOM and applicable MPL-2.0 source-availability obligations for the exact ABI files we intend to ship.
- Run Hindi and English synthesis on the target Android phone and measure memory, first-audio latency, real-time factor, and output quality.
- Keep DviTTS-Nano out of the production app until the technical and licence gates are both cleared.

This is an engineering diligence record, not legal advice.

# DviTTS-Nano model package audit — 2026-12-23

## Candidate package

- Official release: https://github.com/codeprakhar25/dvitts-nano/releases/tag/v1.0
- Model package: `dvitts-nano-v1.0.zip`, exact size 350,921,787 bytes.
- Model package SHA-256: `ccda7ff6ca30968f5b85705cafae59b9aab71c9cd7b577b19d5545d35113d59f`.
- Model card: https://huggingface.co/prakharkhatri/dvitts-nano
- Upstream Android source is pinned separately at `b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087`.
- Release tag v1.0 resolves to commit `32081fbe6e92f442d05e6d6d910fdaebeb943fde`; comparing it to the Android source pin shows one commit ahead, with only README.md changed.

## Automated package integrity result

**PASS — latest model package audit workflow run 51271217240.**

- Archive entries: 35.
- Manifest entries checked: 32.
- Missing required files: 0.
- MD5 mismatches: 0.
- Unsafe ZIP paths: 0.
- Config identifies DviTTS-Nano v1.0, 24 kHz output, and the required ONNX graphs.
- Package contains 18 preset voice embedding files and `voices/index.json`.
- Evidence: https://github.com/edxelite-pixel/ai-voice-motion-studio/actions/runs/51271217240

This verifies package integrity against the publisher-provided manifest; it is not an independent proof of model quality or legal provenance.

## Licence and attribution inventory

- Package `LICENSE`: Apache License 2.0.
- `THIRD_PARTY_LICENSES` includes MIT notices for AudioSeal watermark graphs, Silero VAD, and AI4Bharat `indic-numtowords` data.
- `voices/index.json` records all 18 preset voices and identifies source datasets as LibriTTS-R, Rasa, or IndicVoices-R, marked CC BY 4.0. It includes voice labels, language, gender, source, and source clip IDs.
- The upstream README says displayed voice names (e.g. Ananya, Emma) are labels, not speakers' names; it expressly prohibits using preset voices to imitate source speakers or imply that generated speech is spoken by them. AudioSeal watermark is enabled by default.
- A project attribution checklist and proposed in-app credit wording is recorded in `docs/DVITTS_NANO_PRESET_VOICE_ATTRIBUTION.md`.
- The model card separately identifies training corpora under CC BY 4.0 and the Python frontend's `num2words` dependency as LGPL-2.1.
- The model ZIP contains Python frontend/reference files, but the Android Kotlin library's resolved runtime graph does not include Python `num2words`. Do not execute or package the Python frontend as an Android dependency.
- Before public distribution, preserve dataset/voice attribution, Apache-2.0 notices, MIT notices, and watermark disclosure. Dataset-specific creator attribution and the legal status of trained weights/voice embeddings still need asset-level review.

## ONNX Runtime and ABI caveat

- The Android runtime dependency graph resolves `com.microsoft.onnxruntime:onnxruntime-android:1.32.0`.
- Maven Central's published POM declares the ONNX Runtime Android artifact under MIT. This is the primary project licence declaration, not a complete inventory of all code statically included in its native binaries.
- The upstream ONNX Runtime `rel-1.32.0` source tree includes a `ThirdPartyNotices.txt` that lists many third-party components, including Eigen under MPL-2.0, as well as components under permissive licences. This notice is for the source distribution/build ecosystem; it does not by itself prove that every listed component is present in the exact Android arm64 binary.
- The built demo APK contains ONNX Runtime native libraries only under `lib/arm64-v8a/`. ELF inspection shows dynamic dependencies on Android system libraries, but cannot identify every statically linked component.
- **Open question:** determine which third-party components from the ONNX Runtime v1.32.0 notice are compiled into the exact `libonnxruntime.so` and `libonnxruntime4j_jni.so` shipped in the AAR/APK. In particular, do not assume Eigen/MPL-2.0 is present or absent until the Android build configuration, link map/build metadata, or maintainer-provided SBOM confirms it.
- If MPL-covered Eigen source is included in the distributed binary, map the exact covered source files and applicable notices/source-availability obligations. Do not publish a blanket claim that the whole application must be open-sourced; MPL is file-level, subject to the actual covered files and distribution facts.
- Do not treat ONNX Runtime as production-cleared until this exact-binary mapping and notice bundle are complete.

## Remaining approval gates

- Complete ONNX Runtime native-binary component/SBOM and MPL-2.0 source-availability review for the exact arm64 files.
- Verify dataset-specific creator attribution and the legal status/redistribution terms of trained model weights and individual voice embeddings.
- Test the actual model on the target Android phone: Hindi and English synthesis, audio quality, memory, first-audio latency, real-time factor, and repeatability. The user has now reported both voices sound clear and supplied a successful phone benchmark; retain that as device-reported evidence, not a universal device guarantee.
- Confirm device compatibility and decide whether 32-bit ABIs are required.
- Keep DviTTS-Nano out of the production app until both technical and licence gates are cleared.

This is an engineering diligence record, not legal advice.

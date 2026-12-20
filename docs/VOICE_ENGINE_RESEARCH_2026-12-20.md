# Neural TTS and My Voice research update

Reviewed: 2026-12-20

## Product requirements retained

- Offline operation; no paid API, hosted inference, subscription, or per-generation fee.
- Hindi and English neural TTS.
- MIT / Apache-2.0 / BSD-only shipped code and assets.
- Model weights, training data, speaker/voice assets, text frontend, tokenizer, codecs, and transitive dependencies must each pass the same provenance and redistribution review.
- My Voice must require ownership or explicit permission, keep recordings/models local by default, and support explicit deletion/export.
- Do not add a production UI or runtime dependency until the engine path passes the technical and licence gates.

## New findings

### VoxCPM2 — strongest shared research candidate, still blocked

Official upstream repository: https://github.com/OpenBMB/VoxCPM

- Upstream now documents Hindi and English among 30 supported languages, Apache-2.0 code and weights, reference-audio cloning, and LoRA/full fine-tuning.
- Upstream documents an on-device C++ route through llama.cpp-omni using GGUF weights. Its published example reports RTF about 1.76 on Apple M4 Pro with Q8_0. This is not an Android benchmark; Android NDK build, ABI packaging, RAM, thermal behaviour, latency and audio quality are unverified.
- The model is 2B parameters; upstream reports roughly 8 GB VRAM for its normal GPU path. This is not a realistic default assumption for ordinary Android phones.
- Fine-tuning guide says adaptation can start from about 5–10 minutes of audio. This is a training workflow, not proof that the resulting LoRA can be trained on a phone or that Android can load/swap it efficiently.
- The upstream licence covers code and weights, but the training corpus provenance remains undisclosed. The prior review found the maintainers declined to disclose exact dataset details (VoxCPM issue #238). Therefore the model still fails this project's provenance gate.
- The referenced `tc-mb/llama.cpp-omni` repository declares MIT, but its README describes Windows/Linux/macOS desktop deployment and does not document an Android NDK build. Its README is primarily about MiniCPM-o 4.5; the VoxCPM2 integration is linked as an ecosystem path, not proof of Android compatibility. Treat the engine as a desktop/edge research route until its exact VoxCPM2 code path and Android build are verified.\n- A saved local reference-audio profile could provide a simpler My Voice UX than per-user fine-tuning: record/import a permitted voice sample, retain its transcript and reuse it as the reference for synthesis. This is still dependent on a cleared base model/runtime and does not mean the user trained a new model.
- Decision: research only; do not bundle weights or integrate the engine yet.

### Maya 2 Native — not an Android fit and provenance remains unclear

Model card: https://huggingface.co/Infinix-ai/maya2-native

- Apache-2.0 is declared for model/inference code and it supports Hindi + English, built-in voices and reference-audio cloning.
- The published checkpoint is about 2.5B parameters / 5 GB BF16; upstream quickstart reports about 9.2 GB peak GPU memory for one serving seat. This is not a practical direct Android target.
- The release describes a mixture of licensed and synthetic speech, but does not disclose dataset identities, total hours, per-language composition or full training configuration.
- Decision: not approved for shipping or Android integration.

### Shiprocket 700-hour Hindi/English/Hinglish dataset — not cleared

Dataset card: https://huggingface.co/datasets/shiprocket-ai/700hrs-hindi-english-hinglish-high-quality-tts-data

- The repository metadata shows Apache-2.0, but the card says the archive is password-protected, access is by contacting maintainers, and individual source licences must be checked in its preprocessing script.
- The same card describes the upload as for research use. The source-by-source licences, speaker consent and commercial redistribution rights are not established.
- Decision: do not train on or redistribute this dataset unless the maintainers provide written commercial-use rights and the complete source manifest/licences.

### Lyric Voice Hindi — excluded by project licence policy

Model card: https://huggingface.co/10X-Technologies/lyric-voice-tts-hi

- It is described as an on-device Hindi model, but usage is governed by the Lyric Community License rather than MIT / Apache-2.0 / BSD.
- It is Hindi-only, so it does not solve the shared Hindi + English engine requirement.
- Decision: do not integrate under the current licence policy.

## Product architecture implications

1. Keep the current Android TTS provider as a temporary compatibility path only.
2. Treat shared Hindi + English neural TTS and My Voice as related but separate deliverables: first clear a base engine and its runtime; then add personal voice profiles/adaptation on top.
3. Prefer the least-complex My Voice workflow that meets the requirement: local recording/import, explicit consent confirmation, quality checks, transcript capture, preview, rename/delete, and a local voice profile. Whether this is reference-audio cloning or a trained LoRA must be decided by the selected engine's verified capabilities and licence.
4. Do not silently upload audio. No cloud training or hosted inference.
5. Before Android integration, require a pinned reproducible engine build, complete SBOM/licence inventory, model/data provenance evidence, and device measurements on a representative mid-range Android phone.
6. If no public pretrained model passes the provenance gate, evaluate a clean-room model trained only on consented recordings and properly licensed data. Do not lower the licence standard to make a candidate fit.

## Next technical work

- Continue the candidate search for a compact Hindi + English model whose training corpus and speaker assets have explicit commercial redistribution rights.
- For VoxCPM2, investigate the exact llama.cpp-omni licence/dependency closure and whether Android ARM64 is technically possible, but keep its model-data provenance blocker visible.
- Define a reference-audio My Voice profile data format and consent/retention behaviour without adding production UI yet.
- No TTS engine or My Voice dependency has been added to the Android app in this research pass.

## Sources

- VoxCPM repository and on-device / fine-tuning documentation: https://github.com/OpenBMB/VoxCPM
- VoxCPM training-data clarification: https://github.com/OpenBMB/VoxCPM/issues/238
- Maya 2 Native model card: https://huggingface.co/Infinix-ai/maya2-native
- Shiprocket dataset card: https://huggingface.co/datasets/shiprocket-ai/700hrs-hindi-english-hinglish-high-quality-tts-data
- Lyric Voice Hindi model card: https://huggingface.co/10X-Technologies/lyric-voice-tts-hi


## Additional candidate audit — DviTTS-Nano, DviTTS full, Maya 2 Native

### DviTTS-Nano — technically strong Android reference, rejected for current licence policy

Official model card: https://huggingface.co/prakharkhatri/dvitts-nano
Android implementation: https://github.com/codeprakhar25/dvitts-nano

- Explicitly supports English, Hindi, Marathi, Bengali, Punjabi, Gujarati and Odia; ONNX Runtime Android Kotlin project is published.
- Maintainer reports roughly 351 MB ONNX model folder, Snapdragon 8 Gen 3 real-time factor 0.58 and peak memory 753 MB on the Hugging Face card. The GitHub README reports 0.61 RTF and 877 MB peak memory. Treat these as maintainer benchmarks, not independent validation on our target device.
- Nano has 18 preset voices only. It does not clone a new voice from reference audio. Full DviTTS is required for cloning.
- The declared model licence is Apache-2.0, but its disclosed training data and preset voice speakers include CC-BY-4.0 datasets (Emilia-YODAS English subset, LibriTTS/LibriTTS-R, VCTK, Rasa, IndicVoices-R and IndicVoices training split). The shipped text frontend uses unmodified LGPL-2.1 `num2words`. Both conflict with this project's MIT / Apache / BSD-only release policy.
- AudioSeal watermark is enabled by default. Preset voice identities are dataset speakers and cannot be used to impersonate them.
- Decision: do not ship, bundle, or adapt Nano under current policy. Keep its Android Kotlin + ONNX architecture as a technical reference only.

### Full DviTTS — cloning feature exists, but not a phone-ready route

- The model card describes cloning from a 3–10 second reference recording, but the full model is listed as a CUDA GPU model; the Nano phone build does not contain cloning.
- It shares the disclosed data/licence constraints above. No Android ARM64 full-model inference proof was found in this review.
- Decision: not approved as our Personal Voice engine.

### Maya 2 Native — cloning is a useful UX reference, not a deployable phone engine

- Its official card documents reference-audio registration using a clean 3–10 second clip and exact transcript, and explicitly instructs developers to obtain speaker permission.
- It is approximately 2.5B parameters / 5 GB BF16. Published GPU serving measurements show 7.7 GB steady GPU memory and 9.2 GB peak on a single seat; these are server GPU measurements, not Android RAM benchmarks.
- Its release describes licensed and synthetic training speech but does not disclose dataset identities, total hours or detailed per-language composition.
- Decision remains unchanged: no Android integration or bundling until provenance and practical on-device runtime are demonstrated.

### Commercial dataset leads — not yet a model solution

- FutureBeeAI advertises a 30-hour Hindi TTS monologue collection from 30 speakers, with written speaker consent and commercial licensing. It says each speaker contributes 1–2 hours; its published page does not expose a public price or sample download. This is a potential training-data lead only, not proof that a model can be trained within budget or that the dataset can be redistributed. Obtain the full licence, consent scope, source manifest, sample and quote before considering it.
- SpeechDataAI advertises a 2,000-hour Hindi conversational collection with signed commercial-use consent at a stated $65/hour. This is a paid dataset lead, not a free/open dataset; confirm current price, rights to train and redistribute resulting weights, and whether TTS-quality paired transcripts are included before budgeting.

## Personal Voice design requirements (engine-independent)

- Start with an explicit user action: record a fresh sample or import a file.
- Require a permission/ownership confirmation and warn against cloning another person's voice without permission.
- Keep source recording, transcript and derived voice profile on-device by default; no upload or cloud training.
- Capture or confirm an exact transcript for the reference sample where the engine needs it.
- Run quality checks (single speaker, clear speech, sufficient duration, no music/background voices) before accepting.
- Preview a fixed phrase before saving; allow rename, replace, delete and export.
- Persist an engine-neutral profile manifest: profile ID, display name, creation time, audio URI, transcript, language, sample rate/channels, engine ID/version, and consent-confirmed flag. Store derived embeddings only if the selected engine exposes a documented local format.
- The profile must be deletable with its source recording and derived data. Do not claim the user has trained a custom model when the engine only conditions on reference audio.
- The final engine must support Hindi and English output from the same profile if cross-language voice cloning is part of the promised feature.

## Updated decision

No model currently passes all three gates simultaneously:
1. MIT / Apache / BSD-only code, weights, datasets and dependency closure;
2. offline Android ARM64 runtime at acceptable memory, speed and quality;
3. Personal Voice support that can reuse a user's local reference recording.

Do not integrate DviTTS-Nano, full DviTTS, Maya 2 Native, or VoxCPM2 as production engines at this stage. Continue searching for a compact, rights-cleared bilingual base model; in parallel, prepare only engine-neutral Personal Voice product/data contracts.


## Android deployment path: ESPnet-ONNX + ONNX Runtime (2026-12-20)

### Newly verified platform facts

- The ESPnet-ONNX README documents a TTS exporter (`TTSModelExport`) and explicitly shows exporting a locally trained ESPnet `Text2Speech` object to ONNX, including quantization. Its inference example loads an ONNX TTS model and returns generated waveform samples. This establishes a documented export path at the Python-tooling level; it does not establish that every VITS graph/config exports correctly.
- ESPnet-ONNX's published installation instructions include `espnet_onnx`, and for exporting a trained/pretrained model additionally require PyTorch, ESPnet, model-zoo and ONNX packages. The README also describes optional developer dependencies. This reinforces that the exporter belongs in a separate offline desktop training/export environment, not in the Android APK.
- ONNX Runtime's official mobile guide explicitly supports Android Java/C/C++ through the `onnxruntime-android` package. Android supports CPU by default and offers NNAPI and XNNPACK execution providers. Its guidance is to benchmark the exact model/device; unsupported operator partitions can make accelerator performance worse.
- ONNX Runtime's Android build guide documents ARM64 Android NDK builds and AAR output. Its R8 guidance requires keeping `ai.onnxruntime` classes in minimized Android builds.
- The official mobile guide's illustrative 1.18.0 ResNet50 custom runtime was about 7.5 MB AAR versus 24.4 MB prebuilt AAR. These are not TTS measurements and must not be used as a promised app-size estimate. A model-specific custom runtime would require generating the operator config from the actual exported TTS graph.
- The official mobile guide requires measuring APK size, model size, latency and power. It also states the model must fit device storage and memory. No VITS-specific Android benchmark has been found for this project.

### Practical architecture conclusion

A plausible clean-room route remains:

1. Train a single-speaker Hindi/English model offline on a desktop/workstation using only consent-cleared recordings and transcripts.
2. Keep the Hindi text frontend project-authored; do not use ESPnet's GPL eSpeak Hindi frontend. Use a separately audited English path or the same Unicode/grapheme frontend only after linguistic quality tests.
3. Export the trained TTS model to ONNX in a pinned desktop environment.
4. Inspect the ONNX graph, operators, dynamic shapes, vocoder path and numerical parity. Quantize only after audio-quality comparison.
5. Build an Android ARM64 inference proof using the official `onnxruntime-android` AAR first; consider a custom reduced runtime only after the model's operator list is known.
6. Benchmark on a real mid-range Android device for peak RSS, cold/warm latency, real-time factor, thermal throttling, battery use, cancellation and Hindi/English audio quality.

### What is still a blocker

- The prior ESPnet review found the Hindi eSpeak frontend is GPL-3.0-or-later and the documented `espnet_tts_frontend` dependency has no explicit upstream licence text. Avoid those components unless the licence issue is resolved.
- The exact minimal single-speaker VITS training dependency closure, custom Hindi/English frontend, vocoder dependencies, ONNX export dependencies and all transitive licences remain unaudited.
- A custom grapheme frontend is a hypothesis, not yet a proven Hindi/English pronunciation solution.
- No target-phone VITS ONNX model has been built or benchmarked. Runtime support at the platform level is not proof that this specific TTS graph will run.
- The amount of clean speech needed for a from-scratch voice with acceptable quality remains unknown; do not promise that a few minutes of recording can train a high-quality model from scratch. Short reference audio may work only with a future cleared pretrained base model that explicitly supports reference conditioning.

### Decision

Keep ESPnet + custom frontend + ONNX Runtime as a **conditional clean-room experiment**, not an approved product engine. It is now clear that a documented ONNX TTS export and Android runtime route exists in principle, but the exact model, licence closure, Hindi frontend and phone performance are not yet proven.

### Official references

- ESPnet-ONNX TTS export/inference README: https://github.com/espnet/espnet_onnx
- ONNX Runtime mobile deployment and benchmarking guidance: https://onnxruntime.ai/docs/tutorials/mobile/
- ONNX Runtime Android NDK/AAR build and R8 guidance: https://onnxruntime.ai/docs/build/android.html
- ONNX Runtime Java API: https://onnxruntime.ai/docs/get-started/with-java.html


### Export-tool licence and current ESPnet packaging note

- The ESPnet-ONNX repository declares MIT in its README and includes an MIT licence. Its TTS exporter is documented, but this does not clear the separate ESPnet training/frontend dependency closure.
- Current ESPnet upstream packaging separates core inference installation from training: training uses the `train` extra and TTS uses the `tts` extra. Its current project metadata specifies Python 3.12–3.13. This is materially different from the older pinned recipe reviewed earlier, so do not combine dependency assumptions from different ESPnet revisions.
- The current official installation guide identifies training extras such as Lightning, TensorBoard, W&B, torch_optimizer, matplotlib and Dask, and task-specific TTS dependencies. Each exact pinned package and transitive dependency still needs a licence inventory; do not install `all` as a shortcut.
- Decision: treat ESPnet-ONNX's MIT exporter licence as a positive component finding only. The exact pinned training + TTS + exporter environment remains **not cleared** until its lockfile/SBOM and every dependency licence are reviewed.

References:
- ESPnet-ONNX README and MIT notice: https://github.com/espnet/espnet_onnx
- ESPnet current installation/dependency groups: https://espnet.github.io/espnet/installation.html
- ESPnet current package metadata: https://github.com/espnet/espnet/blob/master/pyproject.toml


## Candidate audit: MOSS TTS family and Android VITS clean-room recipe

### MOSS-TTS-Nano — excluded for language coverage

- Official MOSS-TTS-Nano model card lists 20 languages; Hindi is not among them. English is supported and the model offers reference-audio voice cloning.
- Its official Android ONNX sample exists, but the demo only uses pre-tokenized prompts. The sample explicitly says custom text requires a SentencePiece tokenizer implementation on Android.
- The TTS ONNX repository is about 673 MB; the companion audio-tokenizer ONNX assets are also required. The model card declares Apache-2.0, but the 20-language Nano does not satisfy the Hindi requirement.
- Decision: no integration. Android example is a useful ONNX implementation reference only.

### MOSS-TTS-v1.5 — excluded for Android device size

- Official card lists Hindi and English, zero-shot voice cloning, code-switching and Apache-2.0. However, the published checkpoint is 8B parameters, BF16, approximately 17 GB on the model repository.
- Official family README lists the local transformer v1.5 variant at 4B parameters; neither published model has a verified Android ARM64 deployment or a documented lightweight ONNX Android path.
- The public model card points to a technical report but the reviewed card does not provide a complete source-by-source training corpus and speaker-rights manifest. Apache model metadata alone is not enough for our strict provenance policy.
- Decision: not an Android candidate and not approved for redistribution under this project's evidence requirements.

### ESPnet VITS: a real no-eSpeak text-token path, with important product limits

- The official ESPnet TTS template supports both `token_type=char` and `token_type=phn`; it documents `g2p=none` as a supported frontend mode. The VITS LJSpeech recipe uses `tts_task=gan_tts`, linear spectrogram features and a VITS training config.
- This means an experiment can avoid the GPL eSpeak phonemizer by feeding normalized Unicode character/grapheme tokens directly. This is a technically supported training configuration, not a guarantee of natural Hindi pronunciation or good code-switching. Devanagari combining marks, nukta, virama, punctuation, Latin spelling and mixed Hindi-English need a project-owned normalization/tokenization specification and human pronunciation evaluation.
- The template's documented VITS setup says its reference configuration was tested on 4 V100 GPUs with 32 GB each and took about two weeks; the 100k-iteration model may already produce reasonable results. This is a reference recipe/hardware observation, not a precise minimum or a promise for our dataset.
- Standard single-speaker VITS is not zero-shot My Voice cloning. It learns a particular training speaker. To support arbitrary user recordings, we would need either a separately trained model per profile (likely impractical on-device) or a different, explicitly supported reference-conditioned architecture. Do not conflate the My Voice reference-profile contract with VITS speaker training.
- Decision: VITS + char tokens + g2p=none remains a conditional clean-room proof-of-concept route for one fixed, consent-cleared voice, not yet a product engine or the final Personal Voice solution.

### Clean-room experiment boundary

If we later approve a desktop training experiment, it must be isolated from Android production and start with:
1. One speaker with documented ownership/consent and commercial rights to both recording and resulting model.
2. A small, carefully transcribed Hindi + English corpus with separate train/validation/test splits and no speaker overlap (single speaker still requires held-out utterances).
3. A pinned ESPnet commit, Python/PyTorch/CUDA versions and exact package lock; do not install `[all]`.
4. VITS `gan_tts` + linear spectrogram + `token_type=char` + `g2p=none`, with only project-authored text normalization. Verify the actual config and inference/export path before training.
5. A short reproducible smoke training run, then export attempt, ONNX graph inspection and parity check before any long training.
6. A written SBOM/licence review for the exact training, preprocessing, audio IO, metrics and export dependencies, including optional native libraries and downloaded assets.
7. Separate Android ARM64 runtime test only after the graph exports and its operator set is known.

Do not spend money on commercial speech data, commission recording, train a long run, or change Android app code until the dependency/licence audit and hardware plan are approved.

### Official references

- MOSS-TTS-Nano supported languages and model facts: https://huggingface.co/OpenMOSS-Team/MOSS-TTS-Nano-100M
- MOSS-TTS-Nano Android ONNX sample: https://github.com/OpenMOSS/MOSS-TTS-Nano/tree/main/examples/android_onnx_runtime
- MOSS-TTS-v1.5 model card and 8B checkpoint: https://huggingface.co/OpenMOSS-Team/MOSS-TTS-v1.5
- ESPnet TTS template: https://github.com/espnet/espnet/blob/master/egs2/TEMPLATE/tts1/README.md
- ESPnet VITS LJSpeech training config: https://github.com/espnet/espnet/blob/master/egs2/ljspeech/tts1/conf/tuning/train_vits.yaml
- ESPnet phoneme tokenizer modes: https://github.com/espnet/espnet/blob/master/espnet2/text/phoneme_tokenizer.py


### ESPnet dependency closure: current upstream snapshot captured

The current upstream master/pyproject.toml was fetched directly on 2026-12-20. It differs from older indexed snapshots, so any future experiment must pin a release/commit and regenerate its own lockfile rather than copying old install commands.

Current declared install groups relevant to VITS:
- Base ESPnet: setuptools, configargparse, packaging, typeguard, humanfriendly, scipy, numpy, PyYAML, soundfile, omniio, filelock, sentencepiece, librosa, torch_complex, einops, tqdm, espnet_model_zoo, hydra-core, omegaconf, torch, torchaudio, huggingface_hub.
- [train]: lightning, tensorboard, torch_optimizer, matplotlib, nltk, wandb, editdistance, datasets, dask[distributed], dask_jobqueue, duckdb.
- [tts]: pyworld, pypinyin, rjieba, vocos, espnet_tts_frontend, espnet-g2p-en, jamo, jaconv.
- Current Python range is 3.12–3.13. The project pins supported Torch versions to 2.11.0, 2.13.0 or 2.14.0 and torchaudio 2.11.x. These are current upstream packaging facts, not a reproducible project lock.

Positive licence-specific finding:
- ESPnet's current packaging replaces kaldiio with omniio; the upstream change explicitly says kaldiio's licence restricts redistribution and describes omniio as a clean-room MIT implementation. This removes one previously identified licensing blocker in the current ESPnet code path.

Still not cleared:
- The exact dependency set for the VITS gan_tts path may be smaller than all of [train,tts], but it has not been proven by a clean minimal install and import/training smoke test. Do not install all extras.
- A direct dependency list is not a complete SBOM. Every pinned wheel, sdist, native library, optional backend and transitive dependency still needs SPDX/licence review.
- espnet_tts_frontend remains a concern; the character-token route is intended to avoid relying on it, but a clean import trace must confirm it is not imported by the selected VITS training/inference/export path.
- wandb, Hugging Face download helpers, model-zoo code, and other optional tools must be disabled or excluded from the reproducible offline run unless required and individually cleared.
- PyPI publisher provenance does not prove training-data or speaker rights for a model trained with the package.

Decision: do not call the ESPnet stack licence-cleared yet. Next gate is a pinned, isolated, minimal VITS install with import tracing and an SBOM; only then decide whether to run a small training smoke test.

References:
- Current ESPnet source metadata: https://raw.githubusercontent.com/espnet/espnet/master/pyproject.toml
- ESPnet 202612.post1 PyPI metadata: https://pypi.org/project/espnet/
- omniio MIT metadata: https://pypi.org/project/omniio/0.1.2/
- ESPnet change replacing kaldiio due to redistribution restrictions: https://github.com/espnet/espnet/pull/6625


## Pinned ESPnet VITS minimal dependency audit

- Audited the exact ESPnet source snapshot at commit `1f9fddf3563da16169b051287cfad3922cfb8e4d` (`version.txt` = `202612.post1`).
- Confirmed the character-token path selects `CharTokenizer`, does not instantiate phoneme G2P, and can be configured with no cleaner. This avoids calling eSpeak in the selected text path; it does not yet prove the full task import closure.
- The VITS reference config selects linear spectrogram features and leaves pitch/energy extractors disabled. `pyworld` is imported inside the DIO extractor constructor, not at module import, so it should not be needed with pitch extraction disabled.
- Static source search found no direct ESPnet2 import of `espnet_tts_frontend` or `vocos` in the reviewed path; pypinyin/rjieba are used in unrelated G2P or ESPnet3 paths. However, `GANTTSTask` unconditionally imports JETS and JointText2Wav as well as VITS, so only a real import trace can establish the minimum dependency set.
- The default training flags enable matplotlib and TensorBoard. A minimal run should explicitly disable matplotlib, TensorBoard, W&B and attention plotting, and use native AdamW optimizers; this may avoid most of the `[train]` extra. This is not yet runtime-verified.
- `omniio` is the current MIT replacement for redistribution-restricted kaldiio. The rest of the direct/transitive dependency closure remains unaudited.
- Full static findings, source links and exact next gate are in `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md`.
- Decision remains conditional research only: no environment installation, SBOM, training, dataset purchase, Android dependency or APK change in this pass.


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


## Parallel model discovery sweep (2026-12-20)

A broad parallel discovery sweep across Hugging Face, GitHub and Google AI Edge surfaced and compared Mithi Tiny/Edge/Flash, Kokoro-82M LiteRT, Suzune S1 Flash/ONNX, Goonj-1-82M, Maya 2 Native, Swan 1.0, Spark-Somya-TTS, Thiva-indic, DhVaani MNN, IndicF5, Indic Parler-TTS, Pocket TTS Hindi, XTTS-v2 and DviTTS-Nano. The common gate checked Hindi+English, Android/offline evidence, model/weight licence, training-data rights, dependency closure and voice cloning.

No model passed every mandatory gate. The strongest Android technical reference is Kokoro-82M LiteRT: official Google MediaPipe TTS docs list Hindi locale and Apache bundle/runtime, the repository provides Kotlin integration, and published phone benchmarks are available. However, upstream Kokoro training disclosure includes CC-BY-3.0 Koniwa audio and CC-BY-4.0 SIWIS audio; no reference voice cloning is provided. It is therefore not approved under the current strict policy.

Mithi models are small and phone-oriented but quick-start runtime pulls eSpeak NG / phonemizer dependencies and training-data rights are not fully itemized. Suzune and Goonj derive from Kokoro; Goonj additionally uses ElevenLabs persona references and Fish Audio S2 Pro synthetic speech, so commercial training-audio rights are not cleared. Maya 2 and Swan support cloning but are too large for ordinary Android phones and have CC-BY / undisclosed provenance issues. Other candidates fail language, data licence, model size, or Android proof. Full candidate-by-candidate matrix and sources: docs/MODEL_SWEEP_2026-12-20.md.

This was a broad public-catalog sweep, not a guarantee that every internet model was enumerated. No Android code, dependencies, training environment or APK changed.


### ESPnet VITS import-surface follow-up (2026-12-20)

A second static audit of the pinned ESPnet and ESPnet-ONNX sources confirms that both the training task and exporter eagerly import unrelated model families. ESPnet's `GANTTSTask` imports JETS and JointText2Wav even when the config selects VITS. ESPnet-ONNX package initializers import ASR + TTS, its TTS registry imports multiple TTS/vocoder families, and the VITS adapter imports a helper from the ASR exporter. The VITS ONNX graph also uses `torch._check` with opset-18/dynamo export, so Android operator support remains unverified. This strengthens the case for import tracing before any installation; it does not yet justify a custom fork or vendored exporter. No packages installed, no code vendored, no training, no Android change. See `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md` for exact pinned files and findings.


### ESPnet VITS character-token dependency finding (2026-12-20)

Static source inspection now indicates the training recipe can likely avoid G2P/eSpeak and the optional TTS frontend: configure `token_type=char`, `cleaner=null`, `g2p=null`, and disable pitch/energy extraction. `PhonemeTokenizer` imports G2P packages behind guarded optional imports, while `build_tokenizer` selects `CharTokenizer` directly and `TextCleaner(None)` uses no cleaner backend. Candidate base becomes ESPnet core + `[train]`, not `[all]` or `[tts]`; full import closure and licence SBOM remain unverified. Exporter still has broad eager imports and unconditional setup metadata dependencies, so its route needs a clean `--no-deps`-style import experiment after dependency inventory. The `espnet-tts-frontend` 0.0.4 PyPI release now carries Apache classifier/provenance, but the source tree has no standalone LICENSE; prefer omitting it if char/no-cleaner path is validated. No install, training, vendoring or Android changes. Details in `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md`.

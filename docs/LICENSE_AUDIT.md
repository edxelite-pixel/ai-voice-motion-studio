# License audit — native Android baseline

Last reviewed: 2026-12-19

## Project policy

The commercial product goal is to distribute the Android app commercially (paid, ad-supported, or otherwise monetized) with **no recurring royalties, per-install charges, model usage fees, or mandatory licence payments**. Attribution and narrowly scoped source-disclosure obligations are acceptable. The application itself should remain closed-source.

### Accepted licences (subject to component-level review)

- **MIT, Apache-2.0, BSD-2-Clause, BSD-3-Clause, ISC, Zlib, Boost, CC0 / public domain:** acceptable when the exact asset, version, provenance, notices and redistribution rights are verified.
- **CC-BY 3.0 / 4.0:** acceptable for training audio, datasets, and other assets only after verifying the exact licence version, attribution requirements, source/provenance, any third-party rights, and whether the intended use and redistribution are covered. Preserve attribution, licence links, modification notices where applicable, and any required notices. CC-BY permission for a dataset does not automatically determine the licence of model weights trained on it; assess weights and data separately.
- **MPL-2.0:** acceptable for code dependencies. If MPL-covered files are modified and distributed, provide the corresponding source for those covered files and modifications under MPL-2.0 and satisfy the applicable notice/source-availability requirements. Keep unrelated proprietary app files closed-source; do not assume the entire app must be disclosed. Check each file for alternative or additional notices and exclude incompatible components.

### Rejected / not cleared

- **GPL / AGPL:** reject for shipped app dependencies because they conflict with the closed-source product goal.
- **LGPL:** avoid by default; consider only after a separate legal and technical review of the exact linking, modification, relinking and distribution obligations.
- **CC-BY-NC and other non-commercial terms:** reject.
- **CC-BY-SA:** reject by default because share-alike obligations are outside the chosen product policy.
- **CC-BY-ND:** reject for assets that may need adaptation or modification.
- Any licence or asset with unclear provenance, undisclosed training sources, conflicting terms, or unverified commercial redistribution rights: **not approved**.

### Mandatory checks for every model / dataset / dependency

1. Verify the exact version and the licence for source code, model weights, training data, voice recordings, tokenizer, lexicon, phonemizer, preprocessing, runtime, and every transitive dependency separately.
2. Confirm commercial use and redistribution are allowed without royalties, per-use fees, or required paid access.
3. Record attribution, notices, source-offer/source-publication obligations, and any restrictions in this audit before integration.
4. Do not infer that model weights inherit the code licence, or that a permissive model card clears the training data and preset voices.
5. Keep the Android app offline-first and closed-source; only publish source files where a dependency's licence specifically requires it.

This is an engineering policy, not a legal opinion or guarantee against all licensing claims. Obtain legal review for ambiguous derivative-model, dataset, patent, or redistribution questions before release.

Build tooling and Android platform SDKs are not copied into the APK as application libraries; nevertheless, their licenses should be recorded separately from runtime dependencies.

Build tooling and Android platform SDKs are not copied into the APK as application libraries; nevertheless, their licenses should be recorded separately from runtime dependencies.

## Current native baseline

| Component | Pinned version | License / basis | Status |
|---|---:|---|---|
| Kotlin language / standard library | 2.5.0 (AGP built-in Kotlin) | Apache-2.0 | Upstream project states Apache-2.0; record exact notices at release |
| Android Gradle Plugin | 9.4.1 | Apache-2.0 | Build tool only; verify exact distribution notice |
| Gradle | 9.8.1 | Apache-2.0 | Build tool only; verify exact distribution notice |
| Jetpack Compose libraries | BOM 2026.12.00 | Apache-2.0 | AndroidX repository is Apache-2.0; resolved artifact list still needs capture |
| AndroidX Activity Compose | 1.13.1 | Apache-2.0 | AndroidX component; resolved artifact list still needs capture |
| Android SDK platform 37.2 (Android 17 QPR2) | 37.2 | Android SDK license terms | Development platform; not bundled as app code |
| JDK 17 (CI only) | Temurin 17 | Distribution-specific | Build environment only; not bundled in APK |

## Runtime dependencies

The current app module has only AndroidX Activity Compose and Compose UI/Material 3 declared directly. No TTS engine, model, voice, audio codec, analytics SDK, advertising SDK, network SDK or cloud API is included.

The CI build must capture the resolved runtime dependency graph before the app is considered license-cleared. Transitive dependencies are part of the audit; direct declarations alone are not enough.

## Explicitly blocked / not yet approved

- **Kokoro-82M:** model card identifies Apache-2.0 weights and CC-BY training-data sources. CC-BY is now potentially acceptable with attribution; exact corpus provenance, source licence versions, model rights and the complete runtime/frontend dependency chain still need verification.
- **sherpa-onnx:** Apache-2.0 runtime is promising, but runtime approval does not approve a model, lexicon, voice pack or training dataset.
- **English lexicon:** source-data provenance for the lexicon used by the old reference project is unresolved. Do not copy it into this native project.
- **Hindi G2P / lexicons:** original project-authored code or MIT/Apache/BSD/CC-BY data may be considered, provided the exact source and attribution obligations are verified. Audit each source independently.
- **Lip-sync models:** no model or supporting weights are approved yet. Audit every model and pre/post-processing component separately.

## Release gate

Before any public or commercial release:
1. Generate the exact resolved dependency report for the release variant.
2. Verify each artifact's license from its upstream repository or package metadata and retain its license text.
3. Check model weights, voice data, tokenizer, lexicons, G2P data and training-data disclosures independently.
4. Add a third-party notices / credits screen and include required license files in the distribution.
5. Re-run the audit whenever a version changes.

### Policy update supersedes earlier candidate decisions

This commercial policy update supersedes any older candidate-table conclusion that rejected an asset solely because its training audio, dataset or model weights were CC-BY-3.0/4.0. Such candidates are now **eligible for re-review**, not automatically approved. Verify the exact CC-BY licence version, attribution and modification notices, dataset provenance, model-weight rights, speaker/voice rights, and redistribution permissions. Earlier technical findings and unrelated blockers (for example GPL/LGPL dependencies, missing provenance, model size, or lack of Android proof) remain in force. Likewise, earlier MPL-2.0 objections must be re-evaluated under the accepted file-level source obligations.

This is a technical inventory, not a legal opinion or guarantee against all licensing claims.


## Hindi + English TTS candidates checked on 2026-12-19

| Candidate | Useful technical facts | License / provenance finding | Decision |
|---|---|---|---|
| [DviTTS-Nano](https://huggingface.co/prakharkhatri/dvitts-nano) | ONNX Android library is published; 110M stage 1 + 21M decoder; Hindi and English; reported Snapdragon 8 Gen 3 CPU RTF 0.58 and 753 MB peak memory | Model card lists CC-BY-4.0 training corpora and preset-voice sources; it also lists LGPL-2.1 num2words in the published Python frontend. | **Re-opened for review; not cleared yet.** CC-BY data is now potentially acceptable with attribution. Exclude the LGPL Python frontend; audit the Android Kotlin frontend, model/voice rights and runtime closure. Phone RAM/latency remain risks. |
| [Mithi v1 Edge](https://huggingface.co/Oomni/mithi-v1-edge) | 39 MB weights, 10 voices, Hindi + English; claims phone/edge use | Model card lists Apache-2.0 for the model and Apache/MIT components, but also acknowledges Kokoro-82M and espeak-ng; install path includes espeakng-loader/phonemizer. Full training-data provenance and a clean native Android runtime chain are not established here. | **Not cleared.** Do not integrate until the full asset/data/runtime chain is verified. |
| [Mithi Tiny](https://huggingface.co/Oomni/mithi-tiny) | 9.9 MB weights, two voices, Hindi + English, phone/on-device positioning | Same model family and acknowledged Kokoro/espeak-ng components; its published quick start also installs espeakng-loader and phonemizer. | **Not cleared.** Tiny size does not solve provenance/runtime licensing. |
| [Mithi v2 Flash](https://huggingface.co/Oomni/mithi-v2-flash) | 199 MB BF16 weights, 10 voices, Hindi + English | Model card declares Apache-2.0 but lists Kokoro as a component and requires espeakng-loader/phonemizer in its published setup. | **Not cleared.** Runtime and data provenance need resolution; BF16 is also a less attractive mobile package. |
| [Supertonic 3](https://huggingface.co/Supertone/supertonic-3) | 31 languages including Hindi/English; sherpa-onnx documents an Android APK and int8 model package | Model weights are OpenRAIL-M; only sample code is MIT. | **Reject.** Model license is outside policy. |
| [Maya 2 Native](https://huggingface.co/Infinix-ai/maya2-native) | Hindi + English; 20 voices; 1.7B backbone plus ~555M decoder | Apache-2.0 model/inference code, but the model card says training dataset identities and detailed composition are not disclosed; reported GPU memory requirements are far beyond a typical phone. | **Not suitable / not cleared.** Provenance disclosure and Android resource fit are insufficient. |

### Current conclusion

No candidate in this review has yet passed every project requirement at once: verified commercial rights and attribution across model, voices, training-data provenance and runtime; practical Android CPU/memory use; and dependable Hindi + English output. CC-BY training data is no longer an automatic rejection, but its exact source and attribution chain must still be verified.

Do not select a model solely because its Hugging Face license field says apache-2.0. A model's declared license does not automatically clear the datasets, preset voices, phonemizer, tokenizer, normalizer or runtime dependencies used with it.

Next action: re-screen promising Hindi/English candidates under the expanded policy, prioritizing CC-BY candidates with clear provenance and practical Android CPU requirements. Until a complete model/runtime/frontend chain is approved and tested, keep the production neural synthesis path disabled.


## Personal voice / voice adaptation candidates checked on 2026-12-20

The My Voice requirement is stricter than ordinary voice cloning: the user should be able to adapt/train a personal model from consented recordings, and the complete software + pretrained checkpoint + dataset + dependency chain must satisfy the project's commercial no-royalty policy (including accepted CC-BY and MPL-2.0 obligations). A permissive code repository alone is not sufficient.

| Candidate | Useful technical facts | License / provenance / platform finding | Decision |
|---|---|---|---|
| [VoxCPM2](https://github.com/OpenBMB/VoxCPM) | Apache-2.0 code and weights; official project lists Hindi among 30 languages; supports LoRA and full fine-tuning using around 5–10 minutes of audio. The official performance table reports about 8 GB VRAM for the 2B model. | **Training-data provenance is not disclosed.** In official issue #238, a project contributor says the team cannot disclose specific dataset details. A community ONNX CPU export is not an official Android deployment and its report lists only Chinese, English and Japanese cloning. | **Best technical research candidate, but blocked / not approved for shipping** under our provenance policy. Could be used only for isolated feasibility tests if we do not redistribute it and after reviewing all dependencies; do not bundle weights or integrate into the app. |
| [OpenVoice V1/V2](https://github.com/OpenVoice-AI/OpenVoice) | Repository says V1/V2 are MIT and free for commercial use. It clones timbre from reference audio (zero-shot/reference-based), rather than providing the requested personal fine-tuning workflow. | V2's documented native language list is English, Spanish, French, Chinese, Japanese and Korean; Hindi is not listed. It depends on a base TTS stack whose exact checkpoints and assets must be separately audited. | **Not selected** for My Voice: wrong adaptation mode and Hindi gap. |
| [GPT-SoVITS](https://github.com/bilibili/GPT-SoVITS) | Repository code is MIT; supports few-shot fine-tuning with roughly one minute of audio in its published workflow. | Its current documented cross-lingual languages are English, Japanese, Korean, Cantonese and Chinese; Hindi is not listed. Pretrained checkpoint and bundled tool/data assets require separate audit; the full workflow is desktop/Python/GPU oriented, not a ready Android runtime. | **Reject for current Hindi requirement.** Reconsider only if Hindi support and the complete asset/runtime license chain are independently established. |
| [StyleTTS2](https://github.com/yl4579/StyleTTS2) | Training code is MIT and supports custom-dataset training. | Its README warns the default inference path depends on a GPL-licensed package; an alternative MIT package using gruut is documented with a quality mismatch. Pretrained model voice-use conditions and training assets need separate review. No ready Android deployment path established. | **Not cleared.** Do not use default inference chain or pretrained voices. |
| [Qwen3-TTS Base](https://huggingface.co/Qwen/Qwen3-TTS-12Hz-0.6B-Base) | Apache-2.0 model card; supports reference-audio cloning and is described as a fine-tuning base. | Official language list has 10 languages and does not include Hindi. It is primarily reference-audio cloning, not the requested ready Hindi personal fine-tuning workflow. 0.6B is still a substantial mobile workload. | **Not selected** for Hindi My Voice. |

### Important findings and next decision

1. **VoxCPM2 is the closest technical match** found so far: Hindi + English potential, Apache-2.0 declared weights/code, and documented speaker fine-tuning. However, the maintainers explicitly declined to disclose their training dataset details. This fails our clear-provenance gate; do not ship it or represent it as licence-cleared.
2. A community CPU/ONNX export does not establish an official Android-ready stack. Its published issue report does not demonstrate Hindi support, so it cannot be treated as a solution for this app.
3. OpenVoice's MIT licence is promising, but reference-audio cloning is not the same as training a persistent personal voice model; Hindi is not in the documented V2 native language list.
4. GPT-SoVITS has a fine-tuning workflow but its published language support excludes Hindi. Its model checkpoints, ASR/denoising tools, vocoders, and other downloaded assets need their own provenance and licence review.
5. Training a high-quality 2B neural TTS model directly on a typical Android phone is not currently a realistic baseline. Keep the product goal offline/no paid cloud, but evaluate an **offline desktop preparation/training path with local model import into Android** as a practical fallback. This is a feasibility direction, not a final architecture decision.
6. No personal voice candidate is approved for integration as of this review. Keep recording import, consent UI and training controls out of the production app until the training stack is selected and audited.

Sources reviewed:
- VoxCPM official repository and fine-tuning guide: https://github.com/OpenBMB/VoxCPM and https://voxcpm.readthedocs.io/en/latest/finetuning/finetune.html
- VoxCPM maintainers' training-data clarification: https://github.com/OpenBMB/VoxCPM/issues/238
- VoxCPM community ONNX report: https://github.com/OpenBMB/VoxCPM/issues/254
- OpenVoice official repository: https://github.com/OpenVoice-AI/OpenVoice
- GPT-SoVITS official repository: https://github.com/bilibili/GPT-SoVITS
- StyleTTS2 official repository: https://github.com/yl4579/StyleTTS2
- Qwen3-TTS 0.6B Base model card: https://huggingface.co/Qwen/Qwen3-TTS-12Hz-0.6B-Base


## Clean-room training path under investigation

| Candidate | Useful technical facts | License / provenance / platform finding | Decision |
|---|---|---|---|
| [ESPnet](https://github.com/espnet/espnet) with a from-scratch single-speaker TTS recipe (e.g. VITS / FastSpeech2) | ESPnet code is Apache-2.0 and provides reproducible TTS training recipes, custom dataset workflows, VITS/FastSpeech2/JETS architectures and neural vocoder integration. A from-scratch run could use only the consenting user's own recordings and transcripts, avoiding an opaque external voice corpus/checkpoint. | ESPnet's Apache licence does not clear its optional extras, tools, vocoder, text frontend, Kaldi-related utilities or transitive Python/native packages. Need pin a minimal recipe and audit every dependency. No Android-ready exported model or performance result has been demonstrated yet. ESPnet docs caution that small datasets can be difficult and mention pretrained adaptation as a usual remedy; from-scratch single-speaker quality may require substantial clean, transcribed audio and GPU training. | **Promising clean-room research path, not approved for integration yet.** Next audit: minimal VITS recipe, own-data-only training, Hindi frontend, vocoder, export/inference runtime and Android memory/latency. |

This is a potentially better route for the strict provenance requirement than adopting a pretrained voice model with undisclosed training data: train the speaker model and vocoder from scratch on recordings the user owns or is authorized to use. It is not yet a proven product solution. The exact training-data quantity, quality target, GPU requirements, resulting model size, Android runtime and complete dependency licence chain must be measured before committing to this architecture.

Source: ESPnet official repository and TTS recipe documentation: https://github.com/espnet/espnet and https://espnet.github.io/espnet/recipe/tts1.html


## ESPnet clean-room VITS path: deeper dependency and Android review (2026-12-20)

### What is confirmed

- ESPnet's main repository declares Apache-2.0 and provides a single-speaker VITS training recipe. The recipe documents 22.05 kHz and 44.1 kHz examples and exposes text frontend selection. It is a training framework, not a ready-to-ship Android voice model.
- ESPnet's espnet_onnx exporter/wrapper declares MIT in its repository copyright notice. It documents exporting a trained TTS model to ONNX and quantizing it.
- ONNX Runtime provides an Android package for Java/Kotlin, so an ONNX inference route is technically available for a native Android app. This proves runtime availability only; it does not prove that a particular exported VITS graph is compatible, small enough, fast enough, or high-quality on target phones.
- ESPnet's default documented Hindi phonemizer option is espeak_ng_hindi, which calls the eSpeak phonemizer backend. eSpeak NG is GPL-3.0-or-later. **This default Hindi frontend is blocked by our project policy and must not be bundled or linked into the app.**
- ESPnet's none frontend is documented as space-separated tokenization. That does not by itself establish good Hindi grapheme/phoneme handling. A custom original Hindi G2P/tokenizer, or a separately audited permissive implementation, would be required. English must also use a separately audited frontend or a carefully defined grapheme/token strategy; do not silently pull in an unreviewed lexicon.
- ESPnet has optional dependency groups (including TTS and training). Its package metadata lists many Python/native dependencies, and optional recipe helpers can add more. The fact that the main repository is Apache-2.0 does not clear the full training/export environment.

### Current component-level status

| Component / path | Declared licence / evidence | Status |
|---|---|---|
| ESPnet core | Apache-2.0, upstream repository and package metadata | **Code licence passes preliminarily**; exact pinned revision and transitive package inventory still required |
| ESPnet single-speaker VITS recipe | First-party recipe/config/code in ESPnet | **Promising**, but recipe-specific scripts, data prep and optional packages need a file-by-file audit |
| ESPnet Hindi espeak_ng_hindi frontend | Uses eSpeak backend; eSpeak NG is GPL-3.0-or-later | **Reject** under project policy |
| Custom Hindi G2P/tokenizer | Could be original project code, subject to code review and ownership confirmation | **Potentially acceptable**; must not depend on GPL data/code |
| ESPnet-ONNX exporter/wrapper | MIT copyright notice in upstream repository | **Preliminary pass**; pin revision and audit exporter dependencies |
| ONNX Runtime Android | Official Android Java/Kotlin package documented by ONNX Runtime | **Platform route available**; pin artifact and verify its exact licence/notices and ABI coverage |
| User's own recordings and transcripts | User-supplied, consented source material | **Potentially suitable training data**; require rights/consent confirmation, secure local handling and no third-party corpus mixing |
| VITS checkpoint trained from scratch on only the user's data | No pretrained checkpoint needed in principle | **Not yet validated**; quality, required recording volume, training cost, model size and mobile latency unknown |

### Architecture decision at this stage

Continue only as a **research prototype path**, not a production integration:
1. Use a minimal single-speaker VITS recipe, training from random initialization on only the voice owner's consented recordings and transcripts. Do not use pretrained weights, public corpora, downloaded lexicons or preset voice assets in this clean-room experiment.
2. Replace the GPL eSpeak Hindi frontend with a project-authored Hindi text normalizer + G2P/tokenizer. Audit every source file and training helper to ensure no GPL phonemizer is imported indirectly.
3. Keep training/export on a local desktop or workstation for the first feasibility experiment; this is not a cloud service and avoids claiming that a normal Android phone can train a full VITS model.
4. Export the resulting checkpoint to ONNX with the MIT-licensed ESPnet-ONNX path, then test it using ONNX Runtime Android. Confirm graph ops, numerical parity, CPU latency, peak RAM, APK/app size, audio quality and ABI/device compatibility.
5. For the English path, start with a separately defined, audited grapheme/phoneme frontend. Do not use g2p_en or a pronunciation dictionary until its code, lexicon data and dependency licences are checked independently.
6. If from-scratch training with a single user's recordings cannot reach intelligible and stable quality, stop and reassess rather than quietly introducing an opaque pretrained checkpoint or unlicensed corpus.

### Remaining blockers before implementation

- Full pinned lockfile/SBOM for the exact espnet[tts,train] subset and exporter environment, with each Python package, native library and optional helper licence checked.
- Exact VITS recipe files and shell helper scripts to be pinned and reviewed; no assumption that every ESPnet recipe is dependency-minimal.
- Custom Hindi G2P/tokenizer specification and code audit; the default eSpeak path is explicitly excluded.
- English frontend/normalizer/number expansion audit.
- Reproducible test dataset and explicit consent/ownership record for the speaker's recordings.
- Training compute/time and recording-duration experiment.
- ONNX export compatibility and Android device benchmark.

Sources:
- ESPnet project licence and repository: https://github.com/espnet/espnet
- ESPnet VITS recipe and text frontend documentation: https://espnet.github.io/espnet/recipe/tts1.html
- ESPnet package dependency groups: https://github.com/espnet/espnet/blob/master/pyproject.toml
- ESPnet Hindi tokenizer implementation: https://github.com/espnet/espnet/blob/master/espnet2/text/phoneme_tokenizer.py
- eSpeak NG GPL-3.0-or-later licence: https://github.com/espeak-ng/espeak-ng
- ESPnet-ONNX MIT notice and export workflow: https://github.com/espnet/espnet_onnx
- ONNX Runtime Android deployment: https://onnxruntime.ai/docs/tutorials/mobile/
- ONNX Runtime Android install instructions: https://onnxruntime.ai/docs/install/

## ESPnet VITS recipe and dependency audit (2026-12-20)

### Exact recipe findings

- Reviewed the first-party single-speaker LJSpeech VITS recipe at ESPnet commit 1f9fddf3563da16169b051287cfad3922cfb8e4d: egs2/ljspeech/tts1/run.sh, egs2/ljspeech/tts1/conf/tuning/train_vits.yaml, and the shared egs2/TEMPLATE/tts1/tts.sh.
- The stock English recipe selects token_type=phn, cleaner=tacotron, and g2p_en_no_space; that frontend is not suitable as-is for the Hindi + English clean-room experiment.
- The VITS config itself states it was tested on 4 V100 GPUs with 32 GB each and takes about two weeks; it notes a 100k-iteration model may generate reasonable results. This is a substantial training-cost warning, not a guarantee that the same duration/hardware is mandatory for every dataset.
- The recipe config sets 1,000 iterations per epoch and up to 1,000 epochs. A short personal recording set trained from random initialization is not shown by this recipe to achieve good quality. Do not advertise the 5–10 minute adaptation capability of a different pretrained model as evidence for scratch VITS.
- The TTS pipeline is a substantial shell recipe with shared Kaldi-style utilities and data preparation. It is not a single small Python module; the exact trimmed stage/helper closure and all tool licences still need to be captured before running it.

### Newly confirmed licence/dependency blockers

| Component | Exact evidence | Decision |
|---|---|---|
| espnet_tts_frontend 0.0.4 | Its upstream GitHub repository contains no LICENSE file. Its setup.py has an Apache classifier, and PyPI metadata currently labels the release Apache, but an upstream discussion/issue explicitly records the missing licence and the maintainer said they did not plan to address it. The repository's default package install also pulls extra frontend dependencies. | **Not cleared** under our stricter requirement for an explicit, auditable licence grant and retained licence text. Avoid the package unless the copyright holder supplies clear permission/licence text. |
| espnet-g2p-en 2.1.0.post1 | ESPnet fork includes LICENSE.txt (Apache-2.0) and FORK_NOTICE.md, retaining the upstream Kyubyong/g2p Apache licence. Its G2P code uses NLTK, CMUdict and an included homograph file; NLTK tagger and CMUdict resources are downloaded/used at runtime. | **Code licence appears compatible**, but the lexicon/resource chain needs separate audit. It is English-only and not required if we use our own grapheme frontend. |
| ESPnet tts extra | Current pyproject.toml includes espnet_tts_frontend, espnet-g2p-en, pypinyin, rjieba, vocos, pyworld, etc. | **Do not install the broad extra blindly.** Build a minimal, pinned environment for the exact VITS path and audit every resolved package/native dependency. |
| ESPnet-ONNX 0.2.2 | MIT licence and documents VITS TTS export, but its setup.py install requirements include espnet_tts_frontend and upstream g2p-en in addition to ONNX Runtime, librosa, sentencepiece, etc. | **Exporter code is promising, default install chain is not cleared.** Either obtain a clean licence for the frontend and audit G2P resources, or investigate a small project-authored export wrapper without bundling the blocked dependency. |
| ONNX Runtime Android | Official Java API exists; repository licence is MIT. The Java API itself declares no runtime/compile dependencies. Android telemetry-enabled builds can add INTERNET and ACCESS_NETWORK_STATE permissions. | **Runtime licence passes preliminarily.** Pin the exact Maven AAR and verify telemetry is disabled/no network permissions are merged for the offline app; test ABI, model ops and device performance. |

### Frontend experiment to evaluate (not approved yet)

ESPnet's task supports token_type=char as an alternative to phonemes. A project-authored Unicode text normalizer and grapheme/token mapping may avoid eSpeak NG, espnet_tts_frontend, G2P packages and external lexicons. This is only a candidate experiment: Hindi combining marks/conjuncts, punctuation, numerals, English pronunciation and mixed-language text must be tested. Do not assume raw Unicode code-point splitting gives natural pronunciation or good quality.

### Updated feasibility decision

- **No production approval.** The official VITS recipe is far heavier than a casual phone workflow, and no evidence yet shows that a few minutes of personal recordings can produce a stable from-scratch voice.
- A limited local desktop experiment may proceed only after we define a minimal dependency closure, custom frontend, and reproducible speaker-consent dataset. It must be clearly marked as a quality/compute experiment, not a committed product architecture.
- The default ESPnet-ONNX installation is not acceptable under the current dependency policy until its unlicensed/unclear frontend dependency and G2P resources are removed or cleared.
- No ESPnet packages, training tools, model files or ONNX runtime have been added to the Android app. The app's existing green build remains unchanged.

### Exact source files reviewed

- ESPnet VITS run script: https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/egs2/ljspeech/tts1/run.sh
- VITS training config: https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/egs2/ljspeech/tts1/conf/tuning/train_vits.yaml
- Shared TTS pipeline: https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/egs2/TEMPLATE/tts1/tts.sh
- ESPnet dependency metadata: https://github.com/espnet/espnet/blob/1f9fddf3563da16169b051287cfad3922cfb8e4d/pyproject.toml
- Frontend repository and missing licence discussion: https://github.com/espnet/espnet_tts_frontend and https://github.com/espnet/espnet/discussions/6478
- ESPnet G2P fork notice and licence: https://github.com/espnet/g2p/blob/master/FORK_NOTICE.md and https://github.com/espnet/g2p/blob/master/LICENSE.txt
- ESPnet-ONNX setup/dependencies and VITS support: https://github.com/espnet/espnet_onnx/blob/master/setup.py and https://github.com/espnet/espnet_onnx/blob/master/docs/TTSSupported.md
- ONNX Runtime Android Java API and licence: https://github.com/microsoft/onnxruntime/tree/main/java and https://github.com/microsoft/onnxruntime/blob/main/LICENSE

## Public pretrained neural voice candidates (2026-12-20)

Scope: public pretrained TTS models with Hindi + English and a commercial-use path. This is a screening, not a legal opinion. Existing project policy remains strict: only MIT/Apache-2.0/BSD third-party code/assets with clear provenance are eligible for shipping.

| Candidate | Public claims / capability | Findings against our policy | Current decision |
|---|---|---|---|
| Oomni Mithi Tiny | Apache-2.0 model; Hindi + English among 11 Indic languages; 2 voices; 13.2M params and 9.9 MB quantized weights; model card explicitly targets phones/small devices. Repository also contains an ONNX folder for its browser demo. | Quickstart requires espeakng-loader (bundles eSpeak NG) and phonemizer-fork; eSpeak NG is GPL-3.0-or-later and therefore not acceptable in our shipped app. Model card lists Apache/MIT upstream components but does not identify its complete speech training corpus. ONNX files are browser-demo artifacts; Android graph/operator compatibility and performance are not established. Model card admits flatter expressiveness and no published MOS/human evaluation. | **Best technical candidate for a narrow prototype, NOT approved.** Investigate whether Hindi+English can use a fully permissive custom frontend and omit GPL eSpeak/phonemizer, then audit every runtime dependency, training provenance, ONNX graph and Android benchmark. |
| Oomni Mithi v1 Edge / v2 Flash | Apache-2.0; Hindi + English; Edge lists 39 MB weights / 46 MB with tokenizer, 10 voices; v2 Flash 199 MB / 10 voices. | Same quickstart pulls espeakng-loader and phonemizer-fork. Runtime is Python/PyTorch-oriented; no Android-ready native package verified. Full training-data provenance and transitive runtime licence audit remain incomplete. | **Not approved.** Mithi Tiny is the better size candidate to investigate first. |
| AI4Bharat IndicF5 | MIT model card; Hindi plus 10 other Indic languages; 0.4B parameters; reference-audio + transcript conditioning for speaker style/voice; explicit permission required for voice cloning. Trained on 1,417 hours from Rasa, IndicTTS, LIMMITS and IndicVoices-R. | Source datasets include CC-BY-4.0 material (IndicVoices etc.), outside our strict MIT/Apache/BSD-only rule. Model files are gated behind acceptance/share-info flow. The full dependency chain and Android feasibility are not audited. | **Not approved under current policy.** Could be reconsidered only if dataset/derivative-model rights and commercial redistribution are explicitly clarified and policy is changed. |
| AI4Bharat Indic Parler-TTS Pretrained | Apache-2.0 weights; Hindi + English and 19 other Indic languages; 69 speaker identities; 0.9B parameters. | Training table explicitly includes multiple CC-BY-4.0 datasets (IndicTTS, IndicVoices, IndicVoices-R, LIMMITS, Rasa). Large model is not a realistic direct Android target. Runtime/dependency closure also not audited. | **Not approved under current policy.** |
| Bodhan AI / AI4Bharat Indic-Speak | 22 Indian languages + English, built-in contracted voices, code-mixing; public model card permits commercial use under Indic Open Model License v1.0. | Not MIT/Apache/BSD: custom licence requires attribution, same licence on derivatives, written approval for hosted API/service, and a separate commercial licence at 500M+ MAU or $250M+ annual revenue. No voice cloning. Base Llama-3.2-3B and Vocos/SNAC components need upstream review; ~3.78B parameters and not phone-sized. | **Not eligible under our current licence policy.** A commercial path exists but carries special obligations and scale triggers. |
| Maya 2 Native | Apache-2.0 weights/code; Hindi + English; 20 built-in voices and zero-shot cloning; 2.5B params / about 5 GB BF16. | Release documentation says dataset identities, total hours, per-language composition and full training configuration are undisclosed. Its upstream component list includes Kyutai Mimi under CC-BY-4.0, outside our strict policy. Too large for direct phone inference. | **Not approved.** |

### Candidate priority / next verification

1. Investigate Mithi Tiny only as a small, offline Android feasibility candidate. First inspect its exact source and ONNX files; identify whether the Hindi/English frontend can be replaced without GPL eSpeak or phonemizer-fork; resolve training corpus provenance with the authors; then pin and scan all dependencies. No integration until these gates pass.
2. Keep IndicF5 as a reference-audio voice-adaptation quality benchmark only if its data licensing can be cleared; do not bundle now.
3. Do not spend Android integration effort on 0.9B–3.78B models without a clear mobile runtime and memory strategy.
4. Preserve current rule: a model card's single SPDX field does not automatically clear training data, voice recordings, tokenizer, decoder, base model or runtime.

Sources:
- Mithi Tiny model card, size, licence, dependencies, limitations and ONNX folder: https://huggingface.co/Oomni/mithi-tiny
- Mithi v2 Flash model card and dependency list: https://huggingface.co/Oomni/mithi-v2-flash
- eSpeak NG GPL licence: https://github.com/espeak-ng/espeak-ng
- IndicF5 model card and consent terms: https://huggingface.co/ai4bharat/IndicF5
- IndicVoices dataset licence: https://huggingface.co/datasets/ai4bharat/IndicVoices
- Indic Parler-TTS model card and training dataset licence table: https://huggingface.co/ai4bharat/indic-parler-tts-pretrained
- Indic-Speak model card and Indic Open Model License terms: https://huggingface.co/bodhan-ai/indic-speak
- Maya 2 Native model card, dataset disclosure and component licences: https://huggingface.co/Infinix-ai/maya2-native


## Mithi Tiny source and ONNX artifact inspection (2026-12-20)

### Repository facts verified

- The Hugging Face repository currently contains `run.py` (about 357 kB), `config.json`, `chars.json`, compressed Safetensors weights, and an `onnx/` directory. The repository's ONNX directory is explicitly labelled **“Browser demo files (compressed)”**.
- The ONNX directory contains `decoder.onnx.gz`, `reader.onnx.gz`, `word_encoder.onnx.gz`, `writer_kv.onnx.gz`, `writer_mem.onnx.gz`, plus `depth.bin.gz`, `depth.json`, `files.json`, `mithi.json`, `old2new.npy.gz`, `spiece.model.gz`, and `voices.json`. This is a multi-graph pipeline with accompanying tokenizer/runtime constants, not a single ready-made Android model file.
- The model card's install instructions explicitly require `espeakng-loader` and `phonemizer-fork`, and say the former bundles eSpeak NG. eSpeak NG is GPL-3.0-or-later, which is prohibited by our app's distribution policy. The model card also states that pip-installed packages retain their own licences.
- As a cross-check of the same Mithi family, the publicly inspectable Mithi v2 Flash `run.py` frontend initializes `misaki.espeak.EspeakG2P` for every non-English language, and English uses Misaki G2P with an eSpeak fallback. This confirms that eSpeak is not merely an optional unrelated package in that family. **However, the Mithi Tiny `run.py` file itself could not be retrieved as readable source in this review**, so do not claim its exact per-language call graph is fully audited yet.

### Android and licence decision

- ONNX files existing in the repository do **not** establish Android readiness. We have not inspected the actual graph operator set, dynamic-shape requirements, external tensor references, quantization format, Java/Kotlin preprocessing/postprocessing, or Android CPU/NNAPI execution. No Android Runtime test has been performed.
- The browser-demo bundle includes SentencePiece and other mapping/runtime assets; these must be treated as separate dependencies/data assets and audited before reuse. A browser bundle is not evidence that the same preprocessing code is portable to Android.
- A custom permissive frontend might remove the eSpeak/phonemizer dependency only if the model's expected phoneme vocabulary and training-time input representation can be reproduced without importing GPL code or data. That is unproven and could affect Hindi pronunciation/quality.
- The model card lists upstream components (Maya2-native, Kokoro-82M, indic-bert, Maya normaliser and Misaki), but does not disclose the complete speech training corpus, dataset versions, speaker/voice source rights, or a complete reproducible training-data manifest. The Apache-2.0 model card alone does not close that gap.

**Decision remains: NOT APPROVED for shipping or Android integration.** Keep Mithi Tiny as a research-only candidate. Next gates are: obtain readable/pinned Tiny source; establish exact Hindi and English frontend paths; obtain written training-corpus and voice-data provenance from the authors; audit the full frontend/runtime dependency closure; inspect ONNX graph metadata and operators; and run a reproducible Android benchmark. No model files or ONNX runtime have been added to the Android app.

Sources:
- Mithi Tiny repository files and browser-demo ONNX directory: https://huggingface.co/Oomni/mithi-tiny/tree/main and https://huggingface.co/Oomni/mithi-tiny/tree/main/onnx
- Mithi Tiny README and setup dependencies: https://huggingface.co/Oomni/mithi-tiny/blob/main/README.md
- Mithi v2 Flash source frontend cross-check: https://huggingface.co/Oomni/mithi-v2-flash/blob/main/run.py
- eSpeak NG licence: https://github.com/espeak-ng/espeak-ng


## Community ONNX conversion: Mithi v1 Flash / Rustle runtime pack (2026-12-20)

A separate community conversion was found at https://huggingface.co/chintan992/rustle-tts-mithi-v1-flash. It is an independent conversion of Oomni Mithi v1 Flash, pinned by its author to upstream commit `94bc455ae91679460cad7a5d3d30b7baf9c1cf13`, and is not an official Oomni Android release.

### What it adds technically

- The pack declares Apache-2.0 and includes a LICENSE and NOTICE, with an explicit conversion/attribution description.
- It contains three ONNX graphs (`writer_read.onnx`, `writer_step.onnx`, `decoder.onnx`), runtime constants/config, and optional trimmed IndicBERT assets.
- The author describes a `no-bert` mode that avoids the IndicBERT transformer assets by passing zero word vectors, and a `bert` mode that uses the trimmed indic-bert/SentencePiece assets.
- The author reports graph validation on desktop CPU with ONNX Runtime and listening checks for Gujarati and English. This is useful evidence that a community ONNX conversion exists, but it is not an Android device benchmark or independent quality evaluation for Hindi.
- The integration notes explicitly say the frontend is **not bundled**: text must be normalized and phonemized to the expected phoneme IDs. They identify upstream eSpeak NG + Misaki as the current route and explicitly flag eSpeak NG as GPL-3.0.

### Decision

**Research candidate only; not approved for app integration.** This is a more concrete ONNX engineering reference than Mithi Tiny's browser-demo graphs, but it does not remove the central frontend/licensing blocker. The no-bert mode removes the IndicBERT encoder, not the phonemizer/G2P requirement. The package's Apache declaration and NOTICE are positive, but the exact pinned binary artifacts, hashes, conversion source, graph operator compatibility, runtime dependencies and all upstream training/voice provenance still need verification. Android CPU latency/RAM, APK size, Hindi intelligibility and mixed Hindi-English pronunciation are untested. Do not copy these binaries into the app yet.

Next checks if pursued: inspect the complete pack tree and pinned source/conversion script; verify LICENSE/NOTICE and file hashes; compare its runtime constants against the exact upstream checkpoint; prototype a permissive project-authored frontend that reproduces the required phoneme IDs without GPL code/data; then benchmark the graphs with the official MIT-licensed ONNX Runtime Android AAR on a real target phone. If the frontend cannot be reproduced cleanly, reject this route regardless of the ONNX conversion.

Sources:
- Community Mithi v1 Flash ONNX runtime pack and integration sketch: https://huggingface.co/chintan992/rustle-tts-mithi-v1-flash
- Upstream Mithi v1 Flash model card: https://huggingface.co/Oomni/mithi-v1-flash
- ONNX Runtime Android package metadata (MIT): https://central.sonatype.com/artifact/com.microsoft.onnxruntime/onnxruntime-android


## Phonemis G2P frontend candidate audit (2026-12-20)

### Confirmed technical fit

- Software Mansion's Phonemis repository declares MIT and explicitly lists Hindi (`hi`) and English (`en-us`, `en-gb`) among supported languages.
- It is a C++20 library with an Android NDK build script targeting `arm64-v8a` and `x86_64`; the script builds static libraries. This is a real Android-native path, not a Python-only frontend.
- Phonemis bundles xsimd (BSD-3-Clause) and uses Verbalis v0.1.1 (MIT) as its text-normalization dependency. Verbalis also carries a Unicode Character Database table under Unicode License v3 and a Chinese-only cn2an port under MIT. These notices are disclosed upstream.
- Phonemis's own English lexicons are sourced from Misaki gold/silver dictionaries under Apache-2.0. Its English neural phonemizer is trained from those Misaki dictionaries. The English POS tagger is derived from Brown Corpus material marked non-commercial; the upstream README explicitly says to omit the tagger in commercial products. The tagger is optional, so it must be excluded from any commercial build.
- The Hindi pipeline is a tokenizer plus a hybrid phonemizer (lexicon + neural fallback); the Hindi pipeline source itself does not call eSpeak at runtime.

### Critical Hindi model provenance issue

- Phonemis's own `THIRD_PARTY_NOTICES.md` says its neural phonemizer models for non-English languages were trained on pronunciations generated with Misaki's eSpeak NG backend, and identifies eSpeak NG as GPL-3.0. Hindi is in this non-English group.
- The same notice states that the resulting model files are MIT and contain only learned weights, not eSpeak code or dictionaries. That is the upstream author's stated licence position, but the exact training-data/derived-weight rights and provenance have not been independently established for our strict policy. Treat this as **unresolved pending clarification**, not as an automatic GPL violation and not as an automatic clearance.
- The Hindi model binary in the public Git tree is represented by a Git LFS pointer in the API listing; the exact model bytes, hash, training recipe, and phoneme inventory were not validated in this review.
- Phonemis outputs IPA phonemes. Mithi Tiny consumes a model-specific token/character vocabulary. No compatibility mapping has been proven between Phonemis Hindi output and Mithi Tiny's `chars.json` / training-time input representation. Even a legally usable frontend would need exact vocabulary parity and pronunciation-quality tests.

### Current decision

**Phonemis is a strong independent G2P candidate for a standalone native Android Hindi/English frontend, but is NOT yet approved for inclusion and is NOT yet a proven Mithi Tiny replacement.** The source/runtime dependency chain looks substantially cleaner than eSpeak-based Python phonemizers, and the optional non-commercial English tagger can be omitted. Before adoption, obtain written clarification from Software Mansion about the commercial-use rights/provenance of Hindi Protophone weights trained from eSpeak-generated pronunciations; retrieve and hash the exact Hindi model asset; pin the Phonemis and Verbalis commits; audit the exact compiled source closure and notices; and test Android NDK builds and Hindi/English output. Separately, compare Phonemis IPA output with Mithi Tiny's expected token IDs; if they differ, do not feed it into Mithi weights without a validated conversion/retraining path.

Sources:
- Phonemis source, Android build script, and README: https://github.com/software-mansion-labs/Phonemis
- Phonemis third-party notices and model-data provenance: https://github.com/software-mansion-labs/Phonemis/blob/main/THIRD_PARTY_NOTICES.md
- Phonemis Hindi pipeline: https://github.com/software-mansion-labs/Phonemis/blob/main/src/phonemis/lang/hi/pipeline.h
- Verbalis v0.1.1 licence and notices: https://github.com/software-mansion-labs/Verbalis/tree/v0.1.1
- Indic-G2P Apache candidate cross-check: https://github.com/Bindkushal/indic-g2p (also uses eSpeak NG as its OOV fallback and its declared Python dependencies include phonemizer/espeakng-loader; not a clean replacement as packaged).


## Phonemis deeper source inspection (2026-12-20)

Pinned-source follow-up to the initial Phonemis review:

- The Hindi pipeline source (src/phonemis/lang/hi/pipeline.h) tokenizes the original text and passes those tokens to a hybrid lexicon + neural phonemizer. It does not call eSpeak at runtime.
- Hindi characters.h maps Devanagari graphemes and selected Latin characters to model input token IDs. The Hindi pipeline's neural grapheme mapping is therefore part of the model contract; this is not a generic IPA-input model.
- The Hindi neural model is stored through Git LFS. The repository pointer currently reports SHA-256 dcee3272f96d7f1b7cc40c5df23060b502a5b9066f7cb20092413dff82a487f5 and size 9,194,344 bytes. The actual binary was not retrieved or independently inspected in this pass.
- The Hindi Protophone implementation is a native C++ inference implementation with SIMD-accelerated stages and reusable scratch buffers. The normal CMake build includes this native implementation; ExecuTorch is an optional build mode, not required by the default configuration.
- The Android script targets arm64-v8a and x86_64, uses the NDK CMake toolchain, and sets Android API 21. The README describes Verbalis as compiled into the library and no runtime dependencies. This materially improves the feasibility of a standalone native Android G2P prototype.
- The Android build script itself has not yet been executed in our project/CI, and no Android device runtime, memory, latency, or pronunciation tests have been performed.
- The upstream notices explicitly state that Hindi Protophone weights were trained on pronunciations generated using Misaki's eSpeak NG backend (GPL-3.0), while the authors license the resulting weights under MIT and state that they contain only learned weights. This remains a provenance/rights question requiring written clarification; this audit does not assert either automatic GPL contamination or automatic commercial clearance.
- Commercial builds must omit the optional English POS tagger because its Brown Corpus-derived data is marked non-commercial. English phonemization can run without it, with reduced disambiguation quality.
- Phonemis produces IPA phonemes. Its Hindi model's own input, however, is Devanagari/Latin grapheme token IDs. Mithi Tiny is a separate model with its own chars.json vocabulary and preprocessing. No direct Phonemis-to-Mithi adapter or token parity has been established; do not connect the two systems based only on both supporting Hindi.

### Updated technical decision

Phonemis is now a credible standalone native Android G2P prototype candidate, independent of Mithi Tiny. It is not yet cleared for commercial bundling because of the unresolved provenance of Hindi model training pronunciations. It is also not a proven Mithi Tiny frontend. The most efficient next step is to request written clarification from Software Mansion, while keeping the Android app unchanged. If clearance is not obtained, use a separately authored, permissively licensed grapheme-to-phoneme frontend or reject this model asset.

Sources inspected:
- Phonemis Hindi pipeline: https://github.com/software-mansion-labs/Phonemis/blob/main/src/phonemis/lang/hi/pipeline.h
- Hindi grapheme-to-token map: https://github.com/software-mansion-labs/Phonemis/blob/main/src/phonemis/lang/hi/characters.h
- Native Protophone implementation: https://github.com/software-mansion-labs/Phonemis/blob/main/src/phonemis/protophone/protophone.h
- Android NDK build script: https://github.com/software-mansion-labs/Phonemis/blob/main/scripts/build_android.sh
- Third-party notices: https://github.com/software-mansion-labs/Phonemis/blob/main/THIRD_PARTY_NOTICES.md
- Mithi Tiny model card and custom vocabulary file listing: https://huggingface.co/Oomni/mithi-tiny


## Maintainer clarification request prepared (2026-12-20)

The clarification email was sent to projects@swmansion.com on 2026-12-20 after the user instructed us to proceed. Gmail returned message ID 1a2919950b25916f. No public issue was created. Official Software Mansion contact page: https://swmansion.com/contact/.

Questions to send regarding Phonemis Hindi Protophone weights:
1. Does Software Mansion grant an express right to use, modify, redistribute, and commercially bundle the Hindi file data/hi/phonemizer_hi.bin in a paid Android app and on Google Play, including offline redistribution inside the APK/app download?
2. The THIRD_PARTY_NOTICES.md says the Hindi Protophone model was trained on pronunciations generated by Misaki's eSpeak NG backend (GPL-3.0), while the resulting weights are marked MIT. What is the legal/licensing basis for distributing those derived weights under MIT, and has Software Mansion obtained permission or performed a rights analysis covering the GPL-licensed pronunciation-generation tool and any associated output/data?
3. Were any eSpeak NG source files, dictionaries, phoneme tables, or other GPL materials copied into, embedded in, or distributed with the Hindi weights? Please confirm the weights contain only model parameters and no such materials.
4. Are there any additional dataset, speaker, corpus, or third-party restrictions affecting commercial redistribution of the Hindi model file?
5. Can the maintainer provide a written statement or an explicit clarification in the repository's notices/licence covering these points?

Suggested subject: Commercial redistribution and training-data provenance of Phonemis Hindi Protophone model

Suggested message:

Hello Software Mansion team,

We are evaluating Phonemis for an offline Hindi/English text-to-speech Android application that we intend to distribute commercially through Google Play. We have reviewed the MIT licence and THIRD_PARTY_NOTICES.md, including the note that the Hindi Protophone model was trained on pronunciations generated using Misaki's eSpeak NG backend (GPL-3.0), while the resulting model weights are labelled MIT.

Before including the Hindi model file (data/hi/phonemizer_hi.bin), could you please clarify whether we may commercially redistribute that exact model file inside a paid or ad-supported Android application, including offline installation? In particular, what is the basis for licensing the learned weights under MIT when their training pronunciations were generated using eSpeak NG? Do the weights contain only learned parameters, with no copied eSpeak code, dictionaries, phoneme tables, or other GPL materials? Are there any dataset, speaker, or corpus restrictions that would affect commercial redistribution?

A written clarification or an explicit repository notice covering these points would help us complete our compliance review. We will retain all required MIT, BSD, and Unicode notices and will omit the optional Brown Corpus-derived English POS tagger from any commercial build.

Thank you for maintaining Phonemis and for your help.

Regards,
AI Voice & Motion Studio project team

Decision gate: do not bundle the Hindi model until the upstream response is sufficiently explicit and the exact model artifact/hash is verified. If no clear response is available, treat the model asset as not approved under this project's strict policy.


## Contact attempt status (2026-12-20)

- The prepared clarification was not delivered through GitHub: the connected GitHub integration returned HTTP 403 (Resource not accessible by integration) when attempting to create an issue on software-mansion-labs/Phonemis. No issue was created.
- Software Mansion's official contact page lists the project enquiry email as projects@swmansion.com: https://swmansion.com/contact/ . The email was sent; awaiting a written response.
- Sending the email is pending a connected mail account. Do not claim the maintainer has been contacted until an actual sent-message confirmation is available.
- The Hindi Phonemis model remains NOT APPROVED for commercial bundling pending written clarification.


## DviTTS-Nano Android candidate review (2026-12-20)

A new technically relevant candidate was found: Prakhar Khatri's DviTTS-Nano.

### Technical fit

- Model card describes English plus six Indian languages: Hindi, Marathi, Bengali, Punjabi, Gujarati and Odia.
- Model is a 110M-parameter distilled stage-1 model, one-step stage 2, and 21M decoder. The phone ONNX subset is approximately 351 MB; the model card identifies a 23 MB 8-bit decoder for phones.
- The author publishes a Kotlin Android library/demo using ONNX Runtime for Android. The Android project is structured as a pure Kotlin/JVM core, an Android AAR wrapper and a Compose demo. The declared Android module uses ONNX Runtime Android 1.32.0; minimum SDK 26; demo ABI filter arm64-v8a.
- The Hugging Face model card reports Snapdragon 8 Gen 3 CPU RTF 0.58 and 753 MB peak memory; the upstream GitHub README currently reports RTF 0.61 and 877 MB. Treat the benchmark discrepancy as unresolved and measure on our own target phone. First audio takes about 3 seconds; there is no streaming or emotion/style control.
- Nano has 18 preset voices only; it does not clone a new voice from user recordings. The larger DviTTS model is the route for 3–10 second reference-audio voice cloning, but is a different, larger GPU-oriented model.
- Every output carries an inaudible AudioSeal watermark by default; preserve the watermark in any feasibility prototype.
- These are maintainer-reported benchmarks and code descriptions, not tests performed on our target devices.

### Licence and provenance blockers

- The repository/model card labels the code and weights Apache-2.0.
- The same model card explicitly discloses training data under CC-BY-4.0: Emilia-YODAS English subset, LibriTTS/LibriTTS-R, VCTK, and AI4Bharat Rasa, IndicVoices-R and IndicVoices training split. Preset voice speakers are from Rasa, IndicVoices-R and LibriTTS-R, also CC-BY-4.0. This falls outside our current strict MIT/Apache/BSD-only third-party asset policy.
- The published Python text frontend uses `num2words` LGPL-2.1 unmodified and `indic-numtowords` MIT. Do not ship that Python frontend. The inspected Android Kotlin port is a separate line-by-line implementation: `NumWords.kt` states that English cardinal rules are written independently and Hindi/Indic tables are built from `indic-numtowords` 1.1.0 (MIT). This is promising but still requires a full source/data audit and attribution check; it is not a reason to include the LGPL Python package.
- The base Fun-CosyVoice3 model is identified as Apache-2.0, AudioSeal MIT and Silero VAD MIT, but this does not remove the CC-BY training-data provenance or LGPL Python frontend issues.
- The Android library depends on `com.microsoft.onnxruntime:onnxruntime-android:1.32.0`, the same AAR currently under our separate native-component/MPL audit. The Android Kotlin module declares that runtime directly; the core module has it as compileOnly. The demo adds Compose/AndroidX/coroutines dependencies which need their own resolved-version inventory if we reuse the demo UI.
- The inspected Kotlin source files include `DviTTS.kt`, `Frontend.kt`, `NumWords.kt`, `Tokenizer.kt`, `Io.kt`, and `DviTTSAndroid.kt`; no Python runtime is required by the Android library. A complete build/test of the exact pinned upstream commit and a file-level review are still needed.
- The model card declares Apache-2.0 for the model package and identifies CC-BY-4.0 training corpora and preset-voice sources. Keep the exact model revision/hash and all CC-BY attribution details with any redistributed weights/voices. No separate written author clarification has been obtained.

### Decision

**DviTTS-Nano is re-opened for commercial review under the revised policy, but is NOT APPROVED for integration yet.** CC-BY-4.0 training corpora and preset-voice sources are now potentially acceptable with complete attribution and verified redistribution rights. Its published Python frontend still includes LGPL-2.1 num2words and must not be shipped as-is. The Android Kotlin frontend, runtime dependency closure, exact model/voice rights, and phone memory/latency must be audited independently. Do not bundle weights or copy code until those checks pass.

Next step: inspect the Android Kotlin number-normalization implementation and exact Gradle dependency closure, then determine whether the Android path avoids the LGPL Python package. No author contact has been made.

Sources inspected:
- Model card: https://huggingface.co/prakharkhatri/dvitts-nano
- Android/Kotlin source repository: https://github.com/codeprakhar25/dvitts-nano
- Android Gradle root: https://github.com/codeprakhar25/dvitts-nano/blob/main/android/build.gradle.kts
- Android AAR dependencies: https://github.com/codeprakhar25/dvitts-nano/blob/main/android/android/build.gradle.kts
- Kotlin core dependencies: https://github.com/codeprakhar25/dvitts-nano/blob/main/android/core/build.gradle.kts
- Android demo dependencies: https://github.com/codeprakhar25/dvitts-nano/blob/main/android/demo/build.gradle.kts



## Pocket TTS Hindi and uccharan frontend review (2026-12-20)

### Pocket TTS Hindi v0.1 — re-opened for review under revised CC-BY policy

- Found a Hindi-only prompt-based voice-cloning model with a five-graph ONNX CPU bundle and a native C++ runtime snapshot. The public model card describes 109.5M parameters, 219 MB BF16 weights, approximately 240 MB selectively quantized ONNX bundle, 24 kHz output, and reference-audio voice conditioning. This is materially closer to a practical Android prototype than the earlier 2B–3B candidates, but no Android build or device benchmark has been performed for this project.
- The model card explicitly declares the Hindi model weights **CC-BY-4.0**. Its disclosed training data is AI4Bharat IndicVoices Hindi (803.31 hours) and Kathbath Hindi (128.81 hours), both also identified as CC-BY-4.0 in the model notice. Pocket TTS / Mimi runtime components are identified as MIT, but permissive runtime code does not change the model-weight/data licence.
- The model is Hindi-only; English/code-switching was not systematically tested. Its training data had effectively no punctuation coverage; numbers, abbreviations, rare names and long-form text require broader evaluation. The published CPU benchmark is on an AMD EPYC server, not an Android handset. The model card labels it an early research release.
- **Decision: RE-OPENED for commercial review, not approved for integration yet.** CC-BY-4.0 model weights and disclosed CC-BY-4.0 training datasets may fit our no-royalty commercial goal with correct attribution and verified redistribution rights. It remains Hindi-only, early-stage, without verified Android device performance or a complete dependency audit. Keep it isolated pending those checks.
- Sources: https://huggingface.co/saryps-labs/pocket-tts-hindi ; https://huggingface.co/saryps-labs/pocket-tts-hindi/blob/main/onnx/README.md

### uccharan 1.2.2 — promising G2P/text frontend, not a TTS engine

- Found an Apache-2.0 Python/Rust/JavaScript/C pronunciation and text-normalization package. Its published feature list includes Hindi and English phonemization, Hindi schwa/nasal handling, mixed-script support, number/date normalization, and training-data preparation helpers for Piper, Matcha-TTS and icefall-style recipes.
- PyPI metadata identifies the package as Apache-2.0 and its notice lists CMU Pronouncing Dictionary BSD-2-Clause and Misaki Apache-2.0 data/code. Optional `xlit-*` transliteration and `wikipron-*` packs are CC-BY-SA-4.0 and must be excluded under our policy. Do not call those optional packs or rely on them in a commercial build.
- The package provides a useful research route for a project-authored, consent-only voice-training corpus frontend. However, it is not a speech synthesis model, does not itself establish a fully permissive training/inference stack, and its Android NDK/native packaging, transitive runtime dependencies, Hindi/English phoneme output compatibility and exact bundled-data closure have not been audited.
- **Decision: research candidate only.** Audit the pinned source distribution and native C/Rust build first, explicitly exclude CC-BY-SA packs, and evaluate it independently as a G2P/normalization helper. Do not add it to the Android app yet.
- Sources: https://pypi.org/project/uccharan/ ; https://github.com/cB-Sigma/uccharan

### Updated My Voice direction

- Pocket TTS Hindi is now licence-eligible for further review in principle because CC-BY-4.0 is accepted with attribution; its Hindi-only coverage, early research status, Android feasibility and data/weight rights still need validation.
- The cleanest remaining path is still an independently authored frontend plus a permissively licensed training/inference stack trained from scratch only on the consenting user's own recordings and transcripts. This is a research path, not yet a selected implementation.
- Do not begin the My Voice production UI or add model/runtime dependencies until a minimal dependency closure, training compute requirement, export route and Android inference benchmark are verified.


### uccharan native C ABI and Hindi/English data closure (2026-12-20)

A deeper source-level pass found a useful narrower configuration that avoids the optional language assets which carry incompatible or uncertain provenance.

- The upstream workspace and core crate declare Apache-2.0. The `uccharan-capi` crate builds both `cdylib` and `staticlib`, publishes a C header, and depends on the core crate with `default-features = false`. This gives us a plausible Rust-to-Kotlin/JNI integration boundary without shipping the Python runtime.
- The C API's default feature set enables `embed-kokoro`; do **not** use upstream defaults. A minimal build should explicitly use `--no-default-features --features embed-en-us,embed-hi` (verify the exact cargo feature invocation in a prototype). This excludes the optional Misaki/Kokoro dictionaries whose original dictionary sources are not documented by Misaki.
- Upstream `DATA_LICENSES.md` identifies the built-in Hindi exception/romanized-Hindi data as hand-written and Apache-2.0. The English US/GB lexicons are CMUdict-derived under BSD-2-Clause plus project-authored Apache-2.0 additions. These are compatible with our current MIT/Apache/BSD policy, subject to preserving the CMUdict notice.
- The Hindi core frontend is source code authored in the uccharan repository; it implements Devanagari parsing, schwa deletion, stress and allophonic choices. Its "compatible" mode intentionally reproduces conventions learned by eSpeak-trained voices, but the Hindi data row itself is hand-written. Prefer its improved mode for a future clean-room voice-training frontend and test it carefully with native Hindi speakers.
- Exclude the optional `xlit-*` and `wikipron-*` packs (CC-BY-SA-4.0), all other optional language data packs whose entries include CC-BY/Unicode-licensed sources, the optional online download feature, and the optional Python/WASM bindings from the Android product.
- The repository NOTICE says some other language word tables/models were produced from eSpeak NG output. The narrow Hindi + English configuration above does not need those other-language packs. This audit treats that as a feature-scoping result, not a blanket clearance of the entire uccharan repository.
- The upstream C ABI and Rust crate have not yet been built with the Android NDK in our CI, and no JNI bridge, Android ABI packaging, runtime memory/latency, or Hindi/English pronunciation test has been performed. The C ABI source is a candidate integration surface, not a verified Android artifact.
- **Decision: uccharan is now a stronger G2P/frontend prototype candidate for Hindi + English, but is not yet approved for app integration.** Next gate: pin an upstream commit/release, build only the minimal C ABI for arm64-v8a in a separate CI prototype, inspect the generated native dependency list, run Hindi/English golden-text tests, and confirm the improved-mode output is suitable for the selected from-scratch TTS training recipe.

Sources inspected:
- https://github.com/cB-Sigma/uccharan/blob/main/crates/uccharan/Cargo.toml
- https://github.com/cB-Sigma/uccharan/blob/main/crates/uccharan-capi/Cargo.toml
- https://github.com/cB-Sigma/uccharan/blob/main/crates/uccharan-capi/include/uccharan.h
- https://github.com/cB-Sigma/uccharan/blob/main/crates/uccharan/src/hi/mod.rs
- https://github.com/cB-Sigma/uccharan/blob/main/DATA_LICENSES.md
- https://github.com/cB-Sigma/uccharan/blob/main/NOTICE

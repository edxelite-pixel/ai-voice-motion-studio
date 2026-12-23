# Project state — AI Voice & Motion Studio

Last updated: 2026-12-20

## Active project direction

The active project is the fresh native Android application in Kotlin + Jetpack Compose. Older Flutter/Windows project notes are historical reference only and must not be treated as the current source tree or implementation.

## Current verified baseline

- Repository: `edxelite-pixel/ai-voice-motion-studio`, branch `main`.
- Latest verified build at this checkpoint: build #100, commit `14d8f0bee1dfc6a438f36a178f996b3c77dd70d0`, completed successfully in GitHub Actions.
- App supports Hindi/English selection, text entry, text metrics, speed control, TXT/DOCX import, WAV generation through an installed Android TTS provider, saved-audio playback/share, and SRT/VTT export.
- Installed voices can be enumerated by selected language, selected by the provider's actual voice name, and previewed. Language, speed and selected voice are persisted in app-private preferences.
- App does not bundle a neural TTS model or voice pack. Offline availability and voice options depend on the installed Android TTS provider.
- Android platform TTS is a temporary compatibility/testing option only. It is not the final bundled commercial voice foundation, and the app must not imply that provider voices are licensed or supplied by this project.
- SRT/VTT cue timing is approximate in current real-world use and has been deferred. Do not spend more time changing subtitle timing until a reliable alignment strategy is selected.
- Advanced pause sliders are currently UI-only and are not applied to Android provider synthesis.
- Pronunciation dictionary is not implemented yet. Local audio history is implemented and confirmed working by the owner on-device. Batch generation (single TXT/DOCX import, paragraph/line segmentation, per-segment offline voice assignment, and separate sequential WAV outputs) is implemented and the owner confirmed on-device that different voices generate and play correctly. One-file story merge is implemented, GitHub Actions build #70 passed, and the owner confirmed on-device that the merged story plays in the correct sequence and appears in Recent Audio. Batch stop-after-current-segment control is implemented, build #71 passed, and the owner confirmed on-device that the button works.
- The Android app package ID is currently `com.edxelite.aivoicemotionstudio`.

## License and model gate

The project policy remains MIT/Apache-2.0/BSD-only for shipped third-party code and assets, with clear provenance and redistribution rights. Do not add GPL/AGPL/LGPL, non-commercial, CC-BY-NC, unclear-provenance, or research-only components.

The current license inventory is in `docs/LICENSE_AUDIT.md`. No reviewed Hindi + English neural TTS candidate has yet passed the complete model, voice, dataset, tokenizer/lexicon, phonemizer and Android-runtime audit. Do not bundle Kokoro or another candidate until the full chain is cleared.

The installed Android TTS provider and its voices are third-party components governed by their own terms. The Android TTS API does not grant rights to redistribute provider voices or establish that their use/output is cleared for every commercial purpose. Keep this provider mode temporary and do not present it as the project's own licensed voice pack.

## Planned feature: My Voice (personal voice model)

- Add a dedicated My Voice workflow so a user can create and use a personal voice model from recordings of their own voice.
- Require the user to confirm that they own the voice or have explicit, documented permission from the voice owner before recording import/training. Do not support non-consensual voice cloning.
- Provide recording/file import, audio quality checks (duration, clipping, noise and sample consistency), training progress, model preview, rename/delete, and local model storage.
- Prefer on-device training and inference. If training proves too resource-intensive for supported phones, evaluate a clearly disclosed offline desktop preparation/import workflow; do not silently upload voice recordings or use paid/cloud APIs.
- Before selecting any training stack, audit the training code, inference runtime, pretrained weights, voice/data assets, tokenizer/phonemizer/G2P/lexicons, transitive dependencies, dataset provenance, commercial-use terms, and redistribution/derivative-model rights.
- The user's ownership of a recording does not override third-party software/model/data licences. Likewise, an Apache/MIT inference runtime does not clear model weights or training data.
- Only ship third-party components/assets that pass the project's strict MIT/Apache-2.0/BSD policy and provenance review. Keep user-created recordings and trained voice models private to the user by default; export/share must be explicit.
- Do not promise that a trained model is legally cleared for redistribution just because the user supplied the recordings. Distinguish personal use of a locally trained model from redistribution of the model.

## Next work, in order

- The two major remaining product deliverables are (1) commercially cleared offline Hindi + English neural TTS and (2) a consent-gated local My Voice workflow. Keep both as the top priorities; do not spend effort on unrelated UI polish while these engine gates remain unresolved.
- Latest candidate review is documented in `docs/VOICE_ENGINE_RESEARCH_2026-12-20.md`.
- Additional audit: DviTTS-Nano has a real Kotlin/ONNX Android implementation, but its disclosed CC-BY-4.0 training/preset voice datasets and LGPL-2.1 `num2words` dependency violate our MIT/Apache/BSD-only policy; Nano itself has preset voices only, while cloning requires full GPU DviTTS. Maya 2 Native supports 3–10 second reference-audio cloning but is 2.5B / ~5 GB BF16, with multi-GB GPU serving memory and undisclosed dataset identities. Neither is approved. Personal Voice engine-neutral requirements are recorded in the research report. VoxCPM2 now has an upstream C++/GGUF on-device inference route and Hindi/English cloning, but its undisclosed training-data provenance blocks approval; its Android performance is also unverified. Do not integrate it unless both gates are resolved.

1. Keep the installed Android provider mode as a temporary compatibility/testing path; verify its user-facing generation feedback and file lifecycle.
2. Personal voice candidate audit (2026-12-20): VoxCPM2 is the closest technical match (Hindi among 30 languages; Apache-2.0 code/weights; LoRA/full fine-tuning from about 5–10 minutes), but maintainers do not disclose training dataset details, so it fails the current provenance gate and is not approved for shipping. OpenVoice is MIT but reference-audio cloning rather than persistent fine-tuning and its documented V2 native languages omit Hindi. GPT-SoVITS documents fine-tuning but its supported language list omits Hindi. StyleTTS2 has a GPL inference dependency in the default path. See `docs/LICENSE_AUDIT.md` for evidence and decisions. Do not integrate any of these candidates yet.
3. Continue searching for a Hindi-capable, fully provenance-cleared training stack. Pocket TTS Hindi has a promising compact ONNX/native shape but is rejected because its weights and disclosed Hindi training datasets are CC-BY-4.0; it is Hindi-only and not Android-benchmarked here. uccharan 1.2.2 is a promising Apache-2.0 Hindi/English G2P/text-preparation candidate. Source review found a C ABI and a narrow `--no-default-features --features embed-en-us,embed-hi` route with hand-written Apache Hindi data and BSD-2-Clause CMU English data; exclude optional Misaki/Kokoro and CC-BY-SA packs. Android NDK build, JNI packaging and device tests remain outstanding. Also investigate a clean-room ESPnet VITS/FastSpeech2 path trained from scratch only on the user's consented recordings and transcripts; ESPnet is Apache-2.0, but its full optional dependency/vocoder/text frontend chain and Android export remain unaudited. Evaluate an offline desktop preparation/training workflow with local Android model import as a feasibility path; direct 2B-model training on ordinary phones is not a realistic baseline.
4. Design the My Voice UI and data flow after the technical feasibility and licence audit; keep recording data local and consent-gated.
5. Merged story WAV and batch stop-after-current-segment: **confirmed working by owner** (sequence, playback, Recent Audio, and safe stop after the active segment).
6. Revisit accurate subtitle alignment later; do not describe current SRT/VTT timing as exact.
7. Before release: package ID decision, third-party notices/credits, dependency report review, crash diagnostics, tests, memory/battery profiling, and Play Store policy review.
8. Plan photo + audio lip-sync as a separate module only after Module 1 is stable and every model/component licence is cleared.

## Build discipline

- Preserve the known green toolchain unless a verified need requires a change.
- Build in GitHub Actions and inspect the actual run result after every code change.
- Do not claim a feature is tested on-device unless the owner has confirmed it.
- Make one focused change at a time; do not mix model integration, UI refactors and release changes in one commit.


### ESPnet VITS deeper audit result (2026-12-20)

- ESPnet core is Apache-2.0; its first-party VITS recipe supports single-speaker training. ESPnet-ONNX declares MIT and documents TTS export; ONNX Runtime has an official Android Java/Kotlin package. These are preliminary technical/licence positives, not an end-to-end approval.
- Critical blocker found: ESPnet's documented Hindi frontend `espeak_ng_hindi` invokes eSpeak, which is GPL-3.0-or-later. This is prohibited by our policy. Do not use or bundle that path.
- A clean-room route may be possible using a project-authored Hindi G2P/tokenizer and audited English frontend, training from scratch only on the consenting speaker's own recordings/transcripts, then exporting to ONNX for Android. No pretrained checkpoints or public voice corpora in that experiment.
- This route remains research-only. The exact VITS recipe scripts, all `tts`/`train` extras and transitive dependencies, exporter dependencies, custom text frontend, model quality, compute cost and Android performance remain unverified. See `docs/LICENSE_AUDIT.md` for the component table and sources.

### ESPnet VITS exact-recipe audit update (2026-12-20)

- Reviewed ESPnet's actual single-speaker LJSpeech VITS recipe, VITS training YAML and shared TTS shell pipeline at pinned ESPnet commit 1f9fddf3563da16169b051287cfad3922cfb8e4d.
- The example config says it was tested on 4 x V100 32 GB GPUs and takes around two weeks; it says a 100k-iteration model may produce reasonable results. This confirms that scratch VITS is a heavy training experiment, not a phone-first personal voice workflow. No evidence yet that a few minutes of personal recordings can produce a good scratch-trained model.
- The stock LJSpeech frontend uses phoneme tokenization, Tacotron cleaner and English G2P. The Hindi eSpeak route remains prohibited (GPL-3.0-or-later). A project-authored Unicode/grapheme frontend with ESPnet's token_type=char is worth testing, but Hindi combining marks, conjuncts, mixed Hindi-English, numerals and pronunciation quality remain unproven.
- New dependency blocker: espnet_tts_frontend has no LICENSE file in its upstream repository. Its setup.py advertises an Apache classifier and PyPI metadata currently says Apache, but an upstream discussion/issue documents the missing licence and the maintainer declined to address it. Under our strict provenance policy it is **not cleared** until an explicit licence grant/text is available.
- ESPnet's tts extra includes this frontend package and other optional dependencies. ESPnet-ONNX is MIT and supports VITS, but its default setup also depends on espnet_tts_frontend and upstream g2p-en; therefore the default exporter installation chain is not cleared.
- The ESPnet-maintained espnet-g2p-en fork does include Apache-2.0 licence text and a fork notice, but uses NLTK/CMUdict resources that need separate provenance review; it is English-only and can be avoided in a custom grapheme frontend.
- ONNX Runtime's Android Java API and MIT licence are promising; exact AAR pinning, telemetry/network-permission configuration, VITS graph compatibility and Android benchmarks remain outstanding.
- **Decision:** do not integrate ESPnet or ONNX dependencies into Android yet. At most, continue a local desktop feasibility experiment after defining a minimal pinned dependency closure and custom frontend. See docs/LICENSE_AUDIT.md for exact files and decisions.

### Public pretrained neural voice audit (2026-12-20)

- Public candidates were screened for Hindi + English, commercial terms, training-data provenance, third-party voice/model assets and Android practicality.
- Mithi Tiny is a promising size/architecture candidate on paper: Apache-2.0, 13.2M parameters, 9.9 MB quantized weights, Hindi + English and 2 built-in voices. However its published quickstart includes espeakng-loader (bundled eSpeak NG, GPL-3.0-or-later) and phonemizer-fork; full training-data provenance and Android ONNX compatibility are not established. **Research prototype candidate only; not approved for shipping.**
- Mithi v1 Edge/v2 Flash have Apache model cards and more voices, but retain the same eSpeak/phonemizer dependency concern and are larger.
- IndicF5 has an MIT model card and Hindi support, but is trained on 1,417 hours from multiple Indic corpora including CC-BY-4.0 sources; its weights are gated behind an information-sharing/acceptance flow. Not approved under the project's strict MIT/Apache/BSD-only rule.
- Indic Parler-TTS Pretrained is Apache-2.0 and supports Hindi/English, but its disclosed training table includes several CC-BY-4.0 datasets and it has 0.9B parameters. Not approved and not phone-sized.
- Indic-Speak supports 22 Indian languages + English and has a commercial-use path, but uses a custom Indic Open Model License with attribution, share-alike, hosted-service approval and scale-triggered commercial licence terms; it is a multi-billion-parameter model. Not eligible under current policy.
- Maya 2 Native is Apache-2.0 and supports Hindi/English with built-in voices, but is approximately 5 GB BF16 / 2.5B parameters, does not disclose dataset identities/composition, and lists an upstream CC-BY-4.0 Mimi component. Not approved.
- No candidate has yet passed all our gates. Next technical investigation should focus narrowly on Mithi Tiny's source/ONNX path and whether the GPL eSpeak frontend can be fully replaced; no model/runtime was added to Android.
- See docs/LICENSE_AUDIT.md for source links, detailed decisions and next checks.


### Mithi Tiny ONNX/frontend follow-up (2026-12-20)

- Inspected the public Hugging Face repository listing: its `onnx/` folder is explicitly described as compressed browser-demo files and contains multiple graphs (decoder, reader, word encoder, writer KV/memory) plus SentencePiece/mapping/voice/runtime metadata. This is not a single Android-ready model package.
- The published Tiny setup requires `espeakng-loader` and `phonemizer-fork`; eSpeak NG is GPL-3.0-or-later and remains a policy blocker. Mithi v2 Flash source independently shows eSpeak G2P used for non-English languages and as an English fallback, but the Tiny `run.py` source was not available in readable form during this pass, so Tiny's exact call graph remains unverified.
- ONNX Android compatibility, graph operators, preprocessing parity, memory, latency and output quality have not been tested. The model card does not provide a complete speech-training corpus/speaker-rights manifest.
- **Decision: Mithi Tiny remains research-only and is not approved for shipping or Android integration.** No model or ONNX runtime was added to the app. See `docs/LICENSE_AUDIT.md` for the exact artifact inventory, dependency findings and remaining verification gates.


### Community Mithi v1 Flash ONNX route (2026-12-20)

- Found an independent community ONNX conversion pack for Mithi v1 Flash, prepared for the Rustle Android app. It has Apache-2.0 LICENSE/NOTICE, three ONNX graphs and runtime constants; the author reports desktop CPU graph validation and Gujarati/English listening checks, not Android device validation.
- Its optional `no-bert` path skips IndicBERT assets, but its text frontend is explicitly not bundled and still needs phoneme IDs. The integration notes point to upstream eSpeak NG + Misaki and flag eSpeak's GPL-3.0 licence. Therefore this does not clear our primary licence blocker.
- **Research reference only, not approved for integration.** Need a clean permissive G2P/frontend, exact artifact/source/hash audit, Hindi quality checks and real Android benchmark before any adoption. See `docs/LICENSE_AUDIT.md`.


### Phonemis Hindi/English G2P investigation (2026-12-20)

- Found Software Mansion's MIT-licensed Phonemis C++ G2P library. It lists Hindi and English, has a native Android NDK build script for arm64-v8a/x86_64, bundles BSD-3-Clause xsimd, and uses MIT Verbalis v0.1.1. This is a stronger native Android frontend candidate than Python/eSpeak-based G2P packages.
- Important exclusions: Phonemis's English POS tagger derives from Brown Corpus data marked non-commercial; upstream says omit it in commercial products. The tagger is optional. Do not bundle it.
- Important unresolved Hindi issue: Phonemis's own third-party notice says its non-English neural phonemizer weights were trained on pronunciations generated by Misaki's eSpeak NG backend (GPL-3.0), while the notice declares the resulting weights MIT and says they contain only learned weights. This provenance/derivative-data position needs written clarification before our strict commercial clearance; neither a GPL conclusion nor a clean licence clearance should be assumed.
- Phonemis Hindi output is IPA; compatibility with Mithi Tiny's model-specific character/token vocabulary has not been demonstrated. No Android NDK build, model asset retrieval/hash validation, or audio-quality benchmark has been run.
- **Decision: research candidate only.** Seek written model-data rights clarification, pin and audit exact source/asset hashes, omit the non-commercial English tagger, test Android build/output, and validate Mithi token-vocabulary compatibility before considering integration. Full findings are in `docs/LICENSE_AUDIT.md`.


### DviTTS-Nano Android feasibility / licence review (2026-12-20)

- Found DviTTS-Nano, a Kotlin + ONNX Runtime Android implementation for Hindi and five other Indian languages plus English. The published phone model subset is about 351 MB; maintainer-reported Snapdragon 8 Gen 3 benchmark is 0.58 real-time factor and 753 MB peak memory. First audio takes about 3 seconds, no streaming, and only 18 preset voices are supported (no personal voice cloning in Nano).
- It is a useful architecture/benchmark reference, not a production candidate under our current licence rules: its model card discloses CC-BY-4.0 training corpora and preset voice speakers (including Rasa, IndicVoices-R, IndicVoices, LibriTTS/LibriTTS-R, VCTK and Emilia-YODAS). Our current third-party asset policy does not approve these datasets.
- The published Python frontend uses LGPL-2.1 num2words. Android has a separate Kotlin port and Gradle modules, but its complete dependency/runtime closure and number normalization implementation have not yet been audited. Do not assume the Android module is clear based only on partial Gradle review.
- The larger DviTTS sibling offers 3–10 second reference-audio cloning but is GPU-oriented; DviTTS-Nano itself is preset-only.
- **Decision: NOT APPROVED for bundling or integration.** Keep as technical reference only unless upstream can provide a separate commercially redistributable checkpoint with compatible training-data rights and we complete a source-level Android audit.
- Full findings: `docs/LICENSE_AUDIT.md`.


### Per-segment batch voice assignment (2026-12-20)

- Reverted the earlier incorrect sequential paragraph-to-WAV-only implementation. It was not the requested feature.
- Correct batch workflow now imports one TXT/DOCX file, lets the user split by paragraphs or physical lines, and presents an offline installed-voice selector for every segment.
- Each segment is synthesized sequentially with its assigned Android TTS voice and saved as its own WAV file. The voice name is included in the output filename; each successful file is added to Recent Audio history.
- Batch stops on a synthesis or storage error and reports which segment failed. The main selected voice is restored when the batch completes or fails.
- GitHub Actions run #64 (commit `321254a5c8eb8e3e501561525d38637407854ffc`) passed Android lint and debug APK build. Owner's end-to-end phone test is pending; do not mark batch as device-verified until confirmed.


### Merge batch dialogues into one story WAV (2026-12-20)

- After all batch segments finish successfully, show **Merge into One Story Audio**.
- Merge uses the saved segment files in original import order; each segment retains its own synthesized voice.
- The merger parses PCM WAV chunks, converts mono/stereo 16-bit PCM and differing sample rates to one mono PCM output format, and inserts a short 250 ms pause between dialogue segments.
- Original per-segment WAV files remain saved. The combined story WAV is also saved to Music/AI Voice Motion Studio and added to Recent Audio as “Mixed voices”.
- GitHub Actions run #70 (commit `c83116f0aad86384350e7ca8e800bb12d5742b25`) passed Android lint and debug APK build. The owner has already confirmed separate batch voices work; combined-story playback/device test remains pending.


### Batch stop-after-current-segment control (2026-12-20)

- Added a batch-only **Stop after current segment** action. It lets the active dialogue finish and save as a complete WAV, then stops before starting the next dialogue.
- This avoids cutting a WAV mid-write or leaving a corrupt partial file. Already completed segment files remain in Recent Audio. The story merge action remains unavailable for an incomplete batch.
- Device test pending; do not mark this control as verified until the owner confirms it.


### Batch stop-after-current-segment device verification (2026-12-20)

- Owner confirmed the **Stop after current segment** button works on-device.
- Build #71 / commit `604f027d249c98666285a82a2a1ad46af29113a5` passed Android lint and debug APK build in GitHub Actions.
- The batch workflow is now device-confirmed for per-segment voice generation, story merge, and safe stop-after-current behavior.

### New My Voice candidate screen (2026-12-20)

- Pocket TTS Hindi v0.1 has a compact 109.5M-parameter, approximately 240 MB selectively quantized ONNX/native CPU bundle and prompt-based Hindi voice cloning. It is **not approved** because the model weights and disclosed IndicVoices/Kathbath Hindi training sources are CC-BY-4.0; it is Hindi-only and has no project Android device benchmark.
- uccharan 1.2.2 is Apache-2.0 and supports Hindi/English phonemization and training-data preparation, but it is a frontend/helper, not a TTS engine. Native Android packaging and full dependency/data audit remain open; optional CC-BY-SA packs must be excluded.
- Next practical step: inspect uccharan's pinned source and native build/dependency closure as a standalone research audit. Do not add dependencies or production My Voice UI yet.


### uccharan native G2P source audit (2026-12-20)

- Reviewed the upstream Rust core, C ABI crate/header, Hindi source and data licence inventory.
- A narrow Hindi + English build appears compatible with the project policy: Apache-2.0 core/C ABI, hand-written Apache-2.0 Hindi data and BSD-2-Clause CMUdict-derived English lexicon. Build without default features and explicitly include only `embed-en-us,embed-hi`; do not include the optional Misaki/Kokoro dictionaries or CC-BY-SA language packs.
- The C ABI builds as `cdylib`/ `staticlib`, making Android JNI integration plausible. No NDK build, JNI bridge, ABI packaging, Android runtime or pronunciation QA has been completed.
- Next step: create an isolated arm64-v8a native build prototype with a pinned upstream revision and golden Hindi/English text tests. This is a G2P frontend only; a compatible, commercially clear TTS training/inference engine is still needed.


### Additional bilingual TTS candidate audit (2026-12-20)

- Added `docs/ADDITIONAL_TTS_CANDIDATE_AUDIT_2026-12-20.md` after reviewing Mithi v2 Flash, Mithi Tiny, Mithi v1 Edge, Spark-Somya-TTS and TruthShield VoiceGen.
- None passes all project gates. Mithi models remain blocked by eSpeak/phonemizer dependencies, incomplete training-data provenance and no verified Android + My Voice path; Spark-Somya lacks documented English support and Android CPU deployment; TruthShield lacks verified dataset/speaker rights and Android proof.
- Identified Cognegica's Hindi + English studio speech dataset as a possible clean-room training-data procurement lead. Its public listing claims commercial voice-cloning/training rights, but the contract, price, sample, legal entity and complete source/consent records have not been verified. It is **not approved data** and no purchase/contact was made.
- No model, dataset, app dependency or production UI was added. The Android app remains unchanged. Continue searching for a candidate that passes every gate; do not lower the licence policy.


### My Voice local profile contract (design-only)

- Added `docs/MY_VOICE_LOCAL_PROFILE_SPEC.md` (commit `34dfbf5e17dc6a37d57b4f90a2e3c571e1742424`). It defines an engine-neutral, app-private profile manifest, source-audio validation, consent acknowledgement, transcript handling, engine-specific artifact binding, lifecycle/deletion/export behaviour, and failure recovery.
- This is deliberately documentation-only. No My Voice UI, permissions, storage code, model, network path, or runtime dependency was added to the Android app.
- The contract distinguishes reference-audio conditioning from actual model fine-tuning and prohibits claiming a trained model unless the selected engine really trains/adapts one.
- Next: continue the clean-room training/runtime feasibility audit. Do not start app implementation until a complete model + dataset + frontend + runtime path passes licence/provenance and representative-device tests.


### ESPnet ONNX / Android route verification update

- Reviewed the official ESPnet-ONNX TTS exporter: it documents exporting a locally trained ESPnet TTS object to ONNX and generating a waveform from ONNX inference. This makes offline desktop training/export technically plausible, but does not prove our future VITS graph will export or run on Android.
- Verified ONNX Runtime's official Android Java/C++ package, Android NDK/AAR build path, CPU/NNAPI/XNNPACK options, and R8 keep-rule requirement. These are platform capabilities, not a TTS device benchmark.
- Recorded the exact remaining blockers in `docs/VOICE_ENGINE_RESEARCH_2026-12-20.md`: minimal dependency/licence closure, GPL Hindi frontend avoidance, custom Hindi/English frontend quality, vocoder graph compatibility, and real-device memory/latency/thermal/audio tests.
- Decision unchanged: no app runtime dependency or neural model integration. Continue with an isolated clean-room experiment only after the minimal training/export dependency closure is audited.


- Follow-up: ESPnet-ONNX's own MIT notice and its trained-TTS-to-ONNX export API were verified. Current ESPnet packaging separates `train` and `tts` extras and requires Python 3.12–3.13; exact pinned dependency/SBOM review is still pending. Details and official references are in the research report. Do not install the broad `all` extra or add exporter packages to Android.


### TTS candidate and clean-room training update

- Audited the MOSS TTS family: Nano has a published Android ONNX smoke sample but its 20-language list excludes Hindi; v1.5 includes Hindi + English and cloning but is an 8B / roughly 17 GB checkpoint with no verified Android path. Neither is approved.
- Verified ESPnet's official TTS recipe supports character tokens and `g2p=none`, so a future experiment may avoid the GPL eSpeak frontend. This still needs a custom Hindi/English Unicode normalization spec and human pronunciation testing.
- Important limitation: ordinary single-speaker VITS is a trained-speaker model, not zero-shot voice cloning. It cannot by itself fulfil arbitrary-user My Voice; that feature still requires a separately cleared reference-conditioned engine or a costly per-profile training design.
- The official VITS reference recipe documents testing on 4× V100 32 GB and around two weeks for the reference run. This is not a minimum hardware guarantee; no training job has been started and no dataset has been purchased.
- Full details and references: `docs/VOICE_ENGINE_RESEARCH_2026-12-20.md`. Android app remains unchanged; no new engine or dependency has been added.


- Current ESPnet upstream dependency metadata was fetched directly and captured in the research report. A positive fix is that upstream replaced redistribution-restricted kaldiio with MIT-licensed omniio. However, exact VITS import closure, transitive licences and SBOM remain open; no training environment was installed and no model training was started.
- Next gate remains a pinned minimal install/import trace and licence inventory before any smoke training. No Android code or APK changed.


### Pinned ESPnet VITS dependency-path audit (2026-12-20)

- Added `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md` after inspecting ESPnet `202612.post1` at exact commit `1f9fddf3563da16169b051287cfad3922cfb8e4d`.
- Static source inspection confirms a `char` + no-cleaner path can avoid invoking phoneme G2P/eSpeak. The reference VITS config uses linear spectrogram features and disables pitch/energy; pyworld is only imported by DIO at construction.
- The main GANTTSTask still imports JETS and JointText2Wav unconditionally. No clean import trace or dependency SBOM has been produced, so the minimal dependency closure is not proven. Candidate training flags disable matplotlib/TensorBoard/W&B and attention plots to avoid optional training packages.
- No dependency installation, training, dataset purchase, Android code change or APK build occurred. ESPnet remains a conditional clean-room experiment, not an approved production engine.


- Follow-up: verified ESPnet-ONNX has an explicit VITS exporter adapter and documents VITS as supported. Export is driven from an ESPnet Text2Speech inference object. This makes the VITS-to-ONNX route technically plausible, but a custom Hindi/English graph export and Android device benchmark remain untested. See `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md`.


- Exporter packaging follow-up: the MIT ESPnet-ONNX source declares mandatory `g2p-en`, `jamo`, and `espnet_tts_frontend` dependencies. The selected char-token route may not need them at runtime, but the normal install pulls them. `espnet_tts_frontend` PyPI metadata now advertises Apache-2.0 while its reviewed GitHub source has no LICENSE file; treat it as unresolved and avoid installing it solely for metadata. A `--no-deps`/narrow exporter path is only a candidate after import tracing. Details in `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md`.


- Exporter import-surface follow-up: static source inspection found eager imports of ASR + all TTS model families in ESPnet-ONNX package initializers. A plain `--no-deps` install may not be enough; the clean test must attempt VITS-only import with optional packages absent. If imports still pull unrelated modules, use a narrowly vendored MIT VITS exporter subset with notices, not the broad exporter package. Android ONNX opset/operator compatibility remains unproven. Full details in the minimal dependency audit.


### Parallel TTS model discovery sweep (2026-12-20)

- Added docs/MODEL_SWEEP_2026-12-20.md with a batch-discovered candidate matrix and primary sources.
- No candidate passed every strict gate. Kokoro-82M LiteRT is the strongest verified Android path (official Google MediaPipe docs, Kotlin path, Hindi+English, 295 MB, device benchmark), but upstream training data includes CC-BY audio and it has no personal voice cloning; not approved under current policy.
- Mithi Tiny/Edge/Flash are compact but require eSpeak NG/phonemizer in their published quick start and have incomplete training data provenance. Suzune/Goonj derive from Kokoro and inherit upstream data issues; Goonj also has unresolved synthetic training-audio rights. Maya 2/Swan support cloning but are too large and/or fail data rights. Other candidates fail language, licensing, data provenance, or Android proof.
- No Android code, dependencies, APK, training environment or dataset procurement changed.


### ESPnet audit follow-up — 2026-12-20

- Static source audit found eager imports of JETS + JointText2Wav in ESPnet's GAN TTS task, even for VITS-only config.
- ESPnet-ONNX also eagerly imports ASR/TTS model families; the VITS adapter has an ASR-layer helper import and uses opset-18/dynamo graph export with `torch._check`.
- No clean import trace, SBOM, package installation, training, vendoring, Android code change or APK build. Continue research only; do not integrate.


### ESPnet VITS character-token route — 2026-12-20

- New static finding: ESPnet VITS training can likely avoid G2P/eSpeak and the optional TTS frontend using `token_type=char`, `cleaner=null`, `g2p=null`, with pitch/energy disabled. G2P imports are guarded; character tokenizer does not instantiate the phoneme tokenizer.
- Candidate training install is ESPnet core + `[train]`, not `[all]`/`[tts]`; still no complete dependency SBOM or clean import trace.
- Exporter remains unresolved: eager ASR/TTS imports plus broad registry; package setup declares G2P/jamo/frontend even though char path may not use them. Need source-level licence/import closure before disposable environment.
- `espnet-tts-frontend` 0.0.4 PyPI now has Apache classifier and publish provenance, but reviewed GitHub tree still lacks standalone LICENSE; preferred path is omit it if possible.
- No dependency install, training, vendoring, Android code change or APK build.


### ESPnet dependency baseline — 2026-12-20

- Pinned ESPnet `pyproject.toml` direct runtime dependencies and `[train]` extra have been enumerated in `docs/ESPnet_VITS_MINIMAL_DEPENDENCY_AUDIT.md`.
- ESPnet uses a supported Torch set (2.11.0 / 2.13.0 / 2.14.0) and Torchaudio 2.11.0; it replaced redistribution-restricted `kaldiio` with `omniio`. Exact resolved package hashes/licences/transitives still need SBOM verification.
- Hydra MIT and OmegaConf BSD-3-Clause fit the allowed licence families; this does not clear the full dependency closure.
- Recipe shape: VITS + char tokens + no cleaner/G2P + no pitch/energy. Candidate package set is core + trimmed `[train]`, not `[all]`/`[tts]`.
- No environment install, model training, vendoring, Android change or APK build. Next gate is pinned lock + SBOM + unresolved licence review before any environment is created.


### ESPnet dependency licence triage — 2026-12-20

- Added `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md`.
- Found two strict-policy blockers in ESPnet's declared core dependency set: `librosa` is ISC and is imported by VITS' LogMel path; `tqdm` declares `MPL-2.0 AND MIT`. Neither fits the project's exact MIT/Apache/BSD allowlist.
- A local numerical test showed Torchaudio's Slaney mel filterbank can reproduce the tested librosa matrix closely (max coefficient difference 7.3e-8), so replacing librosa in a narrowly maintained ESPnet subset is technically plausible; this is not yet a patch or a training test.
- ESPnet's PyPI 202612.post1 provenance points to commit `15aec4e0a7f64609f16198e93c31345346e4c06c`; dependency metadata was compared against the earlier static-audit pin and matched in the reviewed sections. Use the attested release commit as the canonical pin for future import/SBOM work.
- No packages installed, no environment created, no model trained/exported, no Android code changed, and no APK build.
- Next gate: prove a minimal ESPnet2 VITS import closure, determine whether librosa/tqdm/model-zoo and unnecessary training extras can be omitted, then complete the exact dependency SBOM before any install.


### ESPnet VITS import-path narrowing — 2026-12-20

- Further pinned source search found no `tqdm` imports under ESPnet2 training, tasks or GAN-TTS modules; current hits are in enhancement inference and Lightning training. The Model Zoo import is lazy in the pretrained-download helper. Both may be omitted from a VITS-only random-initialization subset, pending a real import trace.
- VITS' active LogMel implementation is the confirmed librosa dependency. Other librosa references found are in optional augmentation paths. A local eight-case Torchaudio-vs-librosa mel-filterbank comparison showed max coefficient difference no greater than 1.25e-7 across tested rates/FFT/mel settings; environment was PyTorch/torchaudio 2.10.0 CPU, not the intended ESPnet-supported versions.
- Preferred next route is a narrowly maintained ESPnet2 VITS subset: replace the LogMel filterbank builder with Torchaudio and prove parity, omit unused Model Zoo/tqdm/optional training extras, then complete SBOM and import trace. No subset has been created and no dependency installation is authorised yet.
- Details: `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md`. No Android code or APK changed.


- Follow-up source inspection at the attested ESPnet release confirmed JETS/JointText2Wav are eagerly imported by the stock GAN task, but their reviewed top-level imports are PyTorch + ESPnet-local modules; no new third-party import blocker was found there. The task still imports LogMelFbank, which reaches the librosa-based LogMel module. A custom VITS-only task wrapper is not justified yet; wait for recursive import evidence.


### ESPnet WAV-only dependency audit update — 2026-12-20

- Additional pinned source review found `soundfile` imports in active ESPnet2 training modules: `sound_scp.py`, `preprocessor.py`, `collate_fn.py`, and `iterable_dataset.py`. The Python wrapper is BSD-3-Clause, but bundled `libsndfile` is LGPL and some platform wheels contain GPL codec libraries; do not use the default binary wheels under the exact MIT/Apache/BSD allowlist.
- `dataset.py` imports `omniio.kaldi` at module scope, while its archive loaders are only needed for Kaldi/Omni-IO data types. `omniio_audio.py` defers its own optional imports. A WAV-only recipe may avoid this package by making archive paths lazy.
- Preferred route is now a WAV-only research fork: use a project-authored SciPy WAV reader/writer for PCM WAV, lazy-load/remove augmentation-only SoundFile/librosa imports, avoid Omni-IO archive paths, and replace VITS LogMel's librosa filterbank with Torchaudio after exact-version parity tests.
- Added package-level licence triage table, including NumPy wheel caveat (possible bundled GPL-3.0-with-GCC-exception libgfortran), and separated training environment artifacts from Android shipped runtime. No package install or environment creation is authorised yet.
- Full evidence and exact source paths: `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md`. No Android code or APK changed.


- Further pinned import search: `torch_complex` is required by the current VITS LogMel/STFT path and is Apache-2.0; SentencePiece is imported eagerly by the generic tokenizer registry but can likely be lazy-loaded/omitted for `token_type=char`; `einops`, `filelock`, `huggingface_hub`, Hydra and OmegaConf appear unrelated to the selected VITS path and are candidates for exclusion after a clean import trace.
- Candidate minimal stack is now narrowed to Python 3.12/3.13, supported Torch + Torchaudio 2.11.0, NumPy/SciPy, PyYAML, typeguard, humanfriendly, packaging, configargparse, torch-complex, and optionally SentencePiece. This is not yet a resolved lockfile or approved installation set.
- See the updated `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md` for package-level licence findings, exact pinned import references, and WAV-only fork scope.


- A no-install SciPy WAV adapter smoke test succeeded for PCM16 and float32 round-trips; PCM24 read convention was verified (SciPy returns left-aligned int32, normalize by 2^31). A WAV-only reader/writer is feasible, but multi-column, slicing, subtype and error semantics still need unit tests before replacing ESPnet's SoundScpReader.


### PyTorch / NumPy strict-licence gate — 2026-12-20

- Checked pinned PyTorch v2.11.0 setup metadata: its runtime requirements include `typing-extensions` (PSF-2.0) and `filelock` (PyPI 3.18.0: Unlicense). Both fall outside the strict MIT / Apache-2.0 / BSD-only policy. This supersedes the earlier preliminary filelock MIT note; exact version matters.
- NumPy's official docs state that most PyPI wheels bundle OpenBLAS (BSD family) and libgfortran (GPL-3.0-with-GCC-exception); NumPy source metadata also includes 0BSD, MIT and CC0-1.0 components. A package-level BSD label is not sufficient for approval. SciPy wheels likewise need exact native-library review.
- PyTorch v2.11.0 main project source licence is BSD-3-Clause, but selected CPU/CUDA wheel contents and bundled native libraries still require an artifact-specific SBOM.
- Decision: do not install or train with the normal PyTorch/NumPy stack under the current policy. Research a narrowly maintained source-build/minimal-dependency route; if it cannot pass, reject this training stack without relaxing the user's licence rule.
- No packages installed, no environment created, no app code changed, no APK build.
- Detailed evidence and links: `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md`.

- Follow-up pinned-source check: PyTorch v2.11.0 `torch/__init__.py` imports `typing_extensions` directly at module import. PSF-2.0 is therefore a confirmed runtime blocker for unmodified PyTorch, not just metadata. A clean-room replacement shim or patch would need a complete API/import audit and regression tests; none has been attempted.


### PyTorch dependency path reassessment — 2026-12-20

- Corrected FileLock finding: FileLock 3.18.0 is Unlicense, but PyTorch 2.11.0 does not pin that version. FileLock 4.0.9 source is MIT, Python >=3.10, exports the API symbols used by inspected PyTorch paths, and declares no runtime third-party dependencies. Candidate pin 4.0.9 replaces the earlier blanket FileLock blocker, pending exact artifact/hash and regression checks.
- Python 3.13 standard library supplies the core typing symbols used by PyTorch 2.11.0 source plus `warnings.deprecated`. A first-party compatibility shim/patch may avoid the separate PSF-licensed typing-extensions package; it is not yet implemented or approved.
- No-install smoke test in the existing Python 3.13.5 + PyTorch/TorchAudio 2.10.0 CPU environment: temporary stdlib shim, FileLock blocked, `TORCHDYNAMO_DISABLE=1`; torch.nn forward/backward, AdamW step and TorchAudio MelSpectrogram passed. This is not an exact PyTorch 2.11.0 or ESPnet VITS training test.
- NumPy/SciPy wheel native-library licences, exact PyTorch/TorchAudio wheel SBOM, and the complete VITS import closure remain open. No install, training, export or Android changes.
- Full evidence: `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md`.


### NumPy/SciPy-free VITS core feasibility — 2026-12-20

- Pinned ESPnet VITS model-source audit found NumPy use in model code is relatively narrow: two `np.prod` calls, one scalar `np.log(np.exp(x)-1)`, the NumPy/Numba monotonic-alignment routine, and broad helper imports. Candidate replacements are Python `math` and a Torch-only monotonic-alignment routine.
- Pure-Python monotonic-alignment prototype exactly matched the upstream recurrence on 7,800 random valid length combinations. Torch batch wrapper matched five variable-length cases; local CPU timing ~2 ms (200×40), ~12 ms (500×100), ~35 ms (1000×150) per sample. Not yet integrated or tested in full VITS.
- Generic ESPnet dataset/preprocessor/collator import NumPy/SciPy/SoundFile/librosa/Omni-IO. A custom WAV-only Torch Dataset/collator could bypass them and avoid NumPy/SciPy entirely in the VITS experiment.
- This is a promising conditional route but needs a complete import graph, alignment tests, WAV loader, exact PyTorch 2.11.0 shim test and wheel SBOM. No packages installed, no model trained, no code fork committed, no Android changes.
- Full detail: `docs/ESPnet_DEPENDENCY_LICENSE_TRIAGE_2026-12-20.md`.


### Narrow VITS training-harness audit — 2026-12-20

- New source-structure audit: `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- Positive: generic ESPnet GAN-TTS task registration, recipe runner, generic trainer, dataset, preprocessor and collator can be bypassed with a first-party compact VITS GAN training loop and WAV-only Torch Dataset/collator.
- Remaining model import blockers: NumPy/Numba monotonic alignment, HiFi-GAN MelSpectrogramLoss, Conformer/legacy helpers and device helpers. These still require exact pinned-commit import tracing and tests.
- Important correction: the earlier section describing FileLock 3.18.0 as a blanket blocker is superseded by the later FileLock 4.0.9 MIT candidate assessment. Candidate only; exact artifact/hash and regression verification remain open. The Python 3.13 stdlib shim remains a candidate, not approved.
- Current upstream source structure was used for this architectural map; exact ESPnet release commit `15aec4e0a7f64609f16198e93c31345346e4c06c` verification remains mandatory before patching.
- No packages installed, environment created, model trained/exported, Android code changed, or APK build triggered.


### VITS import-path refinement — 2026-12-21

- Public upstream source inspection refined the mel-loss dependency: `VITS -> HiFiGAN MelSpectrogramLoss -> LogMelFbank -> LogMel -> librosa.filters.mel`; the LogMel module also imports legacy `make_pad_mask`. This is a narrow candidate for a TorchAudio Slaney/HTK-compatible matrix plus a local Torch mask helper, pending exact numerical/gradient tests.
- Corrected the text encoder map: VITS directly imports the legacy Conformer `Encoder` and `make_non_pad_mask`, not the newer ASR `ConformerEncoder`. The legacy Encoder eagerly imports `VGG2L` although VITS config uses `input_layer=None`, and also uses legacy `nets_utils.get_activation`; attention/positional/convolution helpers remain to trace.
- This source inspection was against current public upstream pages, not yet a verified exact import trace at ESPnet release pin `15aec4e0a7f64609f16198e93c31345346e4c06c`. Pin verification remains mandatory.
- No package install, environment, training, Android change or APK build.


### Exact pinned VITS source and mel parity — 2026-12-21

- Successfully fetched the previously missing ESPnet VITS, HiFi-GAN loss, LogMel, STFT, text encoder and legacy Conformer source files at release-attested commit `15aec4e0a7f64609f16198e93c31345346e4c06c`. This closes source retrieval for the listed files, but is not yet a full executable import trace.
- Confirmed exact mel-loss chain: VITS -> HiFi-GAN MelSpectrogramLoss -> LogMelFbank -> LogMel + STFT. LogMel uses librosa's default Slaney-normalized mel matrix; STFT and LogMel both import masks from broad legacy nets_utils.
- A no-install local comparison of librosa and TorchAudio Slaney-normalized filterbanks across six configurations gave maximum matrix differences from 6.89e-8 to 1.25e-7. VITS-default logmel output max difference 2.63e-6; L1-loss difference 2.98e-8; input-gradient max difference 3.32e-9.
- Experiment environment: existing PyTorch/TorchAudio 2.10.0+cpu, not target 2.11.0. Treat as encouraging parity evidence only, not final validation.
- Corrected text encoder finding: VITS uses legacy Conformer Encoder; VGG2L is eagerly imported but not instantiated with VITS input_layer=None. The high-value narrow replacement is local Torch-only get_activation/make_non_pad_mask/make_pad_mask helpers to avoid broad nets_utils/NumPy import, preserving legacy Conformer math.
- No packages installed, no environment created, no training, no Android code changes, no APK build.


### VITS pinned core import audit and Torch mask parity — 2026-12-21

- Extended exact ESPnet pin inspection through VITS generator, flow, duration predictor, posterior encoder, residual coupling, HiFi-GAN, WaveNet, alignment, device helpers and random-segment utilities at commit `15aec4e0a7f64609f16198e93c31345346e4c06c`.
- Positive: most VITS/HiFi-GAN/WaveNet model modules and random segment helpers are Torch-only at direct import level. The NumPy uses in HiFi-GAN and VITS generator are each a single `np.prod` and candidates for `math.prod`; device helper NumPy use is confined to ndarray conversion branches.
- Remaining active core blockers: NumPy/Numba monotonic alignment, broad legacy `nets_utils` import for selected mask/activation helpers, and librosa in the active HiFi-GAN mel loss path. Candidate replacements remain unintegrated.
- Candidate Torch-only padding/non-padding helper matched the exact pinned traceable helper across 720 generated shape/length combinations on existing PyTorch 2.10 CPU. No packages installed.
- This is static source inspection plus helper-level parity, not an executable full VITS import trace or training test. Exact PyTorch/TorchAudio binary licence and runtime compatibility gates remain open.
- Detailed evidence: `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- No Android code changed; no APK build triggered.

- Follow-up math parity: pinned VITS transform's scalar `np.log(np.exp(x)-1)` constant matched `math.log(math.expm1(x))` within 2.22e-16 across seven tested values (existing local Python, no install). Still requires integration and flow tests.


### NumPy/Numba-free VITS alignment candidate — 2026-12-21

- New preferred candidate: independently written Cython CPU kernel using raw contiguous Torch tensor pointers; no NumPy C API, NumPy headers or Numba/llvmlite in its runtime path.
- Built with Cython 3.2.4 + setuptools on existing Python 3.13.5/Linux environment; extension smoke-tested with NumPy imports blocked.
- Exact output match against upstream Numba recurrence on 900 randomized batched cases (float16/32/64, tie-rich values and extreme negative scores); zero-length padded batch returns zeros.
- CPU microbenchmarks for one batch: 200x40 0.039ms; 500x100 0.123ms; 1000x150 0.457ms; 1500x200 0.514ms. Similar to Numba reference in this local environment; pure Python was far slower.
- Cython official project license is Apache-2.0. Candidate is not yet integrated; Windows/MSVC, exact PyTorch 2.11, build-SBOM, multi-batch stress and pointer validation remain open.
- Detailed results: `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- No training, Android code change or APK build.


### Reproducible Cython alignment package and cross-platform CI — 2026-12-21

- Added an experimental isolated package at `research/vits_alignment/`: Cython pointer kernel, Torch wrapper, build setup, pinned build-only tools and standard-library tests. Production Android code does not import it.
- GitHub Actions run `50708575061` passed on Windows Server and Ubuntu, Python 3.13; both compiled the extension and passed the randomized/tie/zero-length/extreme-score/path-invariant tests.
- The extension build/test suite uses no NumPy or Numba. Local Torch wrapper smoke also passed while NumPy imports were blocked.
- This verifies cross-platform compilation and kernel tests, not full ESPnet VITS training, CUDA alignment or exact PyTorch 2.11 integration.
- Detailed audit: `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- No Android code changed and no APK build was triggered.


### Further VITS import-closure reductions — 2026-12-21

- Exact pinned STFT path imports ESPnet complex utilities, which eagerly import `torch_complex`; its tensor module imports NumPy at module scope. The VITS STFT inverse tensor path can use native `torch.view_as_complex` instead. A waveform round-trip comparison was exactly identical (max output difference 0; reconstruction error 7.15e-7).
- VITS also imports broad `device_funcs.py` only for `force_gatherable` at two return sites. A narrow Torch/Python-only recursive helper can cover the selected loss/stats/batch-size structure without its module-level NumPy import; nested-structure smoke test passed.
- These are candidate clean-room patches, not yet integrated. Detailed evidence in `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- Updated Cython alignment workflow run `50708691219` completed successfully on Windows and Ubuntu, Python 3.13, including the updated empty-dimension guard.


### Torch-only mel and selected Conformer closure — 2026-12-21

- Added `research/vits_alignment/vits_alignment/mel_filterbank.py`: independent Slaney/HTK filterbank implementation using only Python math + PyTorch; no librosa or torchaudio imports.
- Matrix matched TorchAudio bit-for-bit across six configurations and librosa within 6.89e-8–1.25e-7. Full waveform parity was previously measured using the exact same TorchAudio matrix; direct end-to-end run through the committed function remains pending.
- Audited exact pinned legacy Conformer helper closure. Selected transformer/Conformer/VGG2L/frontend modules are Torch-only at direct import level; the only broad `nets_utils` helper needed in the selected path is activation mapping, alongside mask helpers.
- Added `research/vits_alignment/vits_alignment/torch_compat.py` for masks, Swish/activation mapping and `force_gatherable`, avoiding the broad NumPy-importing helper modules. Local mask parity covered 144 shape/dimension combinations.
- Details: `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- No Android code changed.

- Latest research CI run `50709070366` passed on Ubuntu and Windows, Python 3.13 after adding the Torch-only mel filterbank and compatibility helper modules. The CI job compiles and tests the Cython alignment extension; the Torch-dependent helper parity script remains a local manual test because the PyTorch 2.11 binary licence gate is not yet cleared.


### PyTorch 2.11 release-tag metadata check — 2026-12-21

- Inspected exact PyTorch v2.11.0 source tag. Package metadata declares BSD-3-Clause; runtime deps are filelock, typing-extensions, setuptools<82, sympy, networkx, jinja2 and fsspec. Build dependencies are broader.
- Source exposes reduced-build switches including USE_NUMPY=0, USE_CUDA=0 and USE_MKLDNN=0. A minimal CPU build is a possible fallback if the wheel/native SBOM cannot meet policy.
- Do not confuse current PyTorch main-branch composite SPDX metadata with the release-tagged v2.11.0 metadata. Exact binary wheel SBOM remains open; no install/build attempted.
- Latest cross-platform research CI run `50709199761` passed on Windows and Ubuntu, including Cython compile, Torch helper Python syntax checks and alignment tests.


### VITS import-closure follow-up (2026-12-21)

- Exact ESPnet VITS call sites at pinned commit `15aec4e0a7f64609f16198e93c31345346e4c06c` confirm the narrow helper requirements: `make_non_pad_mask` in TextEncoder and PosteriorEncoder, `make_pad_mask(olens, output, 1)` in STFT, and `force_gatherable((loss, stats, batch_size), loss.device)` in both generator/discriminator loss returns. The minimal loop must pass only Torch tensors and Python scalars to the replacement gather helper.
- Updated `research/vits_alignment/vits_alignment/torch_compat.py` for `make_pad_mask` edge semantics (explicit maxlen, dimension-zero rejection and reference-batch validation) and added local Torch regression cases. These optional Torch tests have not yet been run; the existing cross-platform CI only syntax-checks this module.
- PyTorch 2.11 default Linux PyPI wheels use CUDA 13.0; official CPU-only wheels are available. CUDA/cuDNN are under NVIDIA SDK agreements and are outside the project's MIT/Apache/BSD-only policy. Do not use CUDA wheels. The CPU wheel remains unapproved until its exact artifact and bundled native-library SBOM are audited. See `docs/VITS_NARROW_IMPORT_AUDIT_2026-12-20.md`.
- No dependencies installed, no training environment created, no model training, no Android code change and no APK build.


### VITS mel frontend follow-up (2026-12-21)

- Added a first-party Torch-only `LogMelFbank` prototype at `research/vits_alignment/vits_alignment/vits_mel.py`. It is intended to replace the single `LogMelFbank` import in the pinned ESPnet HiFi-GAN loss module, allowing the rest of its loss functions to remain unchanged while removing `librosa`, `torch_complex`, `torchaudio` and broad ESPnet STFT/mask imports from this mel path.
- Local Python 3.13.5 / Torch 2.10 CPU parity prototype across four Slaney/HTK audio configurations: feature lengths exact; max log-mel feature difference 1.76e-6 to 5.30e-6; max input-gradient difference 7.23e-11 to 1.13e-10. Manual regression test added but not yet run from the committed repository checkout. This is frontend parity only, not a VITS model/training result.
- CPU-only PyTorch 2.11 wheels are published for Python 3.13 on Windows x64 and Linux x86_64; the exact wheel contents and native SBOM are still unaudited. CUDA 13/cuDNN wheels remain outside the strict MIT/Apache/BSD policy. No package install or environment creation.
- Research CI now syntax-checks the new frontend; run #12 is pending at this checkpoint. No Android code or APK changes.


- Exact PyTorch 2.11 CPU wheel index includes Python 3.13 Windows x64 and Linux x86_64 artifacts. PyTorch's v2.11 wheel build regenerates a combined licence notice from the populated third-party source tree; the checked-in source `LICENSES_BUNDLED.txt` alone is not a wheel SBOM. The actual CPU wheel has not been downloaded or approved. Next artifact audit requires generated licence bundle, RECORD, native binaries, transitive runtime requirements and locally computed SHA256.


- Research CI verification: run #12 (`50710209784`) passed on Ubuntu + Windows for the VITS frontend syntax and Cython kernel tests; run #13 (`50710309337`) also passed on both platforms and additionally syntax-checked the optional PyTorch parity test files. These runs do **not** execute the optional Torch/librosa parity tests or build the Android APK.


### Reproducible VITS patch preparation (2026-12-21)

- Added `research/vits_alignment/apply_espnet_narrow_patches.py`. It refuses any ESPnet source revision other than the release-attested commit `15aec4e0a7f64609f16198e93c31345346e4c06c`, checks all expected source snippets before writing any files, and defaults to dry-run. It prepares eight focused import/math changes to connect the Torch-only mel frontend, Torch helpers and Cython monotonic alignment kernel to the VITS source.
- Added synthetic tests proving the patch preparation detects duplicate/missing source snippets and does not write partial changes. Research CI run #15 (`50710510652`) passed on Ubuntu and Windows, including the new patch-script tests and syntax checks.
- The script has not been run against a real ESPnet checkout. No ESPnet source was modified, no PyTorch package installed, no VITS training executed, and no Android code/APK changed.

### VITS import-closure + PyTorch wheel audit checkpoint (2026-12-21)

- The pinned ESPnet patch script now applies nine exact source edits at commit `15aec4e0a7f64609f16198e93c31345346e4c06c`. It replaces the selected NumPy/librosa/torch_complex paths with first-party Torch helpers and Cython alignment, and removes the optional eager FlashAttention import from the default Conformer attention module.
- Corrected AST import scanner now follows both ESPnet modules and the copied first-party `vits_alignment` package. Latest report traversed 38 Python modules from `espnet2.gan_tts.vits.vits`, found zero forbidden imports and zero unresolved ESPnet imports. It does not cover dynamic imports or compiled extension internals.
- Research workflow run #49 (`50712520005`) passed all five jobs on Ubuntu + Windows: Cython build/tests, exact ESPnet patch application, 38-module static import audit, patched-source syntax compile, and Linux/Windows PyTorch CPU wheel artifact audits.
- PyTorch 2.11.0 official CPU wheels were downloaded only inside CI and inspected, not installed. Linux wheel SHA256 `45025d7752dbc6b4c784c03afaee9c5f19730ce084b2e43fc9a2fe1677d9ff86`; Windows wheel SHA256 `ed70d4a4fc9f8b826c02fa1a9800a83820fb2fa6ae607680b53390f9ef394d85`. Both RECORD inventories verify, but neither wheel passes the exact MIT/Apache-2.0/BSD policy: Linux bundles required `libgomp.so.1` (GPLv3 with GCC Runtime Library Exception) and both include SLEEF BSL-1.0 plus exception-labelled third-party components. Windows `torch_cpu.dll` requires `libiomp5md.dll`, whose exact binary licence provenance is still unmapped. See `docs/PYTORCH_CPU_WHEEL_AUDIT_2026-12-21.md`.
- PyTorch metadata also requires `typing-extensions>=4.10.0` (PSF-2.0); no dependency was installed. A source build with `USE_OPENMP=OFF` is a candidate to avoid libgomp, but SLEEF remains required by pinned ATen CMake and needs a policy-approved replacement or explicit allowlist decision.
- No PyTorch package installed, no VITS model runtime/training test, no Android code change and no APK build. Android app remains untouched while the training framework licence gate is unresolved.


### PyTorch CPU training stack follow-up (2026-12-21)

- Official PyTorch 2.11 CPU wheels remain unapproved: Linux bundles GPLv3+GCC-exception `libgomp`; Windows OpenMP DLL provenance is unresolved and the wheel contains BSL/exception-labelled dependencies.
- Exact v2.11.0 source pins SLEEF to BSL-1.0. Desktop ATen CMake links SLEEF by default; `USE_SYSTEM_SLEEF` only switches to a system copy. `USE_OPENMP=OFF` is supported, but does not remove SLEEF.
- A narrow x86_64 experiment may be possible by disabling AVX2/AVX512 compiler capability checks, patching the ATen SLEEF dependency guard, and testing a DEFAULT-only CPU build. This is not yet built or approved; VITS training speed and all remaining JIT/Inductor paths must be tested.
- fmt is pinned to an MIT licence with an optional additional exception; retain the MIT notice and keep the exception flagged for explicit policy review.
- Detailed source-build feasibility and exact pins: `docs/PYTORCH_SOURCE_BUILD_FEASIBILITY_2026-12-21.md`. The wheel artifact audit remains in `docs/PYTORCH_CPU_WHEEL_AUDIT_2026-12-21.md`.
- No PyTorch package was installed, no training was run, and Android app code was not changed. Latest verified Android build remains #100.


### Upstream scalar-only CPU build option discovered (2026-12-21)

- Positive finding: current PyTorch development branch documents `USE_CPU_VECTORIZATION=0`, which disables AVX2/AVX512/VSX/ZVECTOR/SVE variants and builds scalar DEFAULT kernels. Upstream's minimal CPU build example includes it.
- Version caution: this setting was not present in the pinned v2.11.0 source snapshot, so it must not be assumed available there.
- SLEEF is still linked by current desktop ATen CMake even with vectorization disabled; a narrow conditional CMake patch and full binary/import audit are still required.
- Upstream says scalar-only builds are for correctness/dispatch work, not CPU benchmarking. Training speed is therefore a major open risk.
- Details: `docs/PYTORCH_SOURCE_BUILD_FEASIBILITY_2026-12-21.md`.
- No app changes, no package install, no training run, and no APK build.


### Stable PyTorch scalar-build path confirmed (2026-12-21)

- Better news: PyTorch v2.16.0 (released 2026-12-17) includes the documented USE_CPU_VECTORIZATION=0 setting; this is now confirmed in a stable release, not only current main. It omits AVX2/AVX512/VSX/ZVECTOR/SVE CPU dispatch variants and keeps DEFAULT scalar kernels. Upstream warns this mode is for correctness/dispatch, not CPU benchmarking.
- v2.16.0 still pins SLEEF to 5a1d179df9cf652951b59010a2d2075372d67f68 (BSL-1.0), and desktop ATen CMake still links it unconditionally. So the release does not itself pass our licence gate.
- A Linux x86_64-only experiment now looks more concrete: disable CPU vectorization and optional LLVM, then apply a narrow CMake guard to omit SLEEF only for that configuration. The LLVM TensorExpr intrinsic source has x86 SLEEF declarations under TORCH_ENABLE_LLVM; therefore USE_LLVM=0 is part of the proposed experiment.
- Still unbuilt: must inspect generated capability lists, compile commands, symbols and ELF dependencies, then run tensor math/autograd and patched ESPnet VITS forward/backward tests and measure throughput. No PyTorch package install or training has happened.
- Full details and exact source pins: docs/PYTORCH_SOURCE_BUILD_FEASIBILITY_2026-12-21.md.
- No Android code change and no APK build; latest verified app build remains #100.


### Guarded PyTorch scalar-x86 SLEEF patch CI passed (2026-12-21)

- Added a research-only patch script pinned to PyTorch v2.16.0 commit 27e20e8715c941909a0fabc8d9efb408936a04b1. It skips ATen SLEEF setup only for Linux x86_64 + USE_CPU_VECTORIZATION=0 + USE_LLVM disabled; other configurations preserve upstream behavior.
- Added tests for guard conditions, unexpected source shape and re-application, plus a dedicated workflow that checks out the exact PyTorch CMake file and validates/applies the patch.
- Workflow run #2 (50715385023) passed: 3 unit tests, Python syntax checks, exact upstream source checkout, dry-run and patch application.
- This confirms patch reproducibility, not a PyTorch build. No CMake configure, compile, binary/ELF audit, Torch install, VITS run or training benchmark has happened. SLEEF remains unapproved until those gates pass.
- Files: research/torch_source_build/README.md, patch_scalar_x86_sleef.py, tests/test_patch_scalar_x86_sleef.py, .github/workflows/torch-source-build-patch.yml.
- Android app code is unchanged; latest verified Android app build remains #100.


- Follow-up source check confirmed SLEEF includes/calls in the four x86 AVX2/AVX512 float/double vector headers are guarded by CPU_CAPABILITY_AVX2 / CPU_CAPABILITY_AVX512. With upstream scalar-only codegen, those variants are omitted; LLVM TensorExpr remains separately excluded. Details added to the source-build feasibility report.


### Pinned scalar-build contract audit passed (2026-12-21)

- Expanded the PyTorch v2.16.0 research workflow to verify exact source-level build contracts: generic forwarding of `USE_*` environment variables, scalar-only guards for AVX512/AVX2/VSX/ZVECTOR/SVE256, and the guarded SLEEF CMake bypass.
- Workflow run #5 (`50721711586`) passed, including unit tests, syntax checks, exact upstream source checkout, patch application and static contract audit.
- Confirmed `USE_LLVM=0` is forwarded to CMake by the generic `USE_*` rule; `USE_CPU_VECTORIZATION=0` is read directly by Codegen. This is source-level evidence only.
- Found the pinned v2.16.0 configure-only route: `python tools/build_libtorch.py --rerun-cmake --cmake-only`. This is separate from the removed setup.py `CMAKE_ONLY` environment switch; it configures CMake and exits before compilation.
- Next bounded experiment: run that command in CI with the exact patched source, complete submodules and minimal CPU-only settings. No CMake configure/compile has yet run; no PyTorch install, VITS runtime/training or benchmark. No Android source change; latest verified Android app build remains #100.
- Details: `docs/PYTORCH_SOURCE_BUILD_FEASIBILITY_2026-12-21.md`; checker: `research/torch_source_build/verify_scalar_build_contract.py`.


### PyTorch scalar-x86 configure-only milestone (2026-12-21)

- Positive result: GitHub Actions run #7 (`50721884321`) completed successfully on Ubuntu 24.04 for the exact PyTorch v2.16.0 source commit `27e20e8715c941909a0fabc8d9efb408936a04b1`, including all submodules. The guarded Linux x86_64 scalar-only SLEEF patch applied, and `python tools/build_libtorch.py --rerun-cmake --cmake-only` generated a valid CMake build tree.
- This is a configure result only: no PyTorch C++ target was compiled, no wheel/package was produced, and no Torch import, autograd or VITS forward/backward test was run. It does not clear the SLEEF licence or the complete native dependency closure.
- Follow-up run #8 (`50725662647`) passed: native C10 target compiled and linked `libc10.so`; `readelf -d` found no direct SLEEF or `libgomp` dependency. CI artifact `pytorch-scalar-c10-audit` (ID `17405789133`) preserves the CMake cache, Ninja graph and dynamic-section report.
- Next bounded validation: audit the generated Ninja graph and compile ATen CPU libraries under the same scalar-only settings, then inspect resulting archives/shared libraries for SLEEF symbols. C10 success does not yet prove ATen/full PyTorch closure or VITS functionality.
- No Android app code changed and no APK was built. The previously verified Android baseline remains build #100.

### PyTorch scalar-x86 native CPU target attempt (2026-12-21)

- Workflow run #9 (`50729054966`) completed with patch-validation PASS and configure-only job failure at the native CPU library step. CMake configure, C10 compilation/link, and generated Ninja graph SLEEF audit all passed.
- The failure was a workflow target-name mismatch: `cmake --build build --target ATen` returned `unknown target 'ATen'`. It was not a compiler or source-code failure. No ATen/torch_cpu library was built and no SLEEF binary-symbol audit was produced.
- The workflow definition has since been corrected to enumerate targets and build `torch_cpu`, then inspect `libtorch_cpu.so` for unresolved SLEEF symbols and direct SLEEF/libgomp dependencies. This corrected workflow still needs a fresh run; do not treat it as passed yet.
- No PyTorch package install, Torch runtime/autograd or VITS forward/backward test, training benchmark, Android code change, or APK build. Latest verified Android baseline remains build #100.

### Full scalar PyTorch CPU runtime compiled (2026-12-21)

- Positive result: workflow run #12 (`50732977840`) completed successfully on Ubuntu 24.04 for exact PyTorch v2.16.0 source commit `27e20e8715c941909a0fabc8d9efb408936a04b1`, with the guarded Linux x86_64 scalar-only patch.
- Generated Ninja graph had no SLEEF reference. C10 and full `torch_cpu` target compiled and linked; the Ninja build completed 1,259 actions.
- Post-build binary audit passed: `libtorch_cpu.so` had no unresolved SLEEF symbols and no direct SLEEF or `libgomp` dynamic dependency. Its direct dependencies include `libopenblas.so.0`, `libc10.so`, and standard system C/C++ libraries, which still need licence/dependency review.
- Audit artifact: `pytorch-scalar-cpu-runtime-audit`, ID `17412207957`.
- Next test added: compile and run a C++ ATen tensor/autograd smoke test against this runtime. The new run is pending.
- This does not yet prove Python `import torch`, patched ESPnet VITS execution, practical training speed, complete dependency/licence closure or shipping approval. No Android code changed; latest verified Android app build remains #100.

### Scalar PyTorch smoke-test diagnostics and licence boundary (2026-12-21)

- Workflow run #16 (`50759938652`) successfully compiled the scalar-only `torch_cpu` runtime and passed the no-SLEEF-symbol / no-direct-SLEEF-or-libgomp-dependency checks, but the following C++ tensor/autograd smoke step exited 1 before emitting its expected PASS marker. The available log did not include the executable's diagnostic output, so this is an unresolved test failure, not evidence that autograd itself is broken.
- Added checkpoint messages to the smoke executable and hardened the workflow to capture `ldd` output, executable exit status, a 120-second timeout, and an always-run evidence upload. Diagnostic workflow run #20 (`50816789586`) was started by the push; patch-validation passed, while exact PyTorch source/submodule checkout was still in progress at the latest check.
- The scalar PyTorch source build remains a **research-only feasibility experiment**. No PyTorch package or model was installed, no third-party model/weights/voice data were copied into Android, and no production Android source or APK was changed.
- Licence boundary remains unchanged: only MIT/Apache-2.0/BSD components with clear provenance may enter shipped app/runtime/assets. The pinned SLEEF BSL-1.0 source is outside the allowlist and is not approved; the experiment's narrow CMake guard omits its build/link path for this one Linux x86_64 scalar configuration. A successful compile does not clear PyTorch's full transitive dependency notices, native libraries, BLAS, Python dependencies or any other licence/provenance question.
- Do not promote this route or integrate ESPnet/PyTorch into Android until the runtime smoke test, Python import, patched VITS forward/backward, full dependency/SBOM audit, and practical performance gates all pass. Latest verified Android build remains #100.


### Additional candidate sweep — Chatterbox and compact Hindi Pocket TTS (2026-12-21)

- Chatterbox Multilingual V3 is advertised at 500M parameters with Hindi + English and cross-language voice cloning under the upstream MIT project, but its training dataset identities/collection methods are undisclosed, the NVIDIA model card targets GPU deployment, Android ARM64 performance is unverified, and upstream says the project was retired/archived in August 2026. Not approved.
- Chatterbox-Nano is 110M and advertised for CPU/on-device use, but is English-only; the separate Hindi single-language pack does not make one bilingual engine. Not approved.
- A community 86 MB 4-bit Hindi Pocket TTS checkpoint advertises MIT, but is Hindi-only and its checkpoint/base-model/voice/training-data lineage is not fully cleared. Not approved.
- Detailed candidate evidence and source links: `docs/ADDITIONAL_TTS_CANDIDATE_AUDIT_2026-12-20.md`. No Android source or APK changed.

### PyTorch scalar runtime diagnostic run #20 update (2026-12-21)

- Run #20 (`50816789586`) patch-validation passed; exact PyTorch v2.16.0 checkout, guarded patch, configure-only and C10 compile all passed. The full `torch_cpu` compile step remained in progress at the latest check; the C++ tensor/autograd smoke step had not started. No new result can yet be claimed.
- The previous full CPU runtime compile in run #12 remains the verified result; the earlier smoke failure from run #16 remains unresolved. Do not claim the tensor/autograd test passes until a run emits the explicit PASS marker and succeeds.
- No Python Torch package was installed, no ESPnet VITS forward/backward test or training was run, and no Android code/APK changed. Latest verified Android build remains #100.


### PyTorch scalar smoke-test path correction (2026-12-21)

- Diagnostic run #20 (`50816789586`) compiled and linked `torch_cpu`; its binary checks again found no direct SLEEF/libgomp dependency and no unresolved SLEEF symbols. The tensor/autograd smoke step failed before the executable was compiled or run.
- Root cause identified from the pinned PyTorch v2.16.0 `aten/src/ATen/CMakeLists.txt`: `Config.h` is generated into the source tree at `aten/src/ATen/Config.h`, not `build/aten/src/ATen/Config.h`. The workflow's precondition checked the wrong location, so this was a workflow path error, not an autograd failure.
- Corrected the workflow to check the source-tree generated header, explicitly capture compiler output/status, and include smoke build/runtime/dependency diagnostics in the artifact. Fix commit: `db5022931c1f553db55959ae391ead9c76b27051`.
- A fresh run against this corrected commit is still required. No Python package/import, ESPnet VITS forward/backward, training or Android build has been run. Latest verified Android build remains #100.


### Scalar PyTorch Python-binding milestone (2026-12-22)

- Workflow run #32 (`50992470459`) passed both `configure-only` and `patch-validation`. The configure job built scalar `torch_cpu`, passed C++ tensor/autograd and VITS-style operator smoke tests, then compiled `libtorch_python.so` with `BUILD_PYTHON=ON`. The binding's direct ELF dependencies had no direct SLEEF or libgomp reference; it still links the scalar runtime and system/OpenBLAS libraries.
- This is **Python binding compilation only**; it is not yet a successful `import torch`. The next CI step now builds the thin `torch._C` extension and runs a Python import/tensor/autograd smoke test. That new step is committed but its run has not yet been verified.
- Remaining feasibility gates after import: execute the pinned patched ESPnet VITS model forward/backward in Python; audit the complete build/runtime dependency and licence closure (including OpenBLAS, libgfortran, Python dependencies and notices); measure realistic training throughput and peak memory. If those pass, separately test ONNX export and Android ARM64 inference, audio quality and device performance.
- No Android app source changed and no APK was built. The PyTorch route remains experimental and is not approved for shipping.

### Offline-first / upstream-owner independence checkpoint (2026-12-23)

- Added `docs/OFFLINE_FIRST_OWNER_INDEPENDENT_MODEL_PLAN_2026-12-23.md`. It records the required local model-import, archive/hash/manifest verification, app-private atomic install, airplane-mode acceptance, dependency provenance, and recovery behaviour if an upstream API, repository, or download host disappears.
- Key distinction: local DviTTS inference does not depend on an inference API once the model is present. Losing the upstream download link affects future acquisition, not already-installed model files. A project-controlled redistribution mirror is permitted only after model/voice redistribution rights are confirmed; a Git mirror is not a licence grant.
- DviTTS-Nano has passed package integrity checks and the user's Samsung SM-S928B Hindi/English phone test, but this is not production integration or universal Android support.
- Production app remains unchanged and continues to use the installed Android TTS provider. Do not add DviTTS or ONNX Runtime to production until model/voice asset rights, attribution and exact ONNX Runtime native SBOM/source obligations are cleared.
- Next step: complete the asset-level model/voice redistribution review and exact ONNX Runtime native component inventory; then prototype local document-picker import and airplane-mode inference in the isolated research app.

### Safe offline model-import research checkpoint (2026-12-23)

- Audited DviTTS-Nano's pinned Android `ModelStore.unpack()` implementation and found a data-safety flaw: it deletes the active model directory before extraction and manifest verification. A failed replacement can therefore remove a previously working model. It also lacks a pinned archive SHA-256 and uses a weak ZIP path check.
- Added an isolated project-side helper, `app/src/main/java/com/edxelite/aivoicemotionstudio/model/VerifiedModelInstaller.kt`, with archive SHA-256 verification, size/entry limits, safe staging extraction, ZIP-slip/duplicate-path checks, manifest MD5 verification, and backup/rollback activation. It is **not wired into production UI or TTS**.
- Added unit tests for successful install, wrong archive hash, ZIP-slip, and manifest mismatch; failed installs must preserve the previous model.
- Initial CI run #110 (`51274773144`) failed on a Kotlin invalid escape in the NUL-path check. That was fixed, along with manifest whitespace parsing and rollback handling. Fresh CI run #114 (`51275062665`) is the current verification run; inspect its final status before treating the helper as build-tested.
- Detailed findings: `docs/SAFE_OFFLINE_MODEL_IMPORTER_AUDIT_2026-12-23.md`.
- Next: confirm the real DviTTS manifest shape and required model-file allowlist, pass CI, then test import only in an isolated research flow. Production TTS remains unchanged. Model/voice redistribution rights and ONNX Runtime native SBOM remain open release gates.


### DviTTS safe model-import validation update (2026-12-23)

- Android build #119 (`51279153085`) completed successfully on commit `a90581d84e3f917ca22cb2397d3c22fbd691a4e2`. Android lint, debug APK assembly, dependency report capture and artifact upload all passed.
- The isolated `VerifiedModelInstaller` now checks DviTTS-Nano's required package layout: config/manifest, tokenizer, text map, constants, voice index, at least one voice embedding, and config-declared s1/mf/dec/wm/vad ONNX graphs. Required model assets must be covered by the publisher manifest.
- Synthetic DviTTS-style package tests are included in the green build. This validates the helper's expected synthetic structure only; the real upstream model archive has **not** yet been inspected against the helper.
- The helper remains isolated and is not connected to production UI or TTS. Production Android app continues to use the installed Android TTS provider.
- Detailed checkpoint: `docs/SAFE_OFFLINE_MODEL_IMPORTER_AUDIT_2026-12-23.md`.
- Next bounded step: inspect pinned upstream Android loader/config metadata and obtain the actual phone-only model archive to compare its file list, manifest and config with the importer. Keep the model/voice redistribution and ONNX Runtime native SBOM/licence gates open; do not integrate into production yet.


### DviTTS phone-only importer test follow-up (2026-12-23)

- Android build #121 (`51287341117`) passed with the isolated model importer allowing absent manifest entries only when marked `laptop_only: true`; any present optional file is still checksum-verified.
- The upstream Kotlin frontend requirement for `frontend_numwords.json` is now reflected in the required asset list and synthetic fixture. The fixture now covers 11 manifest-verified assets.
- Android build #123 (`51291502169`) passed on commit `484c1ab1e08159317b47aa81197c7a00cb11e212`, including lint, debug APK assembly, dependency report capture and artifact upload.
- This is synthetic-package CI validation only. The real phone-only model ZIP/config/manifest has not yet been fetched and validated. The helper remains disconnected from production UI/TTS; production continues using the installed Android TTS provider.
- Next: obtain and hash the exact phone-only archive, verify its real manifest/config/file layout, then continue asset redistribution and ONNX Runtime native SBOM/licence review. Do not integrate into production before those gates pass.


### Real DviTTS-Nano phone-only package audit (2026-12-23)

- Added a dedicated GitHub Actions workflow to download the official Hugging Face phone-only snapshot, resolve/pin the actual model revision, verify the publisher manifest and package layout, and produce a locally repacked ZIP SHA-256 without uploading or committing model binaries.
- Successful run #4 (`51298100781`) pinned Hugging Face revision `64d8dc359770a59ec46cbc1a1d2e19390119330f`. Manifest MD5 mismatches: **0**; missing required files: **0**; required frontend/voice assets and config-declared ONNX graphs passed.
- The three absent manifest entries were explicitly marked laptop-only: `dec_lite_fp32.onnx`, `s1_q8_0.gguf`, and `wm_fp32.onnx`. The phone-only exclusion check passed.
- The locally repacked phone-only ZIP was 214,071,159 bytes with SHA-256 `0a02db793689d2623f483aad2c3d39411b2c0f86d854ee883cd5a25f8f057b03`. This is not an upstream-hosted ZIP hash; it identifies the workflow-generated archive.
- Audit evidence artifact ID: `17647646109` (report/hash only; model binaries were not redistributed).
- This validates real package structure and manifest integrity, but not yet actual Android ONNX inference with this exact snapshot, model/voice redistribution rights, or ONNX Runtime native SBOM/licence closure. The isolated helper remains disconnected from production UI/TTS; production still uses the installed Android TTS provider.
- Next: use the exact pinned snapshot and ZIP hash for an isolated Android import + offline inference test, while separately resolving model/voice asset rights and the ONNX Runtime native component inventory. Do not integrate into production before those gates pass.

### Real DviTTS archive installer + ONNX graph validation (2026-12-23)

- Workflow run 51299167227 passed on commit f68e9c52e4ca8d132cf710ac9efe5529f1a606c8. The actual 214 MB phone-only archive from Hugging Face revision 64d8dc359770a59ec46cbc1a1d2e19390119330f passed the Kotlin VerifiedModelInstaller test.
- Added a pinned ONNX 1.19.0 static audit; all five config-declared real graphs passed ONNX checker validation and their input/output metadata was captured.
- This does not yet prove Android ONNX Runtime can load/execute these graphs or generate speech end-to-end. No production TTS integration was made.
- Detected that ZIP timestamps/metadata made the locally repacked archive SHA-256 vary between runs even though the ZIP byte count matched. Fixed ZIP timestamps, permissions and compression settings, then pinned and rechecked the exact model revision. Run 51300014663 passed the explicit reproducibility check: ZIP 214,072,079 bytes, SHA-256 cf639350a59f88aadee224a6954ef49468f43fce485a2da91edc6c9f8b9e3389. This is a local repack hash, not an upstream-hosted ZIP hash.
- Audit report/hash artifact ID: 17648610784; no model binaries were uploaded.
- Next: build an isolated Android model-probe flow to import the exact pinned package, load the five real ONNX sessions, and proceed to actual CPU inference. Keep model/voice redistribution and ONNX Runtime native SBOM/licence gates open. Production app remains unchanged and uses Android system TTS.
- Detailed record: docs/SAFE_OFFLINE_MODEL_IMPORTER_AUDIT_2026-12-23.md.

### Isolated real DviTTS Android probe APK (2026-12-23)

- Built an isolated research APK in workflow run 51307464720 (commit e51c91cd940ffa901f8323af84683b0734522640). All steps passed and the APK artifact uploaded successfully.
- Artifact ID: 17649744697 (`android-dvitts-real-model-probe`). APK size: 151,964,195 bytes. APK SHA-256: `fa7580041689ca6778840ee1d087976b937e57338c9eb981a13bf481dd1659e6`.
- APK imports a user-selected model ZIP using the verified installer, creates ONNX Runtime Android 1.32.0 sessions for all five real graphs, and runs a small real Silero VAD CPU inference. Other four synthesis graphs are session-load tested only.
- This APK is research-only and not wired into production. Physical-phone testing is still pending. The user must supply a ZIP made from the official reviewed HF snapshot revision `64d8dc359770a59ec46cbc1a1d2e19390119330f`; model binaries are not bundled in the APK/artifact.
- Next: run the APK on the phone, review all five session-load results and VAD inference, then proceed to full DviTTS synthesis only after addressing input contracts and memory. Keep redistribution and ONNX Runtime native SBOM/licence gates open.
- Detailed steps and limits: `research/android-onnx-smoke-app/README.md`; detailed audit: `docs/SAFE_OFFLINE_MODEL_IMPORTER_AUDIT_2026-12-23.md`.

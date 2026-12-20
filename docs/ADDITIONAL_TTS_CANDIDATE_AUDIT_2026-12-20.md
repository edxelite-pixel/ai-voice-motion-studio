# Additional Hindi-English TTS candidate audit

Reviewed: 2026-12-20

## Decision

**No newly reviewed candidate passes the complete project gate. Do not integrate any of these models.** This review does not change the current Android app or add model/runtime dependencies.

Project gates:
- Offline Android ARM64 inference with practical memory, speed and quality.
- Hindi and English from the same engine.
- MIT / Apache-2.0 / BSD-only shipped code, weights, voices, datasets and dependencies.
- Explicit training-data and speaker/voice provenance.
- My Voice support using a locally supplied reference recording or an approved personal adaptation workflow.

## Mithi v2 Flash — not approved

Model: https://huggingface.co/Oomni/mithi-v2-flash

- Model card declares Apache-2.0, Hindi + English and nine other Indic languages, 10 preset voices, 99.1M parameters, approximately 199 MB BF16 weights and 24 kHz mono output.
- It has a CPU inference path in the Python runner, but the documented install still includes `espeakng-loader` (bundled eSpeak NG, GPL-3.0-or-later) and `phonemizer-fork`. This violates the project's dependency policy unless replaced by a separately cleared frontend.
- The card acknowledges Kokoro-82M, Maya2-native, IndicBERT, Misaki and eSpeak NG. The published acknowledgements do not provide a complete source-by-source speech training corpus, speaker-consent manifest or model-weight lineage statement.
- No user reference-audio cloning or personal voice adaptation is documented.
- No official Android NDK/JNI package or target-phone benchmark was found. The BF16 package is also not yet shown to be practical on the intended Android device range.
- **Decision: not approved.** Strong bilingual compact-model research reference only; not a production or My Voice solution.

## Mithi Tiny / Mithi v1 Edge — not approved

Models:
- https://huggingface.co/Oomni/mithi-tiny
- https://huggingface.co/Oomni/mithi-v1-edge

- Tiny is 13.2M parameters / 9.9 MB weights with two voices; Edge is 47.6M parameters / 39 MB weights with ten voices. Both list Hindi and English and declare Apache-2.0.
- Their published setup also includes eSpeak NG via `espeakng-loader` and `phonemizer-fork`; complete training-corpus provenance is not published in the model cards.
- Tiny's `onnx/` directory is described as browser-demo assets, not a verified Android-ready package. No validated Android graph/runtime parity or target-device benchmark is available.
- Neither model documents personal voice cloning.
- **Decision: not approved.** Do not bundle weights or frontend dependencies.

## Spark-Somya-TTS — not approved

Model card: https://huggingface.co/Prince-1/Spark_Somya_TTS

- Apache-2.0 is declared and the model supports Hindi plus several Indic languages, with reference-audio cloning.
- English support is not listed in the model's supported language set, so it does not satisfy the shared Hindi + English requirement.
- Published inference requires CUDA and a 0.5B-parameter Spark-TTS base; no Android CPU/NDK deployment is documented.
- The model card does not establish a complete training-data/speaker-rights manifest.
- **Decision: not approved.**

## TruthShield VoiceGen — not approved

Model card: https://huggingface.co/prabindersinghh/TruthShieldAIVoiceGen

- The card claims Apache-2.0, Hindi + English and other Indic languages, reference audio, VITS, ECAPA-TDNN and HiFi-GAN.
- It points to SYSPIN Indian Languages Dataset, SpiCor Indian English Accents and a `datasets.csv` file, but the accessible model card does not establish the exact dataset licences, speaker consents, redistribution rights or a complete provenance manifest.
- No Android ARM64 runtime or mobile benchmark was established.
- **Decision: not approved until source datasets, speaker permissions, exact checkpoint lineage and Android feasibility are independently verified.**

## Commercial dataset procurement lead — Cognegica Networks

Dataset listing: https://www.cognegicanetworks.com/datasets/tts-frontend-conversational/

- The vendor advertises studio-recorded Hindi + English conversational speech with code-mixing, 10+ hours per speaker, verbatim/normalized transcripts, speaker agreements, and explicit consent for AI training and commercial voice cloning.
- The advertised non-exclusive licence claims worldwide, perpetual, transferable and sublicensable commercial TTS/voice-cloning rights. This could support a clean-room model trained from scratch without relying on unclear public speech corpora.
- Public page does not expose a price, downloadable sample, full contract, complete data card, legal-entity verification or an actual delivered source manifest. Claims have not been independently verified.
- **Decision: procurement lead only, not cleared data.** Before purchase or training, require a signed contract expressly allowing model training, commercial deployment and redistribution of resulting weights, plus speaker consent forms, source/provenance logs, sample data, transcript QA report, deletion/withdrawal terms and a fixed quote. Confirm whether both Hindi and English hours are guaranteed per speaker.

## Next action

Continue looking for a fully provenance-cleared bilingual model. In parallel, assess a clean-room single-speaker training experiment only if the data rights and compute budget are viable. Do not begin My Voice production UI or change the Android app until an engine and its complete data/dependency chain pass review.

## Sources

- Mithi v2 Flash model card and files: https://huggingface.co/Oomni/mithi-v2-flash
- Mithi Tiny model card: https://huggingface.co/Oomni/mithi-tiny
- Mithi v1 Edge model card: https://huggingface.co/Oomni/mithi-v1-edge
- Spark-Somya-TTS model card: https://huggingface.co/Prince-1/Spark_Somya_TTS
- TruthShield VoiceGen model card: https://huggingface.co/prabindersinghh/TruthShieldAIVoiceGen
- Cognegica dataset card: https://www.cognegicanetworks.com/datasets/tts-frontend-conversational/

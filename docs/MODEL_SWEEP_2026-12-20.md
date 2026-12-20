# Batch model discovery sweep — 2026-12-20

## Scope and method

A parallel discovery sweep was run across Hugging Face model cards, upstream GitHub repositories and Google AI Edge documentation using one shared filter:
- Hindi + English output (including Hinglish where documented)
- offline / on-device Android feasibility
- commercial redistribution rights
- weights, training-data provenance and runtime dependency licences
- personal voice / zero-shot cloning support
- evidence of actual mobile deployment, not merely "edge" marketing claims

This is a broad public-catalog sweep, not a mathematical guarantee that every model on the internet was found. Search discovery was batched; candidates were then validated against primary model cards and upstream documentation. Duplicated mirrors and quantizations were grouped with their parent model.

## Key result

**No candidate found in this sweep passes every mandatory project gate.** One model family has unusually strong Android deployment evidence and is worth retaining as a near-match for possible future policy review: Kokoro-82M LiteRT. It does not pass the current data-licence rule because its upstream training disclosure explicitly includes CC-BY audio, and it does not provide personal voice cloning.

## Candidate matrix

| Candidate | Languages / cloning | Size / deployment evidence | Rights / dependency findings | Decision |
|---|---|---|---|---|
| Kokoro-82M LiteRT (litert-community/Kokoro-82M) | Hindi + English; 54 preset voices; no reference cloning | 82M; ~295 MB; explicit MediaPipe Kotlin Android path; measured 0.35–0.5 GB GPU peak on Galaxy S26, slower CPU fallback | Apache weights/runtime and self-contained G2P; upstream Kokoro v1.0 disclosure includes <1h CC-BY-3.0 Koniwa and <11h CC-BY-4.0 SIWIS | **Near-match, not approved**: CC-BY training audio violates current strict MIT/Apache/BSD-only asset policy; no My Voice |
| Mithi Tiny / Edge / Flash / v2 Flash | Hindi + English + 9 other Indic languages; preset voices only | Tiny 13.2M / 9.9 MB; Edge 47.6M / 39 MB; Flash ~99M / ~197–199 MB. Tiny/Edge claim phone use; no verified Android app/runtime package found in this sweep | Apache model cards, but quick-start installs eSpeak NG (espeakng-loader) and phonemizer-fork; also num2words. Training corpus manifest/speaker rights not sufficiently disclosed | **Not approved**: GPL phonemizer dependency and unresolved training-data provenance |
| Suzune S1 Flash / ONNX | Hindi + English; fixed studio voices; no personal reference cloning shown | 82M; companion ONNX quantized checkpoints; CPU/edge positioning; no verified Android NDK/Kotlin app | Apache model card, but model lineage is Kokoro-82M; upstream Kokoro training includes CC-BY audio. Need full package/dependency SBOM | **Not approved**: inherited upstream CC-BY data issue; Android integration not proven |
| Goonj-1-82M | Hindi, Indian English, Hinglish; 15 preset persona voicepacks; no runtime reference cloning | 82M; CPU-friendly; PyTorch/Kokoro implementation | Apache label inherited from Kokoro; dataset uses ElevenLabs persona references and Fish Audio S2 Pro generated speech; commercial redistribution rights for all generated training audio not established; eSpeak G2P dependency | **Not approved**: synthetic-audio rights unclear, inherited CC-BY data and GPL G2P |
| Maya 2 Native | 11 Indic languages + English; 20 voices; 3–10 sec zero-shot cloning; cross-lingual | ~2.5B total backbone + decoder; documented single-seat 7.7 GB steady / 9.2 GB peak GPU memory; CUDA server route | Apache weights/code, but dataset identities and per-language training composition undisclosed; Mimi codec has a separate CC-BY-4.0 component in derivative bundles | **Not approved**: not phone-sized and data provenance incomplete |
| Swan 1.0 | Hindi, Hinglish, Indian English plus other languages; zero-shot reference cloning | 2B; 48 kHz; GGUF/llama.cpp-omni edge route documented, but not Android NDK proof | Apache model label, but disclosed training corpora include CC-BY-4.0 datasets (Hindi TTS, MUCS-Hinglish, LibriTTS-R and Svarah components) | **Not approved**: CC-BY data conflicts with strict policy and model too large for typical phones |
| Spark-Somya-TTS | Hindi and 10 Indic languages; zero-shot cloning | 0.5B; example inference explicitly uses CUDA; no Android runtime proof | Apache model card; exact fine-tuning dataset and speaker-rights manifest not disclosed in inspected card | **Not approved**: no English listed, no Android proof, provenance incomplete |
| Thiva-indic | 16 Indic languages + English; voice/style description prompting, not demonstrated personal cloning | 0.9B; 1.88 GB FP16 weights plus ~1.74 GB mobile archive; "mobile" claim without verified Android integration | Apache model card; derived from AI4Bharat Indic-Parler-TTS, but complete training-data rights and exact mobile runtime closure not established | **Not approved**: large package and provenance/runtime evidence incomplete |
| DhVaani-0.5 / MNN mirror | 27 Indic languages; zero-shot reference cloning | 123M base family; third-party MNN mirror includes Android JNI/Kotlin sample | Official upstream model licence is CC-BY-NC-4.0. A converted mirror's Apache metadata cannot relicense upstream weights | **Rejected**: non-commercial upstream licence |
| IndicF5 / IndicF5-Hinglish | Hindi and other Indic languages; reference-conditioned synthesis | ~0.3–0.4B; no verified Android runtime | MIT model code/weights metadata, but training data includes CC-BY datasets; Hinglish community fine-tune's data rights not independently cleared | **Rejected**: CC-BY training data / no Android proof |
| Indic Parler-TTS / Thiva base family | Hindi + English and broad Indic language coverage; style/speaker prompts | ~0.9B; server/GPU-oriented, no phone-ready Android deployment | Apache weights, but dataset components and rights include non-permissive/CC-BY concerns; gated access | **Not approved**: dataset rights and mobile feasibility |
| Pocket TTS Hindi | Hindi; reference voice cloning | ~109M; ONNX/CPU direction, but no Hindi+English | CC-BY-4.0 weights and disclosed IndicVoices/Kathbath sources | **Rejected**: licence mismatch and Hindi-only |
| XTTS-v2 | Hindi + English among 17 languages; 6-sec cloning | Large Python/PyTorch runtime; no credible Android offline proof | Coqui Public Model License / model-use restrictions; not MIT/Apache/BSD | **Rejected** |
| DviTTS-Nano | Hindi + English; 18 preset voices; personal cloning only in full model | ONNX, phone CPU; 110M stage 1 + decoder | Apache model card, but disclosed CC-BY-4.0 training sources and LGPL-2.1 num2words dependency | **Rejected** under current policy |

## Strongest technical lead

Kokoro-82M LiteRT is the clearest verified Android path discovered in this sweep:
- official Google MediaPipe Text-to-Speech documentation lists the bundle, locale hi, Apache-2.0, and ~295 MB size;
- the model repository provides Kotlin integration guidance;
- the bundle includes Hindi and English G2P and does not require external GPL phonemizer libraries;
- published device tests include Galaxy S26 and Pixel 10 Pro, with a documented CPU fallback.

But upstream Kokoro's own training disclosure explicitly lists CC-BY-3.0 and CC-BY-4.0 audio. The conversion repository does not add training data and cannot erase upstream data provenance. Therefore it is **not approved** under the current policy. It is the most useful technical reference, not a production recommendation.

## Personal Voice finding

Only some larger candidates in this sweep offer true reference-audio cloning (Maya 2, Swan, Spark-Somya, DhVaani, XTTS, IndicF5). None passes both the licence policy and Android-device feasibility gates. Preset voice packs (Kokoro, Mithi, Goonj, Suzune) are not the same as a user's own voice profile.

The engine-neutral My Voice profile design already recorded in docs/MY_VOICE_LOCAL_PROFILE_SPEC.md remains valid. We should not promise custom voice cloning until a cleared local engine is identified.

## Next engineering direction

1. Keep the app's Android TTS provider and engine-independent generation pipeline intact.
2. Continue a clean-room VITS experiment only if its full dependency SBOM passes the MIT/Apache/BSD policy.
3. In parallel, pursue commercially licensed Hindi + English recording data with speaker consent so we can train a model ourselves if public checkpoints remain blocked.
4. Revisit Kokoro LiteRT only if the user explicitly changes the training-data licence policy; do not bundle it by default.
5. Do not add an Android model dependency or build an APK based on this discovery sweep alone.

## Primary sources

- Google AI Edge supported TTS model list: https://developers.google.com/edge/mediapipe/solutions/audio/text_to_speech
- Kokoro LiteRT model bundle: https://huggingface.co/litert-community/Kokoro-82M
- Kokoro upstream model/training disclosure: https://huggingface.co/hexgrad/Kokoro-82M
- Mithi Tiny: https://huggingface.co/Oomni/mithi-tiny
- Mithi Edge: https://huggingface.co/Oomni/mithi-v1-edge
- Mithi v2 Flash: https://huggingface.co/Oomni/mithi-v2-flash
- Suzune S1 Flash: https://huggingface.co/sorika-labs/suzune-s1-flash
- Suzune ONNX: https://huggingface.co/sorika-labs/suzune-s1-flash-gguf
- Goonj-1-82M: https://huggingface.co/BH-Builds/goonj-1-82M
- Maya 2 Native: https://huggingface.co/Infinix-ai/maya2-native
- Swan 1.0: https://huggingface.co/myjellylabs/Swan-1.0
- Spark-Somya-TTS: https://huggingface.co/somyalab/Spark_somya_TTS
- Thiva-indic: https://huggingface.co/Cortiqa/Thiva-indic
- DhVaani upstream: https://huggingface.co/ARTPARK-IISc/DhVaani-0.5
- DhVaani MNN mirror: https://huggingface.co/Bbkblo/DhVaani-0.5-MNN
- IndicF5: https://huggingface.co/ai4bharat/IndicF5
- Indic Parler-TTS: https://huggingface.co/ai4bharat/indic-parler-tts
- Pocket TTS Hindi: https://huggingface.co/Thanushttk/pocket-tts-hindi
- XTTS-v2: https://github.com/coqui-ai/TTS
- DviTTS-Nano: https://huggingface.co/prakharkhatri/dvitts-nano

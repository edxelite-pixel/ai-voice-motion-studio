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

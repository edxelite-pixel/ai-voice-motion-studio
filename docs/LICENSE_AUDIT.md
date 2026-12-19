# License audit — native Android baseline

Last reviewed: 2026-12-19

## Project policy

For application code and shipped third-party components, prefer **MIT or Apache-2.0 only**. Reject GPL/AGPL/LGPL, non-commercial restrictions, CC-BY-NC, unclear provenance, and assets whose redistribution terms cannot be established. Keep exact license texts and required notices for every shipped component.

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

- **Kokoro-82M:** model card identifies Apache-2.0 weights but also discloses CC-BY training-data sources. Under the current strict policy, do not ship it until provenance and attribution compatibility have been separately resolved.
- **sherpa-onnx:** Apache-2.0 runtime is promising, but runtime approval does not approve a model, lexicon, voice pack or training dataset.
- **English lexicon:** source-data provenance for the lexicon used by the old reference project is unresolved. Do not copy it into this native project.
- **Hindi G2P / lexicons:** only original project-authored code or clearly MIT/Apache data may be added. Audit each source independently.
- **Lip-sync models:** no model or supporting weights are approved yet. Audit every model and pre/post-processing component separately.

## Release gate

Before any public or commercial release:
1. Generate the exact resolved dependency report for the release variant.
2. Verify each artifact's license from its upstream repository or package metadata and retain its license text.
3. Check model weights, voice data, tokenizer, lexicons, G2P data and training-data disclosures independently.
4. Add a third-party notices / credits screen and include required license files in the distribution.
5. Re-run the audit whenever a version changes.

This is a technical inventory, not a legal opinion or guarantee against all licensing claims.


## Hindi + English TTS candidates checked on 2026-12-19

| Candidate | Useful technical facts | License / provenance finding | Decision |
|---|---|---|---|
| [DviTTS-Nano](https://huggingface.co/prakharkhatri/dvitts-nano) | ONNX Android library is published; 110M stage 1 + 21M decoder; Hindi and English; reported Snapdragon 8 Gen 3 CPU RTF 0.58 and 753 MB peak memory | Model card lists CC-BY-4.0 training corpora and CC-BY-4.0 preset-voice sources; it also lists LGPL-2.1 num2words. | **Reject under current policy.** Strong technical fit, but license/data chain is not MIT/Apache-only. |
| [Mithi v1 Edge](https://huggingface.co/Oomni/mithi-v1-edge) | 39 MB weights, 10 voices, Hindi + English; claims phone/edge use | Model card lists Apache-2.0 for the model and Apache/MIT components, but also acknowledges Kokoro-82M and espeak-ng; install path includes espeakng-loader/phonemizer. Full training-data provenance and a clean native Android runtime chain are not established here. | **Not cleared.** Do not integrate until the full asset/data/runtime chain is verified. |
| [Mithi Tiny](https://huggingface.co/Oomni/mithi-tiny) | 9.9 MB weights, two voices, Hindi + English, phone/on-device positioning | Same model family and acknowledged Kokoro/espeak-ng components; its published quick start also installs espeakng-loader and phonemizer. | **Not cleared.** Tiny size does not solve provenance/runtime licensing. |
| [Mithi v2 Flash](https://huggingface.co/Oomni/mithi-v2-flash) | 199 MB BF16 weights, 10 voices, Hindi + English | Model card declares Apache-2.0 but lists Kokoro as a component and requires espeakng-loader/phonemizer in its published setup. | **Not cleared.** Runtime and data provenance need resolution; BF16 is also a less attractive mobile package. |
| [Supertonic 3](https://huggingface.co/Supertone/supertonic-3) | 31 languages including Hindi/English; sherpa-onnx documents an Android APK and int8 model package | Model weights are OpenRAIL-M; only sample code is MIT. | **Reject.** Model license is outside policy. |
| [Maya 2 Native](https://huggingface.co/Infinix-ai/maya2-native) | Hindi + English; 20 voices; 1.7B backbone plus ~555M decoder | Apache-2.0 model/inference code, but the model card says training dataset identities and detailed composition are not disclosed; reported GPU memory requirements are far beyond a typical phone. | **Not suitable / not cleared.** Provenance disclosure and Android resource fit are insufficient. |

### Current conclusion

No candidate in this review passes every project requirement at once: MIT/Apache-only licensing across model, voices, training-data provenance and runtime; practical Android CPU/memory use; and dependable Hindi + English output.

Do not select a model solely because its Hugging Face license field says apache-2.0. A model's declared license does not automatically clear the datasets, preset voices, phonemizer, tokenizer, normalizer or runtime dependencies used with it.

Next action: continue looking for a Hindi/English model with explicit MIT/Apache-only data and voice provenance, or evaluate a deliberately authored/licensed dataset and model path. Until then, keep the synthesis button disabled.

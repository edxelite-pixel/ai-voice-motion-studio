# License audit — native Android baseline

Last reviewed: 2026-12-19

## Project policy

For application code and shipped third-party components, prefer **MIT or Apache-2.0 only**. Reject GPL/AGPL/LGPL, non-commercial restrictions, CC-BY-NC, unclear provenance, and assets whose redistribution terms cannot be established. Keep exact license texts and required notices for every shipped component.

Build tooling and Android platform SDKs are not copied into the APK as application libraries; nevertheless, their licenses should be recorded separately from runtime dependencies.

## Current native baseline

| Component | Pinned version | License / basis | Status |
|---|---:|---|---|
| Kotlin language / standard library | 2.5.0 (AGP built-in KGP) | Apache-2.0 | Upstream project states Apache-2.0; record exact notices at release |
| Android Gradle Plugin | 9.6.0 | Apache-2.0 | Build tool only; verify exact distribution notice |
| Gradle | 9.9.3 | Apache-2.0 | Build tool only; verify exact distribution notice |
| Jetpack Compose libraries | BOM 2026.12.00 | Apache-2.0 | AndroidX repository is Apache-2.0; resolved artifact list still needs capture |
| AndroidX Activity Compose | 1.13.1 | Apache-2.0 | AndroidX component; resolved artifact list still needs capture |
| Android SDK platform 37 | 37 | Android SDK license terms | Development platform; not bundled as app code |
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

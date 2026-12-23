# DviTTS-Nano preset voice attribution and use notes

Status: engineering attribution checklist; not legal advice.

## What the upstream project states

The pinned DviTTS-Nano README identifies its 18 preset voices as speakers sourced from Rasa, IndicVoices-R, and LibriTTS-R, under CC BY 4.0. It says the displayed voice names (for example, Ananya and Emma) are labels, not the speakers' real names. The README explicitly says not to use the voices to imitate the real speakers or make anyone believe they are hearing those speakers. The model adds an AudioSeal watermark by default.

Upstream references:
- DviTTS-Nano source: https://github.com/codeprakhar25/dvitts-nano
- Pinned source revision: b587c7b839f23fa48e70aa8d7ae3d4b5d6ae5087
- Model card: https://huggingface.co/prakharkhatri/dvitts-nano
- Voice metadata: `voices/index.json` in the official model package
- CC BY 4.0 legal code: https://creativecommons.org/licenses/by/4.0/

## Product implications

- CC BY 4.0 generally permits commercial use and redistribution, provided its attribution and other conditions are met.
- Credit the relevant dataset creators/source and link to CC BY 4.0 in the app's About / Open-source & voice credits screen and in distributed documentation.
- Preserve the voice labels only as fictional preset labels. Do not claim they are the actual speakers' names.
- Do not market or use preset voices to impersonate the source speakers or imply endorsement/identity.
- Keep the model's AudioSeal watermark enabled; do not remove or bypass it.
- If audio or voice assets are adapted, identify the changes as required by the licence.

## Suggested in-app credit wording

"DviTTS-Nano preset voices use recordings from the Rasa, IndicVoices-R, and LibriTTS-R datasets, credited under CC BY 4.0. Display names are fictional labels and are not the speakers' names. These voices must not be used to imitate the original speakers or to suggest that generated speech is spoken by them. DviTTS-Nano audio includes an AudioSeal watermark by default."

Link the dataset/source credits and licence from this screen:
- Rasa / AI4Bharat dataset source: https://ai4bharat.iitm.ac.in/
- IndicVoices-R / AI4Bharat dataset source: https://ai4bharat.iitm.ac.in/
- LibriTTS-R dataset source: https://www.openslr.org/141/
- CC BY 4.0: https://creativecommons.org/licenses/by/4.0/
- DviTTS-Nano acknowledgements and citation: https://github.com/codeprakhar25/dvitts-nano#acknowledgements

The exact attribution text and dataset-specific creator details should be checked against the dataset cards and `voices/index.json` before public release; the links above are navigation starting points, not a substitute for preserving all required author/credit information.

## Open legal/technical question

The dataset recordings are identified as CC BY 4.0, but that alone does not conclusively resolve the legal status and redistribution conditions of the trained model weights and individual voice embeddings. Keep this item open for asset-level review. Also complete the separate ONNX Runtime native-component/SBOM and MPL-2.0 source-availability review before shipping the engine in the production app.

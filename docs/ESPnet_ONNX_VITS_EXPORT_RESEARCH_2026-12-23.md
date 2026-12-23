# ESPnet VITS to ONNX export feasibility — 2026-12-23

## Finding

The upstream `espnet/espnet_onnx` project contains a dedicated VITS inference wrapper, `OnnxVITSModel`, and its TTS architecture table lists VITS as supported.

Research snapshot:
- Repository: `https://github.com/espnet/espnet_onnx`
- Inspected source commit: `3c2cb0dafd885746073831ef4dd97d13aa8d61e1`
- Package version in setup.py: `0.2.2`
- Project licence: MIT (see that exact revision's LICENSE).
- Export uses ONNX opset 18.
- Wrapper exports the VITS generator inference path and returns waveform, attention and duration outputs. The discriminator is a training component and is not needed for inference.
- The exporter declares dynamic text and waveform dimensions and includes an ONNX Runtime CPU test suite for VITS-related export components.

This is a promising route for an offline Android runtime because ONNX Runtime has Android CPU support. It is not yet evidence that our patched PyTorch/ESPnet build exports successfully, or that the resulting graph runs correctly or quickly on an Android phone.

## Important technical risks

1. The exporter source uses the newer `torch.export`-based ONNX export path and opset 18. Compatibility with our exact PyTorch v2.16.0 scalar build must be tested, not assumed.
2. The wrapper has custom VITS duration/flow handling and a fixed maximum sequence length setting. Dynamic text lengths and generated waveform lengths need parity tests.
3. The wrapper's source contains CPU-oriented tensor construction in the inference path. Device placement and dynamic output behaviour need inspection before any mobile packaging.
4. ONNX export success alone is insufficient. Run ONNX checker, ONNX Runtime CPU inference, compare waveform/attention/duration with PyTorch, and test multiple text lengths.
5. Android proof requires packaging the exported graph and tokenizer/text frontend, running it through the Android ONNX Runtime AAR, and measuring latency, peak memory and output quality on the target phone.
6. This validates a technical export path only. It does not approve any model, dataset, tokenizer, phonemizer or voice asset for commercial distribution.

## Validation status (2026-12-23)

The synthetic export gate is now complete:

1. The pinned ESPnet-ONNX wrapper exported a tiny synthetic VITS graph at opset 18.
2. ONNX checker passed.
3. ONNX Runtime CPU inference passed for text lengths 2 and 6.
4. The ONNX outputs were compared against the patched PyTorch wrapper and passed the configured numeric tolerances.
5. The same synthetic VITS graph was packaged in a separate Android research APK and **ONNX Runtime CPU inference passed on the user's physical Android phone** for text lengths 2 and 6; all three outputs were present and finite. This is a synthetic architecture/runtime test, not a trained Hindi/English voice or a performance benchmark.
6. The ONNX Runtime Android AAR's exact native third-party inventory remains under audit. MPL-2.0 is now accepted by project policy, but per-ABI mapping and source-notice compliance still need proof.

The parallel PNNX/ncnn conversion experiment remains failed at full-graph conversion (`std::invalid_argument: stoi`) even though isolated operator probes and ONNX export/CPU parity pass. ExecuTorch export remains blocked by a data-dependent dynamic-shape guard. These two paths are paused rather than receiving more speculative patches.

## Next validation gate

Prioritize the already demonstrated ONNX Runtime Android route:

1. Complete the exact ONNX Runtime Android AAR native-component and licence/source-availability audit under the revised MPL-2.0 policy.
2. Keep the production app unchanged until the runtime is cleared.
3. Prepare a real, consented Hindi/English single-speaker model only after the training-data, frontend and dependency licences are cleared.
4. Export that real checkpoint and repeat Android CPU correctness, memory, latency, audio-quality and device-compatibility tests.
5. Only then plan production integration.

Do not treat the synthetic graph as a trained voice model or as proof of real-time phone performance.

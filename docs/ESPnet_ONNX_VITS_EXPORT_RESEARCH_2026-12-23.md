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

## Next validation gate

After the current PyTorch/ESPnet CPU inference smoke test passes:

1. Add a tiny synthetic VITS export test using the exact pinned ESPnet-ONNX wrapper.
2. Export an ONNX graph with opset 18.
3. Validate the graph with ONNX checker.
4. Run ONNX Runtime CPU inference for multiple text lengths.
5. Compare outputs with the PyTorch wrapper within documented numeric tolerances.
6. Audit the exporter and runtime dependency licences separately from the model/data licences.

Do not integrate an ONNX graph into Android or call the route production-ready until those checks pass.

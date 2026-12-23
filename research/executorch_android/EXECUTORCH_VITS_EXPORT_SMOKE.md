# ExecuTorch synthetic VITS export smoke

This workflow is an isolated research experiment. It does not touch the production Android app.

## What it checks

1. Installs the exact version pair documented for ExecuTorch 1.6.0: PyTorch 2.15.0 + ExecuTorch 1.6.0.
2. Checks out the pinned ESPnet VITS source and the pinned ESPnet-ONNX wrapper.
3. Applies the project's narrow ESPnet compatibility patch and builds the Cython alignment extension.
4. Builds the same tiny synthetic VITS generator used by the existing ONNX smoke test.
5. Exports it with `torch.export`, lowers for XNNPACK, serializes a `.pte`, and runs the host ExecuTorch runtime.
6. Uses explicit unit durations tied to the input text length so the generated waveform length remains shape-derived; this isolates dynamic text-shape export from the data-dependent duration-prediction output-size problem.
7. Because the pinned ESPnet-ONNX wrapper calls `randn_like` even when its noise scale is zero, the smoke temporarily substitutes `zeros_like` for that call. At zero noise scale the random contribution is mathematically zero; this keeps the test deterministic and removes the unsupported random operator from the exported graph.
8. Compares all three outputs against eager PyTorch for token lengths 2 and 6.

## Important boundaries

- This is a synthetic VITS graph, not a trained Hindi/English voice model.
- The ExecuTorch export smoke bypasses the stochastic duration predictor with explicit unit durations. It validates the VITS text-encoder/flow/decoder graph and dynamic text-length handling, but does not validate exported duration prediction.
- The zero-noise substitution means this smoke does not test stochastic sampling or non-zero noise settings.
- Host runtime success does not prove Android runtime success or phone performance.
- It does not clear the ExecuTorch AAR or dependency licences.
- No production dependency or Android application code is changed.

A successful run will unlock the next step: package the generated synthetic `.pte` with the isolated ExecuTorch Android test APK and validate it on the user's physical phone.

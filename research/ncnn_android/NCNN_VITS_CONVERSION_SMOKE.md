# ncnn VITS conversion smoke

Status: research-only; review the actual workflow result before making compatibility claims.

## Goal

Test whether the synthetic ESPnet VITS graph that exports to ONNX can be converted with pnnx and executed by ncnn CPU at text lengths 2 and 6. Compare all named outputs against ONNX Runtime CPU.

## Why ncnn

The upstream ncnn project declares BSD-3-Clause and documents Android, desktop, CPU and Vulkan deployment. It recommends pnnx for PyTorch/ONNX conversion. This is a promising cross-platform runtime candidate, not proof that this VITS graph is supported.

## Scope and limits

- Synthetic tiny VITS fixture only; no trained Hindi/English voice or audio-quality test.
- CPU host test only; no Android build, phone inference or performance benchmark.
- Reuses the existing ONNX exporter fixture and its deterministic test settings.
- pnnx/ncnn conversion and output parity are tested separately from the Android application.
- A green run does not clear the full native binary/dependency licence inventory or any future model/data licence.

## Pass criteria

1. Existing ONNX export and ONNX Runtime CPU parity succeeds.
2. pnnx creates both .ncnn.param and .ncnn.bin.
3. ncnn loads the converted graph and executes text lengths 2 and 6.
4. All outputs have matching names/shapes, finite values and numerical parity against ONNX Runtime CPU.

## References

- ncnn upstream: https://github.com/Tencent/ncnn
- pnnx conversion guide: https://github.com/Tencent/ncnn/wiki/use-ncnn-with-pytorch-or-onnx
- pnnx operator support: https://github.com/Tencent/ncnn/tree/master/tools/pnnx#supported-onnx-operator-status

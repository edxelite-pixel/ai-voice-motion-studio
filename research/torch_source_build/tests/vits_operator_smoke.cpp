#include <ATen/ATen.h>

#include <iostream>

int main() {
  auto options = at::TensorOptions().dtype(at::kFloat).device(at::kCPU);
  auto input = at::randn({1, 2, 16}, options);
  auto conv_weight = at::randn({4, 2, 3}, options);
  auto projection = at::randn({4, 6}, options);
  input.set_requires_grad(true);
  conv_weight.set_requires_grad(true);
  projection.set_requires_grad(true);

  auto conv = at::conv1d(input, conv_weight, {}, 1, 1, 1, 1);
  auto hidden = at::tanh(conv);
  auto logits = at::matmul(hidden.transpose(1, 2), projection);
  auto probabilities = at::softmax(logits, -1);
  auto loss = probabilities.square().mean();
  loss.backward();

  if (!conv.defined() || !logits.defined() || !at::isfinite(loss).item<bool>()) {
    std::cerr << "FAIL: VITS-style CPU forward produced invalid output\n";
    return 1;
  }
  if (!input.grad().defined() || !conv_weight.grad().defined() ||
      !projection.grad().defined()) {
    std::cerr << "FAIL: VITS-style CPU backward did not produce all gradients\n";
    return 1;
  }
  if (!at::isfinite(input.grad()).all().item<bool>() ||
      !at::isfinite(conv_weight.grad()).all().item<bool>() ||
      !at::isfinite(projection.grad()).all().item<bool>()) {
    std::cerr << "FAIL: VITS-style CPU backward produced non-finite gradients\n";
    return 1;
  }

  std::cout << "PASS: scalar CPU conv1d, tanh, matmul, softmax and autograd\n";
  return 0;
}

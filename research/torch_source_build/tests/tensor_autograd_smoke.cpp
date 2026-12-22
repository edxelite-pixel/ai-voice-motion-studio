#include <ATen/ATen.h>

#include <iostream>

int main() {
  std::cerr << "SMOKE: entered main\n";
  // Tensor factories reject TensorOptions with requires_grad=true.
  // Create the leaf tensor first, then enable gradient tracking in-place.
  auto options = at::TensorOptions().dtype(at::kDouble);
  auto input = at::tensor({1.0, 2.0, 3.0}, options);
  input.set_requires_grad(true);
  std::cerr << "SMOKE: tensor created\n";
  auto loss = (input * input).sum();
  std::cerr << "SMOKE: loss computed\n";
  loss.backward();
  std::cerr << "SMOKE: backward completed\n";

  auto actual = input.grad();
  if (!actual.defined()) {
    std::cerr << "FAIL: autograd did not produce an input gradient\n";
    return 1;
  }

  auto expected = at::tensor({2.0, 4.0, 6.0}, options);
  if (!actual.allclose(expected, 1e-10, 1e-10)) {
    std::cerr << "FAIL: tensor autograd gradient mismatch\n";
    std::cerr << "actual: " << actual << "\n";
    std::cerr << "expected: " << expected << "\n";
    return 1;
  }

  std::cout << "PASS: scalar CPU tensor math and autograd gradient [2, 4, 6]\n";
  return 0;
}

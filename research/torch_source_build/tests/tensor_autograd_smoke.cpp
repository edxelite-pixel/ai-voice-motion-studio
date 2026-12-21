#include <ATen/ATen.h>

#include <cmath>
#include <iostream>

int main() {
  auto options = at::TensorOptions().dtype(at::kDouble).requires_grad(true);
  auto input = at::tensor({1.0, 2.0, 3.0}, options);
  auto loss = (input * input).sum();
  loss.backward();

  auto actual = input.grad();
  auto expected = at::tensor({2.0, 4.0, 6.0}, actual.options());
  if (!actual.defined() || !actual.allclose(expected, 1e-10, 1e-10)) {
    std::cerr << "FAIL: tensor autograd gradient mismatch\n";
    if (actual.defined()) {
      std::cerr << actual << "\n";
    }
    return 1;
  }

  std::cout << "PASS: scalar CPU tensor math and autograd gradient [2, 4, 6]\n";
  return 0;
}

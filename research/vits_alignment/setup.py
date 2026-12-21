# SPDX-License-Identifier: MIT
"""Build the experimental Cython extension without NumPy headers."""
from Cython.Build import cythonize
from setuptools import Extension, setup

extensions = [
    Extension(
        "vits_alignment._maximum_path",
        ["vits_alignment/_maximum_path.pyx"],
    )
]

setup(
    name="vits-alignment-research",
    version="0.1.0",
    packages=["vits_alignment"],
    ext_modules=cythonize(extensions, compiler_directives={"language_level": 3}),
)

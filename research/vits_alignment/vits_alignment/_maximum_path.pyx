# SPDX-License-Identifier: MIT
"""Small Cython kernel for VITS monotonic alignment.

The kernel accepts pointers to contiguous CPU buffers owned by Torch tensors.
It intentionally has no NumPy C-API, NumPy import, or Numba dependency.
"""
from libc.stdint cimport uintptr_t
from libc.math cimport INFINITY
from cython.parallel import prange
cimport cython

@cython.boundscheck(False)
@cython.wraparound(False)
cdef void _maximum_path_one(
    float* values,
    int* paths,
    int t_y,
    int t_x,
    int max_tx,
) noexcept nogil:
    cdef int x, y, index
    cdef float v_prev, v_cur
    cdef float neg_inf = -INFINITY

    if t_y <= 0 or t_x <= 0:
        return

    index = t_x - 1
    for y in range(t_y):
        for x in range(max(0, t_x + y - t_y), min(t_x, y + 1)):
            if x == y:
                v_cur = neg_inf
            else:
                v_cur = values[(y - 1) * max_tx + x]

            if x == 0:
                v_prev = 0.0 if y == 0 else neg_inf
            else:
                v_prev = values[(y - 1) * max_tx + x - 1]

            values[y * max_tx + x] += max(v_prev, v_cur)

    for y in range(t_y - 1, -1, -1):
        paths[y * max_tx + index] = 1
        if index != 0 and (
            index == y
            or values[(y - 1) * max_tx + index]
            < values[(y - 1) * max_tx + index - 1]
        ):
            index -= 1


@cython.boundscheck(False)
@cython.wraparound(False)
cpdef void maximum_path_ptr(
    uintptr_t values_addr,
    uintptr_t paths_addr,
    uintptr_t t_ys_addr,
    uintptr_t t_xs_addr,
    int batch,
    int max_ty,
    int max_tx,
):
    """Run the DP kernel over batch buffers supplied by a validated wrapper."""
    cdef float* values = <float*>values_addr
    cdef int* paths = <int*>paths_addr
    cdef int* t_ys = <int*>t_ys_addr
    cdef int* t_xs = <int*>t_xs_addr
    cdef int b

    for b in prange(batch, nogil=True):
        if t_ys[b] > 0 and t_xs[b] > 0:
            _maximum_path_one(
                values + b * max_ty * max_tx,
                paths + b * max_ty * max_tx,
                t_ys[b],
                t_xs[b],
                max_tx,
            )

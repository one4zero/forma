"""Дерево объёмов по треугольникам: ближайшая точка и первый удар луча. Чистая numba."""
import numpy as np
from numba import njit, prange

LEAF = 4


@njit(cache=True)
def _build(cen, lo, hi, order, nlo, nhi, left, cnt):
    """Деление по середине самой длинной оси центров, запасной вариант — медиана по месту."""
    n = len(order); st = [(0, 0, n)]; nn = 1
    while st:
        node, a, b = st.pop()
        l0 = np.array([1e30, 1e30, 1e30]); h0 = -l0; cl = l0.copy(); ch = h0.copy()
        for i in range(a, b):
            t = order[i]
            for k in range(3):
                if lo[t, k] < l0[k]: l0[k] = lo[t, k]
                if hi[t, k] > h0[k]: h0[k] = hi[t, k]
                if cen[t, k] < cl[k]: cl[k] = cen[t, k]
                if cen[t, k] > ch[k]: ch[k] = cen[t, k]
        for k in range(3):
            nlo[node, k] = l0[k]; nhi[node, k] = h0[k]
        if b - a <= LEAF:
            left[node] = a; cnt[node] = b - a; continue
        ax = 0
        for k in range(1, 3):
            if ch[k] - cl[k] > ch[ax] - cl[ax]: ax = k
        mid = .5 * (cl[ax] + ch[ax]); i = a; j = b - 1
        while i <= j:
            if cen[order[i], ax] < mid: i += 1
            else:
                order[i], order[j] = order[j], order[i]; j -= 1
        if min(i - a, b - i) < max(1, (b - a) // 16):
            sub = order[a:b].copy(); sub = sub[np.argsort(cen[sub, ax])]; order[a:b] = sub; i = (a + b) // 2
        left[node] = nn; cnt[node] = 0
        st.append((nn, a, i)); st.append((nn + 1, i, b)); nn += 2
    return nn


class BVH:
    def __init__(s, V, F):
        s.V = np.ascontiguousarray(V, 'f4'); s.F = np.ascontiguousarray(F, 'i4')
        t = s.V[s.F].astype('f4'); lo, hi = t.min(1), t.max(1); cen = (lo + hi) * .5; n = len(F)
        order = np.arange(n, dtype='i4'); m = 2 * n + 2
        nlo, nhi = np.zeros((m, 3), 'f4'), np.zeros((m, 3), 'f4'); left, cnt = np.zeros(m, 'i4'), np.zeros(m, 'i4')
        nn = _build(cen, lo, hi, order, nlo, nhi, left, cnt)
        s.nlo, s.nhi, s.left, s.cnt, s.order = nlo[:nn].copy(), nhi[:nn].copy(), left[:nn].copy(), cnt[:nn].copy(), order
        s.tri = t[order].reshape(n, 9).copy()        # треугольники подряд в порядке листьев

    def closest(s, P, rmax=1e9):
        """-> расстояние, номер треугольника (-1, если дальше rmax), барицентрические u, v второго и третьего углов."""
        P = np.ascontiguousarray(P, 'f4'); n = len(P); d = np.empty(n, 'f4'); t = np.empty(n, 'i4'); uv = np.empty((n, 2), 'f4')
        _closest(s.nlo, s.nhi, s.left, s.cnt, s.order, s.tri, P, float(rmax), d, t, uv); return d, t, uv

    def ray(s, O, D, tmax=1e9, back=True):
        """Первый удар луча O + t*D: -> t, номер треугольника (-1 — мимо), u, v. back=False — изнанку пропускать."""
        O = np.ascontiguousarray(O, 'f4'); D = np.ascontiguousarray(D, 'f4'); n = len(O)
        tm = np.broadcast_to(np.asarray(tmax, 'f4'), (n,)).copy(); d = np.empty(n, 'f4'); t = np.empty(n, 'i4'); uv = np.empty((n, 2), 'f4')
        _ray(s.nlo, s.nhi, s.left, s.cnt, s.order, s.tri, O, D, tm, back, d, t, uv); return d, t, uv


@njit(cache=True, inline='always')
def _boxd2(nlo, nhi, i, x, y, z):
    dx = max(nlo[i, 0] - x, 0., x - nhi[i, 0]); dy = max(nlo[i, 1] - y, 0., y - nhi[i, 1]); dz = max(nlo[i, 2] - z, 0., z - nhi[i, 2])
    return dx * dx + dy * dy + dz * dz


@njit(cache=True, fastmath=True)
def pt_tri(t, px, py, pz):
    """Ближайшая точка треугольника (Эриксон): квадрат расстояния, u, v."""
    ax, ay, az = t[0], t[1], t[2]
    bx, by, bz = t[3] - ax, t[4] - ay, t[5] - az; cx, cy, cz = t[6] - ax, t[7] - ay, t[8] - az; qx, qy, qz = px - ax, py - ay, pz - az
    d1 = bx * qx + by * qy + bz * qz; d2 = cx * qx + cy * qy + cz * qz
    if d1 <= 0 and d2 <= 0: u = 0.; v = 0.
    else:
        ex, ey, ez = qx - bx, qy - by, qz - bz; d3 = bx * ex + by * ey + bz * ez; d4 = cx * ex + cy * ey + cz * ez
        if d3 >= 0 and d4 <= d3: u = 1.; v = 0.
        else:
            vc = d1 * d4 - d3 * d2
            if vc <= 0 and d1 >= 0 and d3 <= 0: u = d1 / (d1 - d3) if d1 != d3 else 0.; v = 0.
            else:
                fx, fy, fz = qx - cx, qy - cy, qz - cz; d5 = bx * fx + by * fy + bz * fz; d6 = cx * fx + cy * fy + cz * fz
                if d6 >= 0 and d5 <= d6: u = 0.; v = 1.
                else:
                    vb = d5 * d2 - d1 * d6
                    if vb <= 0 and d2 >= 0 and d6 <= 0: u = 0.; v = d2 / (d2 - d6) if d2 != d6 else 0.
                    else:
                        va = d3 * d6 - d5 * d4
                        if va <= 0 and d4 - d3 >= 0 and d5 - d6 >= 0:
                            s = (d4 - d3) + (d5 - d6); v = (d4 - d3) / s if s != 0 else 0.; u = 1. - v
                        else:
                            s = va + vb + vc
                            if s == 0: u = 0.; v = 0.
                            else: u = vb / s; v = vc / s
    gx = qx - u * bx - v * cx; gy = qy - u * by - v * cy; gz = qz - u * bz - v * cz
    return gx * gx + gy * gy + gz * gz, u, v


@njit(cache=True, parallel=True)
def _closest(nlo, nhi, left, cnt, order, tri, P, rmax, D, T, UV):
    n = len(P); ch = 512
    for c in prange((n + ch - 1) // ch):
        st = np.empty(128, np.int32); sd = np.empty(128, np.float64)
        for i in range(c * ch, min(n, (c + 1) * ch)):
            x, y, z = float(P[i, 0]), float(P[i, 1]), float(P[i, 2]); best = rmax * rmax; bt = -1; bu = 0.; bv = 0.
            sp = 1; st[0] = 0; sd[0] = _boxd2(nlo, nhi, 0, x, y, z)
            while sp:
                sp -= 1; k = st[sp]
                if sd[sp] >= best: continue
                if cnt[k]:
                    for q in range(left[k], left[k] + cnt[k]):
                        d, u, v = pt_tri(tri[q], x, y, z)
                        if d < best: best = d; bt = order[q]; bu = u; bv = v
                else:
                    a = left[k]; da = _boxd2(nlo, nhi, a, x, y, z); db = _boxd2(nlo, nhi, a + 1, x, y, z)
                    if da < db:
                        if db < best: st[sp] = a + 1; sd[sp] = db; sp += 1
                        if da < best: st[sp] = a; sd[sp] = da; sp += 1
                    else:
                        if da < best: st[sp] = a; sd[sp] = da; sp += 1
                        if db < best: st[sp] = a + 1; sd[sp] = db; sp += 1
            D[i] = np.sqrt(best); T[i] = bt; UV[i, 0] = bu; UV[i, 1] = bv


@njit(cache=True, inline='always')
def _slab(nlo, nhi, i, ox, oy, oz, ix, iy, iz, best):
    a = (nlo[i, 0] - ox) * ix; b = (nhi[i, 0] - ox) * ix; t0 = min(a, b); t1 = max(a, b)
    a = (nlo[i, 1] - oy) * iy; b = (nhi[i, 1] - oy) * iy; t0 = max(t0, min(a, b)); t1 = min(t1, max(a, b))
    a = (nlo[i, 2] - oz) * iz; b = (nhi[i, 2] - oz) * iz; t0 = max(t0, min(a, b)); t1 = min(t1, max(a, b))
    return t0 if (t1 >= max(t0, 0.) and t0 < best) else 1e30


@njit(cache=True, parallel=True)
def _ray(nlo, nhi, left, cnt, order, tri, O, R, TM, back, D, T, UV):
    n = len(O); ch = 512
    for c in prange((n + ch - 1) // ch):
        st = np.empty(128, np.int32); sd = np.empty(128, np.float64)
        for i in range(c * ch, min(n, (c + 1) * ch)):
            ox, oy, oz = float(O[i, 0]), float(O[i, 1]), float(O[i, 2]); dx, dy, dz = float(R[i, 0]), float(R[i, 1]), float(R[i, 2])
            ix = 1. / (dx if abs(dx) > 1e-12 else 1e-12); iy = 1. / (dy if abs(dy) > 1e-12 else 1e-12); iz = 1. / (dz if abs(dz) > 1e-12 else 1e-12)
            best = float(TM[i]); bt = -1; bu = 0.; bv = 0.; sp = 1; st[0] = 0; sd[0] = _slab(nlo, nhi, 0, ox, oy, oz, ix, iy, iz, best)
            while sp:
                sp -= 1; k = st[sp]
                if sd[sp] >= best: continue
                if cnt[k]:
                    for q in range(left[k], left[k] + cnt[k]):
                        t = tri[q]; ax, ay, az = float(t[0]), float(t[1]), float(t[2]); e1x, e1y, e1z = t[3] - ax, t[4] - ay, t[5] - az; e2x, e2y, e2z = t[6] - ax, t[7] - ay, t[8] - az
                        px = dy * e2z - dz * e2y; py = dz * e2x - dx * e2z; pz = dx * e2y - dy * e2x; det = e1x * px + e1y * py + e1z * pz
                        if abs(det) < 1e-18 or (not back and det < 0): continue
                        inv = 1. / det; sx, sy, sz = ox - ax, oy - ay, oz - az; u = (sx * px + sy * py + sz * pz) * inv
                        if u < -1e-6 or u > 1.000001: continue
                        qx = sy * e1z - sz * e1y; qy = sz * e1x - sx * e1z; qz = sx * e1y - sy * e1x; v = (dx * qx + dy * qy + dz * qz) * inv
                        if v < -1e-6 or u + v > 1.000001: continue
                        h = (e2x * qx + e2y * qy + e2z * qz) * inv
                        if h > 0 and h < best: best = h; bt = order[q]; bu = u; bv = v
                else:
                    a = left[k]; da = _slab(nlo, nhi, a, ox, oy, oz, ix, iy, iz, best); db = _slab(nlo, nhi, a + 1, ox, oy, oz, ix, iy, iz, best)
                    if da < db:
                        if db < best: st[sp] = a + 1; sd[sp] = db; sp += 1
                        if da < best: st[sp] = a; sd[sp] = da; sp += 1
                    else:
                        if da < best: st[sp] = a; sd[sp] = da; sp += 1
                        if db < best: st[sp] = a + 1; sd[sp] = db; sp += 1
            D[i] = best if bt >= 0 else 1e9; T[i] = bt; UV[i, 0] = bu; UV[i, 1] = bv


def at(attr, F, t, uv):
    """Интерполяция признака по треугольнику t и (u, v)."""
    f = F[t]; u, v = uv[:, :1], uv[:, 1:]
    a = attr if attr.ndim > 1 else attr[:, None]
    r = a[f[:, 0]] * (1 - u - v) + a[f[:, 1]] * u + a[f[:, 2]] * v
    return r if attr.ndim > 1 else r[:, 0]

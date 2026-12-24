"""Обработка признаков прямо на поверхности сетки: соседи, размытие, расстояния, смыкание и размыкание масок."""
import numpy as np
from numba import njit, prange


def graph(V, F):
    """Соседи вершин (CSR) и длины рёбер."""
    e = np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]).astype('i8'); e = np.concatenate([e, e[:, ::-1]]); n = len(V)
    k = np.unique(e[:, 0] * n + e[:, 1]); a, b = k // n, k % n; ptr = np.zeros(n + 1, 'i8'); np.add.at(ptr, a + 1, 1); ptr = np.cumsum(ptr)
    L = np.linalg.norm(V[a] - V[b], axis=1).astype('f4'); return ptr.astype('i4'), b.astype('i4'), L


@njit(cache=True, parallel=True)
def _diff(ptr, nb, w, x, y, lam):
    c = x.shape[1]
    for i in prange(len(ptr) - 1):
        a, b = ptr[i], ptr[i + 1]; s = 0.
        for k in range(c): y[i, k] = 0.
        for j in range(a, b):
            q = w[j]; s += q; u = nb[j]
            for k in range(c): y[i, k] += q * x[u, k]
        if s > 0:
            for k in range(c): y[i, k] = x[i, k] + lam * (y[i, k] / s - x[i, k])
        else:
            for k in range(c): y[i, k] = x[i, k]


@njit(cache=True, parallel=True)
def _msq(ptr, nb, L, w):
    r = np.zeros(len(ptr) - 1)
    for i in prange(len(ptr) - 1):
        s = 0.; t = 0.
        for j in range(ptr[i], ptr[i + 1]): s += w[j]; t += w[j] * L[j] * L[j]
        r[i] = t / max(s, 1e-12)
    return r.mean()


def blur(g, x, sigma, lam=.7, mask=None):
    """Размытие на поверхности с заданной сигмой (м). mask — усреднять только внутри маски (нормированно)."""
    ptr, nb, L = g; one = x.ndim == 1; x = (x[:, None] if one else x).astype('f4'); w = np.ones(len(nb), 'f4')
    if mask is not None:
        m = mask.astype('f4'); a = blur(g, x * m[:, None], sigma, lam); b = blur(g, m, sigma, lam); r = a / np.maximum(b, 1e-4)[:, None]; return r[:, 0] if one else r
    step = lam * _msq(ptr, nb, L, w) / 2; n = max(1, int(round(sigma * sigma / step))); lam = min(1., lam * sigma * sigma / step / n) if n <= 2 else lam
    y = np.empty_like(x)
    for _ in range(n): _diff(ptr, nb, w, x, y, lam); x, y = y, x
    return x[:, 0].copy() if one else x.copy()


@njit(cache=True)
def _dijk(ptr, nb, L, src, rmax):
    n = len(ptr) - 1; d = np.full(n, np.float32(1e9)); cap = max(1024, 8 * n // 4); hk = np.empty(cap, np.float32); hv = np.empty(cap, np.int32); m = 0
    for i in range(n):
        if src[i]:
            d[i] = 0.
            for j in range(ptr[i], ptr[i + 1]):
                if not src[nb[j]]:
                    if m == len(hk): hk = np.append(hk, np.empty(len(hk), np.float32)); hv = np.append(hv, np.empty(len(hv), np.int32))
                    hk[m] = 0.; hv[m] = i; m += 1; break
    while m > 0:                                             # ключи нулевые — куча уже корректна
        k = hk[0]; v = hv[0]; m -= 1
        if m > 0:
            lk = hk[m]; lv = hv[m]; i = 0
            while True:
                c = 2 * i + 1
                if c >= m: break
                if c + 1 < m and hk[c + 1] < hk[c]: c += 1
                if hk[c] >= lk: break
                hk[i] = hk[c]; hv[i] = hv[c]; i = c
            hk[i] = lk; hv[i] = lv
        if k > d[v]: continue
        for j in range(ptr[v], ptr[v + 1]):
            u = nb[j]; e = k + L[j]
            if e < d[u] and e <= rmax:
                d[u] = e
                if m == len(hk): hk = np.append(hk, np.empty(len(hk), np.float32)); hv = np.append(hv, np.empty(len(hv), np.int32))
                i = m; m += 1
                while i > 0:
                    p = (i - 1) >> 1
                    if hk[p] <= e: break
                    hk[i] = hk[p]; hv[i] = hv[p]; i = p
                hk[i] = e; hv[i] = u
    return d


def dist(g, src, rmax=1.): return _dijk(*g, np.ascontiguousarray(src, bool), np.float32(rmax))
def dilate(g, m, r): return dist(g, m, r) <= r if m.any() else m.copy()
def erode(g, m, r): return dist(g, ~m, r) > r if m.any() else m.copy()
def close_(g, m, r): return erode(g, dilate(g, m, r), r)
def open_(g, m, r): return dilate(g, erode(g, m, r), r)


@njit(cache=True)
def _label(ptr, nb, m):
    n = len(ptr) - 1; l = np.full(n, -1, np.int32); st = np.empty(n, np.int32); c = 0
    for i in range(n):
        if m[i] and l[i] < 0:
            l[i] = c; st[0] = i; s = 1
            while s:
                s -= 1; v = st[s]
                for j in range(ptr[v], ptr[v + 1]):
                    u = nb[j]
                    if m[u] and l[u] < 0: l[u] = c; st[s] = u; s += 1
            c += 1
    return l, c


def keep_big(g, m, share, area=None):
    """Связные куски маски не мельче share от крупнейшего."""
    l, c = _label(g[0], g[1], np.ascontiguousarray(m, bool))
    if c < 2: return m
    s = np.bincount(l[m], weights=None if area is None else area[m], minlength=c); return m & np.r_[s >= share * s.max(), False][l]


def fill_holes(g, m, amax, area):
    """Закрыть дыры маски площадью меньше amax (м²)."""
    l, c = _label(g[0], g[1], ~m)
    if c < 2: return m
    s = np.bincount(l[~m], weights=area[~m], minlength=c); return m | np.r_[s < amax, False][l] & ~m


def vert_area(V, F):
    a = np.linalg.norm(np.cross(V[F[:, 1]] - V[F[:, 0]], V[F[:, 2]] - V[F[:, 0]]), axis=1) / 6; r = np.zeros(len(V)); [np.add.at(r, F[:, k], a) for k in range(3)]; return r

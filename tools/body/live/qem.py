"""Упрощение сетки свёрткой рёбер по квадрикам (Гарланд — Хекберт), numba. Кроме формы бережёт признаки вершин
(нормаль и затенение, квадрика Хоппа): крупная грань остаётся только там, где свет на ней меняется ровно.
Вершины на плоскости x = 0 с неё не сходят."""
import numpy as np
from numba import njit

NA = 4                                                       # признаков: нормаль (3) и затенение, уже умноженные на вес в метрах
NQ = 10 + NA * 4 + 1


@njit(cache=True)
def _solve(q, axis, mx, my, mz, reg):
    """Точка с наименьшей ошибкой квадрики q; axis — удержать x = 0. reg тянет к середине ребра, чтобы система не вырождалась."""
    a00, a01, a02, b0, a11, a12, b1, a22, b2 = q[0] + reg, q[1], q[2], q[3] - reg * mx, q[4] + reg, q[5], q[6] - reg * my, q[7] + reg, q[8] - reg * mz
    if axis:
        d = a11 * a22 - a12 * a12
        if abs(d) < 1e-30: return 0., my, mz
        return 0., (-b1 * a22 + b2 * a12) / d, (-b2 * a11 + b1 * a12) / d
    c00 = a11 * a22 - a12 * a12; c01 = a02 * a12 - a01 * a22; c02 = a01 * a12 - a02 * a11; d = a00 * c00 + a01 * c01 + a02 * c02
    if abs(d) < 1e-40: return mx, my, mz
    c11 = a00 * a22 - a02 * a02; c12 = a01 * a02 - a00 * a12; c22 = a00 * a11 - a01 * a01
    return -(c00 * b0 + c01 * b1 + c02 * b2) / d, -(c01 * b0 + c11 * b1 + c12 * b2) / d, -(c02 * b0 + c12 * b1 + c22 * b2) / d


@njit(cache=True)
def _err(q, x, y, z):
    return q[0] * x * x + 2 * q[1] * x * y + 2 * q[2] * x * z + 2 * q[3] * x + q[4] * y * y + 2 * q[5] * y * z + 2 * q[6] * y + q[7] * z * z + 2 * q[8] * z + q[9]


@njit(cache=True)
def _addplane(q, a, b, c, d, w):
    q[0] += w * a * a; q[1] += w * a * b; q[2] += w * a * c; q[3] += w * a * d; q[4] += w * b * b; q[5] += w * b * c; q[6] += w * b * d; q[7] += w * c * c; q[8] += w * c * d; q[9] += w * d * d


@njit(cache=True)
def _push(hc, hu, hv, hs, n, c, u, v, s):
    i = n
    while i > 0:
        p = (i - 1) >> 1
        if hc[p] <= c: break
        hc[i] = hc[p]; hu[i] = hu[p]; hv[i] = hv[p]; hs[i] = hs[p]; i = p
    hc[i] = c; hu[i] = u; hv[i] = v; hs[i] = s
    return n + 1


@njit(cache=True)
def _pop(hc, hu, hv, hs, n):
    c, u, v, s = hc[0], hu[0], hv[0], hs[0]; n -= 1
    if n > 0:
        lc, lu, lv, ls = hc[n], hu[n], hv[n], hs[n]; i = 0
        while True:
            k = 2 * i + 1
            if k >= n: break
            if k + 1 < n and hc[k + 1] < hc[k]: k += 1
            if hc[k] >= lc: break
            hc[i] = hc[k]; hu[i] = hu[k]; hv[i] = hv[k]; hs[i] = hs[k]; i = k
        hc[i] = lc; hu[i] = lu; hv[i] = lv; hs[i] = ls
    return n, c, u, v, s


@njit(cache=True)
def _cost(P, Q, A, wt, bnd, u, v, lam, tmp):
    for k in range(NQ): tmp[k] = Q[u, k] + Q[v, k]
    W = tmp[NQ - 1]
    if W > 0:                                                  # признаки вершины сразу берутся наилучшими: остаётся квадрика только от места
        for k in range(NA):
            o = 10 + 4 * k; a, b, c, d = tmp[o], tmp[o + 1], tmp[o + 2], tmp[o + 3]; _addplane(tmp, a, b, c, d, -1. / W)
    ax = bnd[u] or bnd[v]; mx, my, mz = .5 * (P[u, 0] + P[v, 0]), .5 * (P[u, 1] + P[v, 1]), .5 * (P[u, 2] + P[v, 2])
    if ax and not (bnd[u] and bnd[v]): j = u if bnd[u] else v; mx, my, mz = 0., P[j, 1], P[j, 2]
    L2 = (P[u, 0] - P[v, 0]) ** 2 + (P[u, 1] - P[v, 1]) ** 2 + (P[u, 2] - P[v, 2]) ** 2; ar = A[u] + A[v]
    x, y, z = _solve(tmp, ax, mx, my, mz, 1e-2 * ar)
    if (x - mx) ** 2 + (y - my) ** 2 + (z - mz) ** 2 > L2 * 1.2: x, y, z = (0. if ax else mx), my, mz
    w = max(wt[u], wt[v]); return max(_err(tmp, x, y, z), 0.) * w + lam * L2 * ar * w, x, y, z


@njit(cache=True)
def simplify(P, F, AT, target, lam, wt, lmax):
    """P (n,3) f8, F (m,3) i4, AT (n,NA) f8 — признаки в «метрах»; lam — штраф за длину ребра; wt — важность вершины; lmax — предел ребра."""
    nv, nt = len(P), len(F); P = P.copy(); F = F.copy(); wt = wt.copy(); Q = np.zeros((nv, NQ)); A = np.zeros(nv); bnd = np.zeros(nv, np.bool_)
    for i in range(nv): bnd[i] = P[i, 0] == 0.
    head = np.full(nv, -1, np.int64); nxt = np.full(nt * 3, -1, np.int64); tail = np.full(nv, -1, np.int64); alive = np.ones(nt, np.bool_); dead = np.zeros(nv, np.bool_); stamp = np.zeros(nv, np.int64); g = np.zeros(3)
    for t in range(nt):
        a, b, c = F[t, 0], F[t, 1], F[t, 2]
        e1 = P[b] - P[a]; e2 = P[c] - P[a]; nx = e1[1] * e2[2] - e1[2] * e2[1]; ny = e1[2] * e2[0] - e1[0] * e2[2]; nz = e1[0] * e2[1] - e1[1] * e2[0]; l = np.sqrt(nx * nx + ny * ny + nz * nz); ar = l * .5
        if l > 0: nx /= l; ny /= l; nz /= l
        d = -(nx * P[a, 0] + ny * P[a, 1] + nz * P[a, 2]); w = ar / 3
        for k in range(3):
            v = F[t, k]; _addplane(Q[v], nx, ny, nz, d, w); A[v] += w; q = t * 3 + k
            if head[v] < 0: head[v] = q
            else: nxt[tail[v]] = q
            tail[v] = q
        if l > 0:
            # градиент признака по грани: (n x e2) (a1-a0)/2A + (e1 x n) ... через взаимный базис
            g1x, g1y, g1z = (e2[1] * nz - e2[2] * ny) / l, (e2[2] * nx - e2[0] * nz) / l, (e2[0] * ny - e2[1] * nx) / l
            g2x, g2y, g2z = -(e1[1] * nz - e1[2] * ny) / l, -(e1[2] * nx - e1[0] * nz) / l, -(e1[0] * ny - e1[1] * nx) / l
            for j in range(NA):
                d1, d2 = AT[b, j] - AT[a, j], AT[c, j] - AT[a, j]; gx, gy, gz = g1x * d1 + g2x * d2, g1y * d1 + g2y * d2, g1z * d1 + g2z * d2; e0 = AT[a, j] - (gx * P[a, 0] + gy * P[a, 1] + gz * P[a, 2])
                for k in range(3):
                    v = F[t, k]; _addplane(Q[v], gx, gy, gz, e0, w); o = 10 + 4 * j; Q[v, o] += w * gx; Q[v, o + 1] += w * gy; Q[v, o + 2] += w * gz; Q[v, o + 3] += w * e0
        for k in range(3): Q[F[t, k], NQ - 1] += w
        for k in range(3):                                   # край на оси: плоскость поперёк грани через ребро, чтобы контур профиля не плыл
            v, u = F[t, k], F[t, (k + 1) % 3]
            if bnd[v] and bnd[u]:
                g = P[u] - P[v]; g2 = np.sqrt(g[1] * g[1] + g[2] * g[2]); ar2 = g2 * g2 * 2
                if g2 > 0:
                    ny2, nz2 = -g[2] / g2, g[1] / g2; d2 = -(ny2 * P[v, 1] + nz2 * P[v, 2]); _addplane(Q[v], 0., ny2, nz2, d2, ar2); _addplane(Q[u], 0., ny2, nz2, d2, ar2)
    cap = nt * 12 + 1000; hc = np.empty(cap); hu = np.empty(cap, np.int32); hv = np.empty(cap, np.int32); hs = np.empty(cap, np.int64); n = 0; tmp = np.zeros(NQ)
    for t in range(nt):
        for k in range(3):
            u, v = F[t, k], F[t, (k + 1) % 3]
            if u < v or (bnd[u] and bnd[v]):
                c, _, _, _ = _cost(P, Q, A, wt, bnd, u, v, lam, tmp); L2 = (P[u, 0] - P[v, 0]) ** 2 + (P[u, 1] - P[v, 1]) ** 2 + (P[u, 2] - P[v, 2]) ** 2; n = _push(hc, hu, hv, hs, n, c if L2 > 1e-8 else L2 * 1e-12, u, v, 0)     # крошечные рёбра — первыми
    left = nt; mark = np.zeros(nv, np.int64); mk = 0; ring = np.empty(512, np.int32); skipped = 0; last = 0.
    while left > target and n > 0:
        n, c, u, v, s = _pop(hc, hu, hv, hs, n)
        if dead[u] or dead[v] or s != stamp[u] + stamp[v]: continue
        mk += 1; q = head[u]
        while q >= 0:
            t = q // 3
            if alive[t]:
                for k in range(3): mark[F[t, k]] = mk
            q = nxt[q]
        mark[u] = 0; mark[v] = 0; common = 0; shared = 0; mk2 = mk; q = head[v]; mk += 1
        while q >= 0:
            t = q // 3
            if alive[t]:
                has = False
                for k in range(3):
                    w = F[t, k]
                    if w == u: has = True
                    elif w != v and mark[w] == mk2: common += 1; mark[w] = mk
                shared += has
            q = nxt[q]
        if common != shared or shared == 0: skipped += 1; continue
        if bnd[u] and bnd[v] and shared != 1: skipped += 1; continue
        cc, x, y, z = _cost(P, Q, A, wt, bnd, u, v, lam, tmp); ok = True
        for a, b in ((u, v), (v, u)):
            q = head[a]
            while q >= 0 and ok:
                t = q // 3
                if alive[t] and F[t, 0] != b and F[t, 1] != b and F[t, 2] != b:
                    k = q % 3; p1, p2 = P[F[t, (k + 1) % 3]], P[F[t, (k + 2) % 3]]; o = P[a]
                    ax, ay, az = p1[0] - o[0], p1[1] - o[1], p1[2] - o[2]; bx, by, bz = p2[0] - o[0], p2[1] - o[1], p2[2] - o[2]
                    n0x, n0y, n0z = ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx
                    ax, ay, az = p1[0] - x, p1[1] - y, p1[2] - z; bx, by, bz = p2[0] - x, p2[1] - y, p2[2] - z
                    n1x, n1y, n1z = ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx
                    dt = n0x * n1x + n0y * n1y + n0z * n1z; l0 = np.sqrt(n0x * n0x + n0y * n0y + n0z * n0z); l1 = np.sqrt(n1x * n1x + n1y * n1y + n1z * n1z)
                    m2 = max(ax * ax + ay * ay + az * az, bx * bx + by * by + bz * bz); cx, cy, cz = p1[0] - p2[0], p1[1] - p2[1], p1[2] - p2[2]
                    if (l0 > 3e-8 and dt < .3 * l0 * l1) or (l0 > 3e-8 and l1 < .08 * max(m2, cx * cx + cy * cy + cz * cz) and l1 < l0 * .9) or m2 > lmax * lmax: ok = False
                q = nxt[q]
        if not ok: skipped += 1; continue
        P[u, 0] = x; P[u, 1] = y; P[u, 2] = z; bnd[u] = bnd[u] or bnd[v]; last = cc
        for k in range(NQ): Q[u, k] += Q[v, k]
        A[u] += A[v]; wt[u] = max(wt[u], wt[v]); q = head[v]
        while q >= 0:
            t = q // 3
            if alive[t]:
                if F[t, 0] == u or F[t, 1] == u or F[t, 2] == u: alive[t] = False; left -= 1
                else: F[t, q % 3] = u
            q = nxt[q]
        nxt[tail[u]] = head[v]; tail[u] = tail[v]; dead[v] = True; stamp[u] += 1
        q = head[u]; h2 = -1; pr = -1; nr = 0; mk += 1; mark[u] = mk
        while q >= 0:
            t = q // 3
            if alive[t]:
                if h2 < 0: h2 = q
                else: nxt[pr] = q
                pr = q
                for k in range(3):
                    w = F[t, k]
                    if mark[w] != mk and nr < 512: mark[w] = mk; ring[nr] = w; nr += 1
            q = nxt[q]
        head[u] = h2; tail[u] = pr
        if pr >= 0: nxt[pr] = -1
        if n + nr >= cap:
            m = 0                                             # куча переполнена: выкинуть устаревшее
            for i in range(n):
                if not dead[hu[i]] and not dead[hv[i]] and hs[i] == stamp[hu[i]] + stamp[hv[i]]: hc[m] = hc[i]; hu[m] = hu[i]; hv[m] = hv[i]; hs[m] = hs[i]; m += 1
            o = np.argsort(hc[:m]); hc[:m] = hc[:m][o]; hu[:m] = hu[:m][o]; hv[:m] = hv[:m][o]; hs[:m] = hs[:m][o]; n = m
        for i in range(nr):
            w = ring[i]; cc, _, _, _ = _cost(P, Q, A, wt, bnd, u, w, lam, tmp); n = _push(hc, hu, hv, hs, n, cc, u, w, stamp[u] + stamp[w])
    AO = np.zeros((nv, NA))                                    # лучшие признаки в новых вершинах
    for v in range(nv):
        if not dead[v] and Q[v, NQ - 1] > 0:
            for k in range(NA):
                o = 10 + 4 * k; AO[v, k] = (Q[v, o] * P[v, 0] + Q[v, o + 1] * P[v, 1] + Q[v, o + 2] * P[v, 2] + Q[v, o + 3]) / Q[v, NQ - 1]
    return P, F[alive], AO, left, skipped, last


def compact(P, F, *extra):
    u, i = np.unique(F, return_inverse=True); return (P[u], i.reshape(-1, 3).astype('i4')) + tuple(e[u] for e in extra)


def check(V, F):
    """Замкнутость: каждое ребро у двух граней, свободные — только на x = 0."""
    e = np.sort(np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]), 1); u, c = np.unique(e, axis=0, return_counts=True)
    free = u[c == 1]; bad = (np.abs(V[free]).max(1)[:, 0] > 0).sum() if len(free) else 0; return dict(edges=len(u), free=len(free), free_off_axis=int(bad), nonmanifold=int((c > 2).sum()))

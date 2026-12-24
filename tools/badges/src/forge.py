# -*- coding: utf-8 -*-
"""Кузница: из фигур собирает карты слоя.
  E  — цвет эмали (sRGB), затёкший под металл
  N  — нормаль XY верхней поверхности (x вправо, y вверх)
  AO — затенение впадин
  M  — расстояние до края металла, единицы, + внутри металла
  S  — расстояние до края силуэта, единицы, + внутри
  G  — 0: глухая эмаль; 0.25..1: прозрачная, значение = высота гравировки под ней"""
import math
import numpy as np, numba as nb, cv2
from scipy import ndimage as ndi
import geo as g


def hexc(h):
    h = h.lstrip('#'); return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)], np.float32)


@nb.njit(parallel=True, fastmath=True, cache=True)
def _sor(h, a, rhs, it, w):
    n = h.shape[0]
    for k in range(it):
        for c in (0, 1):
            for j in nb.prange(1, n - 1):
                for i in range(1 + (j + c) % 2, n - 1, 2):
                    v = (h[j - 1, i] + h[j + 1, i] + h[j, i - 1] + h[j, i + 1] + rhs[j, i]) / (4. + a[j, i])
                    h[j, i] += w * (v - h[j, i])


def pillow(cov, lam, it=None):
    """Налитая капля: (1 - lam^2 * лапласиан) h = 1 внутри ячеек, 0 на металле. cov — доля эмали в пикселе."""
    n = cov.shape[0]; lp = lam * n / 1000. * g.VIEW[0]; s = 1. / lp ** 2
    if n > 1024:                                   # сначала грубо, потом уточнить
        lo = cv2.resize(cov, (n // 2, n // 2), interpolation=cv2.INTER_AREA)
        h = cv2.resize(pillow(lo, lam), (n, n), interpolation=cv2.INTER_CUBIC); it = it or 40
    else:
        h = np.zeros_like(cov); it = it or int(60 + lp * 5)
    a = (s + 6. * (1 - cov) ** 2 * (cov < .999)).astype(np.float32); rhs = (s * (cov > .5)).astype(np.float32)
    h = h.astype(np.float32).copy(); _sor(h, a, rhs, it, 1.75 if lp > 6 else 1.4)
    return np.clip(h, 0, 1.05)


@nb.njit(parallel=True, fastmath=True, cache=True)
def _ao(z, nd, ns, rad, out):
    n = z.shape[0]
    for j in nb.prange(n):
        for i in range(n):
            acc = 0.
            for d in range(nd):
                a = 2 * math.pi * (d + .37) / nd
                ca = math.cos(a); sa = math.sin(a); m = 0.
                for k in range(1, ns + 1):
                    r = rad * (k / ns) ** 1.6 + .7
                    x = int(i + ca * r + .5); y = int(j + sa * r + .5)
                    if x < 0 or y < 0 or x >= n or y >= n: break
                    t = (z[y, x] - z[j, i]) / r
                    f = 1. - (k / ns) ** 2 * .6
                    if t * f > m: m = t * f
                acc += m / math.sqrt(1 + m * m)
            out[j, i] = 1. - acc / nd


def fbm(seed, scale, octs=3):
    """Мягкий шум, около -1..1, scale — длина волны в единицах."""
    r = np.random.default_rng(seed); out = np.zeros((g.R, g.R), np.float32); amp = 1.; tot = 0.
    for o in range(octs):
        n = max(4, int(1000 / g.VIEW[0] / scale * 2 ** o)) + 4
        a = r.standard_normal((n, n)).astype(np.float32)
        out += amp * cv2.resize(a, (g.R, g.R), interpolation=cv2.INTER_CUBIC); tot += amp; amp *= .5
    return out / tot


class Layer:
    """Один слой значка. Уровень эмали — 0, металл выше. Высоты и радиусы в единицах."""

    def __init__(s, sil, tier=3, rim=26, enamel='#222222', soft_sil=0.):
        """tier 1..4 — борт по рангу: плоский, скруглённый, с канавкой, двойной; 0 — без борта."""
        s.S = g.soften(sil, soft_sil, soft_sil) if soft_sil else g.redist(sil); s.rim = rim
        s.pieces = []; s.paints = [(None, hexc(enamel), None, None)]; s.wave = 1.; s.seed = 7; s.lam = 13.; s.puff = 4.2; s.matte = None
        s.border(s.S, rim, tier)

    def border(s, S, rim, tier):
        """Борт вдоль контура S (S < 0 внутри)."""
        if tier == 1: s.pieces.append((g.band(S, rim), 7.5, (9., 6.), 'rim', (S, rim)))
        if tier == 2: s.pieces.append((g.band(S, rim), 10., (15., 9.), 'rim', (S, rim)))
        if tier == 3:                                             # узкая канавка делит борт на два валика
            a = rim * .62; s.pieces += [(g.band(S, a), 10., (13., 5.), 'rim', (S, a)), (g.band(S + a - 1.5, rim - a + 1.5), 7., (4., 5.), 'rim2', a - 1.5)]
        if tier >= 4:                                             # ступень и полированный валик
            a = rim * .40; s.pieces += [(g.band(S, a + 4), 5., (8., 3.), 'rim', (S, a + 4)), (g.band(S + a, rim - a), 11., (8., 8.), 'rim2', a)]

    def metal(s, sdf, h=6., r=4., mask=None, flush=False):
        """Металл с фаской r и высотой h над эмалью; mask обрезает деталь, не меняя её профиля; flush — вровень, эмаль вокруг не вспухает."""
        s.pieces.append((sdf, h, (r, r), 'flush' if flush else 'top' if mask is None else 'cut', 0 if mask is None else mask)); return s

    def wire(s, sdf, w=10., h=4.6):
        """Перегородка: проволока шириной w вдоль линии sdf=0."""
        return s.metal(np.abs(sdf) - w / 2, h, w * .5)

    def enamel(s, mask, col, groove=None, grade=None):
        """Залить область эмалью. groove — гравировка под прозрачной эмалью (0..1); grade — множитель яркости."""
        s.paints.append((mask, hexc(col) if isinstance(col, str) else col, groove, grade)); return s

    def build(s):
        n = g.R; u = g.UNIT
        M = np.full((n, n), 1e3, np.float32); Z = np.zeros((n, n), np.float32); F = M.copy()
        for sd, h, (ro, ri), kind, w in s.pieces:
            sd = np.maximum(sd, s.S)
            if kind == 'cut':
                t = np.clip(-sd / ro, 0, 1); Z = np.where(w < 0, np.maximum(Z, h * np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1))), Z)
                M = np.minimum(M, np.maximum(sd, w)); continue
            if kind == 'flush':
                F = np.minimum(F, sd); t = np.clip(-sd / ro, 0, 1); Z = np.maximum(Z, h * np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1))); continue
            M = np.minimum(M, sd)
            if kind == 'rim2':                                    # валик, отступивший от края на w
                t = np.clip(-sd / ro, 0, 1); Z = np.maximum(Z, h * np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1)))
            elif kind == 'rim':
                t1 = np.clip(-w[0] / ro, 0, 1); t2 = np.clip((w[0] + w[1]) / ri, 0, 1)
                f = np.sqrt(np.clip(1 - (1 - t1) ** 2, 0, 1)) * np.sqrt(np.clip(1 - (1 - t2) ** 2, 0, 1)) * (sd < 0)
                Z = np.maximum(Z, f * h)
            else:
                t = np.clip(-sd / ro, 0, 1); Z = np.maximum(Z, h * np.sqrt(np.clip(1 - (1 - t) ** 2, 0, 1)))
        # эмаль: пологая подушка в каждой ячейке
        cov = np.clip(np.minimum(M, -s.S) / u + .5, 0, 1).astype(np.float32); s.cov = cov
        P = pillow(cov, s.lam); P = cv2.GaussianBlur(P, (0, 0), 1.3 / u * .6)
        ze = (P - 1.) * s.puff                               # у стенок ниже, в середине вровень с 0
        M = np.minimum(M, F)
        zz = np.where(M < 0, Z, ze)
        zz = cv2.GaussianBlur(zz.astype(np.float32), (0, 0), .9 / u)
        # нормали: металл и эмаль отдельно, чтобы край не размывался
        def grad(z):
            z = z.astype(np.float32); gx = cv2.Scharr(z, cv2.CV_32F, 1, 0) / 32 / u; gy = cv2.Scharr(z, cv2.CV_32F, 0, 1) / 32 / u; return gx, gy
        zm = cv2.GaussianBlur(Z, (0, 0), 1.15 / u); mx, my = grad(zm * 1.15)
        ex, ey = grad(ze)
        # рукотворность: у металла лёгкая волна полировки, у эмали едва заметная «апельсиновая корка»
        wx, wy = grad(fbm(s.seed, 70, 3) * .34 * s.wave); ox, oy = grad(fbm(s.seed + 1, 110, 2) * .16 * s.wave)
        hx, hy = hair(s.seed + 2); mx += wx + hx * s.wave; my += wy + hy * s.wave; ex += ox; ey += oy
        k = np.clip(-M / u + .5, 0, 1)
        nx = -(mx * k + ex * (1 - k)); ny = (my * k + ey * (1 - k)); l = 1 / np.sqrt(1 + nx * nx + ny * ny)
        s.N = np.stack([nx * l, ny * l], -1).astype(np.float32)
        # затенение
        q = 1024; k = g.VIEW[0]; z2 = cv2.resize(np.where(s.S > 0, -40, zz * 1.05).astype(np.float32), (q, q), interpolation=cv2.INTER_AREA) * (q * k / 1000.)
        ao = np.empty((q, q), np.float32); _ao(z2, 28, 10, 34. * k * q / 1000, ao)
        ao = cv2.GaussianBlur(ao, (0, 0), 1.1); s.AO = np.clip(cv2.resize(ao, (n, n), interpolation=cv2.INTER_CUBIC), 0, 1)
        # цвет эмали и гравировка
        E = np.empty((n, n, 3), np.float32); G = np.zeros((n, n), np.float32)
        for mask, col, gr, grade in s.paints:
            w = np.ones((n, n), np.float32) if mask is None else np.clip(-mask / u + .5, 0, 1)
            c = col[None, None, :] if col.ndim == 1 else col
            if grade is not None: c = np.clip(c * grade[..., None], 0, 1)
            E = c * w[..., None] + (E if mask is not None else 0) * (1 - w[..., None])
            gg = np.zeros((n, n), np.float32) if gr is None else .25 + .75 * np.clip(gr, 0, 1)
            G = np.where(w > .5, gg, G)
        E = np.broadcast_to(E, (n, n, 3)).copy()
        # затечь под металл: граница цветов прячется под перегородкой
        core = (M > 1.2) & (s.S < 0)
        if core.any():
            iy, ix = ndi.distance_transform_edt(~core, return_distances=False, return_indices=True)
            d = np.hypot(iy - np.arange(n)[:, None], ix - np.arange(n)[None]) > 0
            E[d] = E[iy[d], ix[d]]; G = G[iy, ix]
        E *= (1 + .008 * fbm(s.seed + 3, 160, 3))[..., None]
        s.E = np.clip(E, 0, 1); s.G = G.astype(np.float32); s.M = (-M * g.VIEW[0]).astype(np.float32); s.Sd = (-s.S * g.VIEW[0]).astype(np.float32); s.z = zz
        return s


def hair(seed, n=260):
    """Редкие волосяные царапины полировки: направление случайное, глубина ничтожная."""
    r = np.random.default_rng(seed); q = 2048; a = np.zeros((q, q), np.float32)
    for _ in range(n):
        x, y = r.uniform(0, q, 2); t = r.uniform(0, math.pi); L = r.uniform(60, 260); c = r.uniform(-.003, .003)
        p = [(int((x + math.cos(t + c * k * L / 8) * L * k / 8) * 16), int((y + math.sin(t + c * k * L / 8) * L * k / 8) * 16)) for k in range(9)]
        cv2.polylines(a, [np.array(p, np.int32)], False, float(r.uniform(.25, 1)), 1, cv2.LINE_AA, 4)
    a = cv2.GaussianBlur(a, (0, 0), .7); a = cv2.resize(a, (g.R, g.R), interpolation=cv2.INTER_AREA)
    return cv2.Sobel(a, cv2.CV_32F, 1, 0) * .006, cv2.Sobel(a, cv2.CV_32F, 0, 1) * .006


# ---------- кодирование в 8 бит ----------
def comp(v, k): return np.clip(.5 + .5 * v / (np.abs(v) + k), 0, 1)     # у нуля точнее, вдали грубее
KS, KM, KN = 24., 8., .3


def planes(l):
    """Все плоскости слоя, float 0..1: A(rgb), B(nx,ny,ao), C(metal,sil,groove)"""
    A = l.E
    B = np.stack([comp(l.N[..., 0], KN), comp(l.N[..., 1], KN), l.AO], -1)
    C = np.stack([comp(np.clip(l.M, -400, 400), KM), comp(np.clip(l.Sd, -400, 400), KS), l.G], -1)
    return A.astype(np.float32), B.astype(np.float32), C.astype(np.float32)


def shrink(p, n):
    return cv2.resize(p, (n, n), interpolation=cv2.INTER_AREA) if p.shape[0] != n else p


# ---------- гравировка под прозрачной эмалью ----------
def tri(x): return np.abs((x % 1.) * 2 - 1)


def rays(cx, cy, n, r0=0.):
    """Солнечные лучи; ближе r0 к центру они сходят на нет, чтобы не сгущались в рябь."""
    r = np.hypot(g.X - cx, g.Y - cy); a = np.arctan2(g.Y - cy, g.X - cx) / (2 * np.pi); k = np.clip(r / r0 - .35, 0, 1) if r0 else 1.
    return tri(a * n) * k + .5 * (1 - k)


def waves(p, amp, lam, deg=0.):
    u, v = g.rot(500, 500, deg); return tri((v + amp * np.sin(u / lam * 2 * np.pi)) / p)


def rings(cx, cy, p): return tri(np.hypot(g.X - cx, g.Y - cy) / p)

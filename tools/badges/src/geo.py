# -*- coding: utf-8 -*-
"""Геометрия значков: точные поля расстояний (SDF) в единицах 0..1000, y вниз.
Отрицательное значение — внутри фигуры. Всё считается на сетке R×R (R задаёт set_res)."""
import os, math, functools
import numpy as np, numba as nb
from scipy import ndimage as ndi
from skimage.measure import find_contours

R = 2048
X = Y = None
VIEW = (1., 500., 500.)      # посадка: масштаб и точка рисунка, которая встаёт в центр карты
UNIT = 1000. / R             # единиц рисунка в одном пикселе
X0 = Y0 = 0.
HERE = os.path.dirname(os.path.abspath(__file__))
FONTS = {'outfit': HERE + '/../fonts/outfit.ttf', 'nunito': HERE + '/../../../app/src/main/res/font/nunito_variable.ttf'}


def set_res(r, view=(1., 500., 500.)):
    global R, X, Y, VIEW, UNIT, X0, Y0
    R = r; VIEW = view; k, cx, cy = view; UNIT = 1000. / r / k; X0 = cx - 500. / k; Y0 = cy - 500. / k
    a = (np.arange(r, dtype=np.float32) + .5) * UNIT
    X, Y = np.meshgrid(a + X0, a + Y0)
    _glyph_sdf.cache_clear()


def norm(x, y):
    """Точка рисунка в осях шейдера (-1..1, y вверх)."""
    k, cx, cy = VIEW; return ((x - cx) * k / 500., (cy - y) * k / 500.)


# ---------- точное расстояние до многоугольников ----------
@nb.njit(parallel=True, fastmath=True, cache=True)
def _poly(px, py, n, unit, x0, y0, out):
    m = len(px)
    for j in nb.prange(n):
        y = (j + .5) * unit + y0
        for i in range(n):
            x = (i + .5) * unit + x0
            best = 1e12
            inside = False
            for k in range(m):
                k2 = k + 1 if k + 1 < m else 0
                ax = px[k]; ay = py[k]; bx = px[k2]; by = py[k2]
                ex = bx - ax; ey = by - ay
                wx = x - ax; wy = y - ay
                l = ex * ex + ey * ey
                t = (wx * ex + wy * ey) / l if l > 1e-12 else 0.
                t = 0. if t < 0. else (1. if t > 1. else t)
                dx = wx - ex * t; dy = wy - ey * t
                d = dx * dx + dy * dy
                if d < best: best = d
                if (ay > y) != (by > y) and x < (bx - ax) * (y - ay) / (by - ay) + ax: inside = not inside
            v = math.sqrt(best)
            out[j, i] = -v if inside else v


def poly(pts):
    p = np.asarray(pts, np.float64)
    if len(p) > 1 and np.allclose(p[0], p[-1]): p = p[:-1]
    out = np.empty((R, R), np.float32)
    _poly(p[:, 0], p[:, 1], R, UNIT, X0, Y0, out)
    return out


@nb.njit(parallel=True, fastmath=True, cache=True)
def _line(px, py, n, unit, x0, y0, out):
    m = len(px)
    for j in nb.prange(n):
        y = (j + .5) * unit + y0
        for i in range(n):
            x = (i + .5) * unit + x0
            best = 1e12
            for k in range(m - 1):
                ax = px[k]; ay = py[k]
                ex = px[k + 1] - ax; ey = py[k + 1] - ay
                wx = x - ax; wy = y - ay
                l = ex * ex + ey * ey
                t = (wx * ex + wy * ey) / l if l > 1e-12 else 0.
                t = 0. if t < 0. else (1. if t > 1. else t)
                dx = wx - ex * t; dy = wy - ey * t
                d = dx * dx + dy * dy
                if d < best: best = d
            out[j, i] = math.sqrt(best)


def line(pts, w=0.):
    """Ломаная толщиной w с круглыми концами."""
    p = np.asarray(pts, np.float64)
    out = np.empty((R, R), np.float32)
    _line(p[:, 0], p[:, 1], R, UNIT, X0, Y0, out)
    return out - w / 2


# ---------- примитивы ----------
def circle(cx, cy, r): return np.hypot(X - cx, Y - cy) - r


def rot(cx, cy, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    dx, dy = X - cx, Y - cy
    return c * dx + s * dy, -s * dx + c * dy


def box(cx, cy, w, h, r=0., deg=0.):
    u, v = rot(cx, cy, deg)
    a = np.abs(u) - (w / 2 - r); b = np.abs(v) - (h / 2 - r)
    return np.hypot(np.maximum(a, 0), np.maximum(b, 0)) + np.minimum(np.maximum(a, b), 0) - r


def ellipse(cx, cy, a, b, deg=0., n=256):
    t = np.linspace(0, 2 * np.pi, n, endpoint=False); c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    x, y = a * np.cos(t), b * np.sin(t)
    return poly(np.c_[cx + c * x - s * y, cy + s * x + c * y])


def half(cx, cy, deg):
    """Полуплоскость: внутри та сторона, куда смотрит угол deg (0 вправо, 90 вниз)."""
    a = math.radians(deg)
    return -((X - cx) * math.cos(a) + (Y - cy) * math.sin(a))


def arc_pts(cx, cy, r, a0, a1, n=None):
    n = n or max(8, int(abs(a1 - a0) / 2))
    t = np.radians(np.linspace(a0, a1, n + 1))
    return np.c_[cx + r * np.cos(t), cy + r * np.sin(t)]


def arc(cx, cy, r, a0, a1, w): return line(arc_pts(cx, cy, r, a0, a1), w)


def bez(*segs, n=40):
    """Кривая из кубических сегментов: первая точка, затем тройки (c1, c2, p). Возвращает точки."""
    p0 = np.array(segs[0], float); out = [p0[None]]
    for c1, c2, p in segs[1:]:
        c1, c2, p = (np.array(v, float) for v in (c1, c2, p))
        t = np.linspace(0, 1, n + 1)[1:, None]
        out.append((1 - t) ** 3 * p0 + 3 * (1 - t) ** 2 * t * c1 + 3 * (1 - t) * t * t * c2 + t ** 3 * p)
        p0 = p
    return np.concatenate(out)


def spline(pts, closed=True, n=16, tension=.5):
    """Гладкая кривая Катмулла — Рома (центростремительная) через точки."""
    P = np.asarray(pts, float); N = len(P); out = []
    idx = range(N) if closed else range(N - 1)
    for i in idx:
        p = [P[(i + k) % N] if closed else P[min(max(i + k, 0), N - 1)] for k in (-1, 0, 1, 2)]
        t = [0.]
        for k in range(3): t.append(t[-1] + max(np.linalg.norm(p[k + 1] - p[k]), 1e-6) ** tension)
        u = np.linspace(t[1], t[2], n, endpoint=False)[:, None]
        def L(a, b, ta, tb): return a if tb == ta else (tb - u) / (tb - ta) * a + (u - ta) / (tb - ta) * b
        a1, a2, a3 = L(p[0], p[1], t[0], t[1]), L(p[1], p[2], t[1], t[2]), L(p[2], p[3], t[2], t[3])
        def M(a, b, ta, tb): return (tb - u) / max(tb - ta, 1e-9) * a + (u - ta) / max(tb - ta, 1e-9) * b
        b1, b2 = M(a1, a2, t[0], t[2]), M(a2, a3, t[1], t[3])
        out.append(M(b1, b2, t[1], t[2]))
    if not closed: out.append(P[-1:])
    return np.concatenate(out)


# ---------- операции ----------
def U(*a): return functools.reduce(np.minimum, a)
def I(*a): return functools.reduce(np.maximum, a)
def sub(a, *b): return functools.reduce(lambda p, q: np.maximum(p, -q), b, a)
def shell(a, w): return np.abs(a) - w / 2
def band(s, w): return np.maximum(s, -(s + w))   # полоса шириной w внутрь от края


def smin(a, b, k):
    h = np.clip(.5 + .5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


@nb.njit(parallel=True, fastmath=True, cache=True)
def _refine(ix, iy, seg, sx, sy, brk, n, out):
    m = len(sx)
    for j in nb.prange(n):
        for i in range(n):
            s0 = seg[iy[j, i], ix[j, i]]
            best = 1e12
            for k in range(s0 - 4, s0 + 5):
                if k < 0 or k + 1 >= m or brk[k]: continue
                ax = sx[k]; ay = sy[k]
                ex = sx[k + 1] - ax; ey = sy[k + 1] - ay
                wx = i - ax; wy = j - ay
                l = ex * ex + ey * ey
                t = (wx * ex + wy * ey) / l if l > 1e-12 else 0.
                t = 0. if t < 0. else (1. if t > 1. else t)
                dx = wx - ex * t; dy = wy - ey * t
                d = dx * dx + dy * dy
                if d < best: best = d
            out[j, i] = math.sqrt(best)


def redist(f):
    """Пересчитать поле в точное расстояние до его нулевой линии (точность около сотой пикселя)."""
    n = f.shape[0]
    g = np.pad(f, 1, constant_values=1e3)
    cs = [c - 1 for c in find_contours(g, 0.) if len(c) > 3]
    if not cs: return np.where(f > 0, 1e3, -1e3).astype(np.float32)
    P = np.concatenate(cs); sy, sx = P[:, 0].copy(), P[:, 1].copy()
    brk = np.zeros(len(P), np.bool_); brk[np.cumsum([len(c) for c in cs]) - 1] = True
    seg = np.full((n, n), -1, np.int32)
    ok = ~brk
    k = np.nonzero(ok)[0]
    mx = np.clip(np.rint((sx[k] + sx[k + 1]) / 2), 0, n - 1).astype(int); my = np.clip(np.rint((sy[k] + sy[k + 1]) / 2), 0, n - 1).astype(int)
    seg[my, mx] = k
    iy, ix = ndi.distance_transform_edt(seg < 0, return_distances=False, return_indices=True)
    out = np.empty((n, n), np.float32)
    _refine(ix, iy, seg, sx, sy, brk, n, out)
    return np.where(f > 0, out, -out).astype(np.float32) * UNIT


def soften(f, r_out=6., r_in=6.):
    """Скруглить внешние (r_out) и внутренние (r_in) углы, как у литого металла."""
    g = redist(f)
    if r_out: g = redist(redist(g + r_out) - r_out)
    if r_in: g = redist(redist(g - r_in) + r_in)
    return g


# ---------- буквы и цифры ----------
@functools.lru_cache(None)
def _font(name, wght, wdth):
    from fontTools.ttLib import TTFont
    from fontTools.varLib import instancer
    f = TTFont(FONTS[name])
    if 'fvar' in f:
        ax = {a.axisTag: a for a in f['fvar'].axes}; loc = {}
        for t, a in ax.items():
            v = wght if t == 'wght' else wdth if t == 'wdth' else a.defaultValue
            loc[t] = min(max(v if v else a.defaultValue, a.minValue), a.maxValue)
        f = instancer.instantiateVariableFont(f, loc)
    return f


def glyphs(text, font='outfit', wght=800, wdth=None, size=200., track=0.):
    """Контуры строки: список (точки, это_дыра), базовая линия y=0, начало x=0; ширина."""
    from fontTools.pens.recordingPen import DecomposingRecordingPen
    f = _font(font, wght, wdth); gs = f.getGlyphSet(); cm = f.getBestCmap(); k = size / f['head'].unitsPerEm
    x = 0.; out = []
    for ch in text:
        g = cm[ord(ch)]; pen = DecomposingRecordingPen(gs); gs[g].draw(pen)
        cur = []; p0 = None
        def flush():
            if len(cur) > 2:
                a = np.array(cur); s = np.sum(a[:, 0] * np.roll(a[:, 1], -1) - np.roll(a[:, 0], -1) * a[:, 1])
                out.append([np.c_[x + a[:, 0] * k, -a[:, 1] * k], s])
        for op, args in pen.value:
            if op == 'moveTo': cur = [args[0]]; p0 = args[0]
            elif op == 'lineTo': cur.append(args[0]); p0 = args[0]
            elif op == 'qCurveTo':
                pts = list(args)
                if pts[-1] is None:
                    pts = pts[:-1]; st = ((pts[-1][0] + pts[0][0]) / 2, (pts[-1][1] + pts[0][1]) / 2); cur = [st]; p0 = st; pts = pts + [st]
                for i in range(len(pts) - 1):
                    c = pts[i]; e = pts[i + 1] if i == len(pts) - 2 else ((pts[i][0] + pts[i + 1][0]) / 2, (pts[i][1] + pts[i + 1][1]) / 2)
                    for t in np.linspace(0, 1, 13)[1:]:
                        cur.append(((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * c[0] + t * t * e[0], (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * c[1] + t * t * e[1]))
                    p0 = e
            elif op == 'curveTo':
                c1, c2, e = args
                for t in np.linspace(0, 1, 17)[1:]:
                    cur.append(tuple((1 - t) ** 3 * p0[i] + 3 * (1 - t) ** 2 * t * c1[i] + 3 * (1 - t) * t * t * c2[i] + t ** 3 * e[i] for i in (0, 1)))
                p0 = e
            elif op in ('closePath', 'endPath'): flush(); cur = []
        x += gs[g].width * k + track
    if not out: return [], x
    big = max(out, key=lambda v: abs(v[1]))[1]
    return [(p, s * big < 0) for p, s in out], x - track


@functools.lru_cache(64)
def _glyph_sdf(text, font, wght, wdth, size, track, cx, cy, sx, sy, deg):
    cs, _ = glyphs(text, font, wght, wdth, size, track)
    P = np.concatenate([p for p, _ in cs]); lo, hi = P.min(0), P.max(0); c = (lo + hi) / 2
    a = math.radians(deg); M = np.array([[math.cos(a), -math.sin(a)], [math.sin(a), math.cos(a)]])
    f = np.full((R, R), 1e3, np.float32); holes = []
    for p, h in cs:
        q = ((p - c) * [sx, sy]) @ M.T + [cx, cy]
        if h: holes.append(poly(q))
        else: f = np.minimum(f, poly(q))
    for h in holes: f = np.maximum(f, -h)
    return f


def text(s, cx, cy, h, font='outfit', wght=800, wdth=None, track=0., sx=1., deg=0., soft=4.):
    """Надпись высотой h единиц (по факту контура), центр в (cx, cy)."""
    cs, _ = glyphs(s, font, wght, wdth, 1000., 0.)
    P = np.concatenate([p for p, _ in cs]); k = h / (P[:, 1].max() - P[:, 1].min())
    f = _glyph_sdf(s, font, wght, wdth, 1000. * k, track, cx, cy, sx, 1., deg)
    return soften(f, soft, soft * .6) if soft else redist(f)


def text_w(s, h, font='outfit', wght=800, wdth=None, track=0.):
    cs, _ = glyphs(s, font, wght, wdth, 1000., 0.); P = np.concatenate([p for p, _ in cs]); k = h / (P[:, 1].max() - P[:, 1].min())
    cs, _ = glyphs(s, font, wght, wdth, 1000. * k, track); P = np.concatenate([p for p, _ in cs])
    return P[:, 0].max() - P[:, 0].min()


set_res(R)

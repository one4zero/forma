# -*- coding: utf-8 -*-
"""Четвёрка b: четыре звена (s4), ведущая звезда на 26 зубьев (s26), тяжелоатлетический пояс (squat, squat_f), штанга на помосте (dead, dead_f). Единицы 0..1000, y вниз."""
import math, numpy as np
import geo as g
from geo import U, I, sub, circle, box, poly, line, text, redist, shell, soften
from forge import Layer, tri
from kit import E
from badges import bk, inlay, C
from motion import spring, span, ease

FIT = dict(s4=.88, s26=.91, squat=.92, squat_f=.92, dead=.93, dead_f=.93)      # доля кадра по большей стороне
SHIFT = dict()


# ---------- общее ----------
def _cam(el, D, S, c, T=(0., 0., 0.)):
    """Камера прямо перед предметом, приподнята на el градусов: точки (x вправо, y вглубь, z вверх) -> рисунок."""
    e = math.radians(el); f = np.array([0., math.cos(e), -math.sin(e)]); u = np.array([0., math.sin(e), math.cos(e)]); T = np.array(T, float)
    def P(p):
        d = np.atleast_2d(np.asarray(p, float)) - T; k = S / (1 + d @ f / D)
        return np.c_[c[0] + d[:, 0] * k, c[1] - d @ u * k]
    return P


def _floor(el, D, S, c, T=(0., 0., 0.)):
    """Обратно: какая точка пола (x, y при z = 0) видна в каждом пикселе."""
    e = math.radians(el); s, k = math.sin(e), math.cos(e); b = (c[1] - g.Y) / S
    y = (b * (1 + T[2] * s / D) + T[2] * k) / np.maximum(s - b * k / D, .05); w = 1 + (y * k + T[2] * s) / D
    return (g.X - c[0]) / S * w + T[0], y + T[1]


def _wall(el, D, S, c, r, near=True):
    """Обратно для кольца радиуса r вокруг вертикали: угол (0 — к зрителю) и высота точки на ближней или дальней стенке."""
    e = math.radians(el); s, k = math.sin(e), math.cos(e); a, b = (g.X - c[0]) / S, (c[1] - g.Y) / S; A = D * k; B = b * s + A
    q = np.sqrt(np.maximum(A * A * B * B - (a * a + B * B) * (A * A - r * r), 0)); w = (A * B + (-q if near else q)) / (a * a + B * B)
    return np.arctan2(a * w, A - w * B), w * (b * k - D * s) + D * s


def _hull(*a):
    import cv2; return cv2.convexHull(np.concatenate(a).astype(np.float32))[:, 0].astype(float)


def _glyphs(s, h, put):
    """Надпись, перенесённая на поверхность: put(x, y) — точки строки (центр 0, высота h, y вниз) -> рисунок."""
    cs, _ = g.glyphs(s, size=1000.); A = np.concatenate([p for p, _ in cs]); lo, hi = A.min(0), A.max(0); k = h / (hi[1] - lo[1]); m = (lo + hi) / 2; f, o = [], []
    for p, hole in cs:
        q = np.concatenate([np.linspace(a, b, 5)[:-1] for a, b in zip(p, np.roll(p, -1, 0))]); q = (q - m) * k; (o if hole else f).append(poly(put(q[:, 0], q[:, 1])))
    return sub(U(*f), *o) if o else U(*f)


# ---------- s4 ----------
def s4():
    """Первые четыре звена той же цепи: каждое продето в соседнее. Верхнее — соединительное, его закрывает муфта."""
    a, W, t = 307., 286., 67.; rho = (W - t) / 2; Lo = 2 * a + t                  # от центра до оси звена; ширина звена; толщина прутка
    ctr = [(C + a, C), (C, C + a), (C - a, C), (C, C - a)]; quad = [(1, 1), (-1, 1), (-1, -1), (1, -1)]      # справа, снизу, слева, сверху; угол между i и i+1
    mid = [box(x, y, W - t, Lo - t, rho * .64, 90 * i) for i, (x, y) in enumerate(ctr)]; f = [redist(np.abs(m) - t / 2) for m in mid]; top = C - a - rho
    f[3] = redist(sub(f[3], box(C, top, 80, t + 30, 4)))                          # соединительное звено разомкнуто, разрыв закроет муфта
    pt = lambda i, d: (C + quad[i % 4][0] * d, C + quad[i % 4][1] * d); near = lambda i, d: box(*pt(i, d), t + 24, t + 24)
    num = text('4', C - 3, C, 2 * (a - W / 2) + 20, soft=7.)
    L = Layer(U(*f, num), tier=0, enamel=E['oxblood']); gr = [tri(np.abs(m) / 18.5 + .5) for m in mid]; col = '#661317'
    # в каждом углу два перекрестья: у внутреннего сверху звено i, у внешнего — i+1
    cut = [U(I(f[(i + 1) % 4], near(i, a)), I(f[i - 1], near(i - 1, a - rho))) for i in range(4)]
    far = lambda i, j, d: np.where(circle(*pt(j, d), t * 1.35) < 0, f[(i + 1) % 4] if j == i else f[i - 1], 1e3)
    sh = [1 - .55 * np.exp(-np.maximum(np.minimum(far(i, i, a), far(i, i - 1, a - rho)), 0) / 15.) for i in range(4)]      # нижнее звено темнеет, уходя под верхнее
    for i in range(4): L.enamel(f[i] + 4, col, groove=gr[i], grade=sh[i])
    for i in range(4):
        for j, d in ((i, a - rho), (i - 1, a)): L.enamel(I(f[i] + 4, near(j, d)), col, groove=gr[i], grade=sh[i])
        L.metal(shell(f[i] + 6., 12.), 8., 6., mask=-cut[i])
    inlay(L, num, w=12.)
    cl = [box(C + s * 78, top, 36, t + 32, 12) for s in (-1, 1)]
    Q = Layer(U(box(C, top, 156, t + 12, 10), *cl), tier=0, soft_sil=3.)
    for k in (-1, 0, 1): Q.metal(box(C, top + k * 26.5, 156, 27.5, 5), 16. - 3 * abs(k), 9.)
    for d in cl: Q.metal(d, 22., 12.)
    return [dict(name='base', layer=L, metal='bronze', burst=g.norm(C, C), groove=.9, back=bk(C, C + a + rho, 196)),
            dict(name='link', layer=Q, metal='bronze', z=.03, T=.10, pivot=g.norm(C, top), shade=(.012, -.018, 14., .5))]


# ---------- s26 ----------
def _cog(n, Rt, Rp, rr, tip):
    """Звёздочка: n впадин радиуса rr с центрами на окружности Rp, между ними зубья до Rt с площадкой 2·tip. Один зуб смотрит вверх."""
    hp = math.pi / n; q = tip / Rt; pts = []; at = lambda r, a: (C + r * math.cos(a), C + r * math.sin(a))
    for k in range(n):
        th = 2 * hp * k - math.pi / 2 + hp; c = at(Rp, th)
        pts += [at(Rt, th - hp + q)] + [(c[0] + rr * math.cos(th + math.pi + w), c[1] + rr * math.sin(th + math.pi + w)) for w in np.radians(np.linspace(84, -84, 17))] + [at(Rt, th + hp - q)]
    return soften(poly(np.array(pts)), 7., 0)


def s26():
    """Ведущая звезда велотренажёра: двадцать шесть зубьев, по одному на неделю. Звезда крутится, ступица с числом стоит."""
    X, Y = g.X, g.Y; r = np.hypot(X - C, Y - C); an = np.arctan2(Y - C, X - C); h = math.radians(36); win = []
    for k in range(5):                                              # окна между спицами постоянной ширины
        d = np.abs((an - math.radians(72 * k - 54) + np.pi) % (2 * np.pi) - np.pi); side = r * np.sin(np.minimum(h - d, np.pi / 2))
        win.append(soften(I(r - 318, 226 - r, 36 - side, d - h), 28., 0))
    w = U(*win); L = Layer(sub(_cog(26, 470., 450., 33., 11.), w), tier=0, enamel=E['plum'])
    L.enamel(None, '#4C2040', groove=tri((r + 8 * np.cos(26 * (an + np.pi / 2))) / 21.))                       # волна под каждым зубом
    L.metal(400 - r, 11., 10.); L.metal(shell(w - 9, 18.), 9., 8.); L.metal(r - 218, 5., 5.)
    bp = [(C + 368 * math.cos(math.radians(72 * k - 90)), C + 368 * math.sin(math.radians(72 * k - 90))) for k in range(5)]
    B = Layer(U(*[circle(x, y, 23) for x, y in bp]), tier=0)
    for x, y in bp: B.metal(circle(x, y, 23), 16., 17.)
    H = Layer(circle(C, C, 206), tier=4, rim=26, enamel=E['graphite']); H.enamel(None, '#37162E', groove=tri(an / (2 * np.pi) * 52)); inlay(H, soften(text('26', C, C, 202, soft=0), 5., 9.))
    o = g.norm(C, C)
    return [dict(name='base', layer=L, metal='gold', pivot=o, burst=o, groove=1.1, back=bk(C, C, 356)), dict(name='bolts', layer=B, metal='platinum', z=.012, T=.05, pivot=o, shade=(.006, -.009, 8., .5)),
            dict(name='hub', layer=H, metal='platinum', z=.03, T=.10, burst=o, groove=.7, shade=(.012, -.018, 16., .5))]


# ---------- squat ----------
def _squat(label, lh, lu):
    """Пояс, застёгнутый кольцом, чуть сверху: язык с прострочкой продет в рамку с двумя язычками, сзади видна изнанка."""
    V = (28., 5., 430., (C, C)); H, th = .74, .075; cam = _cam(*V); lin, cat, rad = np.linspace, np.concatenate, np.radians
    def at(u, v, r=1.): u, v = np.broadcast_arrays(rad(np.atleast_1d(np.asarray(u, float))), np.asarray(v, float)); return cam(np.c_[r * np.sin(u), -r * np.cos(u), v])
    al = lin(-180, 180, 181)[:-1]; ot, it, ib = poly(at(al, H / 2)), poly(at(al, H / 2, 1 - th)), poly(at(al, -H / 2, 1 - th))
    full = poly(_hull(at(al, H / 2), at(al, -H / 2))); front = sub(full, ot); L = Layer(sub(full, I(it, ib)), tier=0, enamel='#2A1812', soft_sil=3.)
    ua, va = _wall(*V, 1.); ui, vi = _wall(*V, 1 - th, False)
    lit = lambda u, d: .74 + .42 * np.clip(np.cos(u - math.radians(d)), 0, 1)                                    # свет слева: кольцо круглое
    L.enamel(it, '#33201A', groove=tri(np.degrees(ui) / 6.) * .8, grade=.72 + .5 * np.clip(np.cos(ui - math.radians(150)), 0, 1))
    gr = tri(va / .0617 + .5); L.enamel(front, '#40200F', groove=gr, grade=lit(ua, -35))
    L.metal(redist(sub(ot, it)), 9., 9.); L.metal(I(shell(redist(full) + 10, 20.), 4 - ot), 10., 9.); L.metal(I(shell(redist(ib) - 5, 11.), it), 6., 5.)
    # язык: край и прострочка
    tip, cu = -51., 9.; t = lin(-90, 90, 31); edge = at(tip + cu * (1 - np.cos(rad(t))), (H / 2 + .05) * np.sin(rad(t)))
    L.enamel(I(poly(cat([edge, at(lin(tip + cu, 90, 40), H / 2), at(lin(90, tip + cu, 40), -H / 2)])), front), '#5E2C14', groove=gr, grade=lit(ua, -35)); L.metal(I(line(edge, 12.), front), 7., 6.)
    k = .11; a = rad(t[::-1]); b0, b1 = 19., 56.; w = lin(-180, 180, 33)[:-1]
    for z in (.125, -.125): L.enamel(poly(at(b0 + 14. + 2.3 * np.cos(rad(w)), z - .028 + .048 * np.sin(rad(w)))), '#170B07')      # отверстия: язычки выходят из них
    su = cat([at(lin(88, tip + cu + 6, 60), H / 2 - k), at(tip + 6 + cu * (1 - np.cos(a)), (H / 2 - k) * np.sin(a)), at(lin(tip + cu + 6, 88, 60), k - H / 2)])
    s = np.r_[0, np.cumsum(np.hypot(*np.diff(su, axis=0).T))]; st = [line(np.c_[np.interp(z, s, su[:, 0]), np.interp(z, s, su[:, 1])], 8.) for z in (lin(46 * i, 46 * i + 27, 4) for i in range(int(s[-1] / 46)))]
    L.metal(U(*st), 4.4, 4., flush=True)
    inlay(L, soften(_glyphs(label, lh, lambda x, y: at(lu + np.degrees(x), -y)), 4., 3.), w=10.)
    # пряжка: рамка и два язычка, они лежат на дальней перекладине
    R, hh = 1.05, H / 2 + .075
    def rr(a0, a1, h, c):
        q = math.degrees(c); z = cat([np.c_[p + q * np.cos(rad(lin(o, o + 90, 9))), v + c * np.sin(rad(lin(o, o + 90, 9)))] for p, v, o in ((a1 - q, h - c, 0), (a0 + q, h - c, 90), (a0 + q, c - h, 180), (a1 - q, c - h, 270))]); return poly(at(z[:, 0], z[:, 1], R))
    fm = sub(rr(b0, b1, hh, .09), rr(b0 + 5., b1 - 6., hh - .085, .05))
    pr = [poly(cat([at(lin(b0 + 11, b1 - 1.2, 12), z + .036, R), at(lin(b1 - 1.2, b0 + 11, 12), z - .036, R)])) for z in (.125, -.125)]
    B = Layer(U(fm, *pr), tier=0, soft_sil=5.); B.metal(redist(fm), 17., 15.)
    for q in pr: B.metal(redist(q), 20., 11.)
    return [dict(name='base', layer=L, metal='steel', groove=.8, burst=g.norm(-3000, C), back=bk(C, 715, 360)),
            dict(name='buckle', layer=B, metal='steel', z=.05, T=.07, pivot=g.norm(*at(b1 - 2, 0, R)[0]), shade=(.014, -.022, 14., .5))]


def squat(): return _squat('×1,5', .435, -10.5)


def squat_f(): return _squat('×1', .435, -12.)


# ---------- dead ----------
def _dead(label, lh, iw, wb):
    """Помост спереди и сверху: доски посередине, рифлёная резина по бокам, поперёк стоит гружёная штанга."""
    X, Y = g.X, g.Y; el = 48.; V = (el, 3.6, 316., (C, 590.), (0., -.1, .1)); cam = _cam(*V); fx, fy = _floor(*V)
    W, y0, y1, th, R, by, bx, tw, n = 1.18, -.98, 1.08, .28, .39, .16, .80, .15, 3; rect = lambda a, b, c, d: poly(cam([(a, c, 0), (b, c, 0), (b, d, 0), (a, d, 0)]))
    front = lambda a, b: poly(cam([(a, y0, 0), (b, y0, 0), (b, y0, -th), (a, y0, -th)])); sil = U(rect(-W, W, y0, y1), front(-W, W)); L = Layer(sil, tier=0, enamel=E['graphite'], soft_sil=6.)
    num = soften(_glyphs(label, lh, lambda x, y: cam(np.c_[x, y0 + .15 + (lh / 2 - y) * 1.28, x * 0])), 4., 3.)       # как дорожная разметка: вытянута, чтобы читалась под углом
    L.enamel(rect(-W, W, y0, y1), '#2F2B28', groove=tri((fy - y0) / .125))
    # доски — одно янтарное поле: у каждой свой распил (продольные волокна, местами сходятся дугой) и тон, швы прорезаны до тёмного
    wd = 2 * wb / n; k = np.clip(np.floor((fx + wb) / wd), 0, n - 1); lu = ((fx + wb) / wd - k - .5) * 2; pick = lambda *v: np.array(v)[k.astype(int)]
    gr = tri(((lu - pick(.25, -.30, .15)) ** 2 * 1.5 + .11 * np.sin(fy * 3.1 + k * 2.2) + fy * pick(1., -1., 1.) * .62 + pick(.13, .71, .42) * 3) * 2.3)
    seam = lambda x: np.abs(x + wb - wd * np.clip(np.round((x + wb) / wd), 1, n - 1)); sm = np.clip((seam(fx) - .004) / .02, 0, 1)
    L.enamel(rect(-wb, wb, y0, y1), '#956428', groove=1 - (1 - gr) * sm, grade=pick(1., 1.08, .94) * (.45 + .55 * sm))
    q = cam([(1., y0, 0), (1., y0, -th)]); L.enamel(front(-wb, wb), '#66421A', grade=np.where(seam((X - C) / (np.interp(Y, q[:, 1], q[:, 0]) - C)) < .011, .45, 1.))      # торцы
    for x in (-wb, wb): L.metal(line(cam([(x, y0, -th), (x, y0, 0), (x, y1, 0)]), 13.), 6., 6.5)
    L.metal(line(cam([(-W, y0, 0), (W, y0, 0)]), 15.), 8., 7.5); L.metal(shell(redist(sil) + 10, 20.), 10., 9.); inlay(L, num, w=iw)
    # штанга: блин — цилиндр поперёк взгляда, торец на рисунке — узкий эллипс
    se, ce = math.sin(math.radians(el)), math.cos(math.radians(el)); at = lambda x, d=0.: cam([(x, by - se * d, R - ce * d)])[0]; cy = at(0)[1]
    def ell(x, r): c = at(x); b = (at(x, r)[1] - at(x, -r)[1]) / 2; t = np.linspace(0, 2 * np.pi, 97)[:-1]; return np.c_[c[0] + b * .33 * np.cos(t), c[1] + b * np.sin(t)]
    bar = lambda a, b, h, r: box((at(a)[0] + at(b)[0]) / 2, cy, abs(at(b)[0] - at(a)[0]), h, r); shaft = bar(-bx, bx, 26., 4.); P = []
    for s in (-1, 1):
        x1, x2 = bx + tw, bx + 2 * tw + .01
        P.append((bar(s * bx, s * (x2 + .22), 40., 8.), redist(poly(_hull(ell(s * (x1 + .01), R * .9), ell(s * x2, R * .9)))), redist(poly(_hull(ell(s * bx, R), ell(s * x1, R)))), redist(poly(ell(s * bx, R))), box(at(s * bx)[0] - s * 10, cy, 28, 68, 9)))
    B = Layer(U(shaft, *[U(*p) for p in P]), tier=0, enamel=E['graphite'], soft_sil=2.5); lum = 1.25 - .6 * np.clip((Y - cy + 130) / 260, 0, 1)
    for sl, o, i, fc, fl in P:                                      # втулка, наружный блин, внутренний блин, его торец, упор втулки
        B.enamel(i, E['oxblood'], grade=lum); B.enamel(fc, '#7E181C')
        B.metal(sl, 16., 17., mask=-U(o, i)); B.metal(shell(o + 6, 12.), 9., 6., mask=-i); B.metal(shell(i + 6, 12.), 13., 6.); B.metal(shell(fc + 5.5, 11.), 13., 5.5); B.metal(fl, 22., 10.)
    B.metal(shaft, 18., 13.)
    return [dict(name='base', layer=L, metal='gold', groove=.6, burst=g.norm(C, -2000), back=bk(C, 640, 420)), dict(name='bar', layer=B, metal='gold', z=.05, T=.09, pivot=g.norm(*at(0)), shade=(.016, -.060, 18., .55))]


def dead(): return _dead('×2', .69, 11., .68)


def dead_f(): return _dead('×1,25', .55, 9.5, .79)


# ---------- собственное движение: пружина, которую _calm доводит ровно до нуля ----------
def _calm(u, a=.50, b=.80): return 1 - ease(span(u, a, b))
def _snap4(u): k = _calm(u) * spring(u, .62, 12); return dict(link=dict(dx=-.32 * k, lift=.03 * max(k, 0)))                       # муфта закрыла разрыв последнего звена
def _snapb(u): k = _calm(u) * spring(u, .55, 13); return dict(buckle=dict(rot=-13 * k, lift=.07 * max(k, 0)))                     # рамка легла вокруг дальней перекладины
def _turn(u): k = 4 * 360 / 26 * _calm(u, .70, 1.) * spring(u, .74, 8.2); return dict(base=dict(rot=k), bolts=dict(rot=k))       # четыре зуба и стоп, число на месте
def _pull(u): k = ease(span(u, 0, .30)) - ease(span(u, .38, .72)); return dict(bar=dict(dy=.13 * k, lift=.05 * k))               # одно повторение
OWN = dict(s4=(.74, _snap4), s26=(.45, _turn), squat=(.74, _snapb), squat_f=(.74, _snapb), dead=(.72, _pull), dead_f=(.72, _pull))

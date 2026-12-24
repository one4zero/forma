# -*- coding: utf-8 -*-
"""Четвёрка d: сковорода с глазуньей (p7), блокнот с морковью (d30), книга с вилкой (d100), песочные часы (f1). Единицы 0..1000, y вниз."""
import math, numpy as np
import geo as g
from geo import U, I, sub, circle, box, poly, line, arc, half, ellipse, text, redist, bez, spline, band, shell, soften, smin, arc_pts
from forge import Layer, rays, waves, rings, tri, hexc
from kit import E
from badges import bk, inlay, ngon, chain, C
from motion import clamp, span, ease, out3, spring, swing

FIT = dict(p7=.86, d30=.91, d100=.885, f1=.92)                    # доля кадра по большей стороне
SHIFT = dict(d100=(0, 12))                                         # запас сверху: вилка опускается в книгу


def _dir(deg): a = math.radians(deg); return np.array([math.cos(a), math.sin(a)]), np.array([-math.sin(a), math.cos(a)])


def _taper(p, deg, prof, bend=0., n=16):
    """Вытянутое тело вдоль оси из точки p: prof = [(расстояние, полуширина)], между ними плавно; bend — прогиб оси."""
    from scipy.interpolate import PchipInterpolator
    s, w = np.array(prof, float).T; t = np.linspace(s[0], s[-1], n * len(prof)); hw = PchipInterpolator(s, w)(t)
    e, q = _dir(deg); k = (t - s[0]) / (s[-1] - s[0])
    ax = np.asarray(p, float) + t[:, None] * e + (bend * np.sin(np.pi * k))[:, None] * q; d = np.gradient(ax, axis=0); d /= np.linalg.norm(d, axis=1)[:, None]
    m = np.c_[-d[:, 1], d[:, 0]] * hw[:, None]; return np.concatenate([ax + m, (ax - m)[::-1]])


def _hull(a, ra, b, rb, n=64):
    """Каплевидная фигура: выпуклая оболочка двух кругов."""
    from scipy.spatial import ConvexHull
    t = np.linspace(0, 2 * np.pi, n, endpoint=False); c = np.c_[np.cos(t), np.sin(t)]; p = np.concatenate([np.asarray(a, float) + ra * c, np.asarray(b, float) + rb * c]); return poly(p[ConvexHull(p).vertices])


def _blob(cs, k):
    """Лужица: круги (x, y, r), слитые мягкими перемычками."""
    f = circle(*cs[0])
    for c in cs[1:]: f = smin(f, circle(*c), k)
    return redist(f)


def p7():
    """Чугунная сковорода и глазунья; в желтке семь дней подряд. Яичница — отдельный слой, она скользит по дну."""
    P = np.array([392., 604.]); R = 350.; e, q = _dir(-45); at = lambda s, t=0.: tuple(P + s * e + t * q)
    pan = circle(*P, R)
    for k in (-1, 1): pan = smin(pan, circle(*at(-10, k * (R - 8)), 42), 44)          # носики для слива
    pan = redist(pan)
    han = U(poly(_taper(P, -45, [(R - 70, 92), (R - 10, 72), (R + 50, 50), (R + 130, 45), (R + 210, 53), (R + 268, 60)])), circle(*at(R + 268), 60))
    hole = _hull(at(R + 272), 27, at(R + 208), 7); slot = _hull(at(R + 152), 14, at(R + 62), 19)          # петля и ложбинка вдоль ручки
    body = redist(sub(smin(pan, han, 14.), hole)); L = Layer(body, tier=0, enamel=E['graphite'])
    L.metal(body, 22., 34., mask=I(-(pan + 4), -slot)); L.metal(shell(slot, 9.), 23., 4.5); L.border(pan, 28, 2)
    r = np.hypot(g.X - P[0], g.Y - P[1]); lit = (g.X - P[0] + g.Y - P[1]) / (1.4142 * np.maximum(r, 1.))      # стенка вогнутая: светлее та, что напротив окна
    L.enamel(None, '#292421', grade=1.05 + .55 * lit)
    bot = circle(*P, 296); L.metal(shell(bot, 10.), 5., 4.5); L.enamel(bot, '#35302C', groove=rings(*P, 29.))
    # глазунья
    O = P + [-2, 6]; ra = [(0, 214), (32, 206), (64, 240), (98, 266), (132, 264), (164, 232), (192, 212), (222, 226), (256, 250), (290, 240), (322, 212), (344, 210)]
    egg = redist(poly(spline([(O[0] + d * math.cos(math.radians(a)), O[1] + d * math.sin(math.radians(a))) for a, d in ra], True)))
    y = O + [4, -8]; yk = circle(*y, 160); Q = Layer(egg, tier=2, rim=19, enamel=E['ivory']); Q.lam = 30.; Q.puff = 10.
    Q.metal(shell(yk, 13.), 8., 6.5); Q.enamel(yk, '#C27A28', groove=rays(*y, 32, 80.))
    inlay(Q, text('7', y[0] + 2, y[1] + 3, 216, soft=5.), w=11.)
    return [dict(name='base', layer=L, metal='bronze', burst=g.norm(*P), groove=.8, back=bk(*P, 420)),
            dict(name='egg', layer=Q, metal='bronze', z=.03, T=.05, burst=g.norm(*y), shade=(.014, -.020, 16., .55))]


def _frond(p, deg, L, W, bend=0.):
    """Веточка ботвы: две пары долей вдоль изогнутого стебля и доля на конце. Возвращает фигуру и точки стебля."""
    e, q = _dir(deg); p = np.asarray(p, float); ax = lambda t: p + e * t * L + q * bend * t * t; f = []
    for t, k in ((.50, .86), (.78, 1.)):
        d = ax(t + .01) - ax(t - .01); th = math.degrees(math.atan2(d[1], d[0])); n = np.array([-d[1], d[0]]) / np.linalg.norm(d)
        for s in (-1, 1): f.append(ellipse(*(ax(t) + n * s * W * .27 * k), W * .40 * k, W * .255 * k, th + s * 40))
    f.append(ellipse(*ax(.99), W * .30, W * .23, th)); f.append(line([tuple(ax(t)) for t in np.linspace(.46, 1, 9)], W * .42))
    return U(*f), [tuple(ax(t)) for t in np.linspace(0, .96, 14)]


def d30():
    """Блокнот на пружине; вместо карандаша морковь, она дописывает строку."""
    X, Y = g.X, g.Y; dg = -8.; N = np.array([408., 548.]); w, h = 560., 720.; e, q = _dir(dg); at = lambda u, v: tuple(N + u * e + v * q)
    cover = box(*N, w, h, 46, dg); pages = box(*at(20, 20), w, h, 48, dg)
    vs = [-h / 2 + 80 + (h - 160) * k / 6 for k in range(7)]; rg = [box(*at(-w / 2 + 4, v), 112, 30, 15, dg + 7) for v in vs]; hl = [circle(*at(-w / 2 + 54, v), 21) for v in vs]
    L = Layer(U(cover, pages, *rg), tier=0, enamel=E['ivory'], soft_sil=2.)
    L.metal(I(band(pages, 9.), -(cover + 8)), 5., 4.5); L.metal(redist(band(cover, 24.)), 10., 11.)
    # гравировка — жилки листа шалфея
    m, n = _dir(dg - 56); o = at(-200, 330); s = (X - o[0]) * m[0] + (Y - o[1]) * m[1]; t = np.abs((X - o[0]) * n[0] + (Y - o[1]) * n[1])
    L.enamel(cover, '#68795F', groove=tri((s - .62 * t - .0007 * t * t) / 46.))
    for r in hl: L.enamel(r, E['graphite']); L.metal(shell(r, 7.), 4.5, 3.5)
    for r in rg: L.metal(r, 19., 15.)
    inlay(L, text('30', *at(16, -186), 218, deg=dg, soft=6.), w=11.)
    wv = lambda u: 12 * math.sin(u / 14.)
    for v, u1 in ((44, 200), (150, 52)): L.metal(line([at(u, v + wv(u)) for u in np.linspace(-164, u1, 140)], 11.), 6., 5.)
    tip = np.array(at(52, 150 + wv(52))); ang = -50.; ce, cq = _dir(ang); ax = lambda d: tip + d * ce + 9 * math.sin(math.pi * d / 392) * cq
    prof = [(0, 5), (34, 22), (130, 43), (260, 62), (350, 72.5), (392, 74)]; hw = lambda d: np.interp(d, [p[0] for p in prof], [p[1] for p in prof]); car = redist(U(poly(_taper(tip, ang, prof, bend=9.)), ellipse(*(tip + 390 * ce), 57, 74, ang)))
    F = [_frond(tip + 436 * ce, d, l, ww, b) for d, l, ww, b in ((-108, 186, 118, -26), (6, 186, 118, 26), (-52, 252, 128, 0))]
    top = redist(U(*[f for f, _ in F])); st = U(*[line(p, 12.) for _, p in F])
    K = Layer(U(car, top, st), tier=0, enamel='#47683D', soft_sil=2.5); K.lam = 20.; K.puff = 7.
    K.metal(I(shell(top + 6, 12.), -car), 7., 5.5); K.metal(st, 7., 6., mask=-car)
    K.enamel(car, '#A84E2C'); K.metal(shell(car + 8.5, 17.), 10., 8.)
    for d, s, f1 in ((150, 1, .02), (214, -1, .10), (290, 1, -.06), (352, -1, .16)):           # поперечные морщинки корня огибают его
        K.metal(I(line([tuple(ax(d) + s * cq * hw(d) * f + ce * 15 * (f * f - .3)) for f in np.linspace(f1, 1, 12)], 8.5), car), 5., 4.2)
    return [dict(name='base', layer=L, metal='bronze', groove=.8, burst=g.norm(*o), back=bk(*at(10, 0), 400, dg)),
            dict(name='carrot', layer=K, metal='bronze', z=.05, T=.075, pivot=g.norm(*tip), shade=(.022, -.034, 20., .5))]


def _skew(s, O, ex, ey, h, wght=800, font='outfit'):
    """Надпись в косой плоскости: ex, ey — оси плоскости на рисунке, O — центр, h — высота вдоль ey."""
    cs, _ = g.glyphs(s, font, wght, None, 1000., 0.); P = np.concatenate([p for p, _ in cs]); lo, hi = P.min(0), P.max(0); k = h / (hi[1] - lo[1]); c = (lo + hi) / 2
    f, hole = [], []
    for p, hh in cs: q = (p - c) * k; q = np.asarray(O, float) + q[:, :1] * np.asarray(ex, float) + q[:, 1:] * np.asarray(ey, float); (hole if hh else f).append(poly(q))
    return sub(U(*f), *hole) if hole else U(*f)


def _fork(p, deg, L=520.):
    """Вилка: p — середина концов зубцов, черенок уходит вдоль deg. Четыре зубца, ложе, шейка."""
    e, q = _dir(deg); at = lambda s, t: tuple(np.asarray(p, float) + s * e + t * q)
    tn = [poly(_taper(at(0, (k - 1.5) * 37), deg, [(0, 4), (12, 8.5), (40, 10.5), (120, 10.5)])) for k in range(4)]
    r = spline([(100, 66), (128, 66), (154, 63.5), (180, 56), (206, 42.5), (232, 28), (256, 19), (284, 15.5)], False); r = np.concatenate([r, [(L, 19)]])
    return soften(U(*tn, poly([at(s, t) for s, t in r] + [at(s, -t) for s, t in r[::-1]])), 3., 6.)


def d100():
    """Толстая книга в пол-оборота, закладкой — вилка: сто дней питания записаны. Вилка стоит между двумя половинами книги."""
    X, Y = g.X, g.Y; O = np.array([300., 392.]); cv, sv, hv = np.array([488., -58.]), np.array([-150., -98.]), np.array([0., 604.]); ch = cv / np.linalg.norm(cv)
    P = lambda u, v, w=0.: tuple(O + u * cv + v * sv + w * hv)
    S = lambda v, w=0., b=31.: tuple(O + v * sv + w * hv - 4 * b * v * (1 - v) * ch)          # корешок круглый
    vv = np.linspace(0, 1, 25); top = [S(v) for v in vv]; low = [S(v, 1.) for v in vv]
    spine = redist(poly(top + low[::-1])); cover = redist(poly([P(0, 0), P(1, 0), P(1, 0, 1), P(0, 0, 1)])); full = redist(U(spine, cover, poly(top + [P(1, 1), P(1, 0)])))
    par = lambda u0, u1, v0, v1: poly([P(u0, v0), P(u1, v0), P(u1, v1), P(u0, v1)])
    B = Layer(full, tier=0, enamel='#2A1320', soft_sil=5.); B.metal(band(full, 17.), 9., 8.); B.enamel(par(.03, 1, 0, 1), E['ivory'])
    for v in (.65, .79): B.metal(line([P(.03, v), P(1, v)], 5.), 2.6, 2.4, flush=True)
    B.metal(line([P(.03, .3), P(.03, 1)], 7.), 5., 3.5)
    # вилка
    fx, fy = P(.53, .5); dg = 84.; e, _ = _dir(dg); tip = np.array([fx, fy]) - 252 * e; fk = _fork(tip, dg); K = Layer(fk, tier=0); K.metal(fk, 17., 24.)
    # передняя половина: крышка, корешок и ближние страницы
    near = poly([S(v) for v in np.linspace(0, .5, 13)] + [P(1, .5), P(1, 0)]); book = U(cover, spine); bands = [line([S(v, w) for v in np.linspace(-.02, .965, 25)], 25.) for w in (.15, .38, .62, .85)]
    F = Layer(U(book, near, *[I(b, -cover) for b in bands]), tier=0, enamel='#2A1320', soft_sil=4.)
    F.enamel(par(.03, 1, 0, .5), E['ivory']); F.metal(line([P(.03, .26), P(1, .26)], 5.), 2.6, 2.4, flush=True)
    F.metal(I(line([P(.03, 0), P(.03, .5)], 7.), -book), 5., 3.5); F.metal(I(line([S(.5), P(1, .5), P(1, 0)], 20.), -book), 7., 7.)
    u = (X - O[0]) / cv[0]; v = Y - O[1] - u * cv[1]; pu, pv = u * 488 / 42., v / 42.
    F.enamel(cover, '#5A283D', groove=np.maximum(np.abs((pu + pv) % 1 - .5), np.abs((pu - pv) % 1 - .5)) * 2); F.enamel(spine, '#3A152B')
    F.border(cover, 28, 4); F.metal(I(shell(redist(book) + 8, 16.), -cover), 10., 8.)
    for b in bands: F.metal(b, 15., 12., mask=-(cover + 1))
    inlay(F, soften(_skew('100', P(.503, 0, .47), ch, (0, 1), 168), 5., 3.), w=10.)
    return [dict(name='base', layer=B, metal='gold', T=.07, back=bk(468, 640, 420)), dict(name='fork', layer=K, metal='steel', z=.035, T=.035, pivot=g.norm(fx, fy), shade=(.012, -.016, 12., .5)),
            dict(name='front', layer=F, metal='gold', z=.07, T=.07, groove=.8, shade=(.010, -.014, 14., .4))]


def f1():
    """Песочные часы, они же гантель: солнце садится в остаток дневного песка, внизу ночь с тонким месяцем."""
    X, Y = g.X, g.Y; pr = [(24, 0), (30, 22), (70, 68), (126, 118), (170, 176), (190, 240), (186, 312)]
    r = spline(pr, False); r = np.concatenate([(r * [1, -1])[::-1], r[1:]]); glass = poly(np.concatenate([r, (r * [-1, 1])[::-1]]) + [C, C]); up = half(C, C, -90)
    big = [box(C, C + s * 341, 528, 88, 18) for s in (-1, 1)]; sm = [box(C, C + s * 426, 380, 62, 15) for s in (-1, 1)]; nut = [box(C, C + s * 470, 132, 34, 11) for s in (-1, 1)]; bar = [box(C, C + s * 400, 150, 60, 4) for s in (-1, 1)]
    caps = U(*big, *sm, *nut, *bar); neck = [box(C, C + s * 11.5, 94, 23, 10) for s in (-1, 1)]; L = Layer(U(glass, caps, *neck), tier=0, enamel=E['night'], soft_sil=2.)
    # ночь: круги расходятся от месяца, внутри его диска гладко
    mc = (C + 4, C + 146); L.enamel(None, '#22304F', groove=tri(np.maximum(np.hypot(X - mc[0], Y - mc[1]) - 60, 0) / 25.))
    sun = (C, C - 124); t = np.clip((Y - C + 296) / 190., 0, 1)[..., None]; L.enamel(up, (1 - t) * hexc('#5B2F43') + t * hexc('#B0532F'), groove=rays(*sun, 40, 40.))
    rip = tri((Y + 5 * np.sin(X / 34.) + 3 * np.sin(X / 13. + 1)) / 17.)                             # рябь на песке
    ts = redist(C - 146 + 30 * np.exp(-((X - C) / 46.) ** 2) - Y); disc = circle(*sun, 52); L.metal(I(disc, -ts), 12., 12.)
    L.enamel(I(ts, up), '#C98B38', groove=rip); L.metal(I(np.abs(ts) - 5.5, up), 5.5, 5.)
    d = redist(C + 284 - 50 * np.exp(-(np.abs(X - C + 6) / 84.) ** 1.6) - Y); L.enamel(d, '#C98B38', groove=rip); L.metal(np.abs(d) - 5.5, 5.5, 5.)
    moon = soften(sub(circle(*mc, 60), circle(mc[0] - 21, mc[1] - 15, 55)), 1.5, 0); L.metal(moon, 13., 13.)
    L.metal(I(shell(glass + 8, 16.), -caps, -box(C, C, 94, 46, 10)), 9., 7.5)
    for s in (0, 1):
        L.metal(bar[s], 8., 12.); L.metal(nut[s], 15., 12.)
        L.enamel(big[s], '#211D1B'); L.metal(shell(big[s] + 7, 14.), 11., 7.); L.metal(I(np.abs((X - C) / 27. - np.rint((X - C) / 27.)) * 27 - 3.6, big[s] + 13), 3.4, 3., flush=True)
        L.enamel(sm[s], E['oxblood']); L.metal(shell(sm[s] + 6.5, 13.), 11., 6.5)
    for d in neck: L.metal(d, 15., 11.)
    rod = [box(C + s * 230, C, 28, 584, 4) for s in (-1, 1)]; nt = [box(C + s * 230, C + k * 287, 46, 28, 7) for s in (-1, 1) for k in (-1, 1)]      # стойка кончается в гайке у самого блина
    S = Layer(U(*rod, *nt), tier=0)
    for d in rod: S.metal(d, 8., 14.)
    for d in nt: S.metal(d, 14., 9.)
    return [dict(name='posts', layer=S, metal='steel', z=-.06, T=.06), dict(name='base', layer=L, metal='bronze', dome=.055, burst=g.norm(*sun), back=bk(C, C + 205, 250))]


def _slide(u): k = swing(u, 1., 3.4, 9.5) * (1 - span(u, .66, .92)); return dict(egg=dict(dx=-.102 * k, dy=-.102 * k, rot=11 * k), base=dict(dx=.016 * k, dy=.016 * k))
def _write(u):
    """Кончик моркови идёт точно по последней волне строки: x — путь вдоль неё, y — высота волны (единицы рисунка)."""
    x = 88 * (ease(span(u, 0, .62)) - 1); y = 12 * (math.sin((x + 52) / 14) - math.sin(52 / 14)); k = .001948; return dict(carrot=dict(dx=k * (.990 * x + .139 * y), dy=k * (.139 * x - .990 * y), rot=-.34 * y))
def _mark(u): a = .115 * (1 - span(u, 0, .30) ** 2) + .018 * math.sin(math.pi * span(u, .30, .50)); b = -.008 * math.sin(math.pi * span(u, .30, .46)); return dict(fork=dict(dx=-.1045 * a, dy=.9945 * a + b), front=dict(dy=b), base=dict(dy=b))
def _turn(u):
    """Начало (0.32 с) — миг, когда значок в обороте стоит ребром: там часы незаметно встают вверх дном, и дата на обороте мелькает правильной стороной."""
    r = 180 * (1 - ease(span(u, .24, .80))) - swing(max(0., u - .80), 4., 7., 21.) * (1 - span(u, 1.02, 1.20)) if u > 0 else 0.; return dict(base=dict(rot=r), posts=dict(rot=r))


OWN = dict(
    p7=(.60, _slide),                                                                                  # сковороду дёрнули, яичница скользнула и вернулась
    d30=(.62, _write),                                                                                 # морковь дописала строку
    d100=(.66, _mark),                                                                                 # вилка-закладка опустилась в книгу
    f1=(.32, _turn),                                                                                   # часы перевернулись и встали
)

# -*- coding: utf-8 -*-
"""Четвёрка «c»: турник с кольцами (pull10), силомер (adv), кираса (body), напольные весы (weigh). Единицы 0..1000, y вниз."""
import math, numpy as np
import geo as g
from geo import U, I, sub, circle, box, poly, line, half, ellipse, text, redist, bez, spline, band, shell, soften, smin
from forge import Layer, rays, tri
from kit import E
from badges import bk, inlay, C
from motion import swing, span, ease, out3, spring

FIT = dict(pull10=.89, adv=.895, body=.91, weigh=.90)       # доля кадра по большей стороне; у турника запас по бокам, чтобы качнувшееся кольцо не резал край
SHIFT = dict(adv=(0, -15), body=(0, -8))                    # внизу запас под помост и тень


def _full(pts):
    """Одна симметричная фигура: контур правой половины сверху вниз (dx от оси, y)."""
    p = np.asarray(pts, float); return poly(np.concatenate([p * [1, 1] + [C, 0], p[::-1] * [-1, 1] + [C, 0]]))


def _pair(p, w):
    """Линия и её отражение, толщина w."""
    p = np.asarray(p, float); return np.minimum(line(p + [C, 0], w), line(p * [-1, 1] + [C, 0], w))


def _lathe(L, prof, h, mask=None):
    """Точёная деталь вокруг оси x = C: prof — точки (радиус, y) сверху вниз, h — подъём в самом широком месте."""
    p = np.asarray(prof, float); r = np.interp(g.Y, p[:, 1], p[:, 0]).astype(np.float32); m = np.maximum(p[0, 1] - g.Y, g.Y - p[-1, 1])
    L.metal(np.abs(g.X - C) - r, h * r / p[:, 0].max(), np.maximum(r, 1.), mask=m if mask is None else np.maximum(m, mask))


def _bell(y):
    """Колокол с верхом на высоте y: гладкий купол, валик по краю идёт дугой. Волна полировки слабая: на широком металле она видна пятнами."""
    X, Y = g.X, g.Y; q = spline([(0, y), (48, y + 4), (90, y + 31), (106, y + 80), (117, y + 126), (146, y + 160), (159, y + 178), (152, y + 191)], False)
    S = _full(np.concatenate([q, bez((152, y + 191), ((110, y + 201), (50, y + 205), (0, y + 205)))[1:]])); knob = circle(C, y - 8, 23); d = np.abs(X - C)
    r = np.interp(Y, q[:, 1], q[:, 0]).astype(np.float32); u = np.clip(d / np.maximum(r, 1), 0, 1); v = np.clip((Y - y) / 90, 0, 1)
    Z = 54 * np.sqrt((1 - u * u) * (1 - (1 - v) ** 2)); arc_y = lambda k: k * (1 - (d / 159) ** 2)
    B = Layer(U(S, knob), tier=0, soft_sil=2.5); B.wave = .15; B.metal(S, Z, 2.); B.metal(knob, 26., 22.)
    B.metal(I(np.abs(Y - y - 178 - arc_y(13)) - 13, S), 60., 13.); B.metal(I(np.abs(Y - y - 62 - arc_y(5)) - 5, S + 5), Z + 5, 5.)
    return B


def _weave(x): return tri((g.Y - np.abs(g.X - x) * .9) / 25.)                    # плетение стропы ёлочкой


def _rope(x, by):
    """Стропа с пряжкой и деревянное кольцо: один слой, качается вокруг перекладины."""
    X, Y = g.X, g.Y; ry, Rm, t = 728., 147., 80.
    ring = redist(shell(circle(x, ry, Rm), t)); top, bot = by - 48, ry - Rm + t / 2 + 16
    st = box(x, (top + bot) / 2, 66, bot - top, 16); yb = 270.; bu = box(x, yb, 104, 112, 20)
    L = Layer(U(ring, st, bu), tier=0, enamel=E['graphite'], soft_sil=2.)
    r = np.hypot(X - x, Y - ry); a = np.arctan2(Y - ry, X - x)
    w = r + 5. * np.sin(2 * a + .6) + 3. * np.sin(3 * a + 2.) + 1.6 * np.sin(7 * a + 1.)
    L.enamel(ring, '#B0722E', groove=.5 * tri(w / 17.) + .5 * tri(w / 28. + .3))
    L.metal(shell(ring + 6, 12.), 8., 6., mask=-(st + 2))
    L.enamel(st, '#7A171B', groove=_weave(x))
    L.metal(shell(st + 4.5, 9.), 8., 4.5)
    win = U(box(x, yb - 23, 68, 24, 9), box(x, yb + 23, 68, 24, 9))
    L.metal(redist(sub(bu, win)), 15., 8.)
    return L


def pull10():
    """Турник: перекладина на упорах, на стропах два деревянных кольца, между ними десятка. На планке десять насечек, по одной за повторение."""
    X, Y = g.X, g.Y; by = 130.; xs = (204., 796.)
    num = text('10', C, 414, 308, soft=7.); bar = box(C, by, 900, 50, 10)
    caps = [box(x, by, 46, 172, 16) for x in (36, 964)]; nuts = [poly([(C + q * 446, by - 50), (C + q * 446, by + 50), (C + q * 384, by + 31), (C + q * 384, by - 31)]) for q in (-1, 1)]
    pl = box(C, by, 384, 98, 22); ties = [(C + d, box(C + d, 226, 50, 120, 4)) for d in (-117, 84)]
    L = Layer(U(bar, *caps, *nuts, pl, *[t for _, t in ties], num), tier=0, enamel=E['graphite'], soft_sil=2.5)
    L.metal(bar, 20., 25., mask=-pl)
    for x, t in ties: L.enamel(t, '#7A171B', groove=_weave(x)); L.metal(shell(t + 4.5, 9.), 8., 4.5, mask=-U(num, pl))
    for d in caps: L.metal(shell(d + 6, 12.), 13., 6.)
    q = np.abs(X - C); r = 31 + 19 * np.clip((q - 384) / 62, 0, 1); L.metal(np.abs(Y - by) - r, 26. * r / 50, r, mask=np.abs(q - 416) - 33)
    L.enamel(pl, '#6E1418', groove=np.full_like(X, .5)); L.metal(shell(pl + 6.5, 13.), 11., 6.5)
    for k in range(10): L.metal(box(C + (k - 4.5) * 33.5, by, 13, 50, 6.5), 6.5, 5.5)
    inlay(L, num, w=11.)
    out = [dict(name='base', layer=L, metal='steel', back=bk(C, by, 256))]
    for n, x in zip(('left', 'right'), xs):
        out.append(dict(name=n, layer=_rope(x, by), metal='steel', groove=.9, z=.03, T=.10, pivot=g.norm(x, by), burst=g.norm(x, 728), shade=(.020, -.030, 22., .45)))
    return out


def adv():
    """Силомер с ярмарки: пять делений, по кромке пять пар ламп. Шайба дошла до четвёртого, четыре пары горят. Наверху колокол."""
    X, Y = g.X, g.Y; y0, y1 = 838., 304.; st = (y0 - y1) / 5; oy = 1400.; hb = 198.
    deck = soften(poly([(C - 318, 870), (C + 318, 870), (C + 370, 962), (C - 370, 962)]), 12., 0)
    pad = redist(I(ellipse(C, 890, 160, 78), half(C, 920, -90))); front = U(deck, pad)
    tower = box(C, 640, 2 * hb, 740, 32); post = box(C, 256, 66, 72, 4); R = np.hypot(X - C, Y - oy); gr = rays(C, 905, 56)
    lamps = [(k, C + q * (hb - 7), y0 - st * (k + .5)) for k in range(5) for q in (-1, 1)]; bulbs = U(*[circle(x, y, 38) for _, x, y in lamps]); m = -U(front, bulbs)
    L = Layer(U(I(tower, half(C, 900, -90)), post, deck, pad, bulbs), tier=0, enamel=E['graphite'], soft_sil=3.)
    for k, c in enumerate(['#D9A99F', '#C97B70', '#B54B43', '#96252A', '#5C1015']): L.enamel((oy - y0 + st * k) - R if k else None, c, groove=gr)
    for k in range(1, 5): L.metal(I(np.abs(R - (oy - y0 + st * k)) - 5.5, tower + 10), 6., 5.5, mask=m)
    L.metal(I(np.abs(X - C) - 9, tower + 14), 9., 9., mask=-front); _lathe(L, [(33, 226), (33, 286)], 15.)
    L.metal(band(tower, 16.), 5., 5., mask=m); L.metal(band(tower + 12, 18.), 11., 8., mask=m)
    for k, x, y in lamps: c = circle(x, y, 38); L.enamel(c, '#E0A044' if k < 4 else '#3A2013', groove=np.clip(1 - (np.hypot(X - x, Y - y) / 30) ** 2, 0, 1)); L.metal(shell(c + 5, 10.), 11., 5.)
    L.enamel(pad, '#97262A'); L.metal(shell(pad + 7, 14.), 14., 7., mask=-(deck + 4))
    L.enamel(deck, '#6E3A1C', groove=tri((Y + 3 * np.sin(X / 60.)) / 24.)); L.metal(shell(deck + 8, 16.), 13., 8.)
    yk = y0 - st * 3.5; puck = circle(C, yk, 69)
    P = Layer(puck, tier=0, enamel=E['ivory']); P.metal(shell(puck + 7, 14.), 11., 7.); P.metal(circle(C, yk, 24), 11., 11.)
    return [dict(name='base', layer=L, metal='gold', burst=g.norm(C, 1150), groove=.9, back=bk(C, 600, 290)),
            dict(name='bell', layer=_bell(42), metal='gold', z=.02, T=.12, pivot=g.norm(C, 34), shade=(.014, -.022, 16., .5)),
            dict(name='puck', layer=P, metal='gold', z=.035, T=.05, pivot=g.norm(C, yk), shade=(.012, -.018, 12., .55))]


def body():
    """Мускульная кираса на цоколе: семнадцать ячеек, по одной на мышцу."""
    X, Y = g.X, g.Y; ax = np.abs(X - C); c = lambda p: spline(p, False)
    neck = bez((0, 168), ((74, 168), (122, 128), (130, 62)))
    hem = bez((254, 748), ((196, 768), (150, 800), (104, 838)), ((66, 866), (32, 874), (0, 874)))
    out = np.concatenate([neck, c([(130, 62), (182, 66), (240, 90), (226, 156), (220, 214), (242, 272), (284, 312), (288, 400), (262, 500), (232, 594), (228, 664), (254, 748)])[1:], hem[1:]])
    S = _full(out); w = 10.
    L = Layer(S, tier=3, rim=28, enamel='#DDAEA4', soft_sil=3.)
    clav = [(0, 238), (60, 218), (130, 218), (200, 236), (300, 262)]
    pec = [(0, 408), (50, 438), (118, 448), (190, 420), (240, 372), (300, 312)]
    lin = [(108, 380), (108, 440), (116, 530), (110, 620), (86, 720)]
    ing = [(0, 742), (84, 722), (150, 692), (222, 656), (300, 632)]
    obl = [(60, 610), (112, 570), (160, 540), (214, 500), (300, 452)]
    dn = lambda p: _full(np.concatenate([c(p), [(320, 1000), (0, 1000)]]))                 # всё ниже кривой
    rectus = _full(np.concatenate([[(0, 300), (108, 300)], c(lin), [(86, 1000), (0, 1000)]])); tong = _full([(0, 600), (80, 600), (88, 720), (106, 900), (0, 900)])
    def fib(x, y, n, r0): r = np.hypot(ax - x, Y - y); k = np.clip(r / r0 - .35, 0, 1); return tri(np.arctan2(Y - y, ax - x) / (2 * np.pi) * n) * k + .5 * (1 - k)
    ga = tri((Y + ax * ax / 900.) / 21); bp, bi, bo = dn(pec), dn(ing), dn(obl)
    L.enamel(None, '#D2A298', groove=fib(150, -60, 150, 20.)); L.enamel(dn(clav), '#B24A41', groove=fib(292, 300, 70, 90.))
    L.enamel(bp, '#962528', groove=tri((ax * .55 - Y * .85) / 21)); L.enamel(I(bp, bo), '#80181C', groove=tri((ax * .75 + Y * .7) / 21))
    rows = [ax * ax / 1200. + y - Y for y in (530., 626.)]
    for m, col in ((-1e3, '#C06C60'), (rows[0], '#AE4A41'), (rows[1], '#9A322F')): L.enamel(I(bp, rectus, m), col, groove=ga)
    L.enamel(bi, '#6C1218', groove=tri((Y + ax * .45) / 21)); L.enamel(I(bi, tong), '#84181C', groove=ga)
    ln = lambda p, *m: L.metal(I(_pair(c(p), w), S + 10, *m), 6., w / 2)
    ln(clav); ln(pec); ln(lin, bp - 3, -bi - 3); ln(ing); ln(obl, -rectus - 3); L.metal(I(ax - w / 2, S + 10, Y - 744), 6., w / 2)
    for m in rows: L.metal(I(np.abs(m) - w / 2, rectus), 6., w / 2)
    L.metal(I(_pair([(88, 722), (106, 900)], w), S + 10, bi - 3), 6., w / 2)
    # цоколь и задний край ворота: отдельный слой позади
    foot = _full(np.concatenate([[(0, 838)], bez((14, 838), ((30, 838), (40, 850), (40, 868))), bez((40, 868), ((36, 892), (58, 906), (112, 912)))[1:], [(0, 912)]])); pl = U(box(C, 922, 262, 34, 11), box(C, 952, 356, 38, 12))
    col = _pair(bez((160, 78), ((120, 100), (60, 112), (0, 112))), 24)
    F = Layer(U(foot, pl, col), tier=0, enamel=E['graphite'], soft_sil=2.); _lathe(F, [(40, 838), (40, 868), (43, 886), (58, 900), (112, 912)], 30.); F.metal(box(C, 922, 262, 34, 11), 15., 12.); F.metal(box(C, 952, 356, 38, 12), 19., 14.); F.metal(col, 12., 11.)
    return [dict(name='stand', layer=F, metal='steel', z=-.05, T=.08), dict(name='base', layer=L, metal='steel', groove=.8, burst=g.norm(C, 300), back=bk(C, 340, 380))]


def weigh():
    """Напольные весы, вид сверху: рифлёные поля для стоп, полукруглое окно, на шкале тридцать делений."""
    X, Y = g.X, g.Y; hx, hy = C, 360.
    plate = smin(box(C, 566, 930, 740, 180), circle(hx, hy, 286), 70.)
    L = Layer(plate, tier=3, rim=30, enamel='#6FA79C')
    q = spline([(-10, -216), (42, -194), (76, -124), (80, -36), (66, 56), (58, 140), (28, 206), (-12, 216), (-50, 188), (-60, 110), (-54, 16), (-70, -76), (-68, -158), (-42, -204)], True)
    a = math.radians(6.); q = q * [.95, 1.] @ np.array([[math.cos(a), math.sin(a)], [-math.sin(a), math.cos(a)]]) + [829, 604]
    pads = U(poly(q), poly(q * [-1, 1] + [1000, 0]))
    L.enamel(pads, '#80A497', groove=tri(Y / 27.)); L.metal(shell(pads, 13.), 8., 6.5)
    win = soften(I(circle(hx, hy, 222), half(hx, hy + 40, -90)), 26., 0)
    L.enamel(win, E['ivory']); a = np.degrees(np.arctan2(X - hx, hy - Y)); r = np.hypot(X - hx, Y - hy)
    tk = lambda st, w: np.abs(((a / st + .5) % 1.) - .5) * np.radians(st) * r - w / 2
    L.enamel(I(tk(6., 5.5), 166 - r, r - 195, np.abs(a) - 92), E['graphite']); L.enamel(I(tk(30., 11.), 149 - r, r - 195, np.abs(a) - 94), E['graphite'])
    L.metal(shell(win, 24.), 14., 12.)
    inlay(L, text('30', C, 666, 266, soft=6.), w=11.)
    nd = U(poly([(hx - 9, hy + 6), (hx + 9, hy + 6), (hx + 2.5, hy - 162), (hx - 2.5, hy - 162)]), circle(hx, hy, 27))
    H = Layer(nd, tier=0, soft_sil=1.); H.metal(redist(nd), 8., 9.); H.metal(circle(hx, hy, 14), 14., 9.)
    return [dict(name='base', layer=L, metal='steel', groove=.9, burst=g.norm(hx, hy), back=bk(C, 600, 470)),
            dict(name='hand', layer=H, metal='blued', z=.04, T=.03, pivot=g.norm(hx, hy), rot=-45., shade=(.014, -.020, 12., .5))]


def _calm(u, a=.62): return 1 - ease(span(u, a, 1.))                            # к концу секунды качание гаснет точно до нуля


OWN = dict(
    pull10=(.74, lambda u: dict(left=dict(rot=swing(u, 8.4, 2.6, 8.6) * _calm(u)), right=dict(rot=swing(max(0., u - .07), 7., 2.6, 8.6) * _calm(u)))),       # кольца качнулись вразнобой
    adv=(.62, lambda u: dict(puck=dict(dy=-.62 * spring(u, .62, 9.5, -8.) * _calm(u, .7)), bell=dict(rot=swing(max(0., u - .26), 4.5, 4.5, 30.) * _calm(u, .7)))),   # шайба взлетела чуть выше метки и села, колокол дрогнул
    body=(.46, lambda u: dict(base=dict(fill=2 if u >= 1. else -.82 + 1.8 * out3(u), wave=.05 * (1 - span(u, .1, .9)) ** 1.2 * math.sin(u * 11)))),          # эмаль поднялась снизу вверх
    weigh=(.70, lambda u: dict(hand=dict(rot=135 * spring(u, .5, 11.) * _calm(u, .7)))),                                                                       # встали на весы: стрелка ушла с нуля, перелетела и успокоилась
)

# -*- coding: utf-8 -*-
"""Набор «а»: гантель (w10), ключ от шкафчика (w50), весовой стек (w250), карьерный самосвал (t500). Единицы 0..1000, y вниз."""
import math, numpy as np
import geo as g
from geo import U, I, sub, circle, box, poly, line, arc, text, redist, bez, spline, band, shell, soften, arc_pts, smin, half, ellipse
from forge import Layer, rays, waves, rings, tri, hexc
from kit import E
from badges import bk, inlay, ngon, chain, C
from motion import clamp, span, ease, out3, spring, swing

FIT = dict(w10=.895, w50=.905, w250=.915, t500=.90)                    # доля кадра по большей стороне
SHIFT = dict(w10=(-8, 0), w50=(-6, -7), w250=(0, -20), t500=(10, 0))   # запас там, куда предмет выходит в движении: край кадра не режет ни его, ни тень


def _axes(deg, cx=C, cy=C):
    """Местные оси, повёрнутые на deg: at(u, v) переводит точку на лист, P рисует многоугольник, B — брусок."""
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    at = lambda u, v: (cx + c * u - s * v, cy + s * u + c * v)
    P = lambda pts: poly([at(*p) for p in pts])
    B = lambda u, v, w, h, r=0., d=0.: box(*at(u, v), w, h, r, deg + d)
    return at, P, B


def _under(L, n0, reg):
    """Металл, положенный после n0-й детали, уходит под область reg (reg < 0 внутри): так одна вещь честно лежит поверх другой."""
    for i in range(n0, len(L.pieces)):
        sd, h, r, kind, w = L.pieces[i]
        if kind == 'rim': L.pieces[i] = (np.maximum(sd, -reg), h, r, kind, w)
        elif kind in ('rim2', 'top'): L.pieces[i] = (sd, h, r, 'cut', -reg)
        elif kind == 'cut': L.pieces[i] = (sd, h, r, kind, np.maximum(w, -reg))


def w10():
    """Разборная гантель: на левой голове 1, на правой 0. Каждая голова — гранёный брусок: свет сверху, грани темнеют книзу."""
    A = -20.; at, P, B = _axes(A); u, v = g.rot(C, C, A)
    hw, hh, cu, cv, hx = 304., 448., 42., 78., 252.
    oct_ = lambda x: soften(P([(x - hw / 2, -hh / 2 + cv), (x - hw / 2 + cu, -hh / 2), (x + hw / 2 - cu, -hh / 2), (x + hw / 2, -hh / 2 + cv), (x + hw / 2, hh / 2 - cv), (x + hw / 2 - cu, hh / 2), (x - hw / 2 + cu, hh / 2), (x - hw / 2, hh / 2 - cv)]), 26., 0)
    heads = [oct_(-hx), oct_(hx)]; hd = U(*heads)
    grip = P(np.concatenate([spline([(-92, -42), (-60, -47), (0, -50), (60, -47), (92, -42)], False), spline([(92, 42), (60, 47), (0, 50), (-60, 47), (-92, 42)], False)]))
    col = [B(s * 87, 0, 28, 190, 10) for s in (-1, 1)]; rod = [B(s * (hx + hw / 2 + 48), 0, 44, 72, 13) for s in (-1, 1)]
    nut = [B(s * (hx + hw / 2 + 14), 0, 44, 154, 10) for s in (-1, 1)]; rib = [B(s * (hx + hw / 2 + 15), q * 35, 54, 24, 10) for s in (-1, 1) for q in range(-2, 3)]      # гайка-звёздочка
    L = Layer(U(hd, grip, *col, *nut, *rib, *rod), tier=0, enamel=E['graphite'], soft_sil=2.5)
    # рукоять: бронза с сеткой накатки, канавки залиты графитом
    p = 35.; ia, ib = (u + v) / p, (u - v) / p; k = p / math.sqrt(2)
    L.metal(I((np.abs(ia % 1. - .5) - .415) * k, (np.abs(ib % 1. - .5) - .415) * k, grip + 13), 9., 6., mask=-hd - 2); L.metal(shell(grip + 5, 10.), 8., 5., mask=-hd - 2)
    for d in rod: L.metal(d, 12., 18., mask=-hd - 2)
    for d in nut: L.metal(d, 11., 8., mask=-hd - 2)
    for d in rib: L.metal(d, 19., 9., mask=-hd - 2)
    for d in col: L.metal(d, 20., 12., mask=-hd - 2)
    f = hh * .25; gr = rays(C, C, 74, 30.)
    for h, ch, cx in zip(heads, '10', (-hx, hx)):
        num = text(ch, *at(cx + (-4 if ch == '1' else 0), 0), 272, sx=1.12 if ch == '1' else .84, deg=A, soft=7.)
        L.enamel(h, '#9C5940', groove=gr); L.enamel(I(h, v + f), '#BC6A4A'); L.enamel(I(h, f - v), '#54241B')
        L.metal(I(np.abs(np.abs(v) - f) - 5, h + 16, -num), 5., 5.)
        L.border(h, 28, 2)
        inlay(L, num, w=11.)
    return [dict(name='base', layer=L, metal='bronze', groove=1., burst=g.norm(C, C), pivot=g.norm(*at(-hx, hh / 2)), back=bk(*at(-hx, 0), 215, A))]


def _hang(cx, cy, deg):
    """Оси предмета, висящего на кольце с центром (cx, cy): v — вниз по предмету, deg — отклонение вправо."""
    return _axes(-deg, cx, cy)


def w50():
    """Ключ от шкафчика в раздевалке: заводное кольцо, бирка с номером 50 и сам ключ. Кольцо честно продето в оба ушка: спереди слева и сверху, сзади между биркой и ключом."""
    rx, ry, rr, w, tk, tt = 430., 176., 128., 36., 44., -13.
    ring = shell(circle(rx, ry, rr), w); coil = [shell(circle(rx, ry, rr + s * w / 4), w / 2 + 1) for s in (-1, 1)]
    R = Layer(ring, tier=0, enamel=E['graphite']); [R.metal(c, 11., 9.) for c in coil]
    # ключ
    at, P, B = _hang(rx, ry, tk); hk = rr - w / 2 + 44; kh = circle(*at(0, hk), 44); ku = -half(rx, ry, -tk)      # ku > 0 справа от оси ключа
    bow = soften(P([(-62, hk - 88), (62, hk - 88), (106, hk - 34), (106, hk + 42), (52, hk + 110), (-52, hk + 110), (-106, hk + 42), (-106, hk - 34)]), 40., 0)
    x0, y0, y1 = 33., hk + 100, hk + 520
    cut = [(x0, y0)]
    for q, d in enumerate((26, 13, 30, 18)):
        z = hk + 236 + q * 59; cut += [(x0, z - 26), (x0 - d, z - 8), (x0 - d, z + 8), (x0, z + 26)]
    blade = soften(P(cut + [(x0, y1 - 44), (6, y1), (-12, y1), (-x0, y1 - 32), (-x0, y0)]), 5., 3.)
    neck = B(0, hk + 122, 98, 48, 13)
    key = soften(U(bow, blade, neck), 3., 8.); K = Layer(sub(key, kh), tier=0, enamel=E['graphite'], soft_sil=2.)
    slot = B(-11, hk + 296, 15, 250, 7.5); fld = redist(I(bow + 27, -kh - 25))
    K.metal(redist(sub(U(blade, neck, bow), slot, fld)), 10., 8.); K.enamel(fld, '#7A3322')
    # бирка
    at, P, B = _hang(rx, ry, tt); ht = rr - w / 2 + 40; th = circle(*at(0, ht), 40); tu = -half(rx, ry, -tt)
    body = B(0, ht + 306, 424, 430, 96); ear = P([(-62, ht - 74), (62, ht - 74), (120, ht + 140), (-120, ht + 140)])
    tag = soften(smin(body, soften(ear, 48., 0), 70.), 10., 20.)
    hid = redist(I(-tu, ku, -th, -kh))                                                 # здесь кольцо уходит назад: между двумя ушками
    arc_ = sub(ring, hid); T = Layer(U(sub(tag, th), arc_), tier=0, enamel=E['graphite'])
    T.enamel(tag, '#2F6468', groove=rays(*at(0, ht), 60, 60.)); T.enamel(arc_, E['graphite'])
    n0 = len(T.pieces); T.border(tag, 26, 3); vt = g.rot(rx, ry, -tt)[1]; T.metal(redist(I(smin(circle(*at(0, ht), 66), vt - ht + 6, 26.), tag + 4)), 7., 7.); T.metal(shell(circle(*at(0, ht), 40 + 8.5), 17.), 11., 8.5); _under(T, n0, arc_ - 1.5)
    end = redist(np.maximum(box(*[q + (rr + w / 4) * f for q, f in ((rx, math.cos(math.radians(-128))), (ry, math.sin(math.radians(-128))))], 6., 40., 0, -128 + 90 + 32), -circle(rx, ry, rr)))
    for c, m in zip(coil, (-hid, I(-hid, -end))): T.metal(c, 11., 9., mask=m)
    inlay(T, text('50', *at(0, ht + 312), 212, deg=-tt, soft=6.), w=10.)
    c = g.norm(rx, ry)
    return [dict(name='ring', layer=R, metal='steel', pivot=c, z=0., T=.05), dict(name='key', layer=K, metal='bronze', pivot=c, T=.09),
            dict(name='tag', layer=T, metal='steel', pivot=c, z=.015, T=.12, groove=.9, burst=g.norm(*at(0, ht)), back=bk(*at(0, ht + 306), 320, -tt))]


def w250():
    """Весовой стек: пять плит по пятьдесят. Трос через блок и карабин держит плиты, в нижней — штырь с красной рукоятью."""
    bw, bh, t0, ph, pw, n = 640., 300., 652., 52., 512., 4; by = t0 + bh / 2; top = t0 - n * ph; kx, ky = C, t0 + 47
    big = box(C, by, bw, bh, 46); pl = [box(C, t0 - ph * (k + .5), pw, ph, 20) for k in range(n)]
    cy = 292.; cap = box(C, top - 18, 244, 42, 14); stem = box(C, top - 46, 44, 40, 8); eye = box(C, cy + 88, 29, 74, 14.5)
    carab = shell(box(C, cy, 92, 136, 46), 21.); sleeve = box(C + 46, cy, 35, 62, 9); fer = box(C, cy - 80, 40, 72, 12)
    core = box(C, (top + by) / 2, 420, by - top, 0)
    S = Layer(U(big, *pl, cap, stem, eye, carab, sleeve, fer, core), tier=0, enamel=E['graphite'], soft_sil=2.)
    S.metal(carab, 9., 10.5); S.metal(sleeve, 15., 11.); S.metal(eye, 16., 14.); S.metal(fer, 16., 15.); S.metal(stem, 11., 16.); S.metal(cap, 14., 12.)
    kn = circle(kx, ky, 47); n0 = len(S.pieces)
    for d in pl: S.metal(shell(d + 5.5, 11.), 9., 5.5)
    for k in range(n): S.metal(shell(circle(C, t0 - ph * (k + .5), 9.6), 6.4), 5., 3.2)
    S.enamel(big, '#1D3A4C', groove=rays(kx, ky, 56, 70.)); S.border(big, 30, 4); _under(S, n0, kn - 5); S.enamel(kn - 5, E['graphite'])
    S.enamel(kn, '#8E1F1A', groove=rings(kx, ky, 16.)); S.metal(shell(kn + 6.5, 13.), 15., 6.5); S.metal(circle(kx, ky, 11.5), 9., 8.)
    inlay(S, text('250', C, t0 + 186, 152, soft=5.), w=10.)
    # станина: направляющие, балка, блок и трос в его ручье; нижний конец троса спрятан в зажиме и при подъёме
    yb = 78.; beam = box(C, yb, 470, 46, 20); rods = [box(C + s * 186, (yb + 940) / 2, 30, 940 - yb, 6) for s in (-1, 1)]
    foot = box(C, t0 + bh + 2, 580, 66, 20); bump = [box(C + s * 186, t0 + bh - 42, 92, 40, 12) for s in (-1, 1)]
    whl = box(C, yb, 96, 112, 34); rope = I(box(C, 110, 24, 180, 0), U(whl + 1, half(C, yb + 30, 90)))
    F = Layer(U(*rods, foot, *bump, beam, whl, rope), tier=0, enamel=E['graphite'], soft_sil=2.)
    for d in rods: F.metal(d, 12., 15., mask=-beam - 2)
    F.metal(beam, 14., 17., mask=-whl - 2); F.metal(foot, 14., 18.)
    for d in bump: F.metal(d, 9., 12.)
    F.metal(shell(whl + 9, 18.), 13., 9., mask=-rope - 1); F.metal(rope, 9., 11.5)
    for k in range(11): F.metal(box(C, 24 + 17 * k, 33, 13, 6.5, -32), 13., 6.5, mask=rope)
    return [dict(name='frame', layer=F, metal='platinum', z=-.05, T=.08), dict(name='stack', layer=S, metal='gold', T=.13, groove=1., burst=g.norm(kx, ky), back=bk(C, t0 + 110, 272))]


def _wheel(cx, cy, r):
    """Колесо самосвала: шина с грунтозацепами, обод, диск на болтах."""
    X, Y = g.X, g.Y; a = np.arctan2(Y - cy, X - cx) / (2 * np.pi); d = np.hypot(X - cx, Y - cy); n = 20
    lug = I((np.abs((a * n) % 1. - .5) - .34) * (2 * np.pi * r / n), d - r); S = redist(U(d - r + 8, lug))
    W = Layer(S, tier=0, enamel=E['graphite'], soft_sil=2.)
    W.metal(shell(S + 4.5, 9.), 6., 4.5); W.metal(shell(circle(cx, cy, r * .56), 17.), 10., 8.)
    W.enamel(circle(cx, cy, r * .56), '#A87A22', groove=rays(cx, cy, 24, 20.))
    for k in range(6): W.metal(circle(cx + r * .39 * math.cos(math.radians(60 * k + 30)), cy + r * .39 * math.sin(math.radians(60 * k + 30)), 9.5), 8., 7.)
    W.metal(circle(cx, cy, r * .22), 15., 14.); W.metal(shell(circle(cx, cy, r * .11), 7.), 18., 3.5)
    return W


def t500():
    """Пятьсот тонн: столько весит гружёный карьерный самосвал. Кузов с рудой, кабина под козырьком, колёса отдельными слоями."""
    R = 150.; w1, w2 = (262., 706.), (738., 706.)
    body = soften(poly([(28, 352), (656, 326), (692, 262), (736, 250), (720, 330), (632, 624), (108, 550)]), 14., 10.)
    canopy = soften(poly([(656, 330), (688, 256), (952, 232), (958, 280), (726, 303), (710, 346)]), 12., 6.)
    G = ('#94887B', '#6A5F55', '#4E453E', '#352F2B')                                     # камень: верх, свет, середина, тень
    rocks = [  # глыбы от дальней к ближней: контур и грани (цвет, вершины)
        ([(188, 372), (176, 268), (214, 188), (296, 148), (372, 178), (414, 262), (408, 372)], [(0, [(214, 188), (296, 148), (372, 178), (330, 232), (250, 226)]), (1, [(176, 268), (214, 188), (250, 226), (226, 372), (188, 372)]), (3, [(372, 178), (414, 262), (408, 372), (362, 372), (330, 232)])]),
        ([(396, 372), (398, 252), (446, 190), (512, 172), (574, 220), (592, 372)], [(0, [(398, 252), (446, 190), (512, 172), (490, 238), (438, 268)]), (3, [(512, 172), (574, 220), (592, 372), (520, 372), (490, 238)])]),
        ([(72, 372), (86, 300), (134, 240), (204, 232), (256, 282), (276, 372)], [(0, [(86, 300), (134, 240), (204, 232), (186, 288), (128, 310)]), (3, [(204, 232), (256, 282), (276, 372), (212, 372), (186, 288)])]),
        ([(520, 372), (510, 300), (552, 240), (618, 234), (658, 280), (668, 372)], [(0, [(510, 300), (552, 240), (618, 234), (606, 284), (556, 306)]), (3, [(618, 234), (658, 280), (668, 372), (622, 372), (606, 284)])]),
        ([(292, 372), (290, 312), (340, 262), (414, 268), (458, 316), (462, 372)], [(0, [(290, 312), (340, 262), (414, 268), (396, 312), (334, 326)]), (3, [(414, 268), (458, 316), (462, 372), (414, 372), (396, 312)])])]
    rk = [poly(r[0]) for r in rocks]
    cab = soften(poly([(736, 296), (884, 282), (896, 530), (714, 530)]), 14., 0); win = soften(poly([(766, 338), (856, 331), (864, 436), (758, 436)]), 14., 0)
    nose = soften(poly([(640, 524), (956, 524), (956, 696), (640, 696)]), 14., 0); bump = box(920, 712, 116, 46, 14); frame = poly([(240, 552), (612, 612), (860, 612), (860, 672), (240, 672)]); tank = box(500, 694, 146, 90, 40)
    L = Layer(U(body, canopy, *rk, cab, nose, bump, frame, tank), tier=0, enamel=E['graphite'], soft_sil=4.)
    L.metal(I(shell(frame + 5, 10.), -body - 2), 6., 5.)
    L.enamel(nose, '#A8712A'); L.metal(shell(nose + 9, 18.), 9., 8.)
    L.enamel(tank, '#7A5220'); L.metal(shell(tank + 8, 16.), 10., 8.); [L.metal(box(500 + s * 28, 694, 11, 100, 0), 12., 5.5, mask=tank) for s in (-1, 1)]
    L.enamel(cab, '#C98A34'); L.metal(shell(cab + 9, 18.), 9., 8.); L.enamel(win, '#33434C'); L.metal(shell(win, 12.), 8., 6.)
    for i, (pt, fc) in enumerate(rocks):
        d = rk[i]; o = I(-body - 2, *[-f for f in rk[i + 1:]]); L.enamel(I(d, -body), G[2])
        for c, q in fc:
            f = redist(poly(q)); L.enamel(I(f, d, -body), G[c]); L.metal(np.abs(f) - 4.5, 5., 4.5, mask=I(d + 5, o))
        L.metal(shell(d + 6, 12.), 8., 6., mask=o)
    L.enamel(body, '#A0761F', groove=rays(*w1, 52)); L.border(body, 26, 4); L.enamel(canopy, E['graphite']); L.metal(redist(sub(canopy, line([(762, 276), (934, 257)], 7.))), 12., 11.)
    inlay(L, text('500', 366, 452, 142, soft=4.5), w=9.5); inlay(L, text('т', 600, 486, 74, wght=900, font='nunito', soft=3.), w=7.)
    lad = box(918, 612, 60, 156, 6); L.enamel(lad, E['graphite'])                       # лесенка на носу
    for s in (-1, 1): L.metal(box(918 + s * 30, 614, 10, 164, 5), 10., 5.)
    for q in range(4): L.metal(box(918, 558 + q * 37, 60, 10, 4), 9., 5.)
    L.metal(bump, 15., 14.)
    c = g.norm
    return [dict(name='base', layer=L, metal='gold', groove=.9, T=.12, pivot=c(500, 706), burst=c(*w1), back=bk(380, 446, 330)), dict(name='rear', layer=_wheel(*w1, R), metal='platinum', z=.03, T=.12, pivot=c(*w1), burst=c(*w1)),
            dict(name='front', layer=_wheel(*w2, R), metal='platinum', z=.03, T=.12, pivot=c(*w2), burst=c(*w2))]


def _roll(u):
    """Самосвал докатился и встал: колёса катятся ровно на пройденный путь, на торможении кузов кивает носом."""
    q = 1 - ease(span(u, .5, 1.)); x = -.075 * spring(u, .58, 8.5) * q; w = dict(dx=x, rot=-x * 200.)      # 200 = градусов на половину карты пути при радиусе колеса .286
    return dict(base=dict(dx=x, rot=-swing(u, 3.4, 4.6, 9.) * q), rear=w, front=w)


# Множитель 1 - ease(span(u, .5, 1.)) гасит остаток качания: к u = 1 поза ровно нулевая.
OWN = dict(
    w10=(.70, lambda u: dict(base=dict(rot=-swing(u, 10., 3.6, 9.6) * (1 - ease(span(u, .5, 1.)))))),                       # гантель качнулась на гранях и встала
    w50=(.62, lambda u: dict(tag=dict(rot=swing(u, 10., 3., 8.2) * (1 - ease(span(u, .5, 1.)))), key=dict(rot=-swing(u, 16., 3., 9.4) * (1 - ease(span(u, .5, 1.)))))),   # бирка и ключ качнулись навстречу и разошлись
    w250=(.70, lambda u: dict(stack=dict(dy=.074 * (ease(span(u, 0, .32)) - ease(span(u, .40, .92)))))),                    # трос потянул, плиты поднялись и мягко легли
    t500=(.62, _roll),                                                                                                      # самосвал докатился и встал
)

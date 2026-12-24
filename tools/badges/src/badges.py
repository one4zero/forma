# -*- coding: utf-8 -*-
"""Рисунок значков. Каждая функция возвращает список слоёв: dict(name, layer, metal, ...). Единицы 0..1000, y вниз."""
import math, numpy as np
import geo as g
from geo import U, I, sub, circle, box, poly, line, arc, text, redist, bez, spline, band, shell, soften, arc_pts
from forge import Layer, rays, waves, rings, tri, hexc
from kit import E

C = 500.
FIT = dict(w1=.90, w100=.885, s12=.885, bench=.92, bench_f=.92, t100=.92, cardio=.92, wt7=.92, ram=.90)     # доля кадра по большей стороне
SHIFT = dict(t100=(0, 12), wt7=(0, -10), ram=(-6, 0))                                             # оптическая поправка, единицы
SHARED = ('bk', 'ngon', 'inlay', 'drop_sd', 'chain')        # вспомогательные рисунки: их правка сбрасывает кеш


def ngon(n, r, turn=0., rad=30.):
    a = np.radians(np.arange(n) * 360 / n + turn); return soften(poly(np.c_[C + r * np.cos(a), C + r * np.sin(a)]), rad, 0)


def bk(x, y, w, deg=0.):
    """Место гравировки на обороте: центр, ширина строки и наклон (в осях лица)."""
    return [*[round(v, 4) for v in g.norm(x, y)], round(w * g.VIEW[0] / 1000, 4), deg]


def inlay(L, sd, col=None, w=9., h=6.5):
    """Цифра или знак светлой эмалью в металлическом контуре."""
    L.metal(shell(sd + w * .45, w), h, w * .48); L.enamel(sd + w * .4, col or E['ivory'])


def w100():
    """Блин с десятью гранями. Средний ноль сотни — отверстие под гриф; по кругу 100 насечек, по одной за тренировку."""
    out = ngon(10, 474, -72, 46.); hub, dx, f0 = 104., 229., 374.
    L = Layer(sub(out, circle(C, C, 46.)), tier=4, rim=30, enamel=E['ruby'])
    r = np.hypot(g.X - C, g.Y - C)
    L.metal(shell(circle(C, C, f0), 13.), 6., 5.)
    a = np.arctan2(g.Y - C, g.X - C) / (2 * np.pi) * 100 + .5
    L.metal(I(np.abs((a % 1.) - .5) * (2 * np.pi * r / 100) - 3.4, redist(out) + 20, -circle(C, C, f0 - 4)), 3., 2.7, flush=True)
    L.enamel(-circle(C, C, f0), E['graphite'])
    L.enamel(circle(C, C, f0), '#84171C', groove=rays(C, C, 50))
    inlay(L, text('1', C - dx + 5, C, 2 * hub - 4, soft=5.))
    inlay(L, redist(I(circle(C, C, hub), -circle(C, C, 58.))))
    inlay(L, redist(I(circle(C + dx, C, hub), -circle(C + dx, C, 51.))))
    L.metal(I(circle(C, C, 63.), -circle(C, C, 46.)), 8.5, 7.)
    return [dict(name='base', layer=L, metal='gold', burst=g.norm(C, C), groove=1.1, reed=100, back=bk(C, 330, 400))]


def w1():
    """Гиря: голая медная дужка, шар в глухой зелёной эмали. Первая ступень: самый простой металл и самая простая эмаль."""
    ball = I(circle(C, 624, 322), g.half(C, 936, -90)); ball = soften(ball, 16., 0)
    path = spline([(330, 470), (292, 335), (283, 215), (316, 128), (400, 100), (500, 96), (600, 100), (684, 128), (717, 215), (708, 335), (670, 470)], closed=False)
    han = line(path, 98)
    L = Layer(g.smin(ball, han, 16.), tier=0, enamel='#3F6A57')
    L.metal(han, 26., 46., mask=-(ball + 3)); L.metal(shell(ball + 13, 26.), 9., 9.)          # дужка уходит за кольцо шара
    sh = circle(C - 70, 624 - 60, 316)                                              # теневой серп шара
    L.enamel(None, '#24413A'); L.enamel(sh, '#3F6A57')
    L.metal(np.maximum(np.abs(sh) - 4.5, ball + 12), 4.6, 4.5)
    L.metal(I(box(C, 886, 700, 11, 4), ball + 12), 6., 5.); L.enamel(-g.half(C, 886, -90), E['graphite'])
    inlay(L, text('1', C - 14, 634, 306, soft=7.), w=11.)
    return [dict(name='base', layer=L, metal='copper', pivot=g.norm(C, 96), back=bk(C, 624, 400))]


def drop_sd(w=0.):
    """Капля: острый верх с лёгким вогнутым плечом, круглый низ."""
    a = bez((500, 42), ((520, 190), (832, 372), (832, 622)), ((832, 806), (684, 948), (500, 948)))
    b = a[::-1] * [-1, 1] + [1000, 0]
    return poly(np.concatenate([a, b[1:-1]]))


def wt7():
    """Капля из семи слоёв воды, по одному на день."""
    L = Layer(drop_sd(), tier=2, rim=28, enamel='#0E3440', soft_sil=8.)
    cols = ['#143C48', '#1C525A', '#2A6B6B', '#438785', '#6BA6A0', '#94C0B8', '#C3D8CC']
    X, Y = g.X, g.Y; ys = [852, 760, 668, 574, 476, 372]
    wav = lambda k, y: Y - (y + 15 * np.sin(X / 245 * 2 * np.pi + k * 1.35) + 5 * np.sin(X / 120 * 2 * np.pi + k * 2.1))
    gr = tri((Y + 15 * np.sin(X / 245 * 2 * np.pi + 1.) + 5 * np.sin(X / 120 * 2 * np.pi)) / 23.)
    L.enamel(None, cols[0], groove=gr)
    seven = text('7', C + 4, 640, 330, soft=7.)
    for k, y in enumerate(ys):
        f = redist(wav(k, y)); L.enamel(f, cols[k + 1], groove=gr); L.metal(I(np.abs(f) - 4.6, -seven), 4.6, 4.6)
    inlay(L, seven, w=11.)
    return [dict(name='base', layer=L, metal='bronze', groove=1.0, back=bk(C, 620, 430))]


def chain(n, i0, i1, R, t, W, cols, turn=0.):
    """Звенья i0..i1 кольца из n: чётные плашмя, нечётные ребром. Возвращает (плашмя, ребром) списки (sdf, цвет)."""
    p = 2 * R * math.sin(math.pi / n); Lo = p + 2 * t; F, B = [], []
    for i in range(i0, i1):
        a = 360 * i / n + turn; x, y = C + R * math.cos(math.radians(a)), C + R * math.sin(math.radians(a))
        if i % 2 == 0: F.append((redist(np.abs(box(x, y, W - t, Lo - t, (W - t) / 2, a)) - t / 2), cols[i % len(cols)]))
        else: B.append((box(x, y, t, Lo, t / 2, a), cols[i % len(cols)]))
    return F, B


def s12():
    """Двенадцать звеньев замкнуты в кольцо; три месяца — три цвета. Последнее звено — отдельный слой, оно защёлкивает цепь."""
    cols = [E['oxblood']] * 4 + ['#A0482F'] * 4 + ['#C98A3C'] * 4
    F, B = chain(12, 0, 12, 350., 47., 164., cols, -60)
    num = text('12', C, C, 336, soft=7.); ring = shell(circle(C, C, 262), 18.)
    sil = U(*[f for f, _ in F], *[b for b, _ in B[:-1]], ring, num)
    L = Layer(sil, tier=0, enamel=E['graphite'])
    L.metal(ring, 6., 7.)
    for f, c in F: L.metal(shell(f + 5., 10.), 7., 5.); L.enamel(f + 4, c)
    for b, c in B[:-1]: L.metal(b, 17., 23.5)
    inlay(L, num, w=11.)
    last = B[-1][0]; Q = Layer(last, tier=0); Q.metal(last, 17., 23.5)
    return [dict(name='base', layer=L, metal='gold'), dict(name='link', layer=Q, metal='gold', z=.002, pivot=g.norm(592, 150), back=bk(C, 150, 190))]


def t100():
    """Сто тонн: столько весит синий кит. Горловые складки — готовый рисунок для перегородчатой эмали. Хвост на шарнире."""
    X, Y = g.X, g.Y; J = (902, 306)                                                  # шарнир хвоста
    top = [(40, 572), (64, 512), (128, 440), (224, 382), (340, 346), (462, 334), (580, 342), (668, 358), (700, 350), (722, 332), (742, 358), (790, 360), (836, 338), (866, 312), (878, 296)]
    bot = [(930, 312), (922, 356), (894, 424), (842, 496), (766, 562), (668, 618), (556, 658), (430, 680), (300, 678), (186, 654), (100, 620)]
    body = U(poly(np.concatenate([spline(top, False), spline(bot, False)])), circle(*J, 30))
    fin = poly(spline([(366, 606), (438, 596), (520, 638), (592, 716), (632, 806), (616, 830), (556, 802), (474, 750), (404, 688)], True))
    L = Layer(soften(U(body, fin), 5., 7.), tier=3, rim=24, enamel=E['slate'])
    gr = tri((Y + 13 * np.sin(X / 210 * 2 * np.pi) + 30 * np.sin((X - 200) / 700 * np.pi)) / 21.)
    L.enamel(None, '#3C566B', groove=gr)
    jaw = np.concatenate([spline([(34, 574), (150, 558), (258, 550), (322, 536), (344, 524)], False), spline([(344, 524), (412, 568), (520, 592), (640, 590), (760, 550), (900, 430)], False)[1:]])
    belly = poly(np.concatenate([jaw, [(900, 900), (0, 900)]]))
    L.enamel(belly, E['ivory'])
    for k in range(6):                                                              # складки идут вдоль брюха
        q = spline([(58 + 14 * k, 586 + 13 * k), (200, 586 + 15.5 * k), (360, 594 + 15.5 * k), (500, 612 + 13.5 * k), (640 - 26 * k, 608 + 11 * k)], False)
        L.metal(I(line(q, 6.6), belly, -fin, X - (470 - 6 * k)), 4., 3.2)
    L.metal(I(line(jaw, 12.), body), 6., 6.)
    L.enamel(fin, '#26394A', groove=gr); L.metal(shell(redist(fin) + 10, 20.), 8., 7.)
    L.metal(circle(306, 502, 10), 7., 6.); L.metal(shell(circle(306, 502, 17), 4.5), 3., 2.2, flush=True)
    inlay(L, text('100', 508, 454, 138, soft=4.), w=8.5); inlay(L, text('т', 716, 484, 78, wght=900, font='nunito', soft=3.), w=7.)
    # хвостовой плавник: круглое основание ходит вокруг шарнира
    fl = poly(spline([(925, 292), (884, 262), (832, 232), (766, 216), (706, 184), (688, 152), (730, 138), (802, 146), (862, 168), (902, 206), (920, 172), (944, 126), (958, 74), (971, 58), (982, 96), (976, 164), (956, 222), (936, 268)], True))
    fl = soften(U(g.smin(fl, circle(*J, 27), 26.)), 4., 7.)
    T = Layer(fl, tier=3, rim=20, enamel='#26394A'); T.enamel(None, '#26394A', groove=gr); T.metal(circle(*J, 13), 9., 9.)
    return [dict(name='base', layer=L, metal='steel', groove=.9, back=bk(500, 470, 420)), dict(name='tail', layer=T, metal='steel', groove=.9, z=.022, T=.10, pivot=g.norm(*J), shade=(.012, -.018, 14., .5))]


def bench(label='×1', size=142):
    """Скамья, стойки и гриф; на подушке вес тела. Штанга отдельным слоем: делает одно повторение."""
    X, Y = g.X, g.Y; bx = (262, 738); by = 292
    up = [box(x, 556, 44, 640, 14) for x in bx]; feet = [box(x, 886, 196, 46, 23) for x in bx]; legs = [box(C + s * 118, 866, 38, 90, 10) for s in (-1, 1)]
    ties = [box(C, 598, 470, 28, 10), box(C, 886, 330, 32, 14)]
    cups = U(*[U(box(x + s * 12, by + 36, 80, 30, 12), box(x + s * 42, by + 8, 24, 84, 11)) for x, s in ((bx[0], 1), (bx[1], -1))])
    top = soften(poly([(446, 390), (554, 390), (724, 772), (276, 772)]), 32., 0); front = I(box(C, 770, 398, 116, 34), -g.half(C, 700, -90))
    pad = redist(U(I(top, g.half(C, 740, -90)), front))
    L = Layer(U(*up, *feet, *legs, *ties, cups, pad), tier=0, enamel=E['graphite'], soft_sil=3.)
    for d in ties: L.metal(d, 11., 15., mask=-pad)
    for d in legs: L.metal(d, 13., 18., mask=-pad)
    for d in up: L.metal(d, 16., 21., mask=-pad)
    for d in feet: L.metal(d, 18., 22.)
    L.metal(cups, 20., 11.)
    L.enamel(pad, E['oxblood'], groove=tri((X - C) / (.44 * (Y - 390) + 108) * 6.)); L.enamel(I(-g.half(C, 716, -90), pad), '#430E11')
    L.metal(shell(pad + 10, 20.), 10., 9.); L.metal(I(np.abs(Y - 716) - 6, pad), 6., 5.)
    inlay(L, text(label, C - 4, 606, size, soft=4.), w=8.5 if size > 120 else 6.5)
    def pl(x, w, h): return box(x, by, w, h, 14)
    bar = U(box(C, by, 640, 28, 6)); sl = [box(x, by, 250, 44, 12) for x in (146, 854)]
    P = [(206, 56, 430), (148, 50, 344), (97, 42, 232)]
    big = U(*[pl(x if s < 0 else 1000 - x, w, h) for x, w, h in P for s in (-1, 1)]); col = [box(x, by, w, h, 8) for x, w, h in ((60, 26, 92), (940, 26, 92), (244, 18, 88), (756, 18, 88))]
    B = Layer(U(bar, *sl, big, *col), tier=0, enamel=E['graphite'], soft_sil=2.)
    B.metal(bar, 13., 14.)
    for (x, w, h), c in zip(P, (E['oxblood'], E['graphite'], E['ivory'])):
        for xx in (x, 1000 - x): d = pl(xx, w, h); B.metal(shell(d + 6, 12.), 10., 6.); B.enamel(d, c)
    for d in sl: B.metal(d, 19., 21.)
    for d in col: B.metal(d, 21., 9.)
    return [dict(name='base', layer=L, metal='steel', groove=.8, back=bk(C, 604, 200)), dict(name='bar', layer=B, metal='steel', z=.06, T=.11, shade=(.022, -.034, 20., .45))]


def bench_f():
    """Та же скамья, половина веса тела."""
    return bench('×0,5', 92)  # 2


def cardio():
    """Секундомер: десять секторов по часу, циферблат делит линия пульса, стрелка обходит круг."""
    X, Y = g.X, g.Y; cy = 566.; r = np.hypot(X - C, Y - cy); po = g.norm(C, cy)
    P = lambda a, R: (C + R * math.sin(math.radians(a)), cy - R * math.cos(math.radians(a)))
    side = U(box(*P(40, 390), 46, 60, 6, 40), box(*P(40, 424), 88, 36, 11, 40)); stem = box(C, 188, 64, 92, 6)
    case = circle(C, cy, 366); L = Layer(U(case, stem, side), tier=0, enamel=E['ivory'], soft_sil=3.)
    L.border(case, 34, 3); L.metal(stem, 15., 30., mask=-case - 2); L.metal(side, 13., 17., mask=-case - 2); L.metal(shell(circle(C, cy, 262), 10.), 5., 4.)
    a = np.arctan2(Y - cy, X - C) / (2 * np.pi) + .25
    tk = lambda n, w: np.abs(((a * n + .5) % 1.) - .5) * (2 * np.pi * r / n) - w / 2
    L.enamel(-circle(C, cy, 262), E['graphite'])
    L.metal(I(tk(60, 6.), circle(C, cy, 345), -circle(C, cy, 306)), 3., 2.6, flush=True); L.metal(I(tk(12, 12.), circle(C, cy, 345), -circle(C, cy, 284)), 4., 5., flush=True)
    p = [(230, cy), (556, cy), (578, cy - 26), (600, cy + 6), (622, cy - 126), (654, cy + 66), (676, cy - 30), (694, cy), (770, cy)]
    low = poly(np.concatenate([p, [(770, 900), (230, 900)]]))
    L.enamel(I(low, circle(C, cy, 262)), '#97392C', groove=rays(C, cy, 40)); L.metal(I(line(p, 12.), circle(C, cy, 262)), 6., 6.)
    inlay(L, text('10', C - 8, cy + 142, 140, soft=4.), w=9.)
    btn = box(C, 126, 152, 68, 18); K = Layer(U(btn, shell(circle(C, 116, 84), 22.)), tier=0, soft_sil=2.)
    K.metal(shell(circle(C, 116, 84), 22.), 9., 10.); K.metal(btn, 15., 16.)
    for k in range(-4, 5): K.metal(box(C + k * 15.5, 126, 9, 50, 4), 20., 4.5)
    hand = U(poly([(C - 12, cy + 60), (C + 12, cy + 60), (C + 11, cy - 150), (C, cy - 306), (C - 11, cy - 150)]), circle(C, cy, 34), circle(C, cy + 58, 22))
    H = Layer(hand, tier=0, soft_sil=1.5); H.metal(redist(hand), 8., 9.); H.metal(circle(C, cy, 19), 15., 12.)
    return [dict(name='crown', layer=K, metal='steel', z=-.03, T=.08), dict(name='base', layer=L, metal='steel', groove=.9, burst=po, back=bk(C, cy, 480)),
            dict(name='hand', layer=H, metal='blued', z=.05, T=.03, pivot=po, rot=60., shade=(.014, -.020, 12., .5))]


def ram():
    """Полумесяц из восьми долей, от ночи к рассвету, по одной за тренировку. На роге висит фонарь."""
    X, Y = g.X, g.Y; o1 = (452, 508); R1, R2, d, ph = 426., 334., 150., math.radians(-20.)
    o2 = (o1[0] + d * math.cos(ph), o1[1] + d * math.sin(ph))
    L = Layer(soften(sub(circle(*o1, R1), circle(*o2, R2)), 8., 0), tier=4, rim=27, enamel=E['night'])
    cols = ['#18233E', '#1F2D4E', '#2C3757', '#453E59', '#694551', '#905044', '#B56C40', '#CF9650']
    cx, cy = o2[0] - 40, o2[1] + 14; aa = lambda p: math.degrees(math.atan2(p[1] - cy, p[0] - cx))
    a = (R1 ** 2 - R2 ** 2 + d * d) / (2 * d); h = math.sqrt(R1 ** 2 - a * a); e = (math.cos(ph), math.sin(ph))
    t1 = (o1[0] + a * e[0] + h * e[1], o1[1] + a * e[1] - h * e[0]); t2 = (o1[0] + a * e[0] - h * e[1], o1[1] + a * e[1] + h * e[0])
    A0 = aa(t1) % 360; span = (A0 - aa(t2)) % 360; an = (A0 - np.degrees(np.arctan2(Y - cy, X - cx))) % 360
    w = np.array([1.62, 1.02, .94, .92, .92, .94, 1.02, 1.62]); cut = np.concatenate([[0], np.cumsum(w) / w.sum()]) * span
    gr = rays(cx, cy, 90)
    for i, c in enumerate(cols):
        L.enamel(np.where((an >= cut[i]) & ((an < cut[i + 1]) | (i == 7)), -1e3, 1e3).astype(np.float32) if i else None, c, groove=gr)
    for i in range(1, 8):
        A = math.radians(A0 - cut[i]); L.metal(I(line([(cx, cy), (cx + 800 * math.cos(A), cy + 800 * math.sin(A))], 11.), L.S + 16), 6., 5.)
    # фонарь
    fx = t1[0] - 34; hy = t1[1] - 12; q = 462.; f = lambda pts: poly([(fx + x, y) for x, y in pts])
    cap = U(f([(-18, 262), (18, 262), (42, 304), (80, 334), (-80, 334), (-42, 304)]), box(fx, 342, 196, 26, 8))
    glass = f([(-84, 350), (84, 350), (116, q), (74, 596), (-74, 596), (-116, q)])
    base = U(box(fx, 604, 180, 26, 8), f([(-60, 612), (60, 612), (86, 660), (-86, 660)]), box(fx, 668, 200, 26, 9))
    r1 = shell(circle(fx, 238, 27), 13.); r2 = box(fx, 183, 13, 78, 6.5); r3 = shell(circle(fx, hy + 20, 25), 12.)
    N = Layer(U(cap, glass, base, r1, r2, r3), tier=0, enamel=E['amber'], soft_sil=2.)
    N.metal(r1, 7., 6.); N.metal(r3, 7., 6.); N.metal(r2, 11., 6.); N.metal(U(cap, base), 12., 12.)
    for sx in (-1, 1): N.metal(line([(fx + sx * 7, 268), (fx + sx * 16, 304), (fx + sx * 34, 330)], 7.), 14.5, 3.5); N.metal(line([(fx + sx * 26, 620), (fx + sx * 36, 654)], 7.), 14.5, 3.5)
    gl_ = redist(glass); N.metal(shell(gl_ + 7, 14.), 8., 6.); gr = rays(fx, q + 34, 28, 70.)
    N.enamel(None, '#D9973F', groove=gr); N.enamel(-g.half(fx - 48, q, 0), '#B87430', groove=gr); N.enamel(-g.half(fx + 48, q, 180), '#B87430', groove=gr)
    for sx in (-1, 1): N.metal(I(line([(fx + sx * 34, 340), (fx + sx * 50, q), (fx + sx * 30, 606)], 10.), glass), 6., 5.)
    c = g.norm
    return [dict(name='base', layer=L, metal='gold', groove=.7, burst=c(cx, cy), back=bk(168, 610, 300, 70.)), dict(name='lamp', layer=N, metal='gold', z=.02, T=.10, pivot=c(fx, hy), burst=c(fx, q + 34), glow=.35)]

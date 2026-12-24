# -*- coding: utf-8 -*-
"""Движение значков. python motion.py <id> [разрешение] -> wip/<id>_move.png: двенадцать кадров получения.
OWN[id] = (начало в секундах, f(u)): u — секунды от начала собственного движения, ответ {имя слоя: {rot (градусы), dx, dy (половина карты = 1, y вверх), lift, fill, wave, glow}}.
Когда движение кончилось, всё должно вернуться точно в покой. Формулы — только эти помощники и math: их переписывают на Kotlin один в один."""
import math, sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
REVEAL = 1.55
clamp = lambda x, a=0., b=1.: min(b, max(a, x))
span = lambda t, a, b: clamp((t - a) / (b - a))
ease = lambda x: 4 * x ** 3 if x < .5 else 1 - (-2 * x + 2) ** 3 / 2
out3 = lambda x: 1 - (1 - x) ** 3
def spring(t, z, w, v=0.):
    """Из 1 в 0: z — затухание, w — частота, v — начальная скорость."""
    if t <= 0: return 1.
    d = w * math.sqrt(1 - z * z); return math.exp(-z * w * t) * (math.cos(d * t) + (z * w + v) / d * math.sin(d * t))
def swing(u, a, k, w): return a * math.exp(-k * u) * math.sin(u * w)          # качнулось и успокоилось


def _link(u): k = spring(u, .62, 13); return dict(link=dict(rot=-78 * k, dx=.030 * k, dy=.075 * k, lift=.05 * max(k, 0)))
def _drop(u): p = out3(span(u, 0, 1.)); return dict(base=dict(fill=2 if u >= 1.12 else -1.02 + 2.25 * p, wave=.075 * (1 - span(u, .1, 1.1)) ** 1.2 * math.sin(u * 11)))
OWN = dict(
    w1=(.78, lambda u: dict(base=dict(rot=swing(u, 8.5, 3., 9.2)))),                                   # гиря качнулась на хвате
    w100=(.42, lambda u: dict(base=dict(rot=108 * spring(u, .74, 8.2)))),                              # блин докрутился до цифры
    s12=(.74, _link),                                                                                  # последнее звено защёлкнулось
    bench=(.72, lambda u: dict(bar=dict(dy=-.150 * (ease(span(u, 0, .30)) - ease(span(u, .36, .72)))))),  # одно повторение
    t100=(.62, lambda u: dict(tail=dict(rot=24 * math.exp(-2.9 * u) * math.sin(u * 9.6 + .15)), base=dict(rot=1.6 * math.exp(-3 * u) * math.sin(u * 9.6 - .9)))),   # кит махнул хвостом
    cardio=(.58, lambda u: dict(hand=dict(rot=360 * (1 - ease(span(u, .06, .92)))), crown=dict(dy=-.030 * math.sin(math.pi * span(u, 0, .18))))),                   # кнопка нажата, стрелка прошла круг
    wt7=(.30, _drop),                                                                                  # вода поднялась и качнулась
    ram=(.72, lambda u: dict(lamp=dict(rot=swing(u, 9, 2.9, 8.4), glow=.42 * ease(span(u, .10, .72)) + .10 * math.sin(math.pi * span(u, .5, .84))))),               # фонарь качнулся и затеплился
)

OWN['bench_f'] = OWN['bench']


def own(bid):
    import look
    m = look.home(bid); return getattr(m, 'OWN', {}).get(bid) or OWN.get(bid)


def reveal(bid, t):
    """Кадр получения: оборот с четвертью, мягкая остановка, своё движение, свет один раз обходит кромку."""
    k = spring(t, .74, 6.6, -1.2); g = span(t, .98, REVEAL); a = math.radians(138 - 372.4 * ease(g)); e = math.radians(34)
    p = 11 * math.sin(math.pi * g) ** .55 if 0 < g < 1 else 0.
    o = own(bid); at, f = o if o else (0, None)
    return dict(yaw=-450 * k, pitch=-10 * spring(t, .9, 5), tx=-3, ty=-3, zoom=1 - .42 * spring(t, .8, 11), glint=(math.cos(a) * math.cos(e), math.sin(a) * math.cos(e), math.sin(e), p), pose=f(max(0., t - at)) if f else {})


if __name__ == '__main__':
    import cv2, numpy as np, gl, look
    bid = sys.argv[1]; res = int(sys.argv[2]) if len(sys.argv) > 2 else 1024; ls = look.build(bid, res); tex = look.textures(ls); o = own(bid); at = o[0] if o else .6
    T = [.12, .22, .34, .46] + [round(at + (REVEAL + .25 - at) * k / 7, 3) for k in range(8)]
    F = [look.frame(ls, 330, 2, res, **reveal(bid, t)) for t in T]
    im = gl.render(F, tex); print(gl.render.log, T); s = [np.ascontiguousarray(gl.over(x, '#25211C')) for x in im]
    for x, t in zip(s, T): cv2.putText(x, f'{t:.2f}', (8, 22), cv2.FONT_HERSHEY_SIMPLEX, .55, (200, 200, 200), 1, cv2.LINE_AA)
    cv2.imwrite(look.W + bid + '_move.png', np.vstack([np.hstack(s[4 * k:4 + 4 * k]) for k in range(3)]))

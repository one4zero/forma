"""Шаг 4: лёгкая сетка половины из подробной. python s4_light.py [граней]"""
from common import *
import sys, time
import qem
from bvh import BVH, at
t0 = time.time(); target = int(sys.argv[1]) if len(sys.argv) > 1 else 50000
d = np.load(CACHE + '/dense.npz'); V, N, F, NS, AO = d['V'].astype('f8'), d['N'], d['F'], d['NS'], d['AO']
V[np.abs(V[:, 0]) < 1e-7, 0] = 0.; print('до', qem.check(V, F))
x, y, z = V.T; box = lambda x, a, b, s: ss(a - s, a + s, x) * ss(b + s, b - s, x)
face = ss(1.45, 1.50, y) * ss(.02, .06, z) * ss(1.63, 1.60, y); hand = ss(.90, .865, y) * ss(.16, .185, x); ear = ss(.0560, .0610, x) * box(y, 1.546, 1.614, .004) * box(z, -.026, .034, .004)
wt = 1 + 4 * face + .3 * hand + 1.5 * ear - .5 * ss(.05, .02, y)                                  # лицо подробнее, подошвы проще
AT = np.c_[NS * .0045, AO[:, None] * .0030].astype('f8')                                          # ошибка света в «метрах»: поворот нормали на 0,1 — как 0,45 мм
P, T, A, left, sk, last = qem.simplify(V, F, AT, target, .010 ** 2, wt, .020); P, T, A = qem.compact(P, T, A); print('после', len(P), len(T), 'пропущено', sk, 'цена', last, qem.check(P, T), round(time.time() - t0, 1), 'с')
n = A[:, :3]; n[P[:, 0] == 0, 0] = 0; n = unit(n); ao = np.clip(A[:, 3] / .0030, 0, 2)
b = BVH(V, F); e, ti, uv = b.closest(P); m = unit(at(NS, F, ti, uv)); c = P[T].mean(1); e2, tc, uc = b.closest(c); nc = unit(n[T].mean(1)); mc = unit(at(NS, F, tc, uc))
print('отклонение вершин/центров, мм: 50/99/max', (np.percentile(e, (50, 99, 100)) * 1e3).round(3), (np.percentile(e2, (50, 99, 100)) * 1e3).round(3)); print('нормаль в центре грани, градусы: 50/90/99', np.degrees(np.arccos(np.clip((nc * mc).sum(1), -1, 1)))[None].repeat(1, 0).ravel()[np.argsort(np.arccos(np.clip((nc * mc).sum(1), -1, 1)))][[len(c) // 2, int(len(c) * .9), int(len(c) * .99)]].round(2))
L = np.linalg.norm(P[T] - P[np.roll(T, 1, 1)], axis=2); ar = np.linalg.norm(np.cross(P[T[:, 1]] - P[T[:, 0]], P[T[:, 2]] - P[T[:, 0]]), axis=1) / 2; print('вырожденных граней', (ar < 1e-9).sum(), 'самая малая, мм2', ar.min() * 1e6); print('рёбра, мм: 0.1/1/50/99/max', (np.percentile(L, (.1, 1, 50, 99, 100)) * 1e3).round(2))
np.savez(CACHE + '/light.npz', V=P.astype('f4'), N=n.astype('f4'), F=T, AO=ao.astype('f4')); print(round(time.time() - t0, 1), 'с')

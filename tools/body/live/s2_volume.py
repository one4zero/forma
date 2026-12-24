"""Шаг 2: кожа как поля расстояний. Проход кожи (все структуры с добавкой толщины) смыкается «катящимся шаром» нескольких
радиусов и сглаживается; s3 смешает поля по участкам, как zs/zv в scan.py. Половина x >= 0; ноги считаются без второй ноги,
чтобы между бёдрами не выросла перепонка. python s2_volume.py [шаг, мм]"""
from common import *
from bvh import BVH
import sys, time
from numba import njit, prange
from scipy import ndimage as nd
from skimage.measure import marching_cubes

HM = float(sys.argv[1]) if len(sys.argv) > 1 else 1.5
# радиус смыкания, сглаживание (м), нижняя граница по высоте, версия «одна нога», уши входят
FIELDS = [(.0021, .0014, 0., True, True), (.0021, .0024, 0., True, True), (.0065, .0028, 0., True, True), (.0106, .0044, 0., True, True), (.0106, .0095, 0., True, True), (.0230, .0065, .74, False, False), (.0480, .0065, 1.30, False, False)]
BODY_LO, BODY_HI = np.array([0., -.005, -.1165]), np.array([.337, 1.706, .165])
t0 = time.time()
def log(*a): print(f'{time.time() - t0:6.1f} с', *a, flush=True)


@njit(cache=True, parallel=True)
def upsample(c, k, shape):
    """Трилинейно растянуть грубую сетку (узлы через k) на полную."""
    out = np.empty(shape, np.float32); nx, ny, nz = c.shape
    for i in prange(shape[0]):
        a = min(i // k, nx - 2); fa = i / k - a
        for j in range(shape[1]):
            b = min(j // k, ny - 2); fb = j / k - b
            for l in range(shape[2]):
                d = min(l // k, nz - 2); fd = l / k - d; s = 0.
                for u in range(2):
                    wu = fa if u else 1 - fa
                    for v in range(2):
                        wv = fb if v else 1 - fb
                        s += wu * wv * ((1 - fd) * c[a + u, b + v, d] + fd * c[a + u, b + v, d + 1])
                out[i, j, l] = s
    return out


class Grid:
    """Узлы сетки: x = 0 приходится ровно на узел i0; left — сколько брать за осью."""
    def __init__(s, h, left, margin, ymin=None):
        s.h = h; s.i0 = int(np.ceil(left / h)); lo = BODY_LO - margin; lo[0] = -s.i0 * h
        if ymin is not None: lo[1] = max(lo[1], ymin - margin)
        s.lo = lo; s.shape = tuple(int(v) for v in np.ceil((BODY_HI + margin - lo) / h).astype(int) + 1)
    def pts(s, i, lo=None): return ((s.lo if lo is None else lo) + i * s.h).astype('f4')


def coarse(b, g, lo, shape, rmax, k=4):
    cs = tuple((n - 1) // k + 2 for n in shape); q = np.stack(np.meshgrid(*[np.arange(n) * k for n in cs], indexing='ij'), -1).reshape(-1, 3)
    c, _, _ = b.closest(g.pts(q, lo), rmax); return upsample(c.reshape(cs), k, shape)


def refine(b, g, lo, f, need, rmax, fn=lambda d: d):
    idx = np.argwhere(need); log('   уточняем', len(idx), 'узлов из', f.size)
    for a in range(0, len(idx), 4_000_000): q = idx[a:a + 4_000_000]; e, _, _ = b.closest(g.pts(q, lo), rmax); f[q[:, 0], q[:, 1], q[:, 2]] = fn(e)
    return f


def closing(g, d0, R, sym, band):
    """Поле смыкания шаром R: < 0 внутри. sym — вторая половина тела на месте (считаем x >= 0), иначе одна нога."""
    D = d0[g.i0:] if sym else d0; org = g.lo.copy()
    if sym: org[0] = 0.
    l, _ = nd.label(D > R); e = l == l[-1, -1, -1]; f = np.where(e, D, np.minimum(D, R * .999)); v, t, _, _ = marching_cubes(f, R, allow_degenerate=False); v = (org + v * g.h).astype('f4'); del l, f
    if sym:                                                      # точке у оси может быть ближе граница второй половины
        near = (v[t][:, :, 0] < R + .012).any(1); t2 = t[near][:, ::-1]; n = len(v); v = np.concatenate([v, v * np.array([-1, 1, 1], 'f4')]); t = np.concatenate([t, t2 + n])
    b = BVH(v, t); log(f'  R={R*1000:.1f} мм, {"вся" if sym else "нога"}: граница {len(t)} треугольников')
    res = np.where(e, D, -band).astype('f4'); c = coarse(b, g, org, D.shape, band + R + .012); need = ~e & (c < band + R + 7 * g.h); res = refine(b, g, org, res, need, band + R + .002, lambda d: R - d); return np.clip(res, -band, band)


def gauss(f, s, h, mirror):
    """Сглаживание поля; mirror — чётное продолжение через x = 0 (первый слой массива лежит на оси)."""
    for ax in range(3): f = nd.gaussian_filter1d(f, s / h, axis=ax, mode='mirror' if (ax == 0 and mirror) else 'nearest', truncate=3.2)
    return f


if __name__ == '__main__':
    d = np.load(CACHE + '/skin.npz'); V, F, S = d['V'], d['F'], d['S']; names = json.load(open(CACHE + '/names.json')); side = np.array([''] + [n[2] or '' for n in names]); nm = np.array([''] + [n[0] for n in names])
    keep = (V[F][:, :, 0].max(1) > -.03) & (side[S] != 'right'); ears = nm[S] == 'External ear'; pv, pf = plug(); V2 = np.concatenate([V, pv]); tree = {True: BVH(V2, np.concatenate([F[keep], pf + len(V)])), False: BVH(V2, np.concatenate([F[keep & ~ears], pf + len(V)]))}; log('деревья', keep.sum())
    main = Grid(HM / 1000, .017, .0155); np.savez(CACHE + '/grid.npz', LO=main.lo, h=main.h, i0=main.i0, shape=np.array(main.shape)); log('сетка', main.shape, round(np.prod(main.shape) / 1e6, 1), 'млн узлов')
    todo = {}
    for k, f in enumerate(FIELDS): todo.setdefault((f[0], f[2], f[3], f[4]), []).append((k, f[1]))
    d0 = None; g0 = None
    for (R, ymin, legs, ear), ks in todo.items():
        fine = R < .015; g = main if fine else Grid(max(.003, main.h), .003, R + .012, ymin); band = min(.026, 2.7 * max(s for _, s in ks) + .002)
        if g0 is not g or not fine:
            rs = sorted({f[0] for f in FIELDS if f[0] < .015}) if fine else [R]; t = tree[ear]; d0 = coarse(t, g, None, g.shape, max(rs) + .03); need = np.zeros(g.shape, bool)
            for r in rs: need |= np.abs(d0 - r) < 2.2 * g.h + 4 * g.h * 1.8
            d0 = refine(t, g, None, d0, need, max(rs) + .03); g0 = g; log('поле до поверхности', g.shape)
        a = closing(g, d0, R, True, band)
        for k, s in ks:
            q = gauss(a, s, g.h, True)
            if fine: np.save(f'{CACHE}/sym{k}.npy', q)
            else: np.savez(f'{CACHE}/big{k}.npz', f=q, lo=np.array([0., g.lo[1], g.lo[2]]), h=g.h)
        if legs:
            n = int((.90 - g.lo[1]) / g.h); a = closing(g, d0[:, :n + int(.03 / g.h)], R, False, band)[:, :n]
            for k, s in ks: np.save(f'{CACHE}/leg{k}.npy', gauss(a, s, g.h, False)[g.i0:])
        log('готово', ks)

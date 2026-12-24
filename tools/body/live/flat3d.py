"""Плоские карты как подсказка: номер мышцы плоской карты в каждой видимой спереди/сзади вершине кожи; -1 — не видно."""
from common import *
import sys
from bvh import BVH
from scipy import ndimage as nd
FL = WORK + '/layers'; WIN = dict(front=(200, 840), back=(660, 1300))


def visible(V, N, F, s):
    """Видна ли вершина (левой половины) в прямом кадре: спереди s = +1, сзади s = -1."""
    b = BVH(V, F); d = np.zeros_like(V); d[:, 2] = s; h, t, _ = b.ray(V + N * .002, d, 1.); return (t < 0) & (N[:, 2] * s > 0)


def flat(V, v, name):
    """Слой плоской карты в точках половины x >= 0. Левая сторона тела в кадре спереди справа (x -> CX + x), в окне карты — зеркально."""
    a = np.load(f'{FL}/{v}_{name}.npy', mmap_mode='r'); w0, w1 = WIN[v]; px = V[:, 0] * PX; py = 2550 - V[:, 1] * PX
    # окно front хранит левую половину кадра (правый бок тела), back — правую; фигура симметрична, берём |x|
    col = (750 - px if v == 'front' else 750 + px) - w0; return a, np.clip(col - .5, 0, w1 - w0 - 1), np.clip(py - .5, 0, a.shape[0] - 1)


def labels(V, v): a, c, r = flat(V, v, 'g'); return np.asarray(a)[r.round().astype(int), c.round().astype(int)]
def value(V, v, name): a, c, r = flat(V, v, name); a = np.asarray(a).astype('f4'); return nd.map_coordinates(a, [r, c], order=1) if a.ndim == 2 else np.stack([nd.map_coordinates(a[..., k], [r, c], order=1) for k in range(a.shape[2])], 1)


if __name__ == '__main__':
    sys.path.insert(0, FLAT); import groups as Q
    import surf
    d = np.load(CACHE + '/dense.npz'); V, N, F = d['V'], d['N'], d['F']; lab = np.load(CACHE + '/groups.npz')['lab']; area = surf.vert_area(V, F)
    K = ['-'] + Q.KEYS
    for v, s in (('front', 1), ('back', -1)):
        vis = visible(V, N, F, s) & (N[:, 2] * s > .35); g = labels(V, v); w = area * np.abs(N[:, 2]) * vis; m = np.zeros((20, 20)); np.add.at(m, (g, lab), w); print(v, 'совпало', round(float(np.trace(m) / m.sum()), 4)); m2 = m.copy(); np.fill_diagonal(m2, 0)
        for i in np.argsort(-m2.ravel())[:16]: a, b = divmod(i, 20); print(f'   плоская {K[a]:12s} -> 3D {K[b]:12s} {m2[a, b] * 1e4:6.2f} см2')

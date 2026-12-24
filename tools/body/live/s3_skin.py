"""Шаг 3: смешать поля по участкам тела, отрезать щель между ног, вынуть подробную сетку половины (marching cubes),
посчитать на ней гладкие нормали с подчёркнутым рельефом и мягкое затенение кожи."""
from common import *
import time, surf
from scipy import ndimage as nd
from skimage.measure import marching_cubes
t0 = time.time()
def log(*a): print(f'{time.time() - t0:6.1f} с', *a, flush=True)
g = np.load(CACHE + '/grid.npz'); LO, h, i0 = g['LO'], float(g['h']), int(g['i0']); ORG = np.array([0., LO[1], LO[2]])
sh = np.load(CACHE + '/sym0.npy', mmap_mode='r').shape
AX = [(ORG[k] + np.arange(sh[k]) * h).astype('f4') for k in range(3)]
box = lambda x, a, b, s: ss(a - s, a + s, x) * ss(b + s, b - s, x)      # 1 внутри (a, b), мягкий край s


def ball(x, y, z, c, r0, r1, k=(1, 1, 1)):
    """1 внутри шара (эллипсоида) r0, 0 снаружи r1."""
    return ss(r1, r0, np.sqrt(((x - c[0]) / k[0]) ** 2 + ((y - c[1]) / k[1]) ** 2 + ((z - c[2]) / k[2]) ** 2))


def zones(x, y, z):
    """Веса полей по участкам тела: кисти, стопы, уши — подробно; лицо, шея, таз, череп — глаже."""
    hand = ss(.905, .872, y) * ss(.150, .172, x); fing = hand * ss(.850, .825, y)
    foot = ss(.120, .075, y); toes = foot * ss(.070, .095, z) * ss(.060, .045, y)
    ear = ss(.0560, .0610, x) * box(y, 1.546, 1.614, .004) * box(z, -.026, .034, .004)
    skull = ss(1.596, 1.625, y); head = ss(1.468, 1.500, y); front = ss(.040, .078, z)
    cheek = ball(x, y, z, (.056, 1.532, .075), .016, .036, (1, 1.2, 1.1)); brow = ss(1.603, 1.622, y); temple = ball(x, y, z, (.068, 1.600, .050), .016, .040, (1, 1.1, 1.2))
    neck = box(y, 1.362, 1.488, .024) * ss(.165, .125, x)
    leg = ss(.9645, .80, y)
    sacrum = ball(x, y, z, (0, .955, -.085), .055, .100, (1, 1.25, 1)); glute = ball(x, y, z, (.080, .865, -.080), .075, .120, (1.1, 1.15, 1)); groin = ball(x, y, z, (.060, .872, .060), .035, .075, (1.3, 1, 1)) * ss(.822, .842, y)
    axil = ball(x, y, z, (.150, 1.235, .0), .050, .095, (1, 1.5, 1.2)); crest = ball(x, y, z, (.120, .985, -.03), .050, .090, (1, .8, 1.4)); acro = ball(x, y, z, (.175, 1.425, -.015), .030, .060)
    return locals()


def mix(a, b, t): return a * (1 - t) + b * t


def smin(a, b, r):
    """Объединение с маленькой галтелью r."""
    k = np.clip(.5 + .5 * (b - a) / r, 0, 1); return mix(b, a, k) - r * k * (1 - k)


BIG = {k: {n: q for n, q in np.load(f'{CACHE}/big{k}.npz').items()} for k in (5, 6)}


def big(k, x, y, z):
    """Крупное поле в узлах слоя (трилинейно)."""
    b = BIG[k]; sh2 = (x.size, y.size, z.size); c = [((q.ravel() - b['lo'][i]) / b['h']) for i, q in enumerate((x, y, z))]
    if c[1].max() < 0: return None
    r = b['f']
    for ax in range(3):
        n = r.shape[ax]; t = np.clip(c[ax], 0, n - 1.001); i = t.astype(int); w = (t - i).astype('f4').reshape([-1 if q == ax else 1 for q in range(3)]); r = np.take(r, i, ax) * (1 - w) + np.take(r, i + 1, ax) * w
    return r.reshape(sh2)


def blend(j0, j1):
    """Поле кожи в слое строк j0..j1."""
    x, y, z = AX[0][:, None, None], AX[1][None, j0:j1, None], AX[2][None, None, :]; Z = zones(x, y, z); wl = ss(.826, .803, y); lo, hi = AX[1][j0], AX[1][j1 - 1]
    def fld(k):
        r = np.array(np.load(f'{CACHE}/sym{k}.npy', mmap_mode='r')[:, j0:j1])
        if lo < .83: q = np.load(f'{CACHE}/leg{k}.npy', mmap_mode='r'); n = min(q.shape[1], j1) - j0; r[:, :n] = r[:, :n] * (1 - wl[:, :n]) + q[:, j0:j0 + n] * wl[:, :n]
        return r
    f3 = fld(3); f2 = np.minimum(fld(2), f3 + .007);                  # узкие лазы внутрь тела закрываем по более крупному шару
    f = mix(f2, f3, .35 + .25 * Z['leg']); f = mix(f, f3, Z['acro'])
    if hi > .60: f4 = fld(4); f = mix(f, f4, np.clip(np.maximum(np.maximum(Z['glute'], Z['axil']), Z['crest']), 0, 1))
    b5 = big(5, x, y, z) if hi > .80 else None; b6 = big(6, x, y, z) if hi > 1.40 else None
    if b5 is not None: f = mix(f, b5, np.clip(np.maximum(np.maximum(.9 * Z['neck'], Z['sacrum']), Z['groin']), 0, 1))
    if b6 is not None:                                          # голова: черты мягкие, но человеческие; череп гладкий; уши приставляются отдельно
        hd = mix(f2, f3, .60); hd = mix(hd, b5, np.clip(np.maximum(Z['cheek'], .12), 0, 1)); hd = mix(hd, b6, np.maximum(np.maximum(Z['brow'] * Z['front'], Z['temple']), Z['skull'])); hd = mix(hd, mix(b5, b6, ss(1.53, 1.57, y)), 1 - Z['front'])
        f = mix(f, hd, Z['head']); e = Z['ear']; f = np.where(e > 0, smin(f, mix(np.float32(.02), fld(0) + .0018, e), .0018), f)
    if lo < .92: f0 = fld(1); f = mix(f, mix(f2, f0, np.maximum(Z['fing'], .25)), Z['hand']); f = mix(f, mix(f3, f0, np.maximum(Z['toes'], .0)), Z['foot'])
    f = np.where(y < .83, np.maximum(f, .0006 - x), f); return f.astype('f4')


def split(v, t):
    """Связные куски; оставляем самый большой."""
    from scipy.sparse import coo_matrix
    from scipy.sparse.csgraph import connected_components
    e = np.concatenate([t[:, [0, 1]], t[:, [1, 2]]]); n, l = connected_components(coo_matrix((np.ones(len(e), 'i1'), (e[:, 0], e[:, 1])), shape=(len(v),) * 2), directed=False)
    c = np.bincount(l[t[:, 0]], minlength=n); print('кусков', n, np.sort(c)[::-1][:8]); k = l[t[:, 0]] == c.argmax(); t = t[k]
    u, i = np.unique(t, return_inverse=True); return v[u], i.reshape(-1, 3).astype('i4')


def sample(f, p): q = ((p - ORG) / h).T.astype('f8'); q[0] = np.abs(q[0]); return nd.map_coordinates(f, q, order=1, mode='nearest')


def grad_at(f, p):
    """Градиент поля в точках (трилинейно по центральным разностям)."""
    return np.stack([(sample(f, p + e) - sample(f, p - e)) / (2 * h) for e in np.eye(3) * h], 1)


def occlusion(f, v, rs=(.0099, .028)):
    """Затенение складок: доля тела в гауссовом шаре (0,5 у ровного места) двух размеров, как aos в scan.py."""
    s = np.clip(.5 - f / (2 * h), 0, 1).astype('f4'); a = np.zeros(len(v), 'f4')
    for r in rs:
        k = max(1, int(r / h / 4)); q = s                         # крупный шар считаем на прореженной сетке
        for ax in range(3): q = nd.uniform_filter1d(q, k, axis=ax, mode='mirror' if ax == 0 else 'nearest') if k > 1 else q
        q = q[::k, ::k, ::k]
        for ax in range(3): q = nd.gaussian_filter1d(q, r / h / k, axis=ax, mode='mirror' if ax == 0 else 'nearest', truncate=3)
        c = ((v - ORG) / h / k).T.astype('f8'); a += np.clip((nd.map_coordinates(q, c, order=1, mode='nearest') - .5) * 2.507 / 1.05, 0, 1)
    return a


if __name__ == '__main__':
    f = np.empty(sh, 'f4')
    for j in range(0, sh[1], 100): f[:, j:j + 100] = blend(j, min(sh[1], j + 100))
    np.save(CACHE + '/skin_sdf.npy', f); log('поле смешано', f.shape)
    v, t, _, _ = marching_cubes(f, 0., allow_degenerate=False); v = (ORG + v * h).astype('f4'); log('сетка', v.shape, t.shape); v, t = split(v, t)
    n = unit(grad_at(f, v)); a = v[t]; fn = np.cross(a[:, 1] - a[:, 0], a[:, 2] - a[:, 0])
    if (fn * n[t[:, 0]]).sum() < 0: t = t[:, ::-1].copy()
    ao = occlusion(f, v); gr = surf.graph(v, t); x, y, z = v.T; abd = ss(Y(800), Y(860), y) * ss(Y(1240), Y(1160), y) * ss(X(190), X(120), x) * ss(0, .03, z); axis = v[:, 0] < 1e-6
    ns = unit(surf.blur(gr, n, .0022)); low = unit(surf.blur(gr, n, .018)); ns = low + (ns - low) * (1.25 + .9 * abd)[:, None]; ns[axis, 0] = 0; ns = unit(ns); print('на оси', axis.sum(), 'nx там', np.abs(n[axis, 0]).max())
    np.savez(CACHE + '/dense.npz', V=v, N=n.astype('f4'), F=t, NS=ns.astype('f4'), AO=ao.astype('f4'), abd=abd.astype('f4')); log('готово', v.shape, t.shape)

"""Общее: пути, чтение модели, «лепка» (наращивание мышц и пластика по высоте) — то же, что в ../flat/render.mjs, но на numpy."""
import os
os.environ.setdefault('NUMBA_NUM_THREADS', '8')
os.environ.setdefault('OPENBLAS_NUM_THREADS', '8')
os.environ.setdefault('OMP_NUM_THREADS', '8')
import json, re, struct
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__)).replace('\\', '/')
WORK = os.environ.get('BODY_WORK', HERE + '/../work').replace('\\', '/')      # общая рабочая папка с tools/body/flat
ROOT = WORK + '/live'; FLAT = HERE + '/../flat'
SRC, OUT, CACHE, LOOK = HERE, ROOT + '/out', ROOT + '/cache', ROOT + '/look'
GLB = WORK + '/ecorche.glb'
SCAN = WORK + '/cfg'
PX = 2500 / 1.76                         # точек плоского кадра 1500x2600 на метр: перевод экранных правил в метры
Y = lambda px: (2550 - px) / PX          # строка плоского кадра -> высота в метрах
X = lambda px: px / PX                   # расстояние от оси в точках кадра -> метры

for _d in (OUT, CACHE, LOOK):
    os.makedirs(_d, exist_ok=True)


def ss(a, b, x):
    """smoothstep; годится и для a > b."""
    t = np.clip((np.asarray(x, 'f4') - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def unit(n):
    return n / np.maximum(np.sqrt((n * n).sum(-1, keepdims=True)), 1e-9)


def read_glb(path=GLB):
    b = open(path, 'rb').read()
    jl = struct.unpack_from('<I', b, 12)[0]
    j = json.loads(b[20:20 + jl])
    o0 = 20 + jl + 8
    T = {5120: 'i1', 5121: 'u1', 5122: '<i2', 5123: '<u2', 5125: '<u4', 5126: '<f4'}
    C = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}
    NM = {5120: 127, 5121: 255, 5122: 32767, 5123: 65535}

    def acc(i):
        a = j['accessors'][i]; v = j['bufferViews'][a['bufferView']]
        t = np.dtype(T[a['componentType']]); n = C[a['type']]
        o = o0 + v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride') or t.itemsize * n
        raw = np.frombuffer(b, 'u1', st * (a['count'] - 1) + t.itemsize * n, o)
        idx = np.arange(a['count'])[:, None] * st + np.arange(t.itemsize * n)[None]
        q = raw[idx].copy().view(t).reshape(a['count'], n)
        return q.astype('f8') / NM[a['componentType']] if a.get('normalized') else q
    parts = []

    def walk(l, s, t):
        for i in l:
            x = j['nodes'][i]
            s2 = np.array(x.get('scale', [1, 1, 1]), 'f8') * s
            t2 = np.array(x.get('translation', [0, 0, 0]), 'f8') * s + t
            if 'mesh' in x:
                ex = x.get('extras', {})
                for p in j['meshes'][x['mesh']]['primitives']:
                    at = p['attributes']
                    parts.append(dict(name=x['name'], layer=ex.get('layer'), side=ex.get('side'),
                                      P=acc(at['POSITION']).astype('f8') * s2 + t2, N=unit(acc(at['NORMAL']).astype('f8')),
                                      K=acc(at['COLOR_0'])[:, :3].mean(1) if 'COLOR_0' in at else None,
                                      I=acc(p['indices']).reshape(-1, 3).astype('i8')))
            if 'children' in x:
                walk(x['children'], s2, t2)
    walk(j['scenes'][0]['nodes'], np.ones(3), np.zeros(3))
    return parts


CFG = json.load(open(SCAN + '/c_mus.json'))
INF = [(re.compile(r), v) for r, v in CFG['inflate']]
DROP = re.compile(CFG['drop'])
SH = np.array(CFG['shape'], 'f8')
HY, HS = CFG['head']


def curve(y, c):
    """Catmull-Rom по узлам shape, векторно (как curve() в render.mjs)."""
    n = len(SH)
    i = np.clip(np.searchsorted(SH[1:-1, 0], y, side='left'), 0, n - 2)
    a, d = SH[i], SH[i + 1]
    t = np.clip((y - a[:, 0]) / (d[:, 0] - a[:, 0]), 0, 1)
    p, q = SH[np.maximum(0, i - 1)], SH[np.minimum(n - 1, i + 2)]
    m0 = np.where(i > 0, (d[:, c] - p[:, c]) / np.where(i > 0, d[:, 0] - p[:, 0], 1) * (d[:, 0] - a[:, 0]), 0)
    m1 = np.where(i < n - 2, (q[:, c] - a[:, c]) / np.where(i < n - 2, q[:, 0] - a[:, 0], 1) * (d[:, 0] - a[:, 0]), 0)
    t2 = t * t; t3 = t2 * t
    return (2 * t3 - 3 * t2 + 1) * a[:, c] + (t3 - 2 * t2 + t) * m0 + (-2 * t3 + 3 * t2) * d[:, c] + (t3 - t2) * m1


def warp(P, Q):
    """Положения и нормали после пластики по высоте и уменьшения головы."""
    x, y, z = P.T; e = 1e-3
    a, c = curve(y, 1), curve(y, 2)
    da, dc = (curve(y + e, 1) - a) / e, (curve(y + e, 2) - c) / e
    n = np.stack([Q[:, 0] / a, Q[:, 1] - x * da / a * Q[:, 0] - z * dc / c * Q[:, 2], Q[:, 2] / c], 1)
    x = x * a; z = z * c
    t = np.clip((y - HY) / .09, 0, 1); s = np.where(y > HY, 1 - (1 - HS) * t * t * (3 - 2 * t), 1)
    x = x * s; z = np.where(y > HY, .01 + (z - .01) * s, z); y = np.where(y > HY, HY + (y - HY) * s, y)
    return np.stack([x, y, z], 1), unit(n)


def inflate_of(name, all_=0., plus=0.):
    for r, v in INF:
        if r.search(name):
            return v + plus
    return all_


def sculpt(parts, all_=0., plus=0., only=None):
    """Список структур после наращивания и пластики: (V, N, T, id треугольника), id = индекс структуры + 1."""
    V, N, F, S = [], [], [], []; o = 0
    for k, p in enumerate(parts):
        if DROP.search(p['name']) or (only and not re.search(only, p['name'])):
            continue
        f = inflate_of(p['name'], all_, plus)
        v, n = warp(p['P'] + p['N'] * f, p['N'])
        V.append(v); N.append(n); F.append(p['I'] + o); S.append(np.full(len(p['I']), k + 1)); o += len(v)
    return np.concatenate(V).astype('f4'), np.concatenate(N).astype('f4'), np.concatenate(F).astype('i4'), np.concatenate(S).astype('i4')


def plug(n=56, m=48):
    """Промежность: в модели тазовое дно открыто, и воздух попадал внутрь туловища. Гладкая «пробка» между лобковым сочленением,
    ветвями седалищных костей и копчиком; -> вершины и треугольники."""
    z = np.array([.046, .030, .008, -.022, -.046, -.066]); yc = np.array([.886, .878, .869, .865, .870, .882]); hw = np.array([.012, .020, .030, .046, .048, .036]); ry = .0185
    from scipy.interpolate import PchipInterpolator as Q
    s = np.linspace(0, 1, n); t = z[0] + (z[-1] - z[0]) * s; r = np.maximum(1 - np.abs(2 * s - 1) ** 7, 1e-4) ** .5; u = np.linspace(0, 2 * np.pi, m, endpoint=False); f = lambda q: Q(z[::-1], q[::-1])(t)
    V = np.stack([(f(hw) * r)[:, None] * np.cos(u), f(yc)[:, None] + ry * r[:, None] * np.sin(u), np.repeat(t[:, None], m, 1)], 2).reshape(-1, 3)
    i, j = np.meshgrid(np.arange(n - 1), np.arange(m), indexing='ij'); a, b, c, d = i * m + j, i * m + (j + 1) % m, (i + 1) * m + j, (i + 1) * m + (j + 1) % m; F = np.concatenate([np.stack([a, b, d], -1).reshape(-1, 3), np.stack([a, d, c], -1).reshape(-1, 3)]); return V.astype('f4'), F.astype('i4')

"""Шаг 9: упаковка для приложения: body.bin, карты, номера, body.json, шейдеры."""
from common import *
import sys, gzip, io, shutil, cv2
from numba import njit
from PIL import Image


@njit(cache=True)
def tipsify(F, nv, k=20):
    """Порядок граней под кэш вершин (Сандер и др.)."""
    nt = len(F); cnt = np.zeros(nv + 1, np.int64)
    for t in range(nt):
        for c in range(3): cnt[F[t, c] + 1] += 1
    ptr = np.cumsum(cnt); fill = ptr[:-1].copy(); adj = np.empty(nt * 3, np.int64)
    for t in range(nt):
        for c in range(3): adj[fill[F[t, c]]] = t; fill[F[t, c]] += 1
    live = np.diff(ptr).copy(); stamp = np.zeros(nv, np.int64); done = np.zeros(nt, np.bool_); out = np.empty(nt, np.int64); n = 0; dead = np.empty(nt * 3 + 1, np.int64); nd = 0; time = k + 1; f = 0; cur = 0
    while f >= 0:
        cand = np.empty(512, np.int64); nc = 0
        for j in range(ptr[f], ptr[f + 1]):
            t = adj[j]
            if done[t]: continue
            for c in range(3):
                v = F[t, c]; dead[nd] = v; nd += 1
                if nc < 512: cand[nc] = v; nc += 1
                live[v] -= 1
                if time - stamp[v] > k: stamp[v] = time; time += 1
            out[n] = t; n += 1; done[t] = True
        best = -1; bp = -1
        for i in range(nc):
            v = cand[i]
            if live[v] > 0:
                p = 0
                if time - stamp[v] + 2 * live[v] <= k: p = time - stamp[v]
                if p > bp: bp = p; best = v
        if best < 0:
            while nd > 0:
                nd -= 1
                if live[dead[nd]] > 0: best = dead[nd]; break
            if best < 0:
                while cur < nv and live[cur] == 0: cur += 1
                best = cur if cur < nv else -1
        f = best
    return out[:n]


def gz(b):
    o = io.BytesIO()
    with gzip.GzipFile('', 'wb', 9, o, 0) as z: z.write(b)
    return o.getvalue()


def webp(path, a, **kw):
    Image.fromarray(a, 'RGB').save(path, 'WEBP', **(dict(lossless=True, quality=100, method=6, exact=True) | kw)); return os.path.getsize(path)


if __name__ == '__main__':
    q = np.load(CACHE + '/verts.npz'); V, N, A, L, UV, F = q['V'].astype('f8'), q['N'], q['a'], q['lab'], q['UV'], q['F']; a = np.load(CACHE + '/atlas.npz'); H, W = a['ao'].shape
    o = tipsify(F.astype('i8'), len(V)); F = F[o]; first = np.full(len(V), -1, 'i8'); fl = F.ravel(); u, i = np.unique(fl, return_index=True); order = u[np.argsort(i)]; first[order] = np.arange(len(order)); F = first[F]; V, N, A, L, UV = V[order], N[order], A[order], L[order], UV[order]
    lo, hi = V.min(0), V.max(0); lo[0] = -hi[0]; sc, sh = (hi - lo) / 2, (hi + lo) / 2; sh[0] = 0.                      # сдвиг по x ровно 0: ось остаётся осью
    v = np.zeros(len(V), np.dtype([('p', '<i2', 3), ('s', 'u1', 2), ('n', 'i1', 4), ('t', '<u2', 2)])); assert v.itemsize == 16
    v['p'] = np.round((V - sh) / sc * 32767); v['s'][:, 0] = np.round(np.clip(A / 2, 0, 1) * 255); v['s'][:, 1] = L * 8; v['n'][:, :3] = np.round(N / np.linalg.norm(N, axis=1, keepdims=True) * 127); v['t'] = np.round(np.clip(UV / [W, H], 0, 1) * 65535)
    head = struct.pack('<4i6f', 0x44334246, 1, len(V), F.size, *sc, *sh); raw = head + v.tobytes() + F.astype('<u2').tobytes(); open(OUT + '/body.bin', 'wb').write(gz(raw)); print('body.bin', len(raw), '->', os.path.getsize(OUT + '/body.bin'), 'вершин', len(V), 'граней', len(F))
    n = a['n']; n = n / np.linalg.norm(n, axis=2, keepdims=True); use = a['near'] & cv2.dilate((a['id'] > 0).astype('u1'), np.ones((15, 15), 'u1')).astype(bool)
    u8 = lambda x: np.clip(np.round(x), 0, 255).astype('u1'); nmap = u8(n * 127.5 + 127.5); nmap[~use] = 128
    det = np.dstack([u8(a['ao'] * 255), u8(np.clip(a['fib'], -2.2, 2.2) / 2.2 * 127 + 128), u8(a['fade'] * 255)]); det[~use] = (255, 128, 255)
    print('body_n.webp', webp(OUT + '/body_n.webp', nmap), 'body_d.webp', webp(OUT + '/body_d.webp', det))
    ids = (a['id'] | (np.round(a['cov'] * 7).astype('u1') << 5)).astype('u1'); ids[(ids >> 5) == 0] = 0; ids[~a['near']] = 0; open(OUT + '/body.ids.gz', 'wb').write(gz(ids.tobytes())); print('body.ids.gz', os.path.getsize(OUT + '/body.ids.gz'))
    lift = ''
    for e in ('vert', 'frag'): s = open(f'{SRC}/body.{e}', encoding='utf-8').read().replace('/*LIFT*/\n', lift); open(f'{OUT}/body.{e}', 'w', encoding='utf-8', newline='\n').write(s)
    json.dump(dict(atlas=dict(width=W, height=H)), open(OUT + '/body.json', 'w')); print('всего', sum(os.path.getsize(f'{OUT}/{f}') for f in ('body.bin', 'body_n.webp', 'body_d.webp', 'body.ids.gz', 'body.vert', 'body.frag', 'body.json')))

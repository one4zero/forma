"""Шаг 5: луч с каждой вершины подробной кожи внутрь — какая структура под ней, глубина и нормаль мышцы; отдельно прямая мышца живота и фасция."""
from common import *
import time
from bvh import BVH, at
t0 = time.time()
d = np.load(CACHE + '/dense.npz'); V, N, F = d['V'], d['N'], d['F']
m = np.load(CACHE + '/mus.npz'); MV, MN, MF, MS = m['V'], m['N'], m['F'], m['S']
names = json.load(open(CACHE + '/names.json')); side = np.array([''] + [n[2] or '' for n in names]); nm = np.array([''] + [n[0] for n in names])
keep = (MV[MF][:, :, 0].max(1) > -.02) & (side[MS] != 'right'); MF, MS = MF[keep], MS[keep]
b = BVH(MV, MF); print('дерево', len(MF), round(time.time() - t0, 1))
O = V + N * .0015; h, t, uv = b.ray(O, -N, .09); hit = t >= 0; print('попаданий', hit.mean(), round(time.time() - t0, 1))
sid = np.where(hit, MS[t], 0).astype('i4'); q = at(MN, MF, t, uv); q[~hit] = N[~hit]
np.savez(CACHE + '/rays.npz', depth=np.where(hit, h - .0015, np.nan).astype('f4'), sid=sid, n=unit(q).astype('f4'))
for tag, rx, mx in (('abs', 'rectus abdominis', .05), ('fascia', 'thoracolumbar', .05), ('serr', 'serratus anterior', .03), ('oblq', 'external oblique', .03)):
    k = np.array([rx in s for s in nm])[MS]; bb = BVH(MV, MF[k]); h2, t2, _ = bb.ray(O, -N, mx); np.save(f'{CACHE}/only_{tag}.npy', np.where(t2 >= 0, h2 - .0015, np.nan).astype('f4')); print(tag, (t2 >= 0).sum())
print('глубина, мм: 1/50/90/99', (np.nanpercentile(h[hit] - .0015, (1, 50, 90, 99)) * 1e3).round(2), round(time.time() - t0, 1), 'с')

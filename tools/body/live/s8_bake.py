"""Шаг 8: запекание. Всё считается на подробной поверхности (затенение складок, сглаженные нормали мышц, плотность, волокна)
и переносится в точки атласа и вершины лёгкой сетки."""
from common import *
import sys, time, cv2
import surf
from bvh import BVH, at
from numba import njit, prange
from scipy import ndimage as nd
sys.path.insert(0, FLAT)
import groups as Q
I = Q.IDX; KEYS = Q.KEYS; t0 = time.time()
def log(*a): print(f'{time.time() - t0:6.1f} с', *a, flush=True)
WT = {'GLUTES': (.92, 8.), 'LOWER_BACK': (.8, 7.), 'ABDUCTORS': (.6, 4.)}     # доля сглаженной нормали и размах сглаживания в точках плоского кадра


def muscle_fields(gr, N, NS, ray, lab, abd, aos, V):
    """Нормаль мышцы, приглаженная внутри группы, и затенение: складки рельефа под гладкой кожей + крупные впадины тела."""
    y = V[:, 1]; n = np.where((ray['sid'] > 0)[:, None], ray['n'], NS).astype('f4'); back = (lab == I['LOWER_BACK']) * ss(Y(1090), Y(1150), y); n = n * (1 - back[:, None]) + NS * back[:, None]; n = np.where((n * N).sum(1, keepdims=True) < -.1, NS, n); out = n.copy()
    for k in range(1, 20):
        b = lab == k
        if not b.any(): continue
        w, s = WT.get(KEYS[k - 1], (.5, 3.2)); q = surf.blur(gr, n, X(s), mask=b); out[b] = n[b] * (1 - w) + q[b] * w
    low = unit(surf.blur(gr, N, .02)); out = unit(out); out = unit(out + (out - low) * (.7 * abd)[:, None])
    H = np.clip(-np.nan_to_num(ray['depth'], nan=.03).astype('f4'), -.03, .01); ao = np.zeros(len(H), 'f4')
    for r in (4, 12): ao += np.clip((surf.blur(gr, H, X(r)) - H) / (X(r) * 1.05), 0, 1)
    ao += .8 * aos; ao = np.where(lab == I['LOWER_BACK'], np.minimum(ao, .35), np.clip(ao, 0, 1.55)); return out.astype('f4'), ao.astype('f4')


# ---------- волокна ----------
FAN = [('deltoid', 'low'), ('pectoralis major', 'out'), ('latissimus', 'top_out'), ('trapezius', 'out')]


def fiber_dirs(gr, V, N, lab, sid, names):
    """Направление волокон в каждой вершине: веер от места прикрепления, ягодичная косо, пресс и косые заданы, остальные вдоль длинной оси."""
    D = np.zeros((len(V), 3), 'f4'); up = np.array([0, 1., 0]); out = np.cross(N, up); out[N[:, 2] > 0] *= -1; out = unit(out); nm = np.array([''] + names)
    fix = {I['ABS']: (.03, 1.), I['OBLIQUES']: (-.55, .83), I['LOWER_BACK']: (.16, .98), I['GLUTES']: (.70, .71)}
    for k, (a, b) in fix.items(): m = lab == k; D[m] = out[m] * a - up * b
    m = lab == I['ABDUCTORS']; D[m] = V[m] - np.array([.165, .83, -.004]); fix[I['ABDUCTORS']] = None
    groups = {}
    for u in np.unique(sid[(lab > 0) & ~np.isin(lab, list(fix))]):
        f = next((f for f in FAN if re.search(f[0], nm[u])), None); groups.setdefault(f[0] if f else f'#{u}', (f[1] if f else None, []))[1].append(u)
    for key, (how, us) in groups.items():
        m = np.isin(sid, us) & (lab > 0) & ~np.isin(lab, list(fix))
        if m.sum() < 60: continue
        p = V[m]
        if how:
            s = {'low': -p[:, 1], 'out': p[:, 0], 'top_out': p[:, 0] + p[:, 1]}[how]; a = p[s >= np.percentile(s, 99.4)].mean(0); a = a + {'low': [0, -.021, 0], 'out': [.0127, 0, 0], 'top_out': [.0127, .014, 0]}[how]; D[m] = p - a
        else:
            q = p - p.mean(0); _, W = np.linalg.eigh(q.T @ q); D[m] = W[:, 2]
    D = unit(D - N * (D * N).sum(1, keepdims=True)); T = np.stack([D[:, 0] ** 2, D[:, 1] ** 2, D[:, 2] ** 2, D[:, 0] * D[:, 1], D[:, 0] * D[:, 2], D[:, 1] * D[:, 2]], 1).astype('f4')   # знак направления не важен: сглаживаем тензор
    for k in range(1, 20):
        b = lab == k
        if b.any(): T[b] = surf.blur(gr, T, .005, mask=b)[b]
    M = np.empty((len(V), 3, 3), 'f4'); M[:, 0, 0], M[:, 1, 1], M[:, 2, 2] = T[:, 0], T[:, 1], T[:, 2]; M[:, 0, 1] = M[:, 1, 0] = T[:, 3]; M[:, 0, 2] = M[:, 2, 0] = T[:, 4]; M[:, 1, 2] = M[:, 2, 1] = T[:, 5]
    m = lab > 0; D[m] = np.linalg.eigh(M[m])[1][:, :, 2]; return D.astype('f4')


@njit(cache=True, parallel=True)
def lic(P, D, noise, cell):
    n = noise.shape[0]; out = np.zeros(len(P), np.float32); ts = np.arange(-15, 16) * .00282; ws = np.exp(-(ts / .0268) ** 2)
    for i in prange(len(P)):
        s = 0.
        for k in range(len(ts)):
            x = (P[i, 0] + D[i, 0] * ts[k]) / cell + 4096; y = (P[i, 1] + D[i, 1] * ts[k]) / cell + 4096; z = (P[i, 2] + D[i, 2] * ts[k]) / cell + 4096
            a, b, c = int(x), int(y), int(z); u, v, w = x - a, y - b, z - c; q = 0.
            for da in range(2):
                for db in range(2):
                    for dc in range(2): q += (u if da else 1 - u) * (v if db else 1 - v) * (w if dc else 1 - w) * noise[(a + da) % n, (b + db) % n, (c + dc) % n]
            s += q * ws[k]
        out[i] = s
    return out


def noise_tile(n=160):
    q = np.random.default_rng(7).standard_normal((n, n, n)).astype('f4')
    for ax in range(3): q = nd.gaussian_filter1d(q, 1.06, axis=ax, mode='wrap')
    return q / q.std()


# ---------- атлас ----------
@njit(cache=True)
def ras_uv(U, F, W, H, T, B):
    for t in range(len(F)):
        x0, y0, x1, y1, x2, y2 = U[F[t, 0], 0], U[F[t, 0], 1], U[F[t, 1], 0], U[F[t, 1], 1], U[F[t, 2], 0], U[F[t, 2], 1]; A = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0)
        if abs(A) < 1e-12: continue
        for y in range(max(0, int(min(y0, y1, y2) - .5)), min(H - 1, int(max(y0, y1, y2) + .5)) + 1):
            for x in range(max(0, int(min(x0, x1, x2) - .5)), min(W - 1, int(max(x0, x1, x2) + .5)) + 1):
                px, py = x + .5, y + .5; u = ((px - x0) * (y2 - y0) - (x2 - x0) * (py - y0)) / A; v = ((x1 - x0) * (py - y0) - (px - x0) * (y1 - y0)) / A
                if u >= -1e-7 and v >= -1e-7 and u + v <= 1 + 1e-7: T[y, x] = t; B[y, x, 0] = u; B[y, x, 1] = v


if __name__ == '__main__':
    d = np.load(CACHE + '/dense.npz'); V, N, F, NS, aos, abd = (d[k] for k in ('V', 'N', 'F', 'NS', 'AO', 'abd')); ray = np.load(CACHE + '/rays.npz'); ray = {k: ray[k] for k in ray.files}; q = np.load(CACHE + '/groups.npz'); P, lab = q['P'], q['lab']; fades = {I[k[5:]]: q[k] for k in q.files if k.startswith('fade_')}
    nj = json.load(open(CACHE + '/names.json')); names = [n[0] for n in nj]; gr = surf.graph(V, F); nm, ao = muscle_fields(gr, N, NS, ray, lab, abd, aos, V); mao = np.clip(1 - .40 * ao, .2, 1).astype('f4'); D = fiber_dirs(gr, V, N, lab, ray['sid'], names); log('мышцы')
    # вершины лёгкой сетки: нормаль и затенение уже подобраны при упрощении
    U = np.load(CACHE + '/uv.npz'); L = np.load(CACHE + '/light.npz'); LV, LF, UV, src = U['V'], U['F'], U['UV'], U['src']; W, H = int(U['W']), int(U['H']); mm = float(U['mm']); db = BVH(V, F); _, t, b = db.closest(LV); vl = lab[F[t, np.argmax(np.c_[1 - b.sum(1), b], 1)]]
    # точки атласа
    nn = len(LF) - int(U['nnull']); T = np.full((H, W), -1, 'i4'); B = np.zeros((H, W, 2), 'f4'); ras_uv(UV.astype('f8'), LF[:nn], W, H, T, B); m = T >= 0; p = at(LV, LF, T[m], B[m]); _, t, b = db.closest(p); log('точек атласа', m.sum(), round(m.mean(), 3))
    f = F[t]; pp = at(V, F, t, b); pn = unit(at(N, F, t, b)); k = np.argmax(np.c_[1 - b.sum(1), b], 1); near = f[np.arange(len(f)), k]
    mu = np.load(CACHE + '/mus.npz'); sd = np.array([''] + [n[2] or '' for n in nj]); kp = (mu['V'][mu['F']][:, :, 0].max(1) > -.02) & (sd[mu['S']] != 'right'); MF = mu['F'][kp]; mb = BVH(mu['V'], MF); h2, t2, b2 = mb.ray(pp + pn * .0015, -pn, .09); hit = t2 >= 0
    raw = unit(at(mu['N'], MF, np.maximum(t2, 0), b2)); smn = unit(at(nm, F, t, b)); log('лучи из атласа', hit.mean().round(4))
    # подробность даёт точный луч, гладкость — поле на поверхности: берём их пополам, как в scan.py
    wt = np.array([1.] + [WT.get(k, (.0, 0))[0] for k in KEYS])[lab[near]]; same = (ray['sid'][near] == np.where(hit, mu['S'][kp][np.maximum(t2, 0)], -1)) & (abd[near] < .02) & ((raw * smn).sum(1) > .6); a = np.where(same & hit, .5 * (1 - wt), 0)[:, None]; tn = unit(smn * (1 - a) + raw * a)
    ax = ss(0, .0032, pp[:, 0]); tn[:, 0] *= ax; tn = unit(tn)      # у оси нормаль ложится в плоскость симметрии: половины сходятся без излома
    img = lambda x, fill=0: (lambda r: (r.__setitem__(m, x), r)[1])(np.full((H, W) + x.shape[1:], fill, 'f4')); fil = nd.distance_transform_edt(~m, return_distances=False, return_indices=True); fill = lambda x: x[fil[0], fil[1]]
    # номер и доля точки, занятая мышцей: 4x4 подвыборки по полям вероятностей; край — расстояние до границы групп
    SI = fill(img(at(P, F, t, b))); cnt = np.zeros((H, W, 20), 'u1'); yy, xx = np.mgrid[:H, :W].astype('f4')
    for oy in (-.375, -.125, .125, .375):
        for ox in (-.375, -.125, .125, .375):
            r = np.dstack([cv2.remap(SI[..., c:c + 4], xx + ox, yy + oy, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE) for c in range(0, 20, 4)]); w = r.argmax(2); np.put_along_axis(cnt, w[..., None], np.take_along_axis(cnt, w[..., None], 2) + 1, 2)
    id_ = cnt[..., 1:].argmax(2) + 1; cov = np.take_along_axis(cnt, id_[..., None], 2)[..., 0] / 16.; id_[cov == 0] = 0
    top = np.partition(SI, 18, axis=2); gap = top[..., 19] - top[..., 18]; gx, gy = cv2.Sobel(gap, cv2.CV_32F, 1, 0, ksize=3) / 8, cv2.Sobel(gap, cv2.CV_32F, 0, 1, ksize=3) / 8; slope = cv2.dilate(np.hypot(gx, gy), np.ones((5, 5))); far = gap / np.maximum(slope, .015) * mm; edge = np.exp(-(far / 1.25) ** 2); log('номера')
    fd = np.ones((H, W), 'f4')
    for k, v in fades.items(): fi = fill(img(at(v, F, t, b))); fd = np.where(id_ == k, fi, fd)
    near_id = nd.distance_transform_edt(id_ == 0, return_distances=False, return_indices=True); fd = fd[near_id[0], near_id[1]]                  # за краем мышцы держим её же плотность
    fib = lic(pp, unit(at(D, F, t, b)), noise_tile(), .001); fi = img(fib); s = 6.3 / mm; hp = fi - cv2.GaussianBlur(fi, (0, 0), s) / np.maximum(cv2.GaussianBlur(m.astype('f4'), (0, 0), s), .05); lab_t = id_[near_id[0], near_id[1]]
    for g in range(1, 20):
        w = (lab_t == g) & m
        if w.any(): hp[w] = np.clip(hp[w] / max(hp[w & (id_ == g)].std(), 1e-6), -2.2, 2.2)
    np.savez(CACHE + '/atlas.npz', n=fill(img(tn)).astype('f4'), ao=fill(img(at(mao, F, t, b))) * (1 - .34 * edge), fib=fill(hp), fade=fd, id=id_.astype('u1'), cov=cov.astype('f4'), inside=m, near=nd.binary_dilation(m, iterations=9), mm=mm)
    np.savez(CACHE + '/verts.npz', V=LV, N=L['N'][src], a=L['AO'][src], lab=vl, UV=UV, F=LF); log('готово')

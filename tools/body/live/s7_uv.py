"""Шаг 7: развёртка лёгкой сетки. Три больших острова (туловище, рука с дельтой, нога с ягодицей), трубки разрезаны там,
где мышц меньше всего; места без мышц не занимают карту. LSCM -> ARAP -> укладка. python s7_uv.py [сторона] [высота] [мм на точку]"""
from common import *
import sys, time, heapq, cv2
import surf
from scipy.sparse import coo_matrix, csc_matrix
from scipy.sparse.linalg import splu
from scipy.spatial import cKDTree
t0 = time.time()
def log(*a): print(f'{time.time() - t0:6.1f} с', *a, flush=True)
ARG = sys.argv[1:] if __name__ == '__main__' else []
W, H = int(ARG[0]) if ARG else 1024, int(ARG[1]) if len(ARG) > 1 else 1024
MM = float(ARG[2]) if len(ARG) > 2 else 1.15
PAD = 7                                                        # точек от края острова до чужого
ARM = r'deltoid|biceps brachii|triceps brachii|brachialis|coracobrach|anconeus|brachioradialis|carpi|pronator|palmaris|flexor digitorum (superf|prof)|extensor digitorum( \(2\))?$|extensor digiti|extensor indicis|pollicis|supinator|humerus|radius|ulna|hand|finger|thumb|metacarp|retinaculum of left wrist|lunate|hamate|capitate|trapezium|trapezoid|triquetral|pisiform|scaphoid'
LEG = r'gluteus|tensor|iliotibial|femoris|vastus|sartorius|adductor (longus|magnus|brevis|minimus)|gracilis|pectineus|semitend|semimemb|gastrocnemius|soleus|tibia|fibul|patella|femur|quadratus femoris|foot|toe|hallucis|calcane|extensor digitorum longus|flexor digitorum longus|metatars|plantaris|popliteus|talus'


def boundary_loops(F):
    """Замкнутые обходы края: списки вершин."""
    e = np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]); k = set(map(tuple, e.tolist())); nx = {}
    for a, b in e.tolist():
        if (b, a) not in k: nx.setdefault(a, []).append(b)
    loops = []
    while nx:
        a = next(iter(nx)); l = [a]; b = nx[a].pop()
        if not nx[a]: del nx[a]
        while b != l[0]:
            l.append(b); c = nx[b].pop()
            if not nx[b]: del nx[b]
            b = c
        loops.append(l)
    return loops


def fans(F):
    """Разделить вершины, в которых край касается сам себя: у каждой вершины остаётся один веер граней."""
    F = F.copy(); n = F.max() + 1; vf = [[] for _ in range(n)]
    for t, f in enumerate(F):
        for v in f: vf[v].append(t)
    src = list(range(n))
    for v in range(n):
        ts = vf[v]
        if len(ts) < 2: continue
        par = {t: t for t in ts}
        def fd(a):
            while par[a] != a: a = par[a]
            return a
        ed = {}
        for t in ts:
            for u in F[t]:
                if u != v:
                    if u in ed: par[fd(t)] = fd(ed[u])
                    else: ed[u] = t
        roots = {}
        for t in ts: roots.setdefault(fd(t), []).append(t)
        for r in list(roots)[1:]:
            for t in roots[r]: F[t][F[t] == v] = len(src)
            src.append(v)
    return F, np.array(src)


def cut_path(V, F, A, B, cost):
    """Кратчайший по цене путь по рёбрам между двумя краями."""
    nb = {}
    e = np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]); L = np.linalg.norm(V[e[:, 0]] - V[e[:, 1]], axis=1) * .5 * (cost[e[:, 0]] + cost[e[:, 1]])
    for (a, b), l in zip(e.tolist(), L.tolist()): nb.setdefault(a, []).append((b, l)); nb.setdefault(b, []).append((a, l))
    A, B = set(A), set(B); d = {a: 0. for a in A}; pr = {}; q = [(0., a) for a in A]; heapq.heapify(q)
    while q:
        k, v = heapq.heappop(q)
        if k > d[v]: continue
        if v in B:
            p = [v]
            while p[-1] in pr: p.append(pr[p[-1]])
            return p[::-1], k
        for u, l in nb[v]:
            if u in A: continue
            if k + l < d.get(u, 1e9): d[u] = k + l; pr[u] = v; heapq.heappush(q, (k + l, u))
    return None, 0


def cut(F, path):
    """Разрезать сетку вдоль пути: левые грани получают копии вершин."""
    F = F.copy(); n = F.max() + 1; pe = set(zip(path[:-1], path[1:])); pe |= {(b, a) for a, b in pe}; vf = {}
    for t, f in enumerate(F.tolist()):
        for v in f: vf.setdefault(v, []).append(t)
    src = list(range(n)); F0 = F.copy()
    for v in path:
        ts = vf[v]; par = {t: t for t in ts}
        def fd(a):
            while par[a] != a: a = par[a]
            return a
        ed = {}
        for t in ts:
            for u in F0[t]:
                if u != v and (v, u) not in pe:
                    if u in ed: par[fd(t)] = fd(ed[u])
                    else: ed[u] = t
        roots = {}
        for t in ts: roots.setdefault(fd(t), []).append(t)
        for r in list(roots)[1:]:
            for t in roots[r]: F[t][F0[t] == v] = len(src)
            src.append(v)
    return F, np.array(src)


def flat_tris(V, F):
    a, b, c = V[F[:, 0]], V[F[:, 1]], V[F[:, 2]]; e = b - a; l = np.maximum(np.linalg.norm(e, axis=1), 1e-7); ex = e / l[:, None]; g = c - a; x = (g * ex).sum(1); h = np.cross(e, g); ar = np.linalg.norm(h, axis=1); y = ar / l
    z = np.zeros(len(F)); return np.stack([np.stack([z, z], 1), np.stack([l, z], 1), np.stack([x, y], 1)], 1), ar / 2


def area2(uv, F):
    a, b = uv[F[:, 1]] - uv[F[:, 0]], uv[F[:, 2]] - uv[F[:, 0]]; return (a[:, 0] * b[:, 1] - a[:, 1] * b[:, 0]) / 2


def lscm(V, F, X2, A):
    n, m = len(V), len(F); r = np.arange(m); I, J, R = [], [], []; s = 1 / np.sqrt(2 * np.maximum(A, 1e-14))
    for k in range(3):
        p, q = X2[:, (k + 1) % 3], X2[:, (k + 2) % 3]; wr, wi = (q[:, 0] - p[:, 0]) * s, (q[:, 1] - p[:, 1]) * s; v = F[:, k]
        I += [r, r, r + m, r + m]; J += [v, v + n, v, v + n]; R += [wr, -wi, wi, wr]
    M = coo_matrix((np.concatenate(R), (np.concatenate(I), np.concatenate(J))), shape=(2 * m, 2 * n)).tocsc()
    ext = V.max(0) - V.min(0); ax = ext.argmax(); a, b = V[:, ax].argmin(), V[:, ax].argmax(); pin = [a, b, a + n, b + n]; val = np.array([0., 0., 0., np.linalg.norm(V[a] - V[b])]); free = np.setdiff1d(np.arange(2 * n), pin)
    Mf, Mp = M[:, free], M[:, pin]; x = np.zeros(2 * n); x[pin] = val; x[free] = splu((Mf.T @ Mf).tocsc()).solve(-(Mf.T @ (Mp @ val))); return np.stack([x[:n], x[n:]], 1)


def arap(V, F, uv, X2, A, it=80):
    """Почти изометрическая укладка: поворот на каждую грань + общая система."""
    n = len(V); cot = np.zeros((len(F), 3))
    for k in range(3):
        a, b, c = X2[:, k], X2[:, (k + 1) % 3], X2[:, (k + 2) % 3]; u, v = b - a, c - a; cot[:, k] = (u * v).sum(1) / np.maximum(np.abs(u[:, 0] * v[:, 1] - u[:, 1] * v[:, 0]), 1e-12)
    cot = np.clip(cot, .02, 12); I, J, R = [], [], []
    for k in range(3):
        i, j, w = F[:, (k + 1) % 3], F[:, (k + 2) % 3], cot[:, k] / 2; I += [i, j, i, j]; J += [j, i, i, j]; R += [-w, -w, w, w]
    L = coo_matrix((np.concatenate(R), (np.concatenate(I), np.concatenate(J))), shape=(n, n)).tocsc(); L = L + csc_matrix(([1.], ([0], [0])), shape=(n, n)); lu = splu(L)
    for _ in range(it):
        S = np.zeros((len(F), 2, 2))
        for k in range(3):
            i, j = (k + 1) % 3, (k + 2) % 3; e, g = X2[:, i] - X2[:, j], uv[F[:, i]] - uv[F[:, j]]; S += cot[:, k, None, None] * g[:, :, None] * e[:, None, :]
        th = np.arctan2(S[:, 1, 0] - S[:, 0, 1], S[:, 0, 0] + S[:, 1, 1]); c, s = np.cos(th), np.sin(th); B = np.zeros((n, 2))
        for k in range(3):
            i, j = (k + 1) % 3, (k + 2) % 3; e = X2[:, i] - X2[:, j]; w = cot[:, k] / 2; r = np.stack([c * e[:, 0] - s * e[:, 1], s * e[:, 0] + c * e[:, 1]], 1) * w[:, None]
            for q in range(2): np.add.at(B[:, q], F[:, i], r[:, q]); np.add.at(B[:, q], F[:, j], -r[:, q])
        uv = lu.solve(B)
    return uv


def stretch(F, uv, X2):
    """Сингулярные числа отображения поверхность -> карта на каждой грани (со знаком ориентации)."""
    P = np.stack([X2[:, 1] - X2[:, 0], X2[:, 2] - X2[:, 0]], 2); U = np.stack([uv[F[:, 1]] - uv[F[:, 0]], uv[F[:, 2]] - uv[F[:, 0]]], 2); d = P[:, 0, 0] * P[:, 1, 1] - P[:, 0, 1] * P[:, 1, 0]; d = np.where(np.abs(d) < 1e-14, 1e-14, d)
    inv = np.stack([np.stack([P[:, 1, 1], -P[:, 0, 1]], 1), np.stack([-P[:, 1, 0], P[:, 0, 0]], 1)], 1) / d[:, None, None]; J = U @ inv
    a, b, c, e = J[:, 0, 0], J[:, 0, 1], J[:, 1, 0], J[:, 1, 1]; q, r = np.hypot((a + e) / 2, (c - b) / 2), np.hypot((a - e) / 2, (c + b) / 2); return q + r, q - r


def raster(uv, F, w, h):
    m = np.zeros((h, w), 'u1')
    for t in F: cv2.fillConvexPoly(m, np.round(uv[t] * 16).astype('i4'), 1, shift=4)
    return m


def pool(m, k):
    h, w = m.shape; H2, W2 = -(-h // k), -(-w // k); q = np.zeros((H2 * k, W2 * k), 'u1'); q[:h, :w] = m; return q.reshape(H2, k, W2, k).max((1, 3))


def pack(charts, W, H, scale, k=4, step=5):
    """Укладка по картам занятости (сетка через k точек): большие вперёд, повороты, самое нижнее-левое место; -> положения или None."""
    occ = np.zeros((H // k, W // k), 'u1'); full = np.zeros((H, W), 'u1'); res = [None] * len(charts); order = np.argsort([-c['area'] for c in charts])
    for i in order:
        c = charts[i]; best = None; u0 = c['uv'] * scale; u0 = u0 - u0.min(0) + 2; w0, h0 = np.ceil(u0.max(0) + 3).astype(int); base = raster(u0, c['F'], w0, h0) * 255
        for ang in range(0, 360, step):
            a = np.radians(ang); R = np.array([[np.cos(a), -np.sin(a)], [np.sin(a), np.cos(a)]]); p = u0 @ R.T; off = PAD / 2 + 1 - p.min(0); p = p + off; w, h = np.ceil(p.max(0) + PAD / 2 + 1).astype(int)
            if w > W or h > H: continue
            m = cv2.warpAffine(base, np.c_[R, off], (int(w), int(h)), flags=cv2.INTER_LINEAR); m = pool(cv2.dilate((m > 2).astype('u1'), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (PAD, PAD))), k); mh, mw = m.shape
            if mh > occ.shape[0] or mw > occ.shape[1]: continue
            f = cv2.filter2D(occ.astype('f4'), cv2.CV_32F, m.astype('f4'), anchor=(0, 0), borderType=cv2.BORDER_CONSTANT)[:occ.shape[0] - mh + 1, :occ.shape[1] - mw + 1]
            ok = np.argwhere(f < .5)
            if not len(ok): continue
            s = np.maximum(ok[:, 0] + mh, 0) + (ok[:, 1] + mw) * .35 - .15 * (m.sum() / (mh * mw)) * mh; j = s.argmin()
            if best is None or s[j] < best[0]: best = (s[j], ok[j], p, m)
        if best is None: return None
        _, (y, x), p, m = best; occ[y:y + m.shape[0], x:x + m.shape[1]] |= m; res[i] = p + [x * k, y * k]; full |= raster(res[i], c['F'], W, H)
    return res, full


def untangle(F, uv, it=400):
    """Вывернутые на карте грани: их вершины сдвигаются к середине соседей, пока грань не расправится."""
    ptr, nb, _ = surf.graph(np.c_[uv, np.zeros(len(uv))], F); lp = set(v for l in boundary_loops(F) for v in l); uv = uv.copy()
    for k in range(it):
        ar = area2(uv, F); bad = F[ar <= 1e-10]
        if not len(bad): break
        for v in np.unique(bad):
            if v in lp and k < it // 2: continue
            uv[v] += .5 * (uv[nb[ptr[v]:ptr[v + 1]]].mean(0) - uv[v])
    return uv, len(bad)


if __name__ == '__main__':
    L = np.load(CACHE + '/light.npz'); V, N, F = L['V'].astype('f8'), L['N'], L['F'].astype('i8'); D = np.load(CACHE + '/dense.npz'); r = np.load(CACHE + '/rays.npz'); q = np.load(CACHE + '/groups.npz')
    names = np.array([''] + [n[0] for n in json.load(open(CACHE + '/names.json'))]); gd = surf.graph(D['V'], D['F']); far = surf.dist(gd, q['P'][:, 1:].max(1) > .02, .05); log('расстояния до мышц')
    tree = cKDTree(D['V']); vi = tree.query(V, workers=8)[1]; ci = tree.query(V[F].mean(1), workers=8)[1]
    s = names[r['sid'][ci]]; arm = np.array([bool(re.search(ARM, a)) for a in s]); leg = np.array([bool(re.search(LEG, a)) for a in s]); c = V[F].mean(1)
    part = np.where(arm, 1, np.where(leg, 2, 0)); part[(c[:, 1] < .80) & (part == 0) & (c[:, 0] < .165)] = 2; part[(c[:, 1] < 1.1) & (c[:, 0] > .185)] = 1; part[(part == 1) & (c[:, 0] < .06)] = 0; part[(part == 2) & (c[:, 1] > 1.08)] = 0
    # соседство граней
    e = np.sort(np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]), 1); fi = np.tile(np.arange(len(F)), 3); o = np.lexsort((e[:, 1], e[:, 0])); e, fi = e[o], fi[o]; same = (e[1:] == e[:-1]).all(1); a, b = fi[:-1][same], fi[1:][same]
    ln = np.linalg.norm(V[e[:-1][same][:, 0]] - V[e[:-1][same][:, 1]], axis=1)
    for _ in range(12):                                            # выровнять границы частей
        vote = np.zeros((len(F), 3)); np.add.at(vote, (a, part[b]), ln); np.add.at(vote, (b, part[a]), ln); vote[np.arange(len(F)), part] += ln.mean() * .9; part = vote.argmax(1)
    from scipy.sparse.csgraph import connected_components
    k = part[a] == part[b]; n, l = connected_components(coo_matrix((np.ones(k.sum()), (a[k], b[k])), shape=(len(F),) * 2), directed=False); sz = np.bincount(l)
    for p in range(3):
        ls = np.unique(l[part == p]); big = ls[sz[ls].argmax()]; print('часть', p, 'кусков', len(ls), sz[ls].max(), 'граней'); part[(part == p) & (l != big)] = 9
    while (part == 9).any():
        for p, u, w in ((part, a, b), (part, b, a)): m = (p[u] == 9) & (p[w] != 9); p[u[m]] = p[w[m]]
    null = far[vi][F].min(1) > .008; charts = []; muscle = q['lab'][vi] > 0
    VV, SS, UV, FF, base = [], [], [], [], 0
    for p, name in enumerate(('туловище', 'рука', 'нога')):
        f = F[(part == p) & ~null]
        # самый большой связный кусок и крошки к нему не пришиваем: крошки тоже отдельные острова
        ed = np.concatenate([f[:, [0, 1]], f[:, [1, 2]], f[:, [2, 0]]]); u, inv = np.unique(f, return_inverse=True); g = inv.reshape(-1, 3); n, l = connected_components(coo_matrix((np.ones(len(g) * 3), (np.concatenate([g[:, 0], g[:, 1], g[:, 2]]), np.concatenate([g[:, 1], g[:, 2], g[:, 0]]))), shape=(len(u),) * 2), directed=False)
        for j in np.argsort(-np.bincount(l[g[:, 0]], minlength=n)):
            h = g[l[g[:, 0]] == j]
            if len(h) < 30: null[np.isin(F, u[h]).all(1) & (part == p)] = True; continue
            uu, hh = np.unique(h, return_inverse=True); idx = u[uu]; hh = hh.reshape(-1, 3); hh, src = fans(hh); idx = idx[src]
            for _ in range(6):                                     # трубка -> диск: режем, пока края не сольются в один (дыры-островки оставляем)
                lp = boundary_loops(hh); per = [np.linalg.norm(V[idx[l2]] - V[idx[np.roll(l2, 1)]], axis=1).sum() for l2 in lp]; big = [l2 for l2, q2 in sorted(zip(lp, per), key=lambda a: -a[1]) if q2 > .15]
                if len(big) < 2: break
                cost = 1 + 5. * muscle[idx] + (200. * (V[idx][:, 1] < 1.33) if p == 0 else 0.); path, cc = cut_path(V[idx], hh, big[0], big[1], cost); hh, src = cut(hh, path); idx = idx[src]; print('  разрез', name, len(path), 'вершин')
            # разрез, задевший край по дороге, делит кусок надвое: каждая часть — свой остров
            nc, lc = connected_components(coo_matrix((np.ones(len(hh) * 2), (np.concatenate([hh[:, 0], hh[:, 1]]), np.concatenate([hh[:, 1], hh[:, 2]]))), shape=(len(idx),) * 2), directed=False); whole = (idx, hh)
            for cj in np.unique(lc[whole[1][:, 0]]):
                h3 = whole[1][lc[whole[1][:, 0]] == cj]
                if len(h3) < 30: null[np.isin(F, whole[0][h3]).all(1) & (part == p)] = True; continue
                u3, hh = np.unique(h3, return_inverse=True); idx = whole[0][u3]; hh = hh.reshape(-1, 3)
                X2, A = flat_tris(V[idx], hh); uv = lscm(V[idx], hh, X2, A); uv = uv * np.sqrt(A.sum() / abs(area2(uv, hh).sum()))
                s1, s2 = stretch(hh, uv, X2); print('  LSCM', name, len(hh), 'граней; растяжение 1/50/99 %', np.percentile(s1, (1, 50, 99)).round(2), 'перевёрнуто', (s2 < 0).sum())
                uv = arap(V[idx], hh, uv, X2, A); b0 = (area2(uv, hh) <= 0).sum(); uv, b1 = untangle(hh, uv); s1, s2 = stretch(hh, uv, X2); print('  вывернутых граней было', b0, 'осталось', b1); wq = lambda x, q3: np.interp(np.array(q3) / 100, np.cumsum(A[np.argsort(x)]) / A.sum(), np.sort(x)).round(2)
                print('  ARAP', name, 'малое/большое растяжение по площади 1/50/99 %', wq(s2, (1, 50, 99)), wq(s1, (1, 50, 99)), 'перевёрнуто', (s2 < 0).sum()); charts.append(dict(name=name, uv=uv, F=hh, idx=idx, area=A.sum()))
    log('острова', [(c['name'], len(c['F']), round(c['area'], 3)) for c in charts])
    lo, hi = None, None; mm = MM
    for _ in range(12):
        z = pack(charts, W, H, 1000 / mm); print('  укладка', round(mm, 3), 'мм:', 'да' if z else 'нет', flush=True)
        if z: best = (mm, z); hi = mm; mm = mm * .97 if lo is None else (lo + hi) / 2
        else: lo = mm; mm = mm * 1.05 if hi is None else (lo + hi) / 2
        if lo and hi and hi / lo < 1.012: break
    mm, (pos, occ) = best; cv2.imwrite(LOOK + '/uv.png', occ * 255); log('масштаб', round(mm, 3), 'мм на точку, занято', occ.mean().round(3))
    for c, p in zip(charts, pos): VV.append(V[c['idx']]); SS.append(c['idx']); UV.append(p); FF.append(c['F'] + base); base += len(p)
    f = F[null]; u, i = np.unique(f, return_inverse=True); free = np.argwhere(cv2.erode((occ == 0).astype('u1'), np.ones((15, 15), 'u1'), borderValue=0) > 0); nul = free[-1][::-1] + .5
    VV.append(V[u]); SS.append(u); UV.append(np.tile(nul, (len(u), 1))); FF.append(i.reshape(-1, 3) + base); print('без мышц', len(f), 'граней; пустая точка карты', nul)
    V2, U2, F2 = np.concatenate(VV), np.concatenate(UV), np.concatenate(FF); np.savez(CACHE + '/uv.npz', V=V2.astype('f4'), src=np.concatenate(SS).astype('i4'), UV=U2.astype('f4'), F=F2.astype('i4'), W=W, H=H, mm=mm, nul=nul, nnull=len(f), chart=np.concatenate([np.full(len(c['F']), k) for k, c in enumerate(charts)] + [np.full(len(f), 99)])); log('вершин', len(V2), 'граней', len(F2))

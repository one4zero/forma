"""Шаг 6: мышцы на поверхности кожи — номера групп с чистыми плавными границами.
Правила те же по смыслу, что в scan/groups2.py и scan.py, но в метрах и по всей поверхности. Там, где место видно спереди или сзади
почти прямо, номер берётся с готовой плоской карты: при 0 и 180 градусах картинка обязана совпасть с нынешней."""
from common import *
import sys, time
import surf, flat3d
sys.path.insert(0, FLAT)
import groups as Q
I = Q.IDX; KEYS = Q.KEYS; t0 = time.time()
def log(*a): print(f'{time.time() - t0:6.1f} с', *a, flush=True)
FRONT_OFF = [I[k] for k in ('GLUTES', 'HAMSTRINGS', 'REAR_DELTS', 'TRICEPS', 'LATS')]                       # что плоские виды намеренно не красили
BACK_OFF = [I[k] for k in ('QUADS', 'BICEPS', 'ADDUCTORS', 'CHEST', 'ABS', 'OBLIQUES')]


def calf_end(NL):
    """Высота, на которой икра переходит в сухожилие: сзади выше, с внутренней стороны ниже (камбаловидная). NL — сильно сглаженные нормали."""
    return .2035 - .056 * ss(.05, .75, -.8 * NL[:, 0] + .45 * NL[:, 2])


def fades(V, NL):
    """Плотность к сухожилиям как поле на всей поверхности, для каждой мышцы своё: предплечье у кисти, трапеция у затылка, бицепс бедра и икра книзу."""
    y = V[:, 1]; e = calf_end(NL); return {'FOREARMS': 1 - ss(Y(1205), Y(1318), y), 'TRAPS': ss(Y(318), Y(400), y), 'HAMSTRINGS': 1 - ss(Y(1835), Y(1925), y), 'CALVES': ss(e + .004, e + .062 - .022 * ss(.2035, .16, e), y)}


from scipy.interpolate import PchipInterpolator
# задний край квадрицепса на наружной стороне бедра (у подвздошно-большеберцового тракта): высота -> z
VLAT = PchipInterpolator([.42, .46, .52, .58, .64, .70, .76, .80, .84, .88, .95], [.026, .025, .026, .023, .016, .012, .016, .025, .037, .052, .07])


def raw_labels(V, N, NL, sid, names, only, depth):
    """Номер группы по структуре под кожей и анатомические правила."""
    x, y, z = V.T; lut = np.array([0] + [Q.of(n) for n in names], 'u1')
    for i, n in enumerate(names):
        if 'anconeus' in n: lut[i + 1] = I['FOREARMS']
    g = lut[sid]; nm = np.array([''] + names); s = nm[sid]
    g[(g == I['FOREARMS']) & (y < Y(1325))] = 0
    front = z > -.02
    # пресс: прямая мышца под апоневрозом косой
    torso = np.isin(g, (I['OBLIQUES'], 0, I['ABS'])) & (x < .20) & front
    ab = np.isfinite(only['abs']) & (N[:, 2] > .15)
    g[ab & torso & (y < Y(770)) & (y > Y(1330))] = I['ABS']; g[(x < X(70)) & (y < Y(820)) & (y > Y(1290)) & torso & (N[:, 2] > .3)] = I['ABS']
    # косые: верх по рёберной дуге, сбоку плавно книзу; без зубцов у подмышки
    top = Y(872) - (x - X(112)) * .55 - .22 * np.maximum(.055 - z, 0); g[(g == I['OBLIQUES']) & (y > top)] = 0
    flank = np.char.find(np.char.lower(s), 'oblique') >= 0; g[flank & (g == 0) & (y < top) & (y > .985) & (z < .06)] = I['OBLIQUES']
    # отводящие: средняя ягодичная веером от гребня до большого вертела, под фасцией между напрягателем и большой ягодичной
    fan = (g == 0) & (np.char.find(s, 'iliotibial') >= 0) & (y > .893 + 8. * (z + .012) ** 2) & (x > .09); g[fan] = I['ABDUCTORS']
    g[(g == I['GLUTES']) & (N[:, 2] > .3) & (x < .06)] = 0                                                  # край ягодичной, видный между ног
    # квадрицепс кончается у надколенника
    g[(g == I['QUADS']) & (y < Y(1885) + ((x - X(150)) / X(70)) ** 2 * X(18))] = 0
    lat = (NL[:, 0] > .35) & (x > .06) & (x < .178) & (y > .44) & (y < .90) & np.isin(g, (0, I['QUADS'])); g[lat] = np.where((z > VLAT(y)) & (y > .455 + .4 * np.maximum(z - .03, 0)), I['QUADS'], 0)[lat]
    # поясница: клин вдоль позвоночника, книзу сходит к крестцу
    back = N[:, 2] < .2; fas = np.isfinite(only['fascia'])
    lb = I['LOWER_BACK']; w1 = x < (Y(930) - y) * .30 + X(22); v3 = (x < (y - Y(1296)) * .58) & (y < Y(1120))
    g[fas & back & (y < Y(930)) & w1 & np.isin(g, (I['LATS'], 0))] = lb; g[(g == lb) & ~(x < (Y(930) - y) * .30 + X(26))] = I['LATS']
    g[(g == lb) & (y < Y(1160)) & ~v3] = 0; g[v3 & back & (y > Y(1290)) & (y < Y(1120)) & (z < -.03)] = lb
    # перемычки кожи под мышкой и между бёдрами: мышца далеко под поверхностью, красить нечего
    deep = np.nan_to_num(depth, nan=1.); g[(deep > .0062) & (x > .125) & (x < .19) & (y > 1.07) & (y < 1.215) & (N[:, 1] < .1)] = 0
    g[(deep > .0075) & (x < .016) & (y > .80) & (y < .875)] = 0
    g[(g == I['CALVES']) & (y < calf_end(NL))] = 0             # икра кончается плавной дугой, а не срезом
    return g


def evidence(V, N, F, g):
    """Подмена номеров плоской картой там, где поверхность смотрит на зрителя: -> номер по карте и её вес, спереди и сзади."""
    r = []
    for v, s, off in (('front', 1, FRONT_OFF), ('back', -1, BACK_OFF)):
        w = np.where(flat3d.visible(V, N, F, s), ss(.34, .62, N[:, 2] * s), 0).astype('f4'); f = flat3d.labels(V, v); w[(f == 0) & np.isin(g, off)] = 0; w[(f == I['CALVES']) | (g == I['CALVES'])] *= .5 if v == 'front' else 1
        if v == 'back': w[(g == I['ABDUCTORS']) | ((f == 0) & (g == 0))] = 0
        r.append((f, w))
    return r


CLOSE = {'ABS': 12, 'UPPER_BACK': 16, 'LATS': 14, 'LOWER_BACK': 12, 'OBLIQUES': 10, 'CHEST': 8, 'CALVES': 4, 'GLUTES': 10, 'ABDUCTORS': 12, 'FOREARMS': 11}
OPEN = {'ADDUCTORS': 4, 'SIDE_DELTS': 4, 'TRAPS': 4, 'GLUTES': 30, 'OBLIQUES': 12, 'CHEST': 14, 'ABDUCTORS': 12}
SIG = {'GLUTES': 9., 'LOWER_BACK': 9., 'OBLIQUES': 8., 'CHEST': 7., 'ABDUCTORS': 8., 'QUADS': 6., 'HAMSTRINGS': 6., 'LATS': 6., 'CALVES': 6., 'TRAPS': 6.}


def clean(gr, g, area, ev, sig=4.5):
    """Сомкнуть щели, срезать усики, подмешать плоские карты, размыть вероятности; наибольшая даёт плавную границу."""
    P = np.zeros((len(g), 20), 'f4'); (ff, wf), (fb, wb) = ev; ws = np.clip(1 - wf - wb, 0, 1)
    for n in range(1, 20):
        m = g == n; key = KEYS[n - 1]
        if area[m].sum() < 2e-4: continue
        c = surf.close_(gr, m, X(CLOSE.get(key, 5))); o = surf.open_(gr, c, X(OPEN.get(key, 7))); o = surf.keep_big(gr, o, .12, area)
        s = SIG.get(key, sig); s = s * (1 - .45 * float(((wf + wb) * m * area).sum() / (m * area).sum())); P[:, n] = surf.blur(gr, o * ws + (ff == n) * wf + (fb == n) * wb, X(s))
    P[:, 0] = np.clip(1 - P[:, 1:].sum(1), 0, 1); return P


if __name__ == '__main__':
    d = np.load(CACHE + '/dense.npz'); V, N, F = d['V'], d['N'], d['F']; r = np.load(CACHE + '/rays.npz'); names = [n[0] for n in json.load(open(CACHE + '/names.json'))]
    only = {k: np.load(f'{CACHE}/only_{k}.npy') for k in ('abs', 'fascia', 'serr', 'oblq')}
    gr = surf.graph(V, F); area = surf.vert_area(V, F); NL = unit(surf.blur(gr, N, .012)); log('граф', len(V), 'площадь половины, м2', area.sum().round(3))
    g = raw_labels(V, N, NL, r['sid'], names, only, r['depth']); ev = evidence(V, N, F, g); log('сырые номера')
    P = clean(gr, g, area, ev); lab = P.argmax(1).astype('u1')
    for n in range(1, 20):                                      # отдельные крошки — в соседнее
        m = lab == n
        if m.any(): b = m & ~surf.keep_big(gr, m, .04, area); P[b, n] = 0
    lab = P.argmax(1).astype('u1'); l, c = surf._label(gr[0], gr[1], lab == 0); sz = np.bincount(l[l >= 0], weights=area[l >= 0], minlength=c); tiny = (l >= 0) & np.r_[sz < 2.2e-4, False][l]; P[tiny, 0] = 0   # узкие щели между мышцами
    lab = P.argmax(1).astype('u1'); log('чистка')
    np.savez(CACHE + '/groups.npz', raw=g, P=P, lab=lab, NL=NL.astype('f4'), **{'fade_' + k: v.astype('f4') for k, v in fades(V, NL).items()}); print({KEYS[k - 1]: round(float(area[lab == k].sum() * 1e4), 1) for k in range(1, 20)}, 'см2; мышц всего', round(float(area[lab > 0].sum()), 3))

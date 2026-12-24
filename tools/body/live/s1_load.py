"""Шаг 1: модель -> проход мышц и проход кожи (только нужная половина и ось), проверка симметрии."""
from common import *
import time
t = time.time(); parts = read_glb(); print('структур', len(parts), 'треугольников', sum(len(p['I']) for p in parts), round(time.time() - t, 1), 'с')
json.dump([[p['name'], p['layer'], p['side']] for p in parts], open(CACHE + '/names.json', 'w'))
for tag, a in dict(mus=(0., 0.), skin=(.004, .0045)).items():
    V, N, F, S = sculpt(parts, *a); np.savez(f'{CACHE}/{tag}.npz', V=V, N=N, F=F, S=S); print(tag, V.shape, F.shape, V.min(0).round(4), V.max(0).round(4))
print(round(time.time() - t, 1), 'с')

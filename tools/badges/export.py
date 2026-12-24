# -*- coding: utf-8 -*-
"""Карты значков для приложения. python export.py <папка assets/badges> [id ...]
  <id>/<слой>_a.webp  цвет эмали, 512×512
  <id>/<слой>_b.webp, _c.webp  по три серых плоскости 512×512 друг под другом: серому WebP не мешает прореживание цвета
  <id>/still.webp, closed.webp  готовая картинка 288×288: полученный и ещё закрытый значок
  badges.json  числа слоёв; badge.agsl  шейдер для Android 13+ (собран из shader/badge_core.glsl)"""
import sys, os, io, json, glob, time
import numpy as np
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE + '/src')
import look, forge, kit, gl
N = 512; STILL = 288
IDS = 'w1 w10 w50 w100 w250 s4 s12 s26 bench bench_f squat squat_f dead dead_f pull10 adv t100 t500 body cardio weigh p7 wt7 d30 d100 f1 ram'.split()


def numbers(l):
    f = lambda v: [round(float(x), 5) for x in v]
    return dict(name=l['name'], metal=f(kit.METAL[l['metal']]), T=l.get('T', .13), dome=l.get('dome', .085), pivot=f(l.get('pivot', (0, 0))), burst=f(l.get('burst', (0, 0))),
                groove=l.get('groove', 1.), reed=float(l.get('reed', 0)), z=l.get('z', 0.), rot=l.get('rot', 0.), glow=l.get('glow', 0.), shade=f(l.get('shade', (.030, -.045, 34., .42))),
                **({'back': f(l['back'])} if l.get('back') else {}))


def one(a):
    b, out = a; t = time.time(); r = np.random.default_rng(3); ls = look.build(b, 2048); d = f'{out}/{b}'; os.makedirs(d, exist_ok=True)
    for f in glob.glob(d + '/*.webp'): os.remove(f)
    for l in ls:
        small = lambda p, e: np.clip(forge.shrink(p, N) * 255 + e, 0, 255).astype(np.uint8)
        noise = lambda: r.uniform(.15, .85, (N, N, 3)).astype(np.float32)          # мягкий дизеринг вместо ступенек
        p = [small(l['p'][0], .5), small(l['p'][1], noise()), small(l['p'][2], noise())]
        Image.fromarray(p[0]).save(f'{d}/{l["name"]}_a.webp', quality=90, method=6)
        for k, q in zip('bc', p[1:]): Image.fromarray(np.concatenate([q[..., i] for i in range(3)], 0)).convert('RGB').save(f'{d}/{l["name"]}_{k}.webp', quality=92, method=6)
    return b, [numbers(l) for l in ls], round(time.time() - t, 1)


def read(out, b, name):
    """То, что получит шейдер в приложении."""
    d = f'{out}/{b}/{name}'; r = [np.asarray(Image.open(d + '_a.webp').convert('RGB'))]
    for k in 'bc':
        g = np.asarray(Image.open(f'{d}_{k}.webp').convert('RGB'))[..., 0]; r.append(np.stack([g[i * N:(i + 1) * N] for i in range(3)], -1))
    return tuple(np.ascontiguousarray(x) for x in r)


def stills(out, J):
    for b, v in J.items():
        ls = [dict(l, maps=f'{b}/{l["name"]}', metal=next(k for k, m in kit.METAL.items() if np.allclose(m, l['metal'], atol=1e-4))) for l in v['layers']]
        tex = {l['maps']: read(out, b, l['name']) for l in ls}
        for name, im in zip(('still', 'closed'), gl.render([look.frame(ls, STILL, 3, N, tx=-3, ty=-3), look.frame(ls, STILL, 3, N, tx=-3, ty=-3, lock=1.)], tex)):
            a = im[..., 3:]; rgb = np.where(a > 1e-4, im[..., :3] / np.maximum(a, 1e-4), 0)
            Image.fromarray((np.clip(np.concatenate([rgb, a], -1), 0, 1) * 255 + .5).astype(np.uint8), 'RGBA').save(f'{out}/{b}/{name}.webp', quality=84, method=6)


AGSL = '''// Собран из tools/badges/shader/badge_core.glsl скриптом export.py: правьте его, а не этот файл.
// Карты: setInputBuffer с линейной фильтрацией, сторона карты в uMap. Холст в точках, y вниз. Цвет предумножен.
uniform shader uA;
uniform shader uB;
uniform shader uC;
uniform float uMap;
vec4 texA(vec2 uv) { return uA.eval(uv * uMap); }
vec4 texB(vec2 uv) { return uB.eval(uv * uMap); }
vec4 texC(vec2 uv) { return uC.eval(uv * uMap); }

'''

if __name__ == '__main__':
    from multiprocessing import Pool
    out = os.path.abspath(sys.argv[1]); ids = sys.argv[2:] or IDS; os.makedirs(out, exist_ok=True); p = out + '/badges.json'
    J = json.load(open(p, encoding='utf-8')) if os.path.exists(p) else {}; new = {}
    with Pool(min(3, len(ids))) as pool:
        for b, ls, t in pool.imap_unordered(one, [(b, out) for b in ids]): new[b] = dict(layers=ls); print(b, t, 'с', flush=True)
    stills(out, new); J.update(new); J = {k: J[k] for k in IDS if k in J}
    json.dump(J, open(p, 'w', encoding='utf-8', newline='\n'), ensure_ascii=False, separators=(',', ':'))
    core = open(gl.CORE, encoding='utf-8').read(); core = core[core.index('uniform vec2 uRes'):]
    open(out + '/badge.agsl', 'w', encoding='utf-8', newline='\n').write(AGSL + core + '\nhalf4 main(float2 p) { return half4(badge(p)); }\n')
    size = {b: sum(os.path.getsize(f) for f in glob.glob(f'{out}/{b}/*')) // 1024 for b in J}; print(size, 'всего', sum(size.values()), 'КБ')

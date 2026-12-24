# -*- coding: utf-8 -*-
"""Быстрый просмотр: python look.py "w10 w50" [разрешение 512|1024|2048] [имя картинки] -> wip/<имя>.png
Рисунок значка — функция с его id в badges.py или в любом set_*.py рядом. Там же необязательные словари FIT (доля кадра) и SHIFT (сдвиг, единицы)."""
import sys, os, time, glob, importlib, inspect, hashlib, pickle, numpy as np, cv2
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
import geo, forge, gl, kit
W = HERE + '/../wip/'; CACHE = HERE + '/../cache/'
for d in (W, CACHE): os.makedirs(d, exist_ok=True)


def home(bid):
    """Модуль, где нарисован значок."""
    for n in ['badges'] + sorted(os.path.basename(f)[:-3] for f in glob.glob(HERE + '/set_*.py')):
        try: m = importlib.import_module(n)
        except Exception as e:
            if n == 'badges': raise
            print('пропускаю', n, repr(e)[:200]); continue
        if inspect.isfunction(vars(m).get(bid)) and vars(m)[bid].__module__ == n: return m
    raise SystemExit('нет рисунка ' + bid)


def fit(bid, fn, m):
    """Прикидка в малом размере: где силуэт и как посадить его в кадр."""
    geo.set_res(320); S = np.minimum.reduce([l['layer'].S for l in fn()]); y, x = np.nonzero(S < 0); u = geo.UNIT
    x0, x1, y0, y1 = x.min() * u, (x.max() + 1) * u, y.min() * u, (y.max() + 1) * u; sx, sy = getattr(m, 'SHIFT', {}).get(bid, (0, 0))
    k = getattr(m, 'FIT', {}).get(bid, .9) * 1000 / max(x1 - x0, y1 - y0); return (k, (x0 + x1) / 2 - sx / k, (y0 + y1) / 2 - sy / k)


def build(bid, res):
    """Слои значка с готовыми картами l['p'] = (A, B, C). Карты лежат в кеше, пока не менялся рисунок."""
    m = home(bid); fn = getattr(m, bid)
    src = ''.join(open(f'{HERE}/{f}', encoding='utf-8').read() for f in ('geo.py', 'forge.py'))
    if m.__name__ == 'badges': own = inspect.getsource(fn) + ''.join(inspect.getsource(getattr(m, n)) for n in m.SHARED)
    else: own = ''.join(inspect.getsource(f) for n, f in sorted(vars(m).items()) if inspect.isfunction(f) and f.__module__ == m.__name__ and (n == bid or n.startswith('_')))
    key = hashlib.md5((src + own + str((res, getattr(m, 'FIT', {}).get(bid), getattr(m, 'SHIFT', {}).get(bid)))).encode()).hexdigest()[:12]; path = f'{CACHE}{bid}_{res}_{key}.pkl'
    if os.path.exists(path): ls = pickle.load(open(path, 'rb'))
    else:
        t = time.time(); geo.set_res(res, fit(bid, fn, m)); ls = fn()
        for l in ls: l['p'] = tuple(q.astype(np.float16) for q in forge.planes(l.pop('layer').build()))
        for f in os.listdir(CACHE):
            if f.startswith(f'{bid}_{res}_'): os.remove(CACHE + f)
        pickle.dump(ls, open(path, 'wb'), 4); print(bid, 'карты', round(time.time() - t, 1), 'с', flush=True)
    for l in ls: l['p'] = tuple(q.astype(np.float32) for q in l['p']); l['maps'] = f'{bid}/{l["name"]}'
    return ls


def frame(ls, w, ss=2, n=2048, h=None, pose=None, **k):
    """Кадр значка. pose = {имя слоя: {rot, dx, dy, lift, fill, wave, glow}} — собственное движение слоёв."""
    pose = pose or {}; back = np.cos(np.radians(k.get('yaw', 0))) * np.cos(np.radians(k.get('pitch', 0))) < 0
    out = []
    for l in (ls[::-1] if back else ls):                    # с оборота ближний слой становится дальним
        q = kit.u(l, w=w, ss=ss, n=n, **{**k, **pose.get(l['name'], {})})
        if back: q['uShade'][0] *= -1
        out.append(dict(maps=l['maps'] + ('~back' if back else ''), u=q))
    return dict(w=w, h=h or w, ss=ss, layers=out)


def textures(ls, back='12.10.2026', small=None):
    """Карты слоёв для gl.render; у оборота вместо цвета эмали гравировка с датой (её рисует телефон)."""
    r = {}
    for l in ls:
        p = l['p']; r[l['maps']] = p; e = np.zeros((*p[0].shape[:2], 3), np.float32)
        if l.get('back'):
            from PIL import Image, ImageDraw, ImageFont
            n = p[0].shape[0]; x, y, wd, deg = l['back']; f = ImageFont.truetype(HERE + '/../fonts/outfit.ttf', 200); f.set_variation_by_axes([500])
            t = ImageDraw.Draw(Image.new('L', (8, 8))).textlength(back, font=f); f = ImageFont.truetype(HERE + '/../fonts/outfit.ttf', max(8, int(200 * wd * n / t))); f.set_variation_by_axes([500])
            im = Image.new('L', (n, n)); ImageDraw.Draw(im).text((n / 2, n / 2), back, font=f, fill=255, anchor='mm'); im = im.rotate(-deg if deg else 0, center=(n / 2, n / 2), translate=(-x * n / 2, -y * n / 2))
            e[:] = np.asarray(im, np.float32)[..., None] / 255
        r[l['maps'] + '~back'] = (e, p[1], p[2])
    return r


if __name__ == '__main__':
    ids = sys.argv[1].split(); res = int(sys.argv[2]) if len(sys.argv) > 2 else 1024; name = sys.argv[3] if len(sys.argv) > 3 else 'look'; tex = {}; F = []; cols = 0
    for b in ids:
        ls = build(b, res)
        for l in ls:
            p = l['p']; tex[l['maps']] = p; tex['s/' + l['maps']] = tuple((forge.shrink(q, 256) * 255 + .5).astype(np.uint8) for q in p)
        sm = [dict(l, maps='s/' + l['maps']) for l in ls]
        F += [look for look in (frame(ls, 760, 2, res, tx=-3, ty=-3), frame(ls, 380, 3, res, tx=-12, ty=-12), frame(ls, 380, 3, res, yaw=38, pitch=-8, zoom=.9), frame(sm, 168, 3, 256, tx=-3, ty=-3), frame(sm, 168, 3, 256, tx=-3, ty=-3, lock=1.))]
    o = gl.render(F, tex); print(gl.render.log); bg = '#25211C'; out = []
    for i in range(len(ids)):
        a = [gl.over(x, bg) for x in o[5 * i:5 * i + 5]]; pad = lambda im, w, h: cv2.copyMakeBorder(im, (h - im.shape[0]) // 2, h - im.shape[0] - (h - im.shape[0]) // 2, (w - im.shape[1]) // 2, w - im.shape[1] - (w - im.shape[1]) // 2, cv2.BORDER_CONSTANT, value=(0x1C, 0x21, 0x25))
        out.append(np.vstack([a[0], np.hstack([a[1], a[2]]), np.hstack([pad(a[3], 380, 190), pad(a[4], 380, 190)])]))
    cv2.imwrite(W + name + '.png', np.hstack(out))

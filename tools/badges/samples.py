# -*- coding: utf-8 -*-
"""Отсчёты движения для BadgeMotionTest. python samples.py <куда.csv>
Строка: id;t;поворот,наклон,размер,сила блика,блик x,блик y;слой=rot,dx,dy,lift,fill,wave,glow;…"""
import sys, os, math
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from export import IDS
import motion
T = [.04, .11, .2, .33, .46, .55, .66, .74, .81, .9, 1.02, 1.17, 1.31, 1.44, 1.6]; f = lambda x: f'{x:.5f}'.rstrip('0').rstrip('.').replace('-0', '-0') or '0'; out = []
for b in IDS:
    try: ok = motion.own(b)
    except SystemExit as e: print(e); continue
    for t in T:
        k = motion.reveal(b, t); g = k['glint']; e = math.cos(math.radians(34)); r = [b, str(t), ','.join(f(x) for x in (k['yaw'], k['pitch'], k['zoom'], g[3], g[0] / e, g[1] / e))]
        for n, p in k['pose'].items():
            assert set(p) <= {'rot', 'dx', 'dy', 'lift', 'fill', 'wave', 'glow'}, (b, n, p)
            r.append(n + '=' + ','.join([f(p.get(q, 0.)) for q in ('rot', 'dx', 'dy', 'lift')] + [f(p.get('fill', 2.)), f(p.get('wave', 0.)), f(p['glow']) if 'glow' in p else '']))
        out.append(';'.join(r))
    if not ok: print(b, 'без своего движения')
open(sys.argv[1], 'w', encoding='utf-8', newline='\n').write('\n'.join(out) + '\n'); print(len(out), 'строк,', len({x.split(';')[0] for x in out}), 'значков')

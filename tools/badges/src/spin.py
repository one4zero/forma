# -*- coding: utf-8 -*-
"""Лист движения: python spin.py <id> [разрешение] -> wip/<id>_spin.png. Первый ряд — наклон света, второй и третий — поворот, четвёртый — бегущий блик."""
import sys, os, math; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cv2, numpy as np, gl, look
bid = sys.argv[1]; res = int(sys.argv[2]) if len(sys.argv) > 2 else 1024; ls = look.build(bid, res); tex = look.textures(ls)
def gd(a, p=9.): r = math.radians(a); e = math.radians(38); return (math.cos(r) * math.cos(e), math.sin(r) * math.cos(e), math.sin(e), p)
F = [look.frame(ls, 330, 3, res, tx=x, ty=y) for x, y in ((-6, 4), (-12, 9), (-17, 14), (12, -10))] + [look.frame(ls, 330, 3, res, yaw=y, pitch=0, zoom=.86) for y in (25, 55, 75, 88, 120, 160, 200, 300)] + [look.frame(ls, 330, 3, res, glint=gd(a)) for a in (150, 80, 10, -70)]
o = gl.render(F, tex); print(gl.render.log); s = [gl.over(x, '#25211C') for x in o]
cv2.imwrite(look.W + bid + '_spin.png', np.vstack([np.hstack(s[4 * k:4 + 4 * k]) for k in range(4)]))

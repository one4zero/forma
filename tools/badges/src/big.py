# -*- coding: utf-8 -*-
"""Крупно, как в приложении: python big.py "<id> <id>" [сторона] [разрешение карт] -> wip/big_<id>.png"""
import sys, os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cv2, numpy as np, gl, look
ids = sys.argv[1].split(); w = int(sys.argv[2]) if len(sys.argv) > 2 else 1024; res = int(sys.argv[3]) if len(sys.argv) > 3 else 1024; tex = {}; F = []
for b in ids:
    ls = look.build(b, res); tex.update({l['maps']: l['p'] for l in ls}); F.append(look.frame(ls, w, 2, res, tx=-3, ty=-3))
o = gl.render(F, tex); print(gl.render.log)
for b, x in zip(ids, o): cv2.imwrite(look.W + f'big_{b}.png', gl.over(x, '#25211C'))

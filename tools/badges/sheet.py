# -*- coding: utf-8 -*-
"""Все значки на одном листе. python sheet.py <куда.png> [разрешение карт] ["id id …"] [сторона значка]"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cv2, numpy as np
from export import IDS
import look, gl


def one(a): return look.build(*a)


if __name__ == '__main__':
    from multiprocessing import Pool
    res = int(sys.argv[2]) if len(sys.argv) > 2 else 512; ids = sys.argv[3].split() if len(sys.argv) > 3 else IDS; w = int(sys.argv[4]) if len(sys.argv) > 4 else 330
    with Pool(5) as p: L = p.map(one, [(b, res) for b in ids], chunksize=1)
    F = [look.frame(ls, w, 2, res, tx=-3, ty=-3) for ls in L]; T = {l['maps']: l['p'] for ls in L for l in ls}
    o = [np.ascontiguousarray(gl.over(x, '#1A1714')).copy() for x in gl.render(F, T)]
    for b, x in zip(ids, o): cv2.putText(x, b, (6, 16), 0, .5, (160, 160, 160), 1, cv2.LINE_AA)
    n = min(7, len(o)); o += [np.zeros_like(o[0])] * (-len(o) % n); cv2.imwrite(sys.argv[1], np.vstack([np.hstack(o[i:i + n]) for i in range(0, len(o), n)]))

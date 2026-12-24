# -*- coding: utf-8 -*-
"""Общее для всех значков: металлы, эмали, поза, сборка кадра."""
import math, numpy as np
# Металл показывает трудность: медь < бронза < сталь < золото < золото с платиной. Линейный F0 и шероховатость.
METAL = dict(copper=(.80, .40, .255, .10), bronze=(.74, .50, .235, .10), steel=(.66, .635, .60, .085), gold=(.95, .665, .335, .075), platinum=(.80, .775, .735, .07), blued=(.085, .095, .125, .09))
E = dict(oxblood='#6B1216', ruby='#8E1A1E', terracotta='#A8452F', amber='#D08A35', ivory='#F6ECDB', graphite='#1C1916', slate='#3C5870', deep='#18343F', teal='#2B807C', aqua='#7CCFC9', night='#1B2747', plum='#4A2442', rose='#C98379', sage='#7F9A74')
CAM = 5.2


def u(l, yaw=0., pitch=0., tx=0., ty=0., w=1024, zoom=1., texel=None, lock=0., glow=None, fill=2., wave=0., glint=(0, 0, 1, 0), rot=0., dx=0., dy=0., lift=0., shadow=True, n=2048, ss=1):
    """Юниформы слоя l (dict из badges) для кадра шириной w пикселей."""
    M = METAL[l['metal']]; r = math.radians; glow = l.get('glow', 0.) * (1 - lock) if glow is None else glow
    sh = l.get('shade', (.030, -.045, 34., .42))
    return dict(uView=[zoom, CAM, 1000. / (w * ss * zoom), 1000. / n], uPose=[r(yaw), r(pitch), r(tx), r(ty)],
                uMove=[r(rot + l.get('rot', 0.)), dx, dy, l.get('z', 0.) + lift], uBody=[*l.get('pivot', (0., 0.)), l.get('T', .13), l.get('dome', .085)],
                uMetal=list(M), uGroove=[*l.get('burst', (0., 0.)), l.get('groove', 1.), float(l.get('reed', 0))],
                uFx=[lock, glow, fill, wave], uGlint=list(glint), uShade=[*(sh if shadow else (0., 0., 1., 0.))])

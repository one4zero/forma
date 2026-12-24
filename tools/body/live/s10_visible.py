"""Шаг 10: какая доля каждой мышцы видна под 24 углами. По этой таблице приложение решает, какой стороной встать фигуре."""
from common import *
import gl
from show import frame
FIND = '''#version 300 es
precision highp float; precision highp usampler2D;
uniform usampler2D uIds; uniform sampler2D uDetail; in vec2 vUv; out vec4 color;
void main() { ivec2 s = textureSize(uIds, 0); uint id = texelFetch(uIds, clamp(ivec2(vUv * vec2(s)), ivec2(0), s - 1), 0).r;
  color = vec4(texture(uDetail, vUv).b > 0.7 && (id >> 5u) > 3u ? float(id & 31u) / 255.0 : 0.0, 0.0, 0.0, 1.0); }'''
if __name__ == '__main__':
    n = 24; ims = gl.render([dict(frame('none', k * 360 / n, 512, 900), debug=True, samples=0) for k in range(n)], debug=FIND); print(gl.render.log)
    c = np.array([np.bincount(np.round(i[..., 0] * 255).astype(int).ravel(), minlength=20)[1:20] for i in ims], 'f8'); t = (c / np.maximum(c.max(0), 1)).round(2)
    j = json.load(open(OUT + '/body.json')); j['visible'] = t.tolist(); json.dump(j, open(OUT + '/body.json', 'w')); print(dict(zip(gl.KEYS, [int(a) * 15 for a in c.argmax(0)])))
    for k in (0, 6, 12, 18): print(k * 15, dict(zip(gl.KEYS, t[k])))

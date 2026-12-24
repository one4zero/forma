"""Крупные планы настоящим шейдером: кадр вдвое подробнее экрана, вырезка. python zoom.py раскладка тег "угол:x0,x1,y0,y1" ..."""
from common import *
import sys, cv2, gl
from show import frame
def crops(rel, specs, H=3200, out=620, **k):
    """specs: [(угол, x0, x1, y0, y1)] в метрах вида -> картинки BGR одинаковой высоты."""
    y0, y1 = -.03, 1.735; s = H / (y1 - y0); W = 1400; ims = gl.render([frame(rel, a[0], W, H, **k) for a in specs]); r = []
    for im, (a, x0, x1, b0, b1) in zip(ims, specs):
        c = gl.on(im)[int((y1 - b1) * s):int((y1 - b0) * s), int(W / 2 + x0 * s):int(W / 2 + x1 * s)]; f = out / c.shape[0]; r.append(cv2.resize(c, None, fx=f, fy=f, interpolation=cv2.INTER_AREA if f < 1 else cv2.INTER_CUBIC))
    return r
if __name__ == '__main__':
    sp = [(float(a.split(':')[0]), *map(float, a.split(':')[1].split(','))) for a in sys.argv[3:]]; r = crops(sys.argv[1], sp); n = 3
    rows = [np.hstack(r[i:i + n]) for i in range(0, len(r), n)]; w = max(q.shape[1] for q in rows); cv2.imwrite(f'{LOOK}/z_{sys.argv[2]}.png', np.vstack([np.pad(q, ((0, 0), (0, w - q.shape[1]), (0, 0))) for q in rows])); print(gl.render.log)

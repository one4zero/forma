"""Листы: поворот (12 углов), крупные планы, сравнение с плоской картинкой."""
from common import *
import sys, cv2, gl
FULL = dict(CHEST=.6, FRONT_DELTS=.62, SIDE_DELTS=.5, REAR_DELTS=.3, BICEPS=.62, TRICEPS=.45, FOREARMS=.3, ABS=.3, OBLIQUES=.1, TRAPS=.1, UPPER_BACK=.5, LATS=.6, LOWER_BACK=.35, GLUTES=1, QUADS=.55, ADDUCTORS=.3, HAMSTRINGS=1, CALVES=.4)
REL = dict(app=FULL, none={}, all={k: .6 for k in gl.KEYS})
def frame(rel, yaw, w=620, h=1500, **k): return dict(w=w, h=h, yaw=float(np.radians(yaw)), cam=k.pop('cam', gl.cam(w, h)), tone=gl.tones(REL[rel] if isinstance(rel, str) else rel), **k)
if __name__ == '__main__':
    rel = sys.argv[1] if len(sys.argv) > 1 else 'app'; yaws = [float(a) for a in sys.argv[2].split(',')] if len(sys.argv) > 2 else list(range(0, 360, 30)); w, h = 460, 1000
    ims = gl.render([frame(rel, y, w, h) for y in yaws]); print(gl.render.log); a = [gl.on(i) for i in ims]; n = 6
    cv2.imwrite(LOOK + f'/turn_{rel}.png', np.vstack([np.hstack(a[i:i + n]) for i in range(0, len(a), n)]))

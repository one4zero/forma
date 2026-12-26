"""Раскраска из карт приложения: образец для Kotlin (BodyPainter). python paint.py <assets/body> <картинка.png>"""
import gzip, sys
import cv2
import numpy as np
from PIL import Image
W, H = 600, 1600
KEYS = "CHEST FRONT_DELTS SIDE_DELTS REAR_DELTS BICEPS TRICEPS FOREARMS ABS OBLIQUES TRAPS UPPER_BACK LATS LOWER_BACK GLUTES ABDUCTORS QUADS ADDUCTORS HAMSTRINGS CALVES".split()
hexc = lambda h: np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], "f4") / 255
lin = lambda h: hexc(h) ** 2.2
mix = lambda a, b, t: a * (1 - t) + b * t


def load(d, v):
    s = np.array(Image.open(f"{d}/{v}_skin.webp").convert("RGBA")).astype("f4") / 255
    m = np.array(Image.open(f"{d}/{v}_muscle.webp").convert("RGBA")).astype("f4") / 255
    b = np.frombuffer(gzip.open(f"{d}/{v}.ids").read(), "u1").reshape(H, W)
    return dict(l=s[..., 0], rim=s[..., 2] ** 2 * .15, mask=s[..., 3], li=m[..., 0] * 1.5, ao=m[..., 1], s9=m[..., 2] ** 2, rme=m[..., 3] ** 2, g=b & 31, fade=(b >> 5) / 7)


def tone(f):
    a, b, c = lin("F4C3BA"), lin("DB5A4F"), lin("A3191C")
    return mix(a, b, 2 * f) if f < .5 else mix(b, c, 2 * f - 1)


def paint(q, rel, weak=.60, sat=.55, gain=1.12):
    f = np.zeros(32, "f4"); base = np.zeros((32, 3), "f4"); rr = np.zeros(32, "f4")
    for k, r in rel.items():
        if r > 0:
            i = KEYS.index(k) + 1; f[i] = 1; rr[i] = r; base[i] = tone(r) * mix(weak, 1, min(1, r / .6))
    g = q["g"]
    hot = f[g] * q["fade"]
    A = cv2.sepFilter2D(hot.astype("f4"), -1, np.array([.25, .5, .25]), np.array([.25, .5, .25]))[..., None]
    l, rim = q["l"][..., None], q["rim"][..., None] * lin("8593A0")
    skin = mix(lin("121518"), lin("4B535B"), l) + rim
    # у границы цвет берём у ближайшей работавшей мышцы
    gg = np.where(f[g] > 0, g, 0).astype("u1"); gg = np.where(gg > 0, gg, cv2.dilate(gg, np.ones((5, 5), "u1")))
    bl, R, li, ao = base[gg], rr[gg], q["li"], q["ao"]
    sh = np.clip(1 - li * 1.6, 0, 1)
    pw = 1 + (sat + .35 * np.clip(1 - 2 * R, 0, 1)) * np.clip(1.05 - li * ao, 0, 1)
    r0 = np.maximum(bl[..., :1], 1e-4); bl = r0 * (bl / r0) ** pw[..., None]
    warm = np.dstack([ao ** .82, ao ** 1.16, ao ** 1.12])
    c = bl * (li ** 1.18)[..., None] * warm * gain * mix(1, np.array([1.06, .82, .86], "f4"), sh[..., None])
    c += ((q["s9"] ** 4 * (.022 + .075 * R) + q["s9"] * .016) * ao)[..., None] * lin("FFE6DE") + (q["rme"] * .045)[..., None] * lin("E9A79B")
    o = mix(skin, c, A)
    return np.dstack([np.clip(o, 0, 1) ** (1 / 2.2), q["mask"]])


def on(p, bg="25211C"):
    return ((p[..., :3] * p[..., 3:] + hexc(bg) * (1 - p[..., 3:])).clip(0, 1) * 255).round().astype("u1")


if __name__ == "__main__":
    d, out = sys.argv[1], sys.argv[2]
    rel = dict(CHEST=.6, FRONT_DELTS=.62, SIDE_DELTS=.5, REAR_DELTS=.3, BICEPS=.62, TRICEPS=.45, FOREARMS=.3, ABS=.3, OBLIQUES=.1, TRAPS=.1, UPPER_BACK=.5, LATS=.6, LOWER_BACK=.35, GLUTES=1, QUADS=.55, ADDUCTORS=.3, HAMSTRINGS=1, CALVES=.4)
    f, b = load(d, "front"), load(d, "back")
    Image.fromarray(np.hstack([on(paint(f, rel)), on(paint(b, rel)), on(paint(f, {})), on(paint(b, dict(LATS=1, BICEPS=.5)))])).save(out)

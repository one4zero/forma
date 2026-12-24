"""Карты плоской фигуры для приложения из слоёв scan.py: python export.py <work/layers> <app/src/main/assets/body>
Сторона — три файла: <сторона>_skin.webp (R свет, B контровой свет, A край), <сторона>_muscle.webp (R свет, G затенение, B блик, A кромка), <сторона>.ids."""
import gzip, os, sys
import cv2
import numpy as np
from PIL import Image

H, FW, CX = 2600, 1500, 750
X0, X1, Y0, Y1 = 276, 1224, 44, 2572          # кадр приложения: фигура с полями, ось ровно посередине
W, HH = 600, 1600
KEY = (-.36, .54, .76)                          # свет сверху и чуть слева
WIN = dict(front=(200, CX + 90), back=(CX - 90, 1300))
unit = lambda *a: np.array(a, "f4") / np.float32(np.linalg.norm(a))
G = lambda a, s: cv2.GaussianBlur(a.astype("f4"), (0, 0), s)


def full(src, v, name):
    """Слой во всю ширину кадра: своя половина как есть, вторая — её отражение."""
    q = np.load(f"{src}/{v}_{name}.npy", mmap_mode="r")
    a, b = WIN[v]
    half = np.array(q[:, : CX - a][:, ::-1] if v == "front" else q[:, CX - a:])   # от оси наружу
    out = np.zeros((H, FW) + q.shape[2:], q.dtype)
    n = half.shape[1]
    left, right = half[:, ::-1], half
    if name in ("ns", "nm"):
        flip = np.array([-1, 1, 1], q.dtype)
        left, right = (left, right * flip) if v == "front" else (left * flip, right)
    out[:, CX - n:CX], out[:, CX:CX + n] = left, right
    return out


def fields(src, v, ex=1.9, rimk=.05, rr2=.10):
    L = lambda n: full(src, v, n)
    m = L("mask").astype("f4")
    ns, nm = L("ns").astype("f4"), L("nm").astype("f4")
    ao, aos = L("ao") * (2 / 255), L("aos") * (2 / 255)
    e, fade = L("e") / 255, L("fade") / 255
    D = lambda n, *d: np.clip(n @ unit(*d), 0, 1)
    l = (.80 * D(ns, *KEY) + .20 * D(ns, .75, .10, .55)) * np.clip(1 - .46 * aos, .2, 1)
    l = np.clip(l, 0, 1) ** ex
    nz = np.clip(1 - ns[..., 2], 0, 1)
    rim = nz ** 2.2 * rimk + nz ** 1.6 * np.clip(ns[..., 0], 0, 1) * rr2 * np.clip(1 - .5 * aos, .2, 1)
    li = .16 + .82 * D(nm, *KEY) ** 1.15 + .13 * D(nm, .8, .05, .5)
    mao = np.clip(1 - .40 * ao, .2, 1) * (1 - .40 * e)
    s9 = np.clip(nm @ unit(-.24, .34, 1.), 0, 1) ** 9
    # одинаковая нагрузка — одинаковый цвет: мышцы, которые лежат в тени, приподнимаем до общей яркости
    g = L("g")
    mean = np.load(f"{src}/../exp_{v}.npy")
    lift = np.where(mean > 0, (.66 / np.maximum(mean, .05)) ** .85, 1.).astype("f4")
    some = (g > 0).astype("f4")
    li = li * (G(lift[g] * some, 1.2) / np.maximum(G(some, 1.2), .05)) ** .85
    # еле заметные волокна вдоль хода мышцы: на свету и в блике
    fib = L("fib").astype("f4")
    li = li * (1 + .055 * fib)
    s9 = s9 * np.clip(1 + .22 * fib, .05, None) ** .25
    rme = np.clip(1 - nm[..., 2], 0, 1) ** 2.6
    return dict(mask=G(m, .9), l=l, rim=rim, li=li, ao=mao, s9=s9, rme=rme, fade=fade), g


TOP = dict(l=1., rim=.15, li=1.5, ao=1., s9=1., rme=1.)       # верх шкалы канала
ROOT = ("l", "rim", "s9", "rme")                                          # тёмные каналы пишем под корнем


def pack(q, a, name, bits):
    v = np.clip(q / TOP[name], 0, 1)
    if name in ROOT:
        v = np.sqrt(v)
    n = (1 << bits) - 1
    return (np.where(a, np.round(v * n) / n, 0) * 255).round().astype("u1")


def save(path, *ch):
    Image.fromarray(np.dstack(ch), "RGBA").save(path, lossless=True, quality=100, method=6, exact=True)
    return os.path.getsize(path)


def export(src, out, v):
    q, g = fields(src, v)
    b = g > 0
    print(v, "li: 50/99/99.9/100 %", np.percentile(q["li"][b], (50, 99, 99.9, 100)).round(2))
    small = {k: cv2.resize(a[Y0:Y1, X0:X1].astype("f4"), (W, HH), interpolation=cv2.INTER_AREA) for k, a in q.items()}
    ids = cv2.resize(g[Y0:Y1, X0:X1], (W, HH), interpolation=cv2.INTER_NEAREST)
    body = small["mask"] > .004
    ids[~body] = 0
    near = cv2.dilate((ids > 0).astype("u1"), np.ones((7, 7), "u1")) > 0
    os.makedirs(out, exist_ok=True)
    a = save(f"{out}/{v}_skin.webp", pack(small["l"], body, "l", 7), np.zeros((HH, W), "u1"),
             pack(small["rim"], body, "rim", 5), (small["mask"].clip(0, 1) * 255).round().astype("u1"))
    b = save(f"{out}/{v}_muscle.webp", pack(small["li"], near, "li", 7), pack(small["ao"], near, "ao", 6),
             pack(small["s9"], near, "s9", 6), pack(small["rme"], near, "rme", 4))
    # плотность берём из той же точки, что и номер: среднее с соседями даёт полоску на конце мышцы
    fade = cv2.resize(q["fade"][Y0:Y1, X0:X1].astype("f4"), (W, HH), interpolation=cv2.INTER_NEAREST)
    byte = ids | ((fade.clip(0, 1) * 7).round().astype("u1") << 5) * (ids > 0)
    with open(f"{out}/{v}.ids", "wb") as f, gzip.GzipFile("", "wb", 9, f, 0) as z:
        z.write(byte.astype("u1").tobytes())
    print(v, a, b, os.path.getsize(f"{out}/{v}.ids"))


if __name__ == "__main__":
    for side in ("front", "back"):
        export(sys.argv[1], sys.argv[2], side)

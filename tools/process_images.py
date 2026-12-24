"""Готовит картинки упражнений для приложения.

Берёт PNG из images/ и кладёт WebP в app/src/main/assets/exercises/:
  images/{id}.png               две панели: сверху начало, снизу конец -> {id}_1.webp, {id}_2.webp
  images/{id}_1.png, {id}_2.png отдельные кадры                          -> {id}_1.webp, {id}_2.webp

Чёрный фон становится прозрачным, лаймовые мышцы — красными: лайм в приложении значит «сюда нажимают». ChatGPT рисует два кадра с небольшим сдвигом и разным
масштабом, поэтому второй кадр сначала совмещается с первым по неподвижным частям:
тренажёру (серые линии) и опоре внизу рисунка. Потом оба кадра обрезаются одной рамкой,
и при смене кадров тренажёр и пол стоят на месте. Результат — 4:3, 1080x810.

Запуск из корня проекта:  python tools/process_images.py [--force] [--no-align] [--only id1,id2]
"""
import json
import pathlib
import re
import sys

import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC_DIR = ROOT / "images"
OUT_DIR = ROOT / "app/src/main/assets/exercises"
DB = ROOT / "app/src/main/assets/data/exercises.json"

OUT_W, OUT_H = 1080, 810
NOISE_FLOOR = 14      # яркость, ниже которой пиксель считается фоном
INK_LEVEL = 48        # яркость линии рисунка при поиске промежутка между панелями
MARGIN = 0.06         # поля вокруг рисунка


def to_rgba(rgb: np.ndarray) -> np.ndarray:
    """Чёрный фон -> прозрачность. Цвет восстанавливается делением на альфу."""
    rgb = rgb.astype(np.float32)
    m = rgb.max(axis=2)
    a = np.clip((m - NOISE_FLOOR) / (255 - NOISE_FLOOR), 0, 1)
    safe = np.maximum(a, 1e-3)[..., None]
    color = np.clip(rgb / safe, 0, 255)
    color[a == 0] = 0
    return np.dstack([color, a * 255]).astype(np.uint8)


def muscles_red(img: Image.Image) -> Image.Image:
    """Лаймовая заливка мышц -> красная той же светлоты. Серые линии фигуры и тренажёра не меняются."""
    a = np.asarray(img).astype(np.float32)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    m = np.clip(((np.maximum(r, g) - b) / 255 - 0.10) / 0.2, 0, 1)[..., None]
    lum = np.clip(g / 250, 0, 1)
    red = np.dstack([lum * 222 + 18, lum * 46 + 10, lum * 40 + 8])
    out = a.copy()
    out[..., :3] = a[..., :3] * (1 - m) + red * m
    return Image.fromarray(out.clip(0, 255).astype(np.uint8), "RGBA")


def split_panels(rgb: np.ndarray):
    """Ищет пустую горизонтальную полосу в средней части картинки и режет по её центру."""
    h, w, _ = rgb.shape
    lo, hi = int(h * 0.3), int(h * 0.7)
    # Иногда между панелями нарисована разделительная черта во всю ширину. Она не часть
    # рисунка: если её оставить, она попадёт в кадр и собьёт совмещение по полу.
    # Черта бывает тусклой (яркость 17–40), поэтому ищем по порогу фона, а не линии рисунка.
    faint = (rgb.max(axis=2) > NOISE_FLOOR).sum(axis=1)
    # Черта идёт во всю ширину; основание тренажёра у края панели бывает шириной до 80 %,
    # поэтому порог 90 %. Края черты (сглаживание) снимаются расширением на несколько строк.
    divider = np.nonzero(faint[lo:hi] > w * 0.9)[0]
    if len(divider):
        rgb = rgb.copy()
        for r in divider:
            top, bottom = lo + r, lo + r
            for _ in range(6):
                if top > 0 and faint[top - 1] > w * 0.3: top -= 1
                if bottom < h - 1 and faint[bottom + 1] > w * 0.3: bottom += 1
            rgb[max(0, top - 2): bottom + 3] = 0
        print("    убрана черта между кадрами")
    ink = (rgb.max(axis=2) > INK_LEVEL).sum(axis=1)
    empty = ink[lo:hi] <= max(2, w * 0.002)
    best_len, best_mid, run_start = 0, None, None
    for i, e in enumerate(list(empty) + [False]):
        if e and run_start is None:
            run_start = i
        elif not e and run_start is not None:
            if i - run_start > best_len:
                best_len, best_mid = i - run_start, lo + (run_start + i) // 2
            run_start = None
    if best_mid is None:
        best_mid = lo + int(np.argmin(ink[lo:hi]))
        print("    внимание: нет пустой полосы между кадрами, режу по самой пустой строке")
    return rgb[:best_mid], rgb[best_mid:]


def _dilate(mask: np.ndarray, r: int) -> np.ndarray:
    out = mask.copy()
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if dx or dy:
                out |= np.roll(np.roll(mask, dy, 0), dx, 1)
    return out


def line_mask(rgb: np.ndarray) -> np.ndarray:
    """Серые и белые линии рисунка (контур фигуры, тренажёр, пол). Лаймовые мышцы не входят."""
    f = rgb.astype(np.int16)
    mx, mn = f.max(axis=2), f.min(axis=2)
    return (mx > 60) & ((mx - mn) < 45)


def _rows_extent(mask: np.ndarray, min_px: int = 3):
    rows = np.nonzero(mask.sum(axis=1) >= min_px)[0]
    return (int(rows.min()), int(rows.max())) if len(rows) else (None, None)


def _scaled_mask(mask: np.ndarray, s: float) -> np.ndarray:
    if abs(s - 1) < 1e-6:
        return mask
    h, w = mask.shape
    img = Image.fromarray((mask * 255).astype(np.uint8)).resize((round(w * s), round(h * s)), Image.BILINEAR)
    return np.asarray(img) > 127


def _best_shift(a: np.ndarray, b: np.ndarray, max_dx: int, dy_center: int, dy_radius: int):
    """Сдвиг (dx, dy), при котором b лучше всего ложится на a, и качество совпадения 0..1."""
    H, W = a.shape[0] + b.shape[0], a.shape[1] + b.shape[1]
    c = np.fft.irfft2(np.fft.rfft2(a, (H, W)) * np.conj(np.fft.rfft2(b, (H, W))), (H, W))
    dy = np.arange(H); dy = np.where(dy > H // 2, dy - H, dy)
    dx = np.arange(W); dx = np.where(dx > W // 2, dx - W, dx)
    ok = (np.abs(dy - dy_center) <= dy_radius)[:, None] & (np.abs(dx) <= max_dx)[None, :]
    c = np.where(ok, c, -np.inf)
    iy, ix = np.unravel_index(int(np.argmax(c)), c.shape)
    norm = float(np.sqrt(a.sum() * b.sum())) or 1.0
    return int(dx[ix]), int(dy[iy]), float(c[iy, ix]) / norm


def align_second(a_rgb: np.ndarray, b_rgb: np.ndarray):
    """
    Масштаб и сдвиг второго кадра так, чтобы совпала опора: нижняя полоса рисунка
    (пол, ступни, ножки скамьи, основание тренажёра). Тогда в анимации двигается
    только то, что двигается в упражнении, а пол стоит на месте.
    При сомнительном совпадении возвращает «без изменений».
    """
    ma, mb = line_mask(a_rgb), line_mask(b_rgb)
    top_a, floor_a = _rows_extent(ma)
    if floor_a is None or _rows_extent(mb)[1] is None:
        return 1.0, 0, 0, 0.0
    band = max(24, int(0.22 * (floor_a - top_a)))
    margin = max(12, band // 2)
    # Нижняя линия (пол, подошвы, опоры стойки) почти всегда самая надёжная: ищем сдвиг
    # только в нескольких пикселях от неё, иначе совпадение тянут на себя ноги или корпус.
    dy_radius = max(8, band // 12)
    a_top = max(0, floor_a - band)
    A = _dilate(ma[a_top:floor_a + 1], 2).astype(np.float32)
    best = (1.0, 0, 0, -1.0)
    for s in np.arange(0.94, 1.0601, 0.01):
        mbs = _scaled_mask(mb, s)
        floor_b = _rows_extent(mbs)[1]
        if floor_b is None:
            continue
        y0 = max(0, floor_b - band - margin)
        y1 = min(mbs.shape[0], floor_b + 1 + margin)
        B = _dilate(mbs[y0:y1], 2).astype(np.float32)
        expected = (floor_a - floor_b) - a_top + y0      # сдвиг, при котором нижние строки совпадают
        dx, dyl, q = _best_shift(A, B, max_dx=int(0.2 * a_rgb.shape[1]), dy_center=expected, dy_radius=dy_radius)
        if q > best[3]:
            best = (float(s), dx, a_top - y0 + dyl, q)
    if best[3] < 0.15:
        return 1.0, 0, 0, max(best[3], 0.0)
    return best


# Ступни в двух кадрах стоят по-разному, поэтому совмещение по полу сдвигает фигуру вбок.
# Для них кадры совмещаются по нижней точке и по горизонтали:
#   "mass" — по центру всей фигуры (симметричные движения: руки и ноги расходятся в стороны);
#   "head" — по голове (бег на месте: колени поднимаются по очереди и тянут центр в сторону).
CENTER_ALIGN = {"jumping_jack": "mass", "high_knees": "head"}


def align_by_center(a_rgb: np.ndarray, b_rgb: np.ndarray, mode: str = "mass"):
    out = []
    for rgb in (a_rgb, b_rgb):
        m = line_mask(rgb) | (rgb.max(axis=2) > INK_LEVEL)
        ys, xs = np.nonzero(m)
        if mode == "head":
            top = ys.min() + int(0.04 * (ys.max() - ys.min()))
            xs = xs[ys <= top]
        out.append((float(xs.mean()), int(ys.max())))
    (cxa, fa), (cxb, fb) = out
    return 1.0, int(round(cxa - cxb)), fa - fb, 1.0


def apply_alignment(a: np.ndarray, b: np.ndarray, s: float, dx: int, dy: int):
    """Кладёт оба RGBA-кадра на общий холст: b масштабирован на s и сдвинут на (dx, dy)."""
    bi = Image.fromarray(b, "RGBA")
    if abs(s - 1) > 1e-6:
        bi = bi.resize((round(b.shape[1] * s), round(b.shape[0] * s)), Image.LANCZOS)
    x0, y0 = min(0, dx), min(0, dy)
    x1, y1 = max(a.shape[1], dx + bi.width), max(a.shape[0], dy + bi.height)
    ca = Image.new("RGBA", (x1 - x0, y1 - y0), (0, 0, 0, 0))
    cb = Image.new("RGBA", (x1 - x0, y1 - y0), (0, 0, 0, 0))
    ca.paste(Image.fromarray(a, "RGBA"), (-x0, -y0))
    cb.paste(bi, (dx - x0, dy - y0))
    return np.asarray(ca), np.asarray(cb)


def bbox(rgba: np.ndarray):
    ys, xs = np.nonzero(rgba[..., 3] > 12)
    if len(xs) == 0:
        return None
    return xs.min(), ys.min(), xs.max() + 1, ys.max() + 1


def frame_pair(a: np.ndarray, b: np.ndarray):
    """Общая рамка для двух кадров, дополненная до 4:3."""
    h = max(a.shape[0], b.shape[0])
    w = max(a.shape[1], b.shape[1])
    canvas = []
    for f in (a, b):
        c = np.zeros((h, w, 4), np.uint8)
        c[: f.shape[0], : f.shape[1]] = f
        canvas.append(c)
    boxes = [bb for bb in (bbox(c) for c in canvas) if bb]
    if not boxes:
        return canvas
    x0 = min(bb[0] for bb in boxes); y0 = min(bb[1] for bb in boxes)
    x1 = max(bb[2] for bb in boxes); y1 = max(bb[3] for bb in boxes)
    bw, bh = x1 - x0, y1 - y0
    bw2, bh2 = bw * (1 + 2 * MARGIN), bh * (1 + 2 * MARGIN)
    if bw2 / bh2 < OUT_W / OUT_H:
        bw2 = bh2 * OUT_W / OUT_H
    else:
        bh2 = bw2 * OUT_H / OUT_W
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    box = (int(round(cx - bw2 / 2)), int(round(cy - bh2 / 2)), int(round(cx + bw2 / 2)), int(round(cy + bh2 / 2)))
    out = []
    for c in canvas:
        img = Image.fromarray(c, "RGBA").crop(box)  # за краями Pillow добавит прозрачность
        out.append(img.resize((OUT_W, OUT_H), Image.LANCZOS))
    return out


def load_rgb(path: pathlib.Path) -> np.ndarray:
    return np.asarray(Image.open(path).convert("RGB"))


def save(img: Image.Image, path: pathlib.Path):
    img.save(path, "WEBP", quality=84, method=6)


# Готовые кадры этих упражнений правились отдельно и лучше исходников в images: --force их не трогает.
HAND_MADE = {"barbell_bench_press", "side_plank"}


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    force = "--force" in sys.argv
    align = "--no-align" not in sys.argv
    only = None
    if "--only" in sys.argv:
        only = set(sys.argv[sys.argv.index("--only") + 1].split(","))
        force = True
    known = {e["id"] for e in json.loads(DB.read_text(encoding="utf-8"))["exercises"]}
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    singles, pairs = {}, {}
    for p in sorted(SRC_DIR.glob("*.png")):
        m = re.fullmatch(r"(.+)_([12])", p.stem)
        if m and m.group(1) in known:
            singles.setdefault(m.group(1), {})[int(m.group(2))] = p
        elif p.stem in known:
            pairs[p.stem] = p
        else:
            print(f"  пропуск: {p.name} — нет такого упражнения в базе")

    done = 0
    for ex_id in sorted(set(pairs) | set(singles)):
        if only is not None and ex_id not in only:
            continue
        if only is None and ex_id in HAND_MADE:
            print(f"  {ex_id}: готовые кадры правлены отдельно, пропуск (нужно заново — --only {ex_id})")
            continue
        out1, out2 = OUT_DIR / f"{ex_id}_1.webp", OUT_DIR / f"{ex_id}_2.webp"
        if ex_id in singles and len(singles[ex_id]) == 2:
            srcs = [singles[ex_id][1], singles[ex_id][2]]
            if not force and out1.exists() and all(out1.stat().st_mtime > s.stat().st_mtime for s in srcs):
                continue
            print(f"  {ex_id}: два отдельных кадра")
            rgb_a, rgb_b = (load_rgb(s) for s in srcs)
        elif ex_id in pairs:
            src = pairs[ex_id]
            if not force and out1.exists() and out1.stat().st_mtime > src.stat().st_mtime:
                continue
            print(f"  {ex_id}: две панели")
            rgb_a, rgb_b = split_panels(load_rgb(src))
        else:
            print(f"  {ex_id}: есть только один отдельный кадр, нужен второй")
            continue
        a, b = to_rgba(rgb_a), to_rgba(rgb_b)
        if align:
            sc, dx, dy, q = (align_by_center(rgb_a, rgb_b, CENTER_ALIGN[ex_id]) if ex_id in CENTER_ALIGN
                             else align_second(rgb_a, rgb_b))
            if (sc, dx, dy) != (1.0, 0, 0):
                print(f"    совмещено: масштаб {sc:.3f}, сдвиг {dx:+d}, {dy:+d} px (совпадение {q:.2f})")
                a, b = apply_alignment(a, b, sc, dx, dy)
            else:
                print(f"    совмещать не нужно (совпадение {q:.2f})")
        f1, f2 = frame_pair(a, b)
        save(muscles_red(f1), out1)
        save(muscles_red(f2), out2)
        done += 1

    ready = {p.stem.rsplit("_", 1)[0] for p in OUT_DIR.glob("*_1.webp")}
    missing = sorted(known - ready)
    print(f"Обработано: {done}. Готово в приложении: {len(ready)} из {len(known)}.")
    if missing:
        print("Ещё нет картинок: " + ", ".join(missing))


if __name__ == "__main__":
    main()

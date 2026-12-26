"""Картинки для Google Play: значок и обложка. Запуск из корня репозитория: python tools/store/render.py
Рисует HTML в Chrome без окна; шрифт, знак и рисунки упражнений — те же, что в приложении."""
import base64, io, os, subprocess, tempfile
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'store', 'graphics')
CHROME = os.environ.get('CHROME', 'C:/Program Files/Google/Chrome/Application/chrome.exe')
EX = os.path.join(ROOT, 'app/src/main/assets/exercises')
FONT = os.path.join(ROOT, 'app/src/main/res/font')


def uri(path, mime):
    return f'data:{mime};base64,' + base64.b64encode(open(path, 'rb').read()).decode()


def drawing(name):
    """Рисунок упражнения без пустых полей."""
    im = Image.open(os.path.join(EX, name + '.webp')).convert('RGBA')
    im = im.crop(im.split()[-1].point(lambda a: 255 if a > 12 else 0).getbbox())
    buf = io.BytesIO()
    im.save(buf, 'PNG')
    return 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode(), im.size


CSS = f'''
@font-face {{ font-family: Semi; src: url({uri(os.path.join(FONT, 'sofia_semi.ttf'), 'font/ttf')}); font-weight: 100 900; }}
* {{ box-sizing: border-box; margin: 0; }}
html, body {{ overflow: hidden; }}
body {{ font-family: Semi; -webkit-font-smoothing: antialiased; }}
'''


def mark(size, ring='#fff', lime='#C5F82A'):
    """Диск штанги: тот же знак, что BrandMark в приложении."""
    import math
    def arc(a, sweep, c):
        p = lambda d: (50 + 40 * math.cos(math.radians(d)), 50 + 40 * math.sin(math.radians(d)))
        (x1, y1), (x2, y2) = p(a), p(a + sweep)
        return f'<path d="M{x1:.3f} {y1:.3f}A40 40 0 {int(sweep > 180)} 1 {x2:.3f} {y2:.3f}" fill="none" stroke="{c}" stroke-width="20"/>'
    return f'<svg width="{size}" height="{size}" viewBox="0 0 100 100">{arc(34, 232, ring)}{arc(-86, 112, lime)}<circle cx="50" cy="50" r="10" fill="{ring}"/></svg>'


def shoot(html, w, h, out):
    tmp = tempfile.mkdtemp(prefix='kuwat_store_')
    page = os.path.join(tmp, 'p.html')
    open(page, 'w', encoding='utf-8').write(f'<!doctype html><meta charset="utf-8"><style>{CSS}</style>{html}')
    png = os.path.join(tmp, 'p.png')
    # Окно выше нужного: Chrome без окна отдаёт под страницу меньше, чем просили.
    subprocess.run([CHROME, '--headless=new', '--disable-gpu', '--hide-scrollbars', f'--user-data-dir={tmp}/chrome', '--force-device-scale-factor=1',
                    f'--window-size={w},{h + 200}', f'--screenshot={png}', 'file:///' + page.replace('\\', '/')], check=True, capture_output=True, timeout=60)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    Image.open(png).convert('RGB').crop((0, 0, w, h)).save(out, optimize=True)
    print(os.path.relpath(out, ROOT), w, h, os.path.getsize(out) // 1024, 'КБ')


def icon(out):
    # Google сам скругляет углы, поэтому фон до края. Знак чуть крупнее, чем в значке приложения: там поля съедает маска.
    shoot(f'<div style="width:512px;height:512px;background:linear-gradient(#262C32,#0B0D0F);display:grid;place-items:center">{mark(330)}</div>', 512, 512, out)


COVER = {
    'ru': 'Дневник тренировок<br>и питания для зала и дома',
    'en': 'Workout and food log<br>for the gym and at home',
    'tr': 'Salonda ve evde antrenman<br>ve beslenme günlüğü',
}


def cover(lang, out):
    (a, sa), (b, sb) = drawing('barbell_back_squat_2'), drawing('barbell_back_squat_1')
    k = 400 / max(sa[1], sb[1])
    shoot(f'''<div style="position:relative;width:1024px;height:500px;background:linear-gradient(100deg,#0B0D0F 30%,#1B2026);color:#fff">
      <div style="position:absolute;left:64px;top:0;height:500px;width:420px;display:flex;flex-direction:column;justify-content:center">
        <div style="display:flex;align-items:center;gap:20px">{mark(68)}<div style="font-size:78px;font-weight:600;letter-spacing:-1px;line-height:1">KuwatUp</div></div>
        <div style="font-size:33px;font-weight:450;line-height:1.28;color:#C6CED6;margin-top:26px">{COVER[lang]}</div>
      </div>
      <img src="{a}" style="position:absolute;left:470px;bottom:52px;width:{sa[0] * k:.0f}px;opacity:.45">
      <img src="{b}" style="position:absolute;right:40px;bottom:52px;width:{sb[0] * k:.0f}px">
    </div>''', 1024, 500, out)


if __name__ == '__main__':
    icon(os.path.join(OUT, 'icon-512.png'))
    for lang in COVER:
        cover(lang, os.path.join(OUT, f'cover-{lang}.png'))

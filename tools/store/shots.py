"""Снимки экрана для Google Play: заголовок и настоящий экран приложения, 1080 × 1920.
python tools/store/shots.py <папка>: в папке лежат ru-1.png … tr-8.png, снятые с телефона 1080 × 2400."""
import base64, io, os, sys
from concurrent.futures import ThreadPoolExecutor
from PIL import Image
from render import OUT, shoot

BAR = 128  # строка состояния: в магазине она лишняя

# Номер снимка, помещать ли экран целиком, заголовок по языкам. Порядок — как на странице магазина.
SHOTS = [
    (1, False, {'ru': 'Тренировки, питание и вес на одном экране', 'en': 'Workouts, food and weight on one screen', 'tr': 'Antrenman, beslenme ve kilo tek ekranda'}),
    (2, False, {'ru': 'Видно, какие мышцы поработали', 'en': 'See which muscles did the work', 'tr': 'Hangi kasların çalıştığını görün'}),
    (3, True, {'ru': 'Подходы, вес и отдых под рукой', 'en': 'Sets, weight and rest timer at hand', 'tr': 'Set, ağırlık ve dinlenme süresi elinizin altında'}),
    (4, False, {'ru': '91 упражнение с рисунками и техникой', 'en': '91 exercises with drawings and technique', 'tr': 'Çizimleri ve tekniğiyle 91 egzersiz'}),
    (8, False, {'ru': 'Программа под вашу цель, для зала и дома', 'en': 'A plan for your goal, at the gym or at home', 'tr': 'Hedefinize uygun program, salonda veya evde'}),
    (5, False, {'ru': 'Калории, белок и вода под вашу цель', 'en': 'Calories, protein and water for your goal', 'tr': 'Hedefinize göre kalori, protein ve su'}),
    (6, False, {'ru': 'Витамины и минералы из вашей еды', 'en': 'Vitamins and minerals from your food', 'tr': 'Yediklerinizden vitamin ve mineraller'}),
    (7, False, {'ru': 'Вес и уровень силы день за днём', 'en': 'Your weight and strength level over time', 'tr': 'Kilonuz ve kuvvet seviyeniz zaman içinde'}),
]


def page(src, whole, title):
    im = Image.open(src).convert('RGB')
    im = im.crop((0, BAR, im.width, im.height))
    buf = io.BytesIO()
    im.save(buf, 'PNG')
    data = 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()
    wide = 690 if whole else 900
    return f'''<div style="position:relative;width:1080px;height:1920px;background:linear-gradient(#232A31,#0F1215 70%);color:#fff;overflow:hidden">
      <div style="position:absolute;left:90px;right:90px;top:0;height:372px;display:flex;align-items:center">
        <div style="font-size:78px;font-weight:600;line-height:1.12;letter-spacing:-.8px;text-wrap:balance">{title}</div></div>
      <div style="position:absolute;left:{(1080 - wide) // 2}px;top:372px;width:{wide}px;border-radius:54px;overflow:hidden;box-shadow:0 0 0 3px #39424B,0 30px 80px #0008">
        <img src="{data}" style="display:block;width:100%"></div>
    </div>'''


def main(raw):
    jobs = [(lang, i, n, whole, names[lang]) for i, (n, whole, names) in enumerate(SHOTS, 1) for lang in names]
    def run(j):
        lang, i, n, whole, title = j
        shoot(page(os.path.join(raw, f'{lang}-{n}.png'), whole, title), 1080, 1920, os.path.join(OUT, lang, f'{i}.png'))
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(run, jobs))


if __name__ == '__main__':
    main(sys.argv[1])

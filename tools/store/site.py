"""Страницы KuwatUp для интернета: главная, политика конфиденциальности, удаление аккаунта. Запуск: python tools/store/site.py

Политику берёт из app/src/main/assets/legal — те же файлы показывает само приложение, поэтому тексты не расходятся.
Пишет в docs/, откуда их отдаёт GitHub Pages: /, /privacy/, /delete-account/. Английская страница главная, рядом ru.html и tr.html."""
import base64, html, io, os, re

from fontTools import subset
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'docs')
LEGAL = os.path.join(ROOT, 'app/src/main/assets/legal')
LANGS = {'en': 'English', 'ru': 'Русский', 'tr': 'Türkçe'}
CONTACT = open(os.path.join(LEGAL, 'contact.txt'), encoding='utf-8').read().strip()
LINK = f'<a href="{"mailto:" if "@" in CONTACT else ""}{CONTACT}">{CONTACT.removeprefix("https://")}</a>'

HOME = {
    'en': ('Workout and food log for the gym and at home',
           ['KuwatUp builds a training plan around your goal, shows every exercise with a drawing and logs your sets. Your food diary, water, body weight and measurements are in the same place.',
            'It works offline and has no ads. The interface is in English, Russian and Turkish. Android 8.0 or newer, for people aged 16 and over.',
            'KuwatUp is not a medical device and does not diagnose or treat. Talk to a doctor before you start training, dieting, fasting or taking supplements.']),
    'ru': ('Дневник тренировок и питания для зала и дома',
           ['KuwatUp собирает программу под вашу цель, показывает каждое упражнение на рисунке и записывает подходы. Дневник питания, вода, вес и замеры лежат там же.',
            'Работает без интернета и без рекламы, на русском, английском и турецком. Нужен Android 8.0 или новее. Приложение рассчитано на людей от 16 лет.',
            'KuwatUp не медицинское изделие: не ставит диагнозов и не лечит. Перед началом тренировок, диеты, поста или приёма добавок посоветуйтесь с врачом.']),
    'tr': ('Salonda ve evde antrenman ve beslenme günlüğü',
           ['KuwatUp hedefinize göre antrenman programı hazırlar, her egzersizi çizimle gösterir ve setlerinizi kaydeder. Beslenme günlüğü, su, kilo ve ölçüler de aynı yerde.',
            'İnternetsiz çalışır, reklam yoktur. Türkçe, İngilizce ve Rusça kullanılabilir. Android 8.0 veya üzeri gerekir. Uygulama 16 yaş ve üzeri kişiler içindir.',
            'KuwatUp tıbbi cihaz değildir: teşhis koymaz ve tedavi etmez. Antrenmana, diyete, oruca veya takviyelere başlamadan önce doktorunuza danışın.']),
}

DELETE = {
    'en': ('Deleting your KuwatUp account', [
        '# In the app',
        'Open Profile, then Settings, then Account, and tap “Delete account”. If you are signed out, sign in to that account first. The records on the server, your name and email are deleted right away.',
        '# Without the app',
        'Write to {contact} from the email you signed in with and ask to delete the account. We will do it within 30 days.',
        '# What is deleted',
        'All synced records: workouts and heart rate, training program, nutrition, water, supplements, body weight and measurements, profile, fasting days and city. Also your name, email and profile picture link.',
        '# What stays',
        'A technical mark stays on the server with no time limit: the account ID and the time of deletion, with no records, name or email. It stops an old sign-in on another phone from writing the data back. Copies in Google’s backups are gone within 180 days.',
        '# Records on the phone',
        'They are not touched. To delete them, delete the app. If Android backup is on, remove the copy in the phone settings: Google, Backup.']),
    'ru': ('Как удалить аккаунт KuwatUp', [
        '# В приложении',
        'Откройте «Профиль», вкладку «Настройки», потом «Аккаунт» и нажмите «Удалить аккаунт». Если вы вышли из аккаунта, сначала войдите в него. Записи на сервере, имя и почта удаляются сразу.',
        '# Без приложения',
        'Напишите на {contact} с той почты, через которую входили, и попросите удалить аккаунт. Мы сделаем это в течение 30 дней.',
        '# Что удаляется',
        'Все записи, которые синхронизировались: тренировки и пульс, программа, питание, вода, добавки, вес и замеры, профиль, дни поста и город. А также имя, почта и ссылка на фото профиля.',
        '# Что остаётся',
        'На сервере бессрочно остаётся служебная отметка: номер аккаунта и время удаления, без записей, имени и почты. Она не даёт старому входу на другом телефоне записать данные снова. Из резервных копий Google данные уходят в срок до 180 дней.',
        '# Записи на телефоне',
        'Их это не трогает. Чтобы удалить и их, удалите приложение. Если включено резервное копирование Android, копию можно убрать в настройках телефона: Google, «Резервное копирование».']),
    'tr': ('KuwatUp hesabını silme', [
        '# Uygulamada',
        'Profil, Ayarlar, ardından Hesap bölümünü açın ve “Hesabı sil” seçeneğine dokunun. Hesaptan çıktıysanız önce o hesaba girin. Sunucudaki kayıtlar, adınız ve e-postanız hemen silinir.',
        '# Uygulama olmadan',
        'Giriş yaptığınız e-postadan {contact} adresine yazıp hesabın silinmesini isteyin. 30 gün içinde sileriz.',
        '# Neler silinir',
        'Eşitlenen tüm kayıtlar: antrenmanlar ve nabız, antrenman programı, beslenme, su, takviyeler, kilo ve ölçüler, profil, oruç günleri ve şehir. Ayrıca ad, e-posta ve profil fotoğrafı bağlantısı.',
        '# Ne kalır',
        'Sunucuda süresiz olarak teknik bir işaret kalır: hesap numarası ve silme zamanı; içinde kayıt, ad veya e-posta yoktur. Bu işaret, başka bir telefondaki eski girişin verileri yeniden yazmasını önler. Google yedeklerindeki kopyalar 180 gün içinde silinir.',
        '# Telefondaki kayıtlar',
        'Bunlara dokunulmaz. Silmek için uygulamayı kaldırın. Android yedeği açıksa kopyayı telefon ayarlarında Google, Yedekleme bölümünden silebilirsiniz.']),
}

WORDS = {'en': ('Privacy policy', 'Account deletion', 'Source code on GitHub'), 'ru': ('Политика конфиденциальности', 'Удаление аккаунта', 'Код на GitHub'),
         'tr': ('Gizlilik politikası', 'Hesabı silme', 'GitHub’daki kaynak kod')}

CSS = '''
@font-face{font-family:Kuwat;src:url(%(up)ssite.woff) format("woff");font-weight:100 900;font-display:swap}
:root{color-scheme:light dark;--ground:#ECEFF2;--ink:#12171B;--soft:#4B565F;--line:#D3D9DE;--ring:#12171B;--lime:#8DBF00;--pair:#12171B}
@media(prefers-color-scheme:dark){:root{--ground:#14181C;--ink:#F2F4F6;--soft:#AEB8C1;--line:#2B3238;--ring:#fff;--lime:#C5F82A;--pair:#fff}}
*{box-sizing:border-box;margin:0}
body{font-family:Kuwat,system-ui,sans-serif;font-size:18px;line-height:1.55;background:var(--ground);color:var(--ink);padding:28px 24px 72px}
main,header,footer{max-width:660px;margin:0 auto}
header{display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:12px 24px;margin-bottom:56px}
.name{display:flex;align-items:center;gap:10px;font-size:22px;font-weight:600;color:inherit;text-decoration:none}
nav{display:flex;gap:18px;font-size:16px}
nav a,footer a{color:var(--soft)}
nav a[aria-current]{color:var(--ink);text-decoration:none}
h1{font-size:clamp(30px,6vw,42px);line-height:1.14;font-weight:600;letter-spacing:-.01em;margin-bottom:28px;text-wrap:balance}
h2{font-size:21px;line-height:1.3;font-weight:600;margin:36px 0 8px}
p{margin-bottom:14px;color:var(--soft);overflow-wrap:anywhere}
a{color:var(--ink);text-underline-offset:3px;text-decoration-thickness:1px}
a:focus-visible{outline:2px solid var(--ink);outline-offset:4px;border-radius:2px}
.pair{display:flex;align-items:flex-end;gap:6%%;margin:0 0 40px}
.pair img{width:44%%;max-width:250px;height:auto}
.pair img:first-child{opacity:.45}
@media(prefers-color-scheme:light){.pair img{filter:invert(1) hue-rotate(180deg)}}
footer{margin-top:56px;padding-top:20px;border-top:1px solid var(--line);display:flex;flex-wrap:wrap;gap:8px 22px;font-size:16px}
'''

MARK = '''<svg width="30" height="30" viewBox="0 0 100 100" aria-hidden="true"><g fill="none" stroke-width="20"><path d="M83.162 72.368A40 40 0 1 1 47.210 10.097" stroke="var(--ring)"/><path d="M52.790 10.097A40 40 0 0 1 85.952 67.535" stroke="var(--lime)"/></g><circle cx="50" cy="50" r="10" fill="var(--ring)"/></svg>'''


def file(lang):
    return 'index.html' if lang == 'en' else lang + '.html'


def write(folder, lang, title, body, about):
    up = '../' if folder else ''
    home = up + ('' if lang == 'en' else file(lang)) or './'
    links = ''.join(f'<a href="{"./" if l == "en" else file(l)}" hreflang="{l}" lang="{l}"{" aria-current=page" if l == lang else ""}>{n}</a>' for l, n in LANGS.items())
    privacy, delete, code = WORDS[lang]
    tail = '' if lang == 'en' else file(lang)
    page = f'''<!doctype html>
<html lang="{lang}">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{html.escape(title)}</title>
<meta name="description" content="{html.escape(about)}">
<link rel="icon" href="{up}site-icon.png">
<style>{CSS % {'up': up}}</style>
<header><a class="name" href="{home}">{MARK}KuwatUp</a><nav>{links}</nav></header>
<main>
{body}
</main>
<footer><a href="{up}privacy/{tail}">{privacy}</a><a href="{up}delete-account/{tail}">{delete}</a><a href="https://github.com/one4zero/kuwatup">{code}</a></footer>
</html>
'''
    path = os.path.join(OUT, folder, file(lang))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w', encoding='utf-8', newline='\n').write(page)
    return page


def text(parts):
    out = []
    for p in parts:
        p = html.escape(p, quote=False).replace('{contact}', LINK)
        out.append(f'<h2>{p[2:]}</h2>' if p.startswith('# ') else f'<p>{p}</p>')
    return '\n'.join(out)


def main():
    pages = []
    for lang in LANGS:
        title, parts = HOME[lang]
        pair = ''.join(f'<img src="squat-{n}.webp" width="{w}" height="{h}" alt="">' for n, (w, h) in SIZES.items())
        pages.append(write('', lang, 'KuwatUp', f'<div class="pair">{pair}</div>\n<h1>{title}</h1>\n{text(parts)}', title))
        raw = open(os.path.join(LEGAL, f'privacy.{lang}.txt'), encoding='utf-8').read().strip().split('\n\n')
        pages.append(write('privacy', lang, raw[0], f'<h1>{raw[0]}</h1>\n{text(raw[1:])}', raw[0]))
        title, parts = DELETE[lang]
        pages.append(write('delete-account', lang, title, f'<h1>{title}</h1>\n{text(parts)}', title))
    # Шрифт приложения, но только с нужными буквами: треть мегабайта ради трёх страниц ни к чему.
    opts = subset.Options(flavor='woff', layout_features=['*'])
    font = subset.load_font(os.path.join(ROOT, 'app/src/main/res/font/sofia_sans.ttf'), opts)
    s = subset.Subsetter(opts)
    s.populate(text=''.join(sorted(set(''.join(pages)))))
    s.subset(font)
    subset.save_font(font, os.path.join(OUT, 'site.woff'), opts)
    Image.open(os.path.join(ROOT, 'store/graphics/icon-512.png')).resize((96, 96), Image.LANCZOS).save(os.path.join(OUT, 'site-icon.png'), optimize=True)
    open(os.path.join(OUT, '.nojekyll'), 'w').close()
    print(len(pages), 'страниц, шрифт', os.path.getsize(os.path.join(OUT, 'site.woff')) // 1024, 'КБ')


SIZES = {}
for n in ('2', '1'):
    im = Image.open(os.path.join(ROOT, f'app/src/main/assets/exercises/barbell_back_squat_{n}.webp')).convert('RGBA')
    im = im.crop(im.split()[-1].point(lambda a: 255 if a > 12 else 0).getbbox())
    im = im.resize((round(im.width * .75), round(im.height * .75)), Image.LANCZOS)
    os.makedirs(OUT, exist_ok=True)
    im.save(os.path.join(OUT, f'squat-{n}.webp'), quality=88)
    SIZES[n] = im.size

if __name__ == '__main__':
    main()

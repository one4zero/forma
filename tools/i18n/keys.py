"""Тексты приложения и их переводы. Запуск из корня репозитория:

  python tools/i18n/keys.py            — чего не хватает и что лишнее в assets/i18n
  python tools/i18n/keys.py --prune    — убрать из словарей то, чего в коде больше нет

Ключ словаря — русский текст. Он берётся из вызовов t("…"), k("…") и plural(…) в коде, из упражнений и продуктов в
assets/data. То же самое при каждой сборке проверяет I18nTest."""
import glob, json, os, re, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
SRC = os.path.join(ROOT, 'app/src/main/java/com/trenapp')
ASSETS = os.path.join(ROOT, 'app/src/main/assets')
CYR = re.compile('[А-Яа-яЁё]')


def literal(s, i):
    """Строка Kotlin с позиции i: (её текст, конец). Подстановок внутри t() нет, они идут отдельными аргументами."""
    if s.startswith('"""', i):
        j = s.index('"""', i + 3)
        return s[i + 3:j], j + 3
    out, i = [], i + 1
    while s[i] != '"':
        if s[i] == '\\':
            c = s[i + 1]
            if c == 'u':
                out.append(chr(int(s[i + 2:i + 6], 16)))
                i += 6
                continue
            out.append({'n': '\n', 't': '\t'}.get(c, c))
            i += 2
            continue
        assert s[i] != '$', 'подстановка внутри t(): ' + s[i - 60:i + 40]
        out.append(s[i])
        i += 1
    return ''.join(out), i + 1


def joined(s, i):
    """Одна строка или несколько через плюс."""
    text, i = literal(s, i)
    while True:
        m = re.compile(r'\s*\+\s*(?=")').match(s, i)
        if not m:
            return text, i
        more, i = literal(s, m.end())
        text += more


def of_code():
    """Ключ → где встретился."""
    keys = {}
    for f in sorted(glob.glob(SRC + '/**/*.kt', recursive=True)):
        s = open(f, encoding='utf-8').read()
        rel = os.path.relpath(f, SRC).replace('\\', '/')
        code = re.sub(r'/\*.*?\*/', lambda m: re.sub(r'[^\n]', ' ', m[0]), s, flags=re.S)
        for m in re.finditer(r'(?<![\w.])(t|k)\((?=\s*")', code):
            if rel == 'i18n/I18n.kt' or code[code.rfind('\n', 0, m.start()) + 1:m.start()].lstrip().startswith('//'):
                continue
            i = m.end()
            while code[i].isspace():
                i += 1
            text, _ = joined(s, i)
            if CYR.search(text):
                keys.setdefault(text, []).append((rel, s.count('\n', 0, m.start()) + 1))
        for m in re.finditer(r'(?<![\w.])plural\([^"]*?(?=")', code):
            if rel == 'i18n/I18n.kt':
                continue
            forms, i = [], m.end()
            for _ in range(3):
                i = s.index('"', i)
                w, i = literal(s, i)
                forms.append(w)
            keys.setdefault('|'.join(forms), []).append((rel, s.count('\n', 0, m.start()) + 1))
    return keys


def of_data():
    keys = {}
    data = lambda n: json.load(open(f'{ASSETS}/data/{n}.json', encoding='utf-8'))
    for e in data('exercises')['exercises']:
        for x in [e['name']] + e['steps'] + e.get('tips', []) + e.get('mistakes', []) + e.get('cautions', []):
            keys.setdefault(x, []).append(('exercises.json', e['id']))
    for f in data('foods')['foods']:
        for x in (f['name'], f['cat'], f.get('sn', '')):
            if x:
                keys.setdefault(x, []).append(('foods.json', f['key']))
        # «1 стакан» — это ещё и «2 × стакан»
        unit = re.sub(r'^1 ', '', f.get('sn', ''))
        if unit:
            keys.setdefault(unit, []).append(('foods.json', f['key']))
    keys.setdefault('{0} шт', []).append(('foods.json', 'portion'))
    return keys


def all_keys():
    keys = of_code()
    for k, v in of_data().items():
        keys.setdefault(k, []).extend(v)
    return keys


def esc(s):
    return s.replace('\n', '\\n')


def read(lang):
    p = f'{ASSETS}/i18n/{lang}.tsv'
    if not os.path.exists(p):
        return {}
    return dict(tuple(x.replace('\\n', '\n') for x in l.rstrip('\n').split('\t')) for l in open(p, encoding='utf-8', newline='\n') if '\t' in l)


def write(lang, words):
    os.makedirs(f'{ASSETS}/i18n', exist_ok=True)
    with open(f'{ASSETS}/i18n/{lang}.tsv', 'w', encoding='utf-8', newline='\n') as f:
        for k in words:
            f.write(esc(k) + '\t' + esc(words[k]) + '\n')


def problems(ru, x):
    """Что не так с переводом x."""
    out = []
    holes = lambda s: sorted(re.findall(r'\{\d+\}', s))
    if '|' not in ru and holes(ru) != holes(x):
        out.append('подстановки')
    if CYR.search(x):
        out.append('кириллица')
    if '—' in x:
        out.append('тире')
    if (ru[:1] == ' ') != (x[:1] == ' ') and x[:1] not in ',.':
        out.append('пробел в начале')
    if (ru[-1:] == ' ') != (x[-1:] == ' '):
        out.append('пробел в конце')
    return out


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    keys = all_keys()
    print('текстов', len(keys), 'знаков', sum(map(len, keys)))
    for lang in ('en', 'tr'):
        have = read(lang)
        if '--prune' in sys.argv:
            write(lang, {k: have[k] for k in keys if k in have})
        miss = [k for k in keys if k not in have]
        print(lang, 'есть', len(have), 'не хватает', len(miss), 'лишних', len([k for k in have if k not in keys]))
        for k in miss[:40]:
            print('  нет:', keys[k][0], esc(k)[:110])
        bad = [(k, p) for k in have if k in keys and (p := problems(k, have[k]))]
        for k, p in bad[:60]:
            print('  плохо:', p, esc(k)[:80], '=>', esc(have[k])[:80])

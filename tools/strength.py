"""Ступени силы для domain/StrengthLevels.kt из открытой базы OpenPowerlifting (общественное достояние).

  python -I tools/strength.py openpowerlifting-latest.zip

Архив: https://data.openpowerlifting.org (около 170 МБ, скрипт читает его, не распаковывая, минуты две).
Берём первые соревнования каждого человека 18–39 лет без экипировки и с допинг-контролем: отношение лучшего подхода
к весу тела. «Средний» — десятый процентиль, «Продвинутый» — середина, «Элита» — девяностый, «Новичок» и «Любитель» —
треть и 55 % середины. На данных от 24 декабря 2026 года вышли числа, которые стоят в приложении."""
import csv
import io
import sys
import zipfile

LIFTS = (('присед', 'Best3SquatKg'), ('жим', 'Best3BenchKg'), ('тяга', 'Best3DeadliftKg'))
YOUNG = ('18-19', '20-23', '24-34', '35-39')


def number(s):
    try:
        return float(s)
    except ValueError:
        return None


def fits(r):
    if r['Equipment'] != 'Raw' or r['Sex'] not in ('M', 'F') or r['Tested'] != 'Yes':
        return False
    age = number(r['Age'])
    return 18 <= age < 40 if age is not None else r['AgeClass'] in YOUNG


first = {}
archive = zipfile.ZipFile(sys.argv[1])
with archive.open(next(n for n in archive.namelist() if n.endswith('.csv'))) as f:
    for r in csv.DictReader(io.TextIOWrapper(f, encoding='utf-8')):
        weight = number(r['BodyweightKg'])
        if not weight or weight < 40 or not fits(r):
            continue
        for lift, column in LIFTS:
            best = number(r[column])
            if best and best > 0:
                key = (r['Sex'], lift, r['Name'])
                if key not in first or r['Date'] < first[key][0]:
                    first[key] = (r['Date'], best / weight)

for sex in 'MF':
    for lift, _ in LIFTS:
        ratios = sorted(v for (s, l, _), (_, v) in first.items() if s == sex and l == lift)
        low, mid, high = (ratios[int(len(ratios) * p / 100)] for p in (10, 50, 90))
        steps = (mid / 3, mid * 0.55, low, mid, high)
        print(sex, lift, len(ratios), ', '.join(f'{x:.2f}' for x in steps))

"""Витамины, минералы и омега-3 встроенных продуктов из открытой базы USDA (FoodData Central, SR Legacy, CC0).

Скачайте FoodData_Central_sr_legacy_food_csv_2018-04.zip с fdc.nal.usda.gov, распакуйте и запустите:
    python -I tools/nutrients.py <папка с csv>
Скрипт дописывает поле "n" каждому продукту в app/src/main/assets/data/foods.json: сколько на 100 г продукта.
Записи соответствия — MAP: номер продукта USDA и сколько его граммов в 100 г нашего. Блюда собраны из продуктов.

Обогащённые продукты не берём: в США в муку, рис и молоко добавляют витамины и железо, у нас обычно нет.
Йода в базе нет, а селен зависит от почвы и в американском зерне намного выше: их не считаем.
"""
import csv
import json
import os
import sys

CODES = {
    'a': 1106, 'b1': 1165, 'b2': 1166, 'b6': 1175, 'b9': 1190, 'b12': 1178, 'c': 1162, 'd': 1114, 'e': 1109, 'k': 1185,
    'pp': 1167, 'ca': 1087, 'mg': 1090, 'fe': 1089, 'zn': 1095, 'kal': 1092,
}
DIGITS = {'a': 0, 'b1': 3, 'b2': 3, 'b6': 3, 'b9': 0, 'b12': 2, 'c': 1, 'd': 1, 'e': 2, 'k': 1, 'pp': 2, 'ca': 0, 'mg': 0, 'fe': 2, 'zn': 2, 'kal': 0, 'epa': 0, 'ala': 2}

# Сколько остаётся после готовки (USDA Table of Nutrient Retention Factors, округлённо).
BAKED = {'b1': .8, 'b2': .95, 'b6': .9, 'b9': .7, 'c': 0.0, 'pp': .95}
STEWED = {'b1': .8, 'b2': .95, 'b6': .9, 'b9': .65, 'c': .5, 'pp': .9}

FLOUR, RYE, OIL, BUTTER = 169761, 168886, 171025, 173430
CURD, SKIM, MILK2, MILK3 = 172181, 173432, 172205, 172217
MILK25 = {MILK2: 60, MILK3: 40}
MILK1 = {SKIM: 50, MILK2: 50}
COFFEE, TEA, WHEY = 171890, 173227, 173180


def mix(share, parts):
    return {k: v * share / 100 for k, v in parts.items()}


def plus(*many):
    out = {}
    for m in many:
        for k, v in m.items():
            out[k] = out.get(k, 0) + v
    return out


MAP = {
    'chicken_breast_raw': 171077, 'chicken_breast_boiled': 171478, 'chicken_breast_grilled': 171534,
    'chicken_thigh_raw': 173627, 'chicken_thigh_baked': 172388, 'turkey_breast_raw': 171098, 'beef_lean_raw': 173110,
    'beef_mince_raw': 171796, 'beef_liver_raw': 169451, 'salmon_raw': 175167, 'tuna_canned': 173709,
    # В образце USDA рыба с добавленной водой: пересчитано на наш белок.
    'pollock_raw': {175130: 130},
    'cod_raw': 171955, 'hake_raw': 173713, 'mackerel_raw': 175119, 'shrimp_boiled': 171971,
    'egg': 171287, 'egg_white': 172183,
    # Творога в базе нет, есть сухой обезжиренный: пересчитан на наш белок, жир добавлен сливочным маслом.
    'cottage_0': {CURD: 174}, 'cottage_5': {CURD: 166, BUTTER: 5.6}, 'cottage_9': {CURD: 161, BUTTER: 10.5},
    # Кефир из базы США обогащён витаминами A и D, поэтому берём молоко той же жирности.
    'milk_1': MILK1, 'milk_25': MILK25, 'kefir_1': MILK1, 'kefir_25': MILK25,
    'greek_yogurt_2': {170894: 85, BUTTER: 2.3}, 'cheese_hard': 171241, 'mozzarella': 170845,
    'sour_cream_15': {171257: 75, MILK2: 25}, 'butter': BUTTER,
    'buckwheat_dry': 170685, 'buckwheat_boiled': 170686, 'rice_dry': 169756, 'rice_boiled': {169757: 89},
    'oats_dry': 173904, 'oatmeal_water': {173904: 24}, 'pasta_dry': 168927, 'pasta_boiled': {168928: 71}, 'bulgur_dry': 170688,
    'lentils_dry': 172420, 'beans_canned': 173741, 'potato_raw': 170026, 'potato_boiled': 170440, 'potato_mashed': 168555,
    'bread_rye': ({RYE: 38, FLOUR: 12}, BAKED), 'bread_white': ({FLOUR: 70, OIL: 2}, BAKED), 'bread_whole': ({168893: 62, OIL: 2}, BAKED), 'lavash': 172816,
    'crispbread': 172739,
    'tomato': 170457, 'cucumber': 168409, 'cabbage': 169975, 'broccoli': 170379, 'carrot': 170393, 'bell_pepper': 170108,
    'onion': 170000, 'zucchini': 169291, 'beet': 169145, 'spinach': 168462, 'lettuce': 169249, 'mushrooms': 169251,
    'veg_mix_frozen': {170379: 30, 170393: 25, 170108: 15, 169291: 30}, 'avocado': 171705,
    'banana': 173944, 'apple': 171688, 'orange': 169097, 'pear': 169118, 'tangerine': 169105, 'kiwi': 168153, 'grapes': 174683,
    'blueberries': 171711, 'berries_frozen': {168173: 34, 167755: 33, 173950: 33}, 'dates': 171726, 'raisins': 168165,
    'dried_apricot': 173941,
    'almonds': 170567, 'walnuts': 170187, 'peanuts': 172430, 'cashew': 170162, 'peanut_butter': 172470, 'sunflower_seeds': 170562,
    'chia': 170554,
    'olive_oil': 171413, 'sunflower_oil': OIL, 'mayo': {OIL: 66, 171287: 8}, 'ketchup': 168556, 'soy_sauce': 174277, 'honey': 169640, 'sugar': 169655,
    'dark_chocolate': 170273, 'milk_chocolate': 167587,
    'oat_cookies': ({173904: 32, FLOUR: 30, OIL: 12, 169655: 25}, BAKED), 'ice_cream': 167573, 'chips': 169677,
    'coffee_black': COFFEE, 'orange_juice': 169100, 'cola': 174852, 'tea': TEA, 'tea_sugar': TEA,
    'coffee_milk': plus(mix(45, {COFFEE: 100}), mix(55, MILK25)), 'cappuccino': plus(mix(25, {COFFEE: 100}), mix(75, MILK25)),
    'compote': ({171688: 15}, STEWED),
    'borscht': ({169145: 12, 169975: 9, 170026: 9, 170393: 4, 170000: 4, 170459: 2, OIL: 1.5, 173110: 3}, STEWED),
    'pelmeni': ({FLOUR: 36, 171287: 3, 171796: 34, 170000: 6}, STEWED),
    'omelette': {172185: 85, **{k: v * .1 for k, v in MILK25.items()}, BUTTER: 5},
    'pilaf_chicken': ({169756: 21, 173627: 30, 170393: 15, 170000: 8, OIL: 4}, STEWED),
    'pizza': ({FLOUR: 40, 170845: 28, 170457: 20, OIL: 1.5}, BAKED),
    'shawarma': {172816: 30, 172388: 27, 169975: 13, 170457: 12, 168409: 11, OIL: 3.5, 168556: 2},
    'creatine': {},
}
# Состав зависит от марки, угадывать нельзя: у этих продуктов витамины не указаны.
UNKNOWN = {'whey', 'whey_water', 'whey_milk', 'protein_bar', 'gainer_water', 'bcaa', 'preworkout', 'isotonic', 'mineral_water'}

# Пробелы в записи USDA заполняем по ближайшему родственнику: сырое филе вместо гриля, мука вместо крупы,
# обогащённая пита вместо простой (в ней отличаются только витамины группы B и железо).
LIKE = {171534: 171077, 170685: 170687, 172816: 174915}
# USDA этого не измеряла, но в растениях B12, D и рыбьих жирных кислот нет, а в фасоли и шоколаде — витаминов A и C.
# Остальные пробелы остаются пробелами: кода у продукта нет, и приложение знает, что это «неизвестно», а не ноль.
ZERO = {173741: {'a'}, 170554: {'a', 'd', 'epa'}, 170273: {'c', 'd'}}

# Где образец USDA расходится с двумя европейскими таблицами в разы, берём норвежскую: Matvaretabellen 2026, Norwegian Food
# Safety Authority, CC BY 4.0, matvaretabellen.no. Витамина A в печени USDA намерила впятеро меньше, фолатов в чечевице — вчетверо больше.
# В хлебцы США добавляют фолиевую кислоту: оставлены только свои фолаты (та же запись USDA, вещество 1187).
OVERRIDE = {
    'beef_liver_raw': {'a': 23220, 'c': 25.0}, 'lentils_dry': {'b9': 118, 'mg': 96}, 'salmon_raw': {'d': 7.0}, 'mackerel_raw': {'d': 5.7},
    'crispbread': {'b9': 22},
}


def main():
    folder = sys.argv[1]
    need = {}
    for v in MAP.values():
        parts = v[0] if isinstance(v, tuple) else v
        for i in (parts if isinstance(parts, dict) else {parts: 100}):
            need[str(i)] = {}
            if i in LIKE:
                need[str(LIKE[i])] = {}
    with open(os.path.join(folder, 'food_nutrient.csv'), encoding='utf-8') as f:
        for r in csv.DictReader(f):
            if r['fdc_id'] in need and r['amount'] != '':
                need[r['fdc_id']][int(r['nutrient_id'])] = float(r['amount'])
    names = {}
    with open(os.path.join(folder, 'food.csv'), encoding='utf-8') as f:
        for r in csv.DictReader(f):
            names[r['fdc_id']] = r['description']
    gaps = {}

    def per100(i):
        n = need[str(i)]
        if not n:
            raise SystemExit(f'нет продукта {i}')
        if i in LIKE:
            n = {**need[str(LIKE[i])], **n}
        out = {}
        for code, nid in CODES.items():
            v = n.get(nid)
            if v is None and code == 'b9':
                v = n.get(1177)
            if v is None:
                if code not in ZERO.get(i, ()):
                    gaps.setdefault(i, []).append(code)
                v = 0.0
            out[code] = v
        # Норма витамина PP — в ниациновых эквивалентах: 60 мг триптофана дают 1 мг. Где триптофан не измерен, он около 1,1 % белка.
        out['pp'] += n[1210] * 1000 / 60 if 1210 in n else n.get(1003, 0) * 11 / 60
        out['epa'] = (n.get(1278, 0) + n.get(1272, 0)) * 1000
        out['ala'] = n.get(1404, n.get(1270, 0))
        if 1278 not in n and 1272 not in n and 'epa' not in ZERO.get(i, ()):
            gaps.setdefault(i, []).append('epa')
        if 1404 not in n and 1270 not in n:
            gaps.setdefault(i, []).append('ala')
        return out

    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'assets', 'data', 'foods.json')
    with open(path, encoding='utf-8') as f:
        root = json.load(f)
    check = []
    for food in root['foods']:
        key = food['key']
        food.pop('n', None)
        if key in UNKNOWN:
            continue
        v = MAP[key]
        parts, keep = v if isinstance(v, tuple) else (v, {})
        if not isinstance(parts, dict):
            parts = {parts: 100}
        total = dict.fromkeys(DIGITS, 0.0)
        kcal = 0.0
        for i, grams in parts.items():
            kcal += need[str(i)].get(1008, 0) * grams / 100
            for code, x in per100(i).items():
                total[code] += x * grams / 100 * keep.get(code, 1.0)
        blank = {c for i in parts for c in gaps.get(i, ())}
        food['n'] = {c: (round(total[c], d) if d else int(round(total[c]))) for c, d in DIGITS.items() if c not in blank}
        food['n'].update(OVERRIDE.get(key, {}))
        check.append((abs(kcal - food['kcal']) / max(food['kcal'], 30), key, round(kcal), food['kcal'], [names[str(i)][:44] for i in parts][:3]))
    # Одна запись — одна строка: так видно, что изменилось.
    items = [json.dumps(x, ensure_ascii=False) for x in root['foods']]
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write('{\n "version": %d,\n "foods": [\n  %s\n ]\n}\n' % (root['version'], ',\n  '.join(items)))
    if '-v' in sys.argv:
        for c in sorted(check, reverse=True)[:25]:
            print('%3d%% %s: %s против %s %s' % (c[0] * 100, *c[1:]))
        for i, g in gaps.items():
            print(i, names[str(i)][:60], g)
    print('продуктов', len(root['foods']), 'с составом', len(check))


main()

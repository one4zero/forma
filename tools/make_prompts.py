"""Собирает images/PROMPTS.md и images/PROMPTS_SEPARATE.md из базы упражнений.

Запуск из корня проекта:  python tools/make_prompts.py
"""
import json
import sys
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/assets/data/exercises.json"
OUT = ROOT / "images/PROMPTS.md"
OUT_SEPARATE = ROOT / "images/PROMPTS_SEPARATE.md"
OUT_REDO = ROOT / "images/PROMPTS_REDO.md"
OUT_FIX = ROOT / "images/PROMPTS_FIX.md"

# Картинки, на которых техника нарисована неверно (разбор от 13.12.2026), и что именно не так.
REDO = {
    "dumbbell_fly": "нарисовано сидя, а упражнение делается лёжа: так нагрузка уходит в плечи",
    "deadlift": "гриф стоит перед носками, а должен быть над серединой стопы у голеней",
    "rear_delt_fly": "руки идут вперёд к голове, как подъём перед собой, а должны идти в стороны",
    "cable_crunch": "таз садится на пятки, а работать должен только позвоночник",
    "chest_dips": "брусья на разной высоте в двух кадрах, анимация прыгает",
    "straight_arm_pulldown": "корпус выпрямляется к концу, это учит раскачке",
    "hanging_leg_raise": "колени только до уровня таза, таз не подкручивается",
    "barbell_bench_press": "гриф касается у ключиц, а должен у низа груди",
    "leg_press": "колени почти выпрямлены до замка вверху",
    "cable_kickback": "нога уходит почти горизонтально, поясница прогибается",
    "ab_wheel_rollout": "слишком глубокий выкат для большинства",
    "plank": "первый кадр — планка с колен, анимация выглядит как повторы",
}

# Вторая попытка (13.12.2026): в виде сбоку ChatGPT путает левую и правую сторону и рисует
# два одинаковых кадра. В базе позы переписаны через «ближнюю» и «дальнюю» ногу или руку.
FIX = {
    "barbell_bench_press": "гриф нарисован вдоль тела, от головы к коленям. Он идёт поперёк тела, "
                           "поэтому сбоку виден только круглый блин",
}
FIX_NOTE = ("IMPORTANT: the two panels must show clearly different poses, the motion must be obvious "
            "when the panels are compared.")

# Новые упражнения: кардио-интервалы и эллипс.
NEW = [
    "burpee", "low_impact_burpee", "mountain_climber", "jump_squat", "kettlebell_swing",
    "battle_rope", "jumping_jack", "high_knees", "jump_rope", "elliptical",
]

MUSCLE_EN = {
    "CHEST": "chest (pectorals)",
    "LATS": "latissimus dorsi",
    "UPPER_BACK": "upper back (rhomboids and middle trapezius)",
    "TRAPS": "upper trapezius",
    "LOWER_BACK": "lower back (spinal erectors)",
    "FRONT_DELTS": "front deltoids",
    "SIDE_DELTS": "side deltoids",
    "REAR_DELTS": "rear deltoids",
    "BICEPS": "biceps",
    "TRICEPS": "triceps",
    "FOREARMS": "forearms",
    "QUADS": "quadriceps",
    "HAMSTRINGS": "hamstrings",
    "GLUTES": "glutes",
    "ADDUCTORS": "inner thigh adductors",
    "ABDUCTORS": "outer hip abductors (gluteus medius)",
    "CALVES": "calves",
    "ABS": "rectus abdominis",
    "OBLIQUES": "obliques",
}

PRIORITY_TITLE = {
    1: "Приоритет 1 — основа программ",
    2: "Приоритет 2 — частые упражнения",
    3: "Приоритет 3 — дополнительные",
}

STYLE = (
    "STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, "
    "no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth "
    "featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. "
    "The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner "
    "mid-gray lines (#8C9096) in correct proportions."
)

CLOTHING = (
    "CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach "
    "well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. "
    "The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. "
    "Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. "
    "The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes."
)

COVERED_HIGHLIGHT = (
    "If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area "
    "of the shorts with the same flat color, keeping the shorts outline drawn on top."
)

NO_TEXT = "No text, letters, numbers, arrows, logos or watermarks."


def muscles(e):
    primary = [MUSCLE_EN[m] for m in e["primary"] if m in MUSCLE_EN]
    secondary = [MUSCLE_EN[m] for m in e.get("secondary", []) if m in MUSCLE_EN]
    if not primary:  # кардио: подсвечиваем основные работающие мышцы
        primary, secondary = secondary, []
    return ", ".join(primary), ", ".join(secondary) or "none"


def highlight(e):
    p, s = muscles(e)
    return (
        f"MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): {p}. "
        f"Secondary muscles filled with dark olive (#5A7414): {s}. No other fills. {COVERED_HIGHLIGHT}"
    )


def diptych_prompt(e):
    img = e["img"]
    return "\n\n".join([
        "Create a fitness app exercise illustration.",
        "LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, "
        "with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. "
        "No divider line, no frame, no labels.",
        STYLE,
        CLOTHING,
        highlight(e),
        f"EXERCISE: {img['en']}.\n"
        f"CAMERA: {img['view']}, identical in both panels. Same scale and same position of the figure, "
        f"only the pose changes. The whole figure and equipment fit inside each panel with margin.\n"
        f"TOP (start): {img['start']}.\n"
        f"BOTTOM (end): {img['end']}.",
        NO_TEXT,
    ])


def single_prompt(e, frame):
    img = e["img"]
    pose = img["start"] if frame == 1 else img["end"]
    lead = (
        "Create a fitness app exercise illustration."
        if frame == 1
        else "Now draw the END position of the same exercise: exactly the same style, figure, camera angle, "
        "scale and framing as the previous image; only the pose changes."
    )
    return "\n\n".join([
        lead,
        "LAYOUT: horizontal 4:3 image, single scene, the whole figure and equipment centered with margin.",
        STYLE,
        CLOTHING,
        highlight(e),
        f"EXERCISE: {img['en']}.\nCAMERA: {img['view']}.\nPOSE: {pose}.",
        NO_TEXT,
    ])


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    data = json.loads(SRC.read_text(encoding="utf-8"))
    items = sorted(data["exercises"], key=lambda e: (e.get("priority", 3), data["exercises"].index(e)))

    lines = [
        "# Картинки упражнений: промпты для ChatGPT",
        "",
        "Файл собран скриптом `tools/make_prompts.py` из базы упражнений. Не правьте его вручную.",
        "",
        "## Как генерировать",
        "",
        "1. Откройте чат в ChatGPT и отправьте промпт упражнения целиком (весь блок кода).",
        "2. На картинке два кадра: **сверху начало движения, снизу конец**. Резать не нужно — это сделает скрипт.",
        "3. Скачайте PNG и назовите его как в заголовке, например `barbell_bench_press.png`.",
        "4. Положите файл в папку `images/` этого проекта.",
        "5. **Сначала сделайте 3 первых упражнения и покажите мне.** Проверим стиль и нарезку, "
        "при необходимости поправлю промпты, потом генерируйте остальные.",
        "",
        "Советы:",
        "",
        "- Делайте 5–10 упражнений в одном чате: стиль держится ровнее. Если стиль поплыл, начните новый чат.",
        "- Если появился текст, стрелки или рамка, ответьте: `same image, remove all text, arrows and frames`.",
        "- Если шорты вышли выше колен или виден пупок, ответьте: "
        "`same image, make the shorts longer, well below the knees, and raise the waistband above the navel`.",
        "- Если кадры получаются в разных ракурсах или масштабе, сгенерируйте их по отдельности по файлу "
        "`PROMPTS_SEPARATE.md` и назовите `{id}_1.png` (начало) и `{id}_2.png` (конец).",
        "- Фон должен быть чисто чёрным: скрипт превратит его в прозрачный.",
        "",
        "Когда картинки лежат в `images/`, запустите `python tools/process_images.py` (или попросите меня).",
        "",
        "## Список файлов",
        "",
        "| № | Файл | Упражнение | Приоритет |",
        "|---|------|------------|-----------|",
    ]
    for i, e in enumerate(items, 1):
        lines.append(f"| {i} | `{e['id']}.png` | {e['name']} | {e.get('priority', 3)} |")

    current = None
    for i, e in enumerate(items, 1):
        pr = e.get("priority", 3)
        if pr != current:
            current = pr
            lines += ["", f"## {PRIORITY_TITLE[pr]}"]
        lines += ["", f"### {i}. `{e['id']}.png` — {e['name']}", "", "```text", diptych_prompt(e), "```"]

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")

    sep = [
        "# Запасной вариант: кадры по отдельности",
        "",
        "Используйте, только если в двухпанельной картинке кадры не совпадают по ракурсу или масштабу.",
        "Отправьте первый промпт, затем в **том же чате** второй. Назовите файлы `{id}_1.png` и `{id}_2.png`.",
    ]
    for i, e in enumerate(items, 1):
        sep += [
            "", f"## {i}. {e['name']}", "",
            f"`{e['id']}_1.png` — начало", "", "```text", single_prompt(e, 1), "```", "",
            f"`{e['id']}_2.png` — конец", "", "```text", single_prompt(e, 2), "```",
        ]
    OUT_SEPARATE.write_text("\n".join(sep) + "\n", encoding="utf-8")

    by_id = {e["id"]: e for e in data["exercises"]}
    redo = [
        "# Переделать и добавить картинки",
        "",
        "Файл собран скриптом `tools/make_prompts.py`. Правила те же, что в `PROMPTS.md`: "
        "одна картинка на упражнение, сверху начало, снизу конец, PNG с именем из заголовка в папку `images/`.",
        "Для переделки просто замените старый файл новым с тем же именем.",
        "",
        "Если ChatGPT снова рисует ту же ошибку, отправьте вдогонку: "
        "`same image, but fix: <что не так>` — текст ошибки можно взять из строки «Что исправить».",
        "",
        "## Переделать",
    ]
    n = 0
    for k, why in REDO.items():
        n += 1
        e = by_id[k]
        redo += ["", f"### {n}. `{k}.png` — {e['name']}", "", f"Что исправить: {why}.", "",
                 "```text", diptych_prompt(e), "```"]
    redo += ["", "## Новые упражнения"]
    for k in NEW:
        n += 1
        e = by_id[k]
        redo += ["", f"### {n}. `{k}.png` — {e['name']}", "", "```text", diptych_prompt(e), "```"]
    OUT_REDO.write_text("\n".join(redo) + "\n", encoding="utf-8")

    fix = [
        "# Переделать ещё раз",
        "",
        "Файл собран скриптом `tools/make_prompts.py`. Эти картинки вышли с ошибкой. "
        "Промпты переписаны. Лучше начать **новый чат** в ChatGPT, "
        "чтобы он не повторил прошлую картинку. Сохраните PNG под тем же именем в `images/`.",
    ]
    for n, (k, why) in enumerate(FIX.items(), 1):
        e = by_id[k]
        fix += ["", f"### {n}. `{k}.png` — {e['name']}", "", f"Что было не так: {why}.", "",
                "```text", diptych_prompt(e).replace(NO_TEXT, FIX_NOTE + "\n\n" + NO_TEXT), "```"]
    OUT_FIX.write_text("\n".join(fix) + "\n", encoding="utf-8")
    print(f"{len(items)} упражнений -> {OUT.relative_to(ROOT)}, {OUT_SEPARATE.relative_to(ROOT)}, "
          f"{len(REDO)} + {len(NEW)} -> {OUT_REDO.relative_to(ROOT)}")


if __name__ == "__main__":
    main()

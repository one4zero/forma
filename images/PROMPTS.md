# Картинки упражнений: промпты для ChatGPT

Файл собран скриптом `tools/make_prompts.py` из базы упражнений. Не правьте его вручную.

## Как генерировать

1. Откройте чат в ChatGPT и отправьте промпт упражнения целиком (весь блок кода).
2. На картинке два кадра: **сверху начало движения, снизу конец**. Резать не нужно — это сделает скрипт.
3. Скачайте PNG и назовите его как в заголовке, например `barbell_bench_press.png`.
4. Положите файл в папку `images/` этого проекта.
5. **Сначала сделайте 3 первых упражнения и покажите мне.** Проверим стиль и нарезку, при необходимости поправлю промпты, потом генерируйте остальные.

Советы:

- Делайте 5–10 упражнений в одном чате: стиль держится ровнее. Если стиль поплыл, начните новый чат.
- Если появился текст, стрелки или рамка, ответьте: `same image, remove all text, arrows and frames`.
- Если шорты вышли выше колен или виден пупок, ответьте: `same image, make the shorts longer, well below the knees, and raise the waistband above the navel`.
- Если кадры получаются в разных ракурсах или масштабе, сгенерируйте их по отдельности по файлу `PROMPTS_SEPARATE.md` и назовите `{id}_1.png` (начало) и `{id}_2.png` (конец).
- Фон должен быть чисто чёрным: скрипт превратит его в прозрачный.

Когда картинки лежат в `images/`, запустите `python tools/process_images.py` (или попросите меня).

## Список файлов

| № | Файл | Упражнение | Приоритет |
|---|------|------------|-----------|
| 1 | `barbell_bench_press.png` | Жим штанги лёжа | 1 |
| 2 | `incline_dumbbell_press.png` | Жим гантелей на наклонной скамье | 1 |
| 3 | `lat_pulldown.png` | Тяга верхнего блока к груди | 1 |
| 4 | `dumbbell_row.png` | Тяга гантели одной рукой | 1 |
| 5 | `seated_cable_row.png` | Тяга горизонтального блока | 1 |
| 6 | `barbell_back_squat.png` | Приседания со штангой | 1 |
| 7 | `leg_press.png` | Жим ногами | 1 |
| 8 | `romanian_deadlift.png` | Румынская тяга | 1 |
| 9 | `leg_extension.png` | Разгибание ног в тренажёре | 1 |
| 10 | `lying_leg_curl.png` | Сгибание ног лёжа | 1 |
| 11 | `hip_thrust.png` | Ягодичный мост со штангой | 1 |
| 12 | `seated_dumbbell_press.png` | Жим гантелей сидя | 1 |
| 13 | `lateral_raise.png` | Махи гантелями в стороны | 1 |
| 14 | `face_pull.png` | Тяга каната к лицу | 1 |
| 15 | `barbell_curl.png` | Подъём штанги на бицепс | 1 |
| 16 | `hammer_curl.png` | Молотки | 1 |
| 17 | `triceps_pushdown.png` | Разгибание рук на блоке | 1 |
| 18 | `treadmill_incline_walk.png` | Ходьба в гору на дорожке | 1 |
| 19 | `incline_barbell_press.png` | Жим штанги на наклонной скамье | 2 |
| 20 | `dumbbell_bench_press.png` | Жим гантелей лёжа | 2 |
| 21 | `cable_crossover.png` | Сведение рук в кроссовере | 2 |
| 22 | `chest_dips.png` | Отжимания на брусьях | 2 |
| 23 | `deadlift.png` | Становая тяга | 2 |
| 24 | `pull_up.png` | Подтягивания | 2 |
| 25 | `barbell_row.png` | Тяга штанги в наклоне | 2 |
| 26 | `chest_supported_row.png` | Тяга в тренажёре с упором грудью | 2 |
| 27 | `hyperextension.png` | Гиперэкстензия | 2 |
| 28 | `goblet_squat.png` | Гоблет-приседания | 2 |
| 29 | `bulgarian_split_squat.png` | Болгарские выпады | 2 |
| 30 | `standing_calf_raise.png` | Подъём на носки стоя | 2 |
| 31 | `hip_abduction.png` | Разведение ног в тренажёре | 2 |
| 32 | `overhead_press.png` | Армейский жим стоя | 2 |
| 33 | `rear_delt_fly.png` | Разведение гантелей в наклоне | 2 |
| 34 | `dumbbell_curl.png` | Подъём гантелей на бицепс | 2 |
| 35 | `overhead_dumbbell_extension.png` | Разгибание гантели из-за головы | 2 |
| 36 | `skull_crusher.png` | Французский жим лёжа | 2 |
| 37 | `plank.png` | Планка | 2 |
| 38 | `hanging_leg_raise.png` | Подъём ног в висе | 2 |
| 39 | `cable_crunch.png` | Скручивания на блоке | 2 |
| 40 | `stationary_bike.png` | Велотренажёр | 2 |
| 41 | `burpee.png` | Бёрпи | 2 |
| 42 | `low_impact_burpee.png` | Бёрпи без прыжка | 2 |
| 43 | `mountain_climber.png` | Скалолаз | 2 |
| 44 | `jump_squat.png` | Приседания с выпрыгиванием | 2 |
| 45 | `kettlebell_swing.png` | Махи гирей | 2 |
| 46 | `battle_rope.png` | Волны канатами | 2 |
| 47 | `elliptical.png` | Эллиптический тренажёр | 2 |
| 48 | `dumbbell_fly.png` | Разведение гантелей лёжа | 3 |
| 49 | `pec_deck.png` | Бабочка (сведение рук в тренажёре) | 3 |
| 50 | `machine_chest_press.png` | Жим от груди в тренажёре | 3 |
| 51 | `push_up.png` | Отжимания от пола | 3 |
| 52 | `t_bar_row.png` | Тяга Т-грифа | 3 |
| 53 | `straight_arm_pulldown.png` | Пуловер на верхнем блоке | 3 |
| 54 | `dumbbell_shrug.png` | Шраги с гантелями | 3 |
| 55 | `front_squat.png` | Фронтальные приседания | 3 |
| 56 | `hack_squat.png` | Гакк-приседания | 3 |
| 57 | `walking_lunge.png` | Выпады с гантелями | 3 |
| 58 | `seated_leg_curl.png` | Сгибание ног сидя | 3 |
| 59 | `seated_calf_raise.png` | Подъём на носки сидя | 3 |
| 60 | `hip_adduction.png` | Сведение ног в тренажёре | 3 |
| 61 | `cable_kickback.png` | Отведение ноги назад в кроссовере | 3 |
| 62 | `cable_lateral_raise.png` | Отведение руки на нижнем блоке | 3 |
| 63 | `reverse_pec_deck.png` | Обратная бабочка | 3 |
| 64 | `preacher_curl.png` | Сгибания на скамье Скотта | 3 |
| 65 | `incline_dumbbell_curl.png` | Сгибания на наклонной скамье | 3 |
| 66 | `close_grip_bench_press.png` | Жим узким хватом | 3 |
| 67 | `side_plank.png` | Боковая планка | 3 |
| 68 | `crunch.png` | Скручивания лёжа | 3 |
| 69 | `ab_wheel_rollout.png` | Ролик для пресса | 3 |
| 70 | `rowing_machine.png` | Гребной тренажёр | 3 |
| 71 | `jumping_jack.png` | Прыжки «звёздочка» | 3 |
| 72 | `high_knees.png` | Бег на месте с высоким коленом | 3 |
| 73 | `jump_rope.png` | Скакалка | 3 |

## Приоритет 1 — основа программ

### 1. `barbell_bench_press.png` — Жим штанги лёжа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids, triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Barbell bench press.
CAMERA: side view, head on the left. The barbell is PERPENDICULAR to the body and points straight at the viewer, so it is seen END-ON: draw only one round weight plate (a circle) with the near hand gripping the bar at its center; the long bar is NOT drawn as a horizontal line along the body, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying on a flat bench, feet flat on the floor, arms vertical and fully extended, the round plate directly above the shoulder joints.
BOTTOM (end): the bar lowered until it TOUCHES the chest: the round plate sits right on the LOWER chest at nipple level, about halfway between the shoulders and the navel, clearly to the right of the shoulders and far from the neck. Forearm vertical directly under the bar, elbow below the level of the bench top.

No text, letters, numbers, arrows, logos or watermarks.
```

### 2. `incline_dumbbell_press.png` — Жим гантелей на наклонной скамье

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals), front deltoids. Secondary muscles filled with dark olive (#5A7414): triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Incline dumbbell press.
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated on a 30-degree incline bench, arms extended holding two dumbbells above the upper chest.
BOTTOM (end): dumbbells lowered beside the upper chest, elbows bent.

No text, letters, numbers, arrows, logos or watermarks.
```

### 3. `lat_pulldown.png` — Тяга верхнего блока к груди

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): biceps, upper back (rhomboids and middle trapezius), rear deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Lat pulldown.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated at a lat pulldown machine, thighs under pads, arms extended overhead gripping a wide bar.
BOTTOM (end): bar pulled down to the upper chest, elbows down and back, torso slightly leaning back.

No text, letters, numbers, arrows, logos or watermarks.
```

### 4. `dumbbell_row.png` — Тяга гантели одной рукой

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): upper back (rhomboids and middle trapezius), rear deltoids, biceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: One-arm dumbbell row.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): one knee and one hand on a flat bench, back flat and parallel to the floor, free arm hanging straight holding a dumbbell.
BOTTOM (end): dumbbell pulled up to the hip, elbow driven back above the torso.

No text, letters, numbers, arrows, logos or watermarks.
```

### 5. `seated_cable_row.png` — Тяга горизонтального блока

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): upper back (rhomboids and middle trapezius), latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): rear deltoids, biceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Seated cable row.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated at a low cable row machine, feet on platform, arms extended forward holding a V-handle, torso upright.
BOTTOM (end): handle pulled to the abdomen, elbows back, shoulder blades squeezed.

No text, letters, numbers, arrows, logos or watermarks.
```

### 6. `barbell_back_squat.png` — Приседания со штангой

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes. Secondary muscles filled with dark olive (#5A7414): inner thigh adductors, hamstrings, lower back (spinal erectors). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Barbell back squat.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright with a barbell on the upper back, feet shoulder-width apart.
BOTTOM (end): deep squat with thighs parallel to the floor, hips back, chest up, barbell on the upper back.

No text, letters, numbers, arrows, logos or watermarks.
```

### 7. `leg_press.png` — Жим ногами

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes. Secondary muscles filled with dark olive (#5A7414): inner thigh adductors, hamstrings. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: 45-degree leg press.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a 45-degree leg press machine, platform pushed up, legs NOT straight: a clearly visible bend at the knee of about 20 degrees (knee angle about 160 degrees), the knee sits visibly above the straight line from hip to foot, the bend is clearly visible through the shorts.
BOTTOM (end): platform lowered with knees bent to 90 degrees.

No text, letters, numbers, arrows, logos or watermarks.
```

### 8. `romanian_deadlift.png` — Румынская тяга

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): hamstrings, glutes. Secondary muscles filled with dark olive (#5A7414): lower back (spinal erectors), forearms. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Barbell Romanian deadlift.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright holding a barbell at the thighs, knees slightly bent.
BOTTOM (end): hips pushed back, torso hinged forward with flat back, barbell lowered to just below the knees.

No text, letters, numbers, arrows, logos or watermarks.
```

### 9. `leg_extension.png` — Разгибание ног в тренажёре

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Leg extension machine.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a leg extension machine, knees bent 90 degrees, shins behind the pad.
BOTTOM (end): legs extended straight forward lifting the pad.

No text, letters, numbers, arrows, logos or watermarks.
```

### 10. `lying_leg_curl.png` — Сгибание ног лёжа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): hamstrings. Secondary muscles filled with dark olive (#5A7414): calves. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Lying leg curl machine.
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying face down on a leg curl machine, legs straight, pad behind the ankles.
BOTTOM (end): knees bent, heels curled toward the glutes.

No text, letters, numbers, arrows, logos or watermarks.
```

### 11. `hip_thrust.png` — Ягодичный мост со штангой

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): glutes. Secondary muscles filled with dark olive (#5A7414): hamstrings, quadriceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Barbell hip thrust.
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): upper back resting on a bench, hips low near the floor, barbell across the hips, knees bent, feet flat.
BOTTOM (end): hips raised so the body forms a straight line from shoulders to knees, barbell across the hips.

No text, letters, numbers, arrows, logos or watermarks.
```

### 12. `seated_dumbbell_press.png` — Жим гантелей сидя

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): front deltoids, side deltoids. Secondary muscles filled with dark olive (#5A7414): triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Seated dumbbell shoulder press.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated on an upright bench, dumbbells at shoulder height, elbows bent.
BOTTOM (end): dumbbells pressed overhead with arms extended.

No text, letters, numbers, arrows, logos or watermarks.
```

### 13. `lateral_raise.png` — Махи гантелями в стороны

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): side deltoids. Secondary muscles filled with dark olive (#5A7414): upper trapezius. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell lateral raise.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, arms at the sides holding dumbbells, elbows slightly bent.
BOTTOM (end): arms raised out to the sides to shoulder height, elbows slightly bent.

No text, letters, numbers, arrows, logos or watermarks.
```

### 14. `face_pull.png` — Тяга каната к лицу

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rear deltoids, upper back (rhomboids and middle trapezius). Secondary muscles filled with dark olive (#5A7414): upper trapezius. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Cable face pull with rope.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing facing a cable pulley at face height, arms extended forward holding a rope.
BOTTOM (end): rope pulled toward the face, hands apart beside the ears, elbows high and wide.

No text, letters, numbers, arrows, logos or watermarks.
```

### 15. `barbell_curl.png` — Подъём штанги на бицепс

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): biceps. Secondary muscles filled with dark olive (#5A7414): forearms. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Standing barbell curl.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, arms extended down holding a barbell with an underhand grip.
BOTTOM (end): elbows bent, barbell curled up to shoulder height, elbows at the sides.

No text, letters, numbers, arrows, logos or watermarks.
```

### 16. `hammer_curl.png` — Молотки

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): biceps, forearms. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell hammer curl.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, arms at the sides holding dumbbells with a neutral grip.
BOTTOM (end): elbows bent, dumbbells curled up with neutral grip to shoulder height.

No text, letters, numbers, arrows, logos or watermarks.
```

### 17. `triceps_pushdown.png` — Разгибание рук на блоке

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): triceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Cable triceps rope pushdown.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing facing a high cable pulley, elbows at the sides bent 90 degrees, holding a rope.
BOTTOM (end): arms fully extended down, rope ends spread apart beside the thighs.

No text, letters, numbers, arrows, logos or watermarks.
```

### 18. `treadmill_incline_walk.png` — Ходьба в гору на дорожке

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): glutes, calves, hamstrings. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Incline treadmill walk.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): walking on an inclined treadmill, left leg forward, right arm forward.
BOTTOM (end): walking on an inclined treadmill, right leg forward, left arm forward.

No text, letters, numbers, arrows, logos or watermarks.
```

## Приоритет 2 — частые упражнения

### 19. `incline_barbell_press.png` — Жим штанги на наклонной скамье

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals), front deltoids. Secondary muscles filled with dark olive (#5A7414): triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Incline barbell bench press.
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated on a bench inclined at 30 degrees, arms fully extended holding a barbell above the upper chest.
BOTTOM (end): barbell lowered to the upper chest just below the collarbones, elbows bent.

No text, letters, numbers, arrows, logos or watermarks.
```

### 20. `dumbbell_bench_press.png` — Жим гантелей лёжа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids, triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell bench press.
CAMERA: three-quarter front view from slightly above, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying on a flat bench, arms extended holding two dumbbells above the chest.
BOTTOM (end): dumbbells lowered to the sides of the chest, elbows bent below bench level.

No text, letters, numbers, arrows, logos or watermarks.
```

### 21. `cable_crossover.png` — Сведение рук в кроссовере

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Cable crossover chest fly.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing between two high cable pulleys in a staggered stance, torso slightly leaning forward, arms spread wide holding handles.
BOTTOM (end): hands brought together in front of the lower chest, elbows slightly bent.

No text, letters, numbers, arrows, logos or watermarks.
```

### 22. `chest_dips.png` — Отжимания на брусьях

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals), triceps. Secondary muscles filled with dark olive (#5A7414): front deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Chest dips on parallel bars.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): supporting the body on parallel bars with arms straight, torso leaning slightly forward, knees bent; the bars are at hip height and stay exactly the same in both panels.
BOTTOM (end): body lowered between the same bars until the upper arms are parallel to the floor, elbows bent to 90 degrees, torso leaning forward; the bars do not move or change height.

No text, letters, numbers, arrows, logos or watermarks.
```

### 23. `deadlift.png` — Становая тяга

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): hamstrings, glutes, lower back (spinal erectors). Secondary muscles filled with dark olive (#5A7414): upper trapezius, latissimus dorsi, quadriceps, forearms. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Conventional barbell deadlift.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): barbell on the floor directly over the middle of the feet and touching the shins, shins almost vertical, hips higher than the knees, shoulders slightly in front of the bar, flat back, arms straight.
BOTTOM (end): standing fully upright, barbell resting against the top of the thighs, arms straight, hips and knees locked, torso vertical without leaning back.

No text, letters, numbers, arrows, logos or watermarks.
```

### 24. `pull_up.png` — Подтягивания

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): biceps, upper back (rhomboids and middle trapezius), rear deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Pull-up.
CAMERA: back view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): hanging from a pull-up bar with arms fully extended, overhand grip slightly wider than shoulders.
BOTTOM (end): body pulled up with chin above the bar, elbows pulled down to the sides.

No text, letters, numbers, arrows, logos or watermarks.
```

### 25. `barbell_row.png` — Тяга штанги в наклоне

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): latissimus dorsi, upper back (rhomboids and middle trapezius). Secondary muscles filled with dark olive (#5A7414): rear deltoids, biceps, lower back (spinal erectors). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Bent-over barbell row.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing bent over at the hips about 45 degrees, flat back, knees slightly bent, arms hanging straight holding a barbell.
BOTTOM (end): barbell pulled to the lower abdomen, elbows driven back past the torso.

No text, letters, numbers, arrows, logos or watermarks.
```

### 26. `chest_supported_row.png` — Тяга в тренажёре с упором грудью

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): upper back (rhomboids and middle trapezius), latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): rear deltoids, biceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Chest-supported machine row.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated with chest against a pad of a row machine, arms extended forward gripping handles.
BOTTOM (end): handles pulled back to the torso, elbows behind the body.

No text, letters, numbers, arrows, logos or watermarks.
```

### 27. `hyperextension.png` — Гиперэкстензия

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): lower back (spinal erectors), glutes. Secondary muscles filled with dark olive (#5A7414): hamstrings. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: 45-degree back extension (hyperextension).
CAMERA: side view, head on the right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): on a 45-degree hyperextension bench, hips on the pad, torso bent down toward the floor, arms crossed on chest.
BOTTOM (end): torso raised in a straight line with the legs.

No text, letters, numbers, arrows, logos or watermarks.
```

### 28. `goblet_squat.png` — Гоблет-приседания

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes. Secondary muscles filled with dark olive (#5A7414): inner thigh adductors, rectus abdominis. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Goblet squat.
CAMERA: three-quarter front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing holding one dumbbell vertically against the chest, feet slightly wider than shoulders.
BOTTOM (end): deep squat holding the dumbbell at the chest, elbows inside the knees, torso upright.

No text, letters, numbers, arrows, logos or watermarks.
```

### 29. `bulgarian_split_squat.png` — Болгарские выпады

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes. Secondary muscles filled with dark olive (#5A7414): inner thigh adductors, hamstrings. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Bulgarian split squat with dumbbells.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing in a split stance, rear foot on a bench behind, holding dumbbells at the sides.
BOTTOM (end): lowered into a lunge, front thigh parallel to the floor, rear knee near the floor.

No text, letters, numbers, arrows, logos or watermarks.
```

### 30. `standing_calf_raise.png` — Подъём на носки стоя

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): calves. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Standing calf raise machine.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing in a calf raise machine, balls of feet on a step, heels dropped below the step.
BOTTOM (end): raised high on the toes, heels lifted.

No text, letters, numbers, arrows, logos or watermarks.
```

### 31. `hip_abduction.png` — Разведение ног в тренажёре

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): outer hip abductors (gluteus medius), glutes. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Hip abduction machine.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a hip abduction machine with knees together, pads on outer knees.
BOTTOM (end): legs pushed wide apart.

No text, letters, numbers, arrows, logos or watermarks.
```

### 32. `overhead_press.png` — Армейский жим стоя

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): front deltoids. Secondary muscles filled with dark olive (#5A7414): side deltoids, triceps, rectus abdominis. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Standing barbell overhead press.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright holding a barbell at the upper chest, elbows slightly forward.
BOTTOM (end): barbell pressed overhead with arms fully extended, bar over mid-foot.

No text, letters, numbers, arrows, logos or watermarks.
```

### 33. `rear_delt_fly.png` — Разведение гантелей в наклоне

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rear deltoids. Secondary muscles filled with dark olive (#5A7414): upper back (rhomboids and middle trapezius). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Bent-over dumbbell rear delt fly.
CAMERA: front view, figure facing the viewer, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): bent forward at the hips with a flat back, torso almost parallel to the floor, head neutral, arms hanging straight down below the shoulders holding dumbbells, palms facing each other.
BOTTOM (end): same bent-over torso, arms raised out to the sides in a T shape to shoulder height, perpendicular to the torso, elbows slightly bent; the arms move sideways, NOT forward toward the head.

No text, letters, numbers, arrows, logos or watermarks.
```

### 34. `dumbbell_curl.png` — Подъём гантелей на бицепс

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): biceps. Secondary muscles filled with dark olive (#5A7414): forearms. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell biceps curl.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, arms hanging at the sides holding dumbbells.
BOTTOM (end): both elbows bent, dumbbells curled to shoulder height, palms facing up.

No text, letters, numbers, arrows, logos or watermarks.
```

### 35. `overhead_dumbbell_extension.png` — Разгибание гантели из-за головы

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): triceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Seated overhead dumbbell triceps extension.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated upright holding one dumbbell overhead with both hands, arms extended.
BOTTOM (end): dumbbell lowered behind the head, elbows bent and pointing up.

No text, letters, numbers, arrows, logos or watermarks.
```

### 36. `skull_crusher.png` — Французский жим лёжа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): triceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: EZ-bar lying triceps extension (skull crusher).
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying on a flat bench, arms extended holding an EZ bar above the forehead.
BOTTOM (end): elbows bent, EZ bar lowered just behind the top of the head, upper arms still.

No text, letters, numbers, arrows, logos or watermarks.
```

### 37. `plank.png` — Планка

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rectus abdominis. Secondary muscles filled with dark olive (#5A7414): obliques, front deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Forearm plank.
CAMERA: side view, head on the right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): full forearm plank, elbows under the shoulders, body in a straight line from head to heels.
BOTTOM (end): the same full forearm plank, identical pose (the plank is a static hold).

No text, letters, numbers, arrows, logos or watermarks.
```

### 38. `hanging_leg_raise.png` — Подъём ног в висе

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rectus abdominis. Secondary muscles filled with dark olive (#5A7414): obliques. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Hanging knee raise.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): hanging from a pull-up bar with arms straight, legs hanging straight down.
BOTTOM (end): knees pulled high to the chest, clearly above hip level, pelvis curled up and tilted toward the bar, lower back rounded.

No text, letters, numbers, arrows, logos or watermarks.
```

### 39. `cable_crunch.png` — Скручивания на блоке

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rectus abdominis. Secondary muscles filled with dark olive (#5A7414): obliques. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Kneeling cable crunch.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): kneeling upright on both knees facing a high cable pulley, hips directly above the knees, holding a rope attachment beside the head.
BOTTOM (end): hips stay directly above the knees in the same place (the pelvis does NOT sit back toward the heels), only the spine curls down, elbows move toward the thighs, back strongly rounded.

No text, letters, numbers, arrows, logos or watermarks.
```

### 40. `stationary_bike.png` — Велотренажёр

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes, calves. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Stationary bike cycling.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated on an upright stationary bike, right pedal at the top, left pedal at the bottom.
BOTTOM (end): seated on an upright stationary bike, left pedal at the top, right pedal at the bottom.

No text, letters, numbers, arrows, logos or watermarks.
```

### 41. `burpee.png` — Бёрпи

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes, chest (pectorals), triceps, rectus abdominis. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Burpee.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, feet hip-width apart, arms relaxed at the sides.
BOTTOM (end): high plank position, hands on the floor under the shoulders, legs extended back, body in a straight line from head to heels.

No text, letters, numbers, arrows, logos or watermarks.
```

### 42. `low_impact_burpee.png` — Бёрпи без прыжка

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes, chest (pectorals), rectus abdominis. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Step-back burpee without jumping.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, feet hip-width apart, both arms raised straight overhead.
BOTTOM (end): high plank position, hands on the floor under the shoulders, legs extended back one after another, body straight from head to heels.

No text, letters, numbers, arrows, logos or watermarks.
```

### 43. `mountain_climber.png` — Скалолаз

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rectus abdominis, front deltoids, quadriceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Mountain climber.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): high plank position, hands under the shoulders, body straight, both legs extended back.
BOTTOM (end): high plank position, right knee pulled toward the chest, left leg extended back, hips level with the shoulders.

No text, letters, numbers, arrows, logos or watermarks.
```

### 44. `jump_squat.png` — Приседания с выпрыгиванием

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes, calves. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Jump squat.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): deep squat with thighs parallel to the floor, back straight, arms extended forward for balance.
BOTTOM (end): in the air after an explosive jump, body fully extended, feet clearly off the floor, arms down along the sides.

No text, letters, numbers, arrows, logos or watermarks.
```

### 45. `kettlebell_swing.png` — Махи гирей

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): glutes, hamstrings, lower back (spinal erectors), rectus abdominis. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Two-hand kettlebell swing.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): hip hinge with a flat back, hips pushed back, knees slightly bent, kettlebell held with both hands between the thighs.
BOTTOM (end): standing tall with hips fully extended, arms straight forward, kettlebell at chest height in front of the body.

No text, letters, numbers, arrows, logos or watermarks.
```

### 46. `battle_rope.png` — Волны канатами

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): front deltoids, side deltoids, forearms, rectus abdominis. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Battle rope double waves.
CAMERA: side view, figure facing right toward the rope anchor, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): athletic half squat with a straight back, holding one rope end in each hand, both hands raised together to shoulder height, both ropes curving up.
BOTTOM (end): the same half squat, both hands slammed down together to hip height, both ropes making a big wave toward the anchor.

No text, letters, numbers, arrows, logos or watermarks.
```

### 47. `elliptical.png` — Эллиптический тренажёр

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes, hamstrings. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Elliptical trainer.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright on an elliptical trainer, the NEAR foot (closest to the viewer) forward and low on its pedal, the far foot back and high, the near handle pulled back close to the chest.
BOTTOM (end): standing upright on an elliptical trainer, the near foot back and high on its pedal, the far foot forward and low, the near handle pushed forward with a straight arm.

No text, letters, numbers, arrows, logos or watermarks.
```

## Приоритет 3 — дополнительные

### 48. `dumbbell_fly.png` — Разведение гантелей лёжа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell chest fly.
CAMERA: elevated three-quarter view from the foot of the bench, looking down, so it is obvious the figure lies on its back, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying flat on the back on a horizontal flat bench (head, shoulders and hips rest on the bench, NOT sitting), feet flat on the floor, arms extended straight up above the chest, dumbbells touching.
BOTTOM (end): still lying flat on the back on the same bench, arms opened wide to the sides in an arc, dumbbells at bench level, elbows slightly bent.

No text, letters, numbers, arrows, logos or watermarks.
```

### 49. `pec_deck.png` — Бабочка (сведение рук в тренажёре)

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Pec deck machine fly.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a pec deck machine, back against the pad, arms open wide holding the handles at chest height.
BOTTOM (end): handles brought together in front of the chest.

No text, letters, numbers, arrows, logos or watermarks.
```

### 50. `machine_chest_press.png` — Жим от груди в тренажёре

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids, triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Seated machine chest press.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a chest press machine, hands on handles beside the chest, elbows bent.
BOTTOM (end): arms extended forward pushing the handles.

No text, letters, numbers, arrows, logos or watermarks.
```

### 51. `push_up.png` — Отжимания от пола

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): chest (pectorals). Secondary muscles filled with dark olive (#5A7414): triceps, front deltoids, rectus abdominis. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Push-up.
CAMERA: side view, head on the right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): high plank position, arms straight, body in a straight line.
BOTTOM (end): body lowered with chest just above the floor, elbows bent about 45 degrees from the torso.

No text, letters, numbers, arrows, logos or watermarks.
```

### 52. `t_bar_row.png` — Тяга Т-грифа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): upper back (rhomboids and middle trapezius), latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): rear deltoids, biceps, lower back (spinal erectors). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: T-bar row.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): straddling a landmine T-bar, bent over with flat back, arms extended holding the handle.
BOTTOM (end): handle pulled to the chest, elbows back.

No text, letters, numbers, arrows, logos or watermarks.
```

### 53. `straight_arm_pulldown.png` — Пуловер на верхнем блоке

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): latissimus dorsi. Secondary muscles filled with dark olive (#5A7414): triceps. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Straight-arm cable pulldown.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing facing a high cable pulley, torso hinged forward about 30 degrees, arms straight and raised in front to head height holding a straight bar.
BOTTOM (end): the same 30-degree torso lean (the torso does NOT straighten up), straight arms pushed down in an arc until the bar touches the thighs.

No text, letters, numbers, arrows, logos or watermarks.
```

### 54. `dumbbell_shrug.png` — Шраги с гантелями

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): upper trapezius. Secondary muscles filled with dark olive (#5A7414): forearms. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell shrug.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, arms hanging at the sides holding dumbbells, shoulders relaxed.
BOTTOM (end): shoulders shrugged up toward the ears, arms straight.

No text, letters, numbers, arrows, logos or watermarks.
```

### 55. `front_squat.png` — Фронтальные приседания

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps. Secondary muscles filled with dark olive (#5A7414): glutes, rectus abdominis, upper back (rhomboids and middle trapezius). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Barbell front squat.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright with a barbell resting on the front of the shoulders, elbows high.
BOTTOM (end): deep squat with upright torso, elbows high, barbell on front shoulders.

No text, letters, numbers, arrows, logos or watermarks.
```

### 56. `hack_squat.png` — Гакк-приседания

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps. Secondary muscles filled with dark olive (#5A7414): glutes, inner thigh adductors. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Machine hack squat.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing in a hack squat machine, back on the pad, shoulders under pads, legs straight.
BOTTOM (end): deep squat in the machine with knees bent beyond 90 degrees.

No text, letters, numbers, arrows, logos or watermarks.
```

### 57. `walking_lunge.png` — Выпады с гантелями

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, glutes. Secondary muscles filled with dark olive (#5A7414): hamstrings, inner thigh adductors. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Dumbbell lunge.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright with feet together holding dumbbells at the sides.
BOTTOM (end): long forward lunge, front thigh parallel to floor, back knee just above the floor.

No text, letters, numbers, arrows, logos or watermarks.
```

### 58. `seated_leg_curl.png` — Сгибание ног сидя

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): hamstrings. Secondary muscles filled with dark olive (#5A7414): calves. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Seated leg curl machine.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a leg curl machine, legs extended forward, pad on the back of the ankles.
BOTTOM (end): knees bent, heels pulled down and back under the seat.

No text, letters, numbers, arrows, logos or watermarks.
```

### 59. `seated_calf_raise.png` — Подъём на носки сидя

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): calves. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Seated calf raise machine.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a seated calf raise machine, pad on the lower thighs, heels dropped low.
BOTTOM (end): heels raised high, on the balls of the feet.

No text, letters, numbers, arrows, logos or watermarks.
```

### 60. `hip_adduction.png` — Сведение ног в тренажёре

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): inner thigh adductors. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Hip adduction machine.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated in a hip adduction machine with legs spread wide, pads on inner knees.
BOTTOM (end): legs squeezed together.

No text, letters, numbers, arrows, logos or watermarks.
```

### 61. `cable_kickback.png` — Отведение ноги назад в кроссовере

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): glutes. Secondary muscles filled with dark olive (#5A7414): hamstrings. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Cable glute kickback.
CAMERA: side view, figure facing right toward the cable machine, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing facing a low cable pulley, ankle strap on one leg, torso slightly leaning forward, both feet together.
BOTTOM (end): strapped leg pushed back behind the body to about 30 degrees from vertical, knee almost straight, lower back neutral without arching, torso still leaning slightly forward.

No text, letters, numbers, arrows, logos or watermarks.
```

### 62. `cable_lateral_raise.png` — Отведение руки на нижнем блоке

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): side deltoids. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Single-arm cable lateral raise.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing side-on to a low cable pulley, working arm across the body holding the handle near the opposite hip.
BOTTOM (end): working arm raised out to the side to shoulder height.

No text, letters, numbers, arrows, logos or watermarks.
```

### 63. `reverse_pec_deck.png` — Обратная бабочка

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rear deltoids. Secondary muscles filled with dark olive (#5A7414): upper back (rhomboids and middle trapezius). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Reverse pec deck rear delt fly.
CAMERA: back view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated facing a pec deck machine, chest on the pad, arms straight forward holding handles together.
BOTTOM (end): arms swept back and out to the sides in line with the shoulders.

No text, letters, numbers, arrows, logos or watermarks.
```

### 64. `preacher_curl.png` — Сгибания на скамье Скотта

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): biceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: EZ-bar preacher curl.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): seated at a preacher bench, upper arms on the pad, arms nearly straight holding an EZ bar.
BOTTOM (end): elbows bent, EZ bar curled up toward the shoulders.

No text, letters, numbers, arrows, logos or watermarks.
```

### 65. `incline_dumbbell_curl.png` — Сгибания на наклонной скамье

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): biceps. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Incline dumbbell curl.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): reclined on a 50-degree incline bench, arms hanging straight down behind the torso holding dumbbells.
BOTTOM (end): elbows bent, dumbbells curled up, upper arms still vertical.

No text, letters, numbers, arrows, logos or watermarks.
```

### 66. `close_grip_bench_press.png` — Жим узким хватом

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): triceps, chest (pectorals). Secondary muscles filled with dark olive (#5A7414): front deltoids. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Close-grip barbell bench press.
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying on a flat bench, arms extended holding a barbell with a shoulder-width grip.
BOTTOM (end): barbell lowered to the lower chest, elbows tucked close to the torso.

No text, letters, numbers, arrows, logos or watermarks.
```

### 67. `side_plank.png` — Боковая планка

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): obliques. Secondary muscles filled with dark olive (#5A7414): rectus abdominis, outer hip abductors (gluteus medius). No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Side plank on forearm.
CAMERA: front view, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying on one side propped on the forearm, hips resting on the floor.
BOTTOM (end): hips lifted so the body forms a straight line, supported on forearm and feet.

No text, letters, numbers, arrows, logos or watermarks.
```

### 68. `crunch.png` — Скручивания лёжа

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rectus abdominis. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Floor crunch.
CAMERA: side view, head on the left, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): lying on the back, knees bent, feet flat, hands beside the head.
BOTTOM (end): shoulder blades lifted off the floor, upper torso curled up.

No text, letters, numbers, arrows, logos or watermarks.
```

### 69. `ab_wheel_rollout.png` — Ролик для пресса

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): rectus abdominis. Secondary muscles filled with dark olive (#5A7414): latissimus dorsi, obliques. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Ab wheel rollout from knees.
CAMERA: side view, head on the right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): kneeling, hands on an ab wheel on the floor below the shoulders, back rounded slightly.
BOTTOM (end): body extended forward with the wheel in front of the head, arms nearly straight, hips in line with the torso, torso about a forearm length above the floor (moderate depth), back flat.

No text, letters, numbers, arrows, logos or watermarks.
```

### 70. `rowing_machine.png` — Гребной тренажёр

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): latissimus dorsi, quadriceps, upper back (rhomboids and middle trapezius). Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Rowing machine (ergometer).
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): catch position on a rowing machine, knees bent to the chest, arms extended forward holding the handle.
BOTTOM (end): finish position, legs extended, torso leaning slightly back, handle pulled to the lower ribs.

No text, letters, numbers, arrows, logos or watermarks.
```

### 71. `jumping_jack.png` — Прыжки «звёздочка»

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): calves, outer hip abductors (gluteus medius), side deltoids. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Jumping jack.
CAMERA: front view, figure facing the viewer, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing upright, feet together, arms straight down at the sides.
BOTTOM (end): feet wide apart, wider than the shoulders, arms raised straight overhead in a V shape.

No text, letters, numbers, arrows, logos or watermarks.
```

### 72. `high_knees.png` — Бег на месте с высоким коленом

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): quadriceps, calves, rectus abdominis. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: High knees running in place.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): running in place, the NEAR leg (closest to the viewer) lifted with the thigh horizontal and the knee at hip height, the far foot on the floor, far arm swung forward, near arm swung back.
BOTTOM (end): running in place, the near foot now on the floor, the FAR leg lifted with the thigh horizontal and the knee at hip height, visible in front of the body, near arm swung forward, far arm swung back.

No text, letters, numbers, arrows, logos or watermarks.
```

### 73. `jump_rope.png` — Скакалка

```text
Create a fitness app exercise illustration.

LAYOUT: vertical 2:3 image (1024x1536) split into two equal panels stacked vertically, with an empty black gap between them. TOP panel = start position. BOTTOM panel = end position. No divider line, no frame, no labels.

STYLE: minimalist technical line art on a solid pure black background (#000000): no gradient, no texture, no floor, no shadows. Anatomical, athletic, gender-neutral mannequin figure with a smooth featureless head, drawn with clean uniform light-gray outlines (#E6E6E6) and subtle muscle contour lines. The inside of the body stays black except the highlighted muscles. Gym equipment is drawn with thinner mid-gray lines (#8C9096) in correct proportions.

CLOTHING (mandatory, same in every image): the figure wears loose, modest athletic shorts that reach well below the knees, so both knees are fully covered at all times, also when sitting, lying or squatting. The shorts have a wide, high waistband that sits clearly above the navel, so the navel is never visible. Draw the shorts with the same light-gray outline, solid black inside and a few simple fold lines. The upper body stays bare so the chest, back and arm muscles are visible. Plain athletic shoes.

MUSCLE HIGHLIGHT: primary muscles filled with flat acid lime (#C5F82A): calves, forearms. Secondary muscles filled with dark olive (#5A7414): none. No other fills. If a highlighted muscle lies under the shorts (glutes, thighs, hips, lower abdomen), fill the matching area of the shorts with the same flat color, keeping the shorts outline drawn on top.

EXERCISE: Jump rope.
CAMERA: side view, figure facing right, identical in both panels. Same scale and same position of the figure, only the pose changes. The whole figure and equipment fit inside each panel with margin.
TOP (start): standing on the balls of the feet, elbows close to the body, hands at hip height, rope passing above the head.
BOTTOM (end): small hop with both feet just off the floor, rope passing under the feet.

No text, letters, numbers, arrows, logos or watermarks.
```

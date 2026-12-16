# Переделать и добавить картинки

Файл собран скриптом `tools/make_prompts.py`. Правила те же, что в `PROMPTS.md`: одна картинка на упражнение, сверху начало, снизу конец, PNG с именем из заголовка в папку `images/`.
Для переделки просто замените старый файл новым с тем же именем.

Если ChatGPT снова рисует ту же ошибку, отправьте вдогонку: `same image, but fix: <что не так>` — текст ошибки можно взять из строки «Что исправить».

## Переделать

### 1. `dumbbell_fly.png` — Разведение гантелей лёжа

Что исправить: нарисовано сидя, а упражнение делается лёжа: так нагрузка уходит в плечи.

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

### 2. `deadlift.png` — Становая тяга

Что исправить: гриф стоит перед носками, а должен быть над серединой стопы у голеней.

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

### 3. `rear_delt_fly.png` — Разведение гантелей в наклоне

Что исправить: руки идут вперёд к голове, как подъём перед собой, а должны идти в стороны.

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

### 4. `cable_crunch.png` — Скручивания на блоке

Что исправить: таз садится на пятки, а работать должен только позвоночник.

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

### 5. `chest_dips.png` — Отжимания на брусьях

Что исправить: брусья на разной высоте в двух кадрах, анимация прыгает.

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

### 6. `straight_arm_pulldown.png` — Пуловер на верхнем блоке

Что исправить: корпус выпрямляется к концу, это учит раскачке.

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

### 7. `hanging_leg_raise.png` — Подъём ног в висе

Что исправить: колени только до уровня таза, таз не подкручивается.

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

### 8. `barbell_bench_press.png` — Жим штанги лёжа

Что исправить: гриф касается у ключиц, а должен у низа груди.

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

### 9. `leg_press.png` — Жим ногами

Что исправить: колени почти выпрямлены до замка вверху.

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

### 10. `cable_kickback.png` — Отведение ноги назад в кроссовере

Что исправить: нога уходит почти горизонтально, поясница прогибается.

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

### 11. `ab_wheel_rollout.png` — Ролик для пресса

Что исправить: слишком глубокий выкат для большинства.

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

### 12. `plank.png` — Планка

Что исправить: первый кадр — планка с колен, анимация выглядит как повторы.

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

## Новые упражнения

### 13. `burpee.png` — Бёрпи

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

### 14. `low_impact_burpee.png` — Бёрпи без прыжка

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

### 15. `mountain_climber.png` — Скалолаз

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

### 16. `jump_squat.png` — Приседания с выпрыгиванием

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

### 17. `kettlebell_swing.png` — Махи гирей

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

### 18. `battle_rope.png` — Волны канатами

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

### 19. `jumping_jack.png` — Прыжки «звёздочка»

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

### 20. `high_knees.png` — Бег на месте с высоким коленом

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

### 21. `jump_rope.png` — Скакалка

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

### 22. `elliptical.png` — Эллиптический тренажёр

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

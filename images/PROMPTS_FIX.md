# Переделать ещё раз

Файл собран скриптом `tools/make_prompts.py`. Эти картинки вышли с ошибкой. Промпты переписаны. Лучше начать **новый чат** в ChatGPT, чтобы он не повторил прошлую картинку. Сохраните PNG под тем же именем в `images/`.

### 1. `barbell_bench_press.png` — Жим штанги лёжа

Что было не так: гриф нарисован вдоль тела, от головы к коленям. Он идёт поперёк тела, поэтому сбоку виден только круглый блин.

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

IMPORTANT: the two panels must show clearly different poses, the motion must be obvious when the panels are compared.

No text, letters, numbers, arrows, logos or watermarks.
```

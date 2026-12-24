---
name: FORMA
description: Gym diary drawn like a technical sheet; big numbers, thin rules, one bright colour that means "press here".
colors:
  ground: "#1A1714"
  card: "#25211C"
  card-high: "#2F2A24"
  card-highest: "#3A342D"
  divider: "#38322B"
  ivory: "#F5EFE6"
  text-secondary: "#B8B0A5"
  text-hint: "#968E83"
  lime: "#C5F82A"
  on-lime: "#1A1714"
  mark: "#DE2E26"
  danger: "#FF8A73"
typography:
  figure-huge: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "104sp" }
  figure-large: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "64sp" }
  figure-medium: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "50sp" }
  figure-small: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "28sp" }
rounded:
  control: "6dp"
spacing:
  page: "24dp"
components:
  button-primary: { backgroundColor: "{colors.lime}", textColor: "{colors.on-lime}", rounded: "{rounded.control}", height: "58dp" }
  button-tonal: { backgroundColor: "{colors.card-high}", textColor: "{colors.ivory}", rounded: "{rounded.control}", height: "48dp" }
  chip-selected: { backgroundColor: "{colors.ivory}", textColor: "{colors.ground}", rounded: "{rounded.control}" }
  nav-bar: { backgroundColor: "{colors.ground}", textColor: "{colors.text-secondary}" }
---

# Design System: FORMA

Values live in `ui/theme/Theme.kt`; shared parts in `ui/components`. If this file and the code differ, the code is right.

## Overview

FORMA is read at a glance between sets, one hand, sweaty thumb. The look comes from a technical drawing: white line figures with the working muscle in red, large numbers, thin rules between sections, no cards. Each screen answers one question first and keeps the rest a tap away.

- **Главная** is a dashboard: next training day, what is left to eat, protein, water, weight, the week. It has no "start" button; while a workout runs it shows «Продолжить».
- **Тренировки** is where a workout starts.
- **Питание** starts with kcal left and one button for the meal of the hour.
- **Прогресс** starts with body weight and the three lifts that grew most. Charts, muscles, calendar and history are second-level screens.

## Colors

- **Lime** marks what can be pressed as the main action, and the active tab icon. It never decorates and never shows data.
- **Red (`mark`)** is only for the working muscle, today in the week strip, the pointer on the weight ruler and the accent in food drawings. It never means an error.
- **Danger** is for a missed target or a destructive confirm inside a dialog.
- **Ivory** is for numbers, titles, filled bars and the selected chip. **Text-secondary** is for notes, **text-hint** for the least important.
- Surfaces lighter than the ground exist only for controls, sheets, dialogs and menus. Dialogs and sheets are `card`; fields inside them are `card-high`, so the field stays visible.

## Typography

One family: Sofia Sans Semi Condensed, with Russian letter forms (`localeList ru`) and tabular digits (`.tabular()`). The thin face stays only in the workout digest and shared pictures.

- The largest thing on a screen is a number or the name of the training day.
- Large figures use `FigureText` and `capped()`: the system font scale enlarges them by 1.1 at most, and they shrink instead of being cut.
- Check every layout at font scale 1.0, 1.15 and 1.3. A name wraps; it does not end in "…" when there is room for another line.
- The font lacks U+2009 and U+202F: use an ordinary or a no-break space.

## Layout

- Page margin 24 dp (`PagePad`). Text, buttons and rules share that edge.
- Sections are separated by `Hairline`, not by boxes. `SoftCard` is only a section with a rule above it.
- Grids with drawings and the facts grid run to the screen edges (`fullBleed`).

## Shapes

Buttons, chips, fields: radius 6 dp. Bars: 5 dp high, square ends. Circles only for a done set, calendar days and weekday choice.

## Components

- **Buttons.** One lime button per screen. Next to it a tonal button or a quiet text link.
- **Rows (`ListRow`).** Title, a grey note under it, a value on the right, a chevron if it opens something.
- **Drawings.** `ExerciseThumb` in lists, `ExerciseCell` in the day grid, `ExerciseDrawing` when large. Every exercise has two frames. Food drawings (`FoodArt`, `food_*.xml`) are small; numbers and names lead.
- **Weight ruler.** Only on «Прогресс». Rulers and scales were tried for food and rejected.
- **Week strip.** Seven ticks: tall ivory for a training day, red for today until it has a workout, short grey for the rest.
- **Charts.** Ivory line, grey axis, no fill colour of their own.
- **Muscle map.** Pink to dark red by number of sets.

### Workout

- One exercise at a time: name with its drawing, last result, sets. The active set has two large numbers; done sets are one line with a small check.
- When all sets are done the lime button becomes «Завершить упражнение», with «Ещё подход» beside it.
- Rest and pause live in a strip at the bottom and never cover the sets.
- «Дальше» and «Сделано» are lists below. A tap switches to that exercise.
- «Завершить тренировку» is quiet and at the very end until everything is done.

## Do

- Put one main thing on each screen.
- Hide cancel and delete in a menu or a quiet link, and confirm them in a dialog.
- Write plain Russian: what it is, what happens on press.

## Don't

- No emoji. No icons on tiles, circles or capsules.
- No red "delete" button on a screen, no cross on a list row.
- No advice cards on the dashboard or in the diary: a row or a link opens them.
- No «+250 мл» button: water amounts are in a sheet.
- No gradients, shadows, or all-caps labels.

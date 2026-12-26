---
name: FORMA
description: Gym diary drawn like a technical sheet; one big number per screen on one calm band, one bright colour that means "press here".
colors:
  ground: "#1A1714"
  card: "#25211C"
  card-high: "#2F2A24"
  card-highest: "#3A342D"
  divider: "#38322B"
  nav-bar: "#25211C"
  slab: "#2B2620"
  field: "#40392F"
  track: "#4A433A"
  fill: "#D8D0C4"
  big: "#E9E2D7"
  ivory: "#F5EFE6"
  text-secondary: "#C9C2B8"
  text-hint: "#A8A196"
  lime: "#C5F82A"
  on-lime: "#1A1714"
  mark: "#DE2E26"
  danger: "#FF8A73"
typography:
  figure-huge: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "54sp" }
  figure-large: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "42sp" }
  figure-timer: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "36sp" }
  figure-medium: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "32sp" }
  figure-field: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "30sp" }
  figure-small: { fontFamily: "Sofia Sans Semi Condensed", fontSize: "23sp" }
rounded:
  control: "6dp"
spacing:
  page: "24dp"
components:
  button-primary: { backgroundColor: "{colors.lime}", textColor: "{colors.on-lime}", rounded: "{rounded.control}", height: "52dp" }
  button-tonal: { backgroundColor: "{colors.card-high}", textColor: "{colors.ivory}", rounded: "{rounded.control}", height: "48dp" }
  chip-selected: { backgroundColor: "{colors.ivory}", textColor: "{colors.ground}", rounded: "{rounded.control}" }
  nav-bar: { backgroundColor: "{colors.nav-bar}", textColor: "{colors.text-hint}" }
---

# Design System: FORMA

Values live in `ui/theme/Theme.kt`; shared parts in `ui/components`. If this file and the code differ, the code is right.

## Overview

FORMA is read at a glance between sets, one hand, sweaty thumb. The look comes from a technical drawing: white line figures with the working muscle in red, one large number, calm full-width bands that split a screen into blocks, no decorative cards. Each screen answers one question first and keeps the rest a tap away.

- **Главная** is a dashboard: next training day, what is left to eat, protein, water, weight, the week. It has no "start" button; while a workout runs it shows «Продолжить».
- **Тренировки** has two sections as fixed tabs, switched by a tap or a swipe: «Программа» (the next day as one list, the start button pinned under it, then the block «Дни программы») and «Упражнения» (the library). The library is never a row of the programme.
- **Питание** starts with kcal left and one quiet button, «Записать воду». Food is logged with the plus on a meal panel, so there is no second button for it; the plus of the meal of the hour is lime, the only lime on the screen. Below it one `NormRow` per nutrient: outline icon, name, a 2 dp line with «118 из 187 г» under it, and what is left on the right («ещё 69 г», «набрано», «сверх 12 г» for fat and carbs only). The line is quieter than the icon, its empty part barely visible: numbers are read, the line only hints. When a large font leaves no room, the line moves under the row. No dots or ticks on the line: they look like a control. What is left is in regular weight, never bold; the kcal number is `Figure.calm` (40 sp, 500). Every row, kcal too, ends with a small pale arrow (16 dp) and opens `SourcesSheet`: the foods behind the number, largest first, with meal, amount and share. Under it every meal is its own panel that opens.
- **Прогресс** has three tabs, «Обзор», «Календарь» and «Советы». The overview is four blocks: body weight, last workouts, strength, goals. Charts and muscles are second-level screens.
- **Календарь** starts with the month grid: the header with arrows stays on top, a day opens in a sheet, sums and charts follow. It lives in one place only, a tab of «Прогресс»; «Эта неделя» on «Главная» leads to it. No calendar buttons on other screens. A day leads on to its diary.
- **Профиль** says who you are, then one band with the daily norm (kcal is the one large number), the plan as label and value, and the band «Настройки»: one row per subject («Тренировка», «Пульс», «Пост», «Данные», «О приложении»), each with its present state under the name. When a rest signal may not arrive, the row says so in `fat` orange. Each subject is its own short screen made of `SettingsBlock`: heading, note, controls; neighbours alternate band and ground. There is no common «Настройки» screen: five unrelated subjects in one feed could not be scanned.

## Colors

- **Lime** marks what can be pressed as the main action, and the active tab icon. It never decorates and never shows data.
- **Red** is only for the working muscle in drawings and on the muscle map. It never means an error.
- **Danger** is for a missed target or a destructive confirm inside a dialog.
- **Ivory** is for names, labels, numbers in text and the selected chip. Figures of 32 sp and more are `big`, a little darker, so they lead by size and do not glare. **Text-secondary** is for units, targets and notes, **text-hint** for the least important.
- The name of a value («Белок», «Вес») is ivory, its unit is grey. When both are grey there is nothing to scan.
- **`slab`** is a calm band, edge to edge. A screen with several subjects alternates ground and slab, one subject per block, each with its own heading (`titleLarge`): the edge of the band is what separates them. Two bands never touch. On «Главная» and «Питание» there is one, with the main answer; the meal panels below it use the same colour. Fields on it are `field`, bars are `fill` on `track`.
- Other surfaces lighter than the ground exist only for controls, sheets, dialogs and menus. Dialogs and sheets are `card`; fields inside them are `card-high`, so the field stays visible.

## Typography

One family: Sofia Sans Semi Condensed, with Russian letter forms (`localeList ru`) and tabular digits (`.tabular()`). The thin face stays only in the workout digest and shared pictures.

- One thing of 42–54 sp per screen and at most one near 32 sp; everything else is 23 sp or less. Weight 700 at most for figures: larger and heavier sizes were tried and felt airless.
- Large figures use `FigureText` and `capped()`: the system font scale enlarges them by 1.1 at most, and they shrink instead of being cut.
- Check every layout at font scale 1.0, 1.15 and 1.3. A name wraps; it does not end in "…" when there is room for another line.
- The font lacks U+2009 and U+202F: use an ordinary or a no-break space.

## Layout

- Air comes from size, not from fewer rows: a list row is at least 76 dp with 10 dp above and below, a new section starts 28–30 dp lower, a slab has 22–24 dp inside.
- Page margin 24 dp (`PagePad`). Text, buttons and rules share that edge.
- Names, headings and buttons share one left edge, 24 dp. A drawing in a list stands on the right, after the text, so the eye goes straight down the names. Only `FactLine` has a second column: values start at 124 dp (`LabelColumn` = 100 dp).
- `Hairline` stands only between rows of one list, never between blocks: the same line inside and between makes one heap. Blocks are separated by the band, smaller sections by space and a heading. `SoftCard` is a section with a rule above it on inner screens.

## Shapes

Buttons, chips, fields: radius 6 dp. Bars: 3–6 dp high, square ends. Circles only for calendar days and weekday choice; a done set or day is a plain tick.

## Components

- **Buttons.** One lime button per screen. Next to it a tonal button or a quiet text link.
- **Header buttons (`HeaderButton`).** An action beside a heading or a date that opens a screen («График», «Весь день и правка») stands on a filled plate, 38 dp high. Bare text there read as a caption, not as a button. `QuietLink` is left for rare and undo actions.
- **Panels that open (`MealRow`).** Only for items that unfold in place: each on its own `slab` plate with 8 dp between them, an arrow down when there is something inside and a plus when it is empty. The contents open inside the same plate, with rules between the entries. The plate is 12 dp wider than the page margin, so its text keeps the common left edge.
- **Rows (`ListRow`).** Title, a grey note under it, a value on the right, a small pale chevron (`Palette.Arrow`, 16 dp) if it opens something: it stands in almost every row and must not compete with the text.
- **Exercise rows (`DrawingRow`).** Name and note on the left, drawing 72 × 54 dp on the right, after it a value if there is one. Same in the day, the whole programme, the library, «Дальше» in a workout and «Сила растёт». Done exercises in a workout have no drawing.
- **Value rows (`FactLine`).** Label, value with its unit. No bar: «72 из 187 г» already says it.
- **Drawings.** `ExerciseThumb` in lists, `ExerciseDrawing` when large. In lists the lines are evened out to about 5:1 (`evenStrokes`): thinner than a pixel they fade next to text. Red is not boosted. Every exercise has two frames. Food drawings (`FoodArt`, `food_*.xml`) are small; numbers and names lead. They are flat, with muted natural colours on the food, dusty blue crockery and ivory outlines; no shading or volume, no bright colours, no lime.
- **Amounts (`AmountRow`).** Minus, a field to type in, plus. Quick sizes stand under it as chips; any other number can be typed.
- **Month grid (`MonthGrid`).** One grid for all calendars: a filled circle for a workout or a supplement, a ring for water, a tinted cell with the difference for food. Today is marked without a mark too.
- **Section tabs (`SectionTabs`).** Sections of one screen («Программа», «Упражнения», «История»; «Дневник», «Что съесть»; «Обзор», «Календарь», «Советы»): fixed under the status bar, edge to edge, an ivory line under the selected one. The line follows the finger while the pages are swiped.
- **Choice (`SegmentedPills`).** A choice inside a page: what the calendar shows, a period. Two or three share the width equally, four and more by the length of the label, so the letters are one size.
- **Weight.** The line of weigh-ins is the top edge of the slab, under it what changed and whether the pace fits the goal. No rulers, ticks or pointers anywhere: they look like a control to turn.
- **Week strip.** Day names, under them a tick for a workout and a dot for the rest. Today is ivory.
- **Charts.** Ivory line, grey axis, no fill colour of their own.
- **Muscle map.** Pink to dark red by number of sets.

- **Similar exercises.** At the end of an exercise page and on top of the picker when replacing. Rows like in the library; a tap opens a sheet with what can be done: replace or add, in the workout or in the programme.
- **Day sheet (`DaySheet`).** A tap on any day of any month grid opens the whole day in a sheet: workouts with sets, food, water, supplements, weight.
- **Supplement advice.** Dose and time stand above the amount while an intake is being recorded. A missed daily supplement is one line in the «Спортпит» plate. The full list is folded at the end of the sheet.

### Motion

- 180 ms, in `Motion`. Tabs cross-fade, inner screens slide a little to the side, panels unfold from the top, strips at the bottom edge rise and sink. Sheets close with their own movement, then the action runs.
- Motion only answers a press. Nothing moves by itself.

### Workout

- Warm-up is the first step, with its steps open and «Приступить к упражнениям». «Начать без разминки» is a quiet link.
- The number in the header is the order of doing, not the place in the list. The time in the header opens the details panel and closes it.
- Buttons name what comes next («Начать подход», «Продолжить»), never «Скрыть» or «Пропустить».
- One exercise at a time: name with its drawing, last result, sets. The active set has two filled fields with the unit beside the number; done sets are one line with a small tick.
- When all sets are done the lime button becomes «Завершить упражнение», with «Ещё подход» beside it.
- Actions with the exercise and with the workout are in one menu at the top.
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
- No read-only element that looks like a picker, dial or slider.
- No «+250 мл» button: water amounts are in a sheet.
- No gradients, shadows, or all-caps labels.

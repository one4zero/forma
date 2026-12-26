---
name: KuwatUp
description: Gym diary drawn like a technical sheet; one big number per screen on one calm band, one bright colour that means "press here".
colors:
  ground: "#0F1113"
  card: "#1A1E22"
  card-high: "#2A3037"
  card-highest: "#38414A"
  divider: "#30373D"
  nav-bar: "#1A1E22"
  slab: "#21262B"
  field: "#39424A"
  track: "#434B53"
  fill: "#FFFFFF"
  big: "#FFFFFF"
  ivory: "#FFFFFF"
  text-secondary: "#C6CED6"
  text-hint: "#98A2AC"
  lime: "#C5F82A"
  on-lime: "#0F1113"
  protein: "#6DB8FF"
  water: "#3FD6CB"
  fat: "#FFB35C"
  carbs: "#C3A0FF"
  fiber: "#9BD08A"
  mark: "#DE2E26"
  danger: "#FF8370"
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

# Design System: KuwatUp

Values live in `ui/theme/Theme.kt`; shared parts in `ui/components`. If this file and the code differ, the code is right.

## Overview

KuwatUp is read at a glance between sets, one hand, sweaty thumb. The look comes from a technical drawing: white line figures with the working muscle in red, one large number, graphite blocks on a nearly black ground, as cards or as full-width bands. White text on graphite carries the contrast; colour belongs to data and to the one button. Each screen answers one question first and keeps the rest a tap away.

- **Главная** is a dashboard: next training day, what is left to eat, protein and water with a line in their own colour, weight, the week as bars, the goal of the month. It has no "start" button; while a workout runs it shows «Продолжить», the drawing of the current exercise and «12 из 24 подходов». The drawing stands on the right, centred to the height of the card.
- **Тренировки** has two sections as fixed tabs, switched by a tap or a swipe: «Программа» (the next day as one list, the start button pinned under it, then the block «Дни программы») and «Упражнения» (the library). The library is never a row of the programme. The last row of «Дни программы», «Пересобрать программу», says what the programme is built for and opens `SetupSheet`: place, gear at home, accent, days. Single and multiple choice are the same pills; the note under them says what the choice does.
- **Питание** starts with kcal left and one quiet button, «Записать воду». Food is logged with the plus on a meal panel, so there is no second button for it; the plus of the meal of the hour is lime, the only lime on the screen. Below it one `NormRow` per nutrient: outline icon, name, a 2 dp line with «118 из 187 г» under it, and what is left on the right («ещё 69 г», «набрано», «сверх 12 г» for fat and carbs only). The line is quieter than the icon, its empty part barely visible: numbers are read, the line only hints. When a large font leaves no room, the line moves under the row. No dots or ticks on the line: they look like a control. What is left is in regular weight, never bold; the kcal number is `Figure.calm` (40 sp, 500). Every row, kcal too, ends with a small pale arrow (16 dp) and opens `SourcesSheet`: the foods behind the number, largest first, with meal, amount and share. Under it every meal is its own panel that opens.
- **Продукты**, the last tab of «Питание», is the catalogue: search, group pills, «Свой продукт» and «Из JSON», then the groups. A tap opens `FoodSheet`: kcal large, macros, up to six vitamins with their share of the day and «Ещё N», the lime «Записать в дневник», and a quiet «Изменить продукт». In the search of a meal the same rows carry a pencil, because there a tap logs the food.
- **Прогресс** has two tabs, «Обзор» and «Календарь» («Советы» exists in code and is switched off with `BuildConfig.ADVICE`). The overview is five blocks: body weight, strength level, last workouts, strength, goals. The level block is the name of the level, a ladder of five steps in `ivory` and one sentence about what to do next; «Все уровни» opens its own screen, where each level opens a sheet with the kilograms it needs. Charts and muscles are second-level screens.
- **Календарь** starts with the month grid: the header with arrows stays on top, a day opens in a sheet, sums and charts follow. It lives in one place only, a tab of «Прогресс»; «Эта неделя» on «Главная» leads to it. No calendar buttons on other screens, with one exception the user asked for: the calendar icon left of the day in «Питание» opens the same grid in a sheet (`DayPicker`) and only picks the day of the diary. A day leads on to its diary.
- **Профиль** has two swipe tabs. «Профиль» says who you are, then the body, the measurements, the daily norm (kcal is the one large number) and the plan as label and value. The body card is a portrait (`BodyCard`): the verdict in words and up to three numbers on the left, the grey figure cut by the hairline on the right (`WaistPortrait`), with a white tape on the waist, pale until the waist is measured. Only a number outside the usual range takes colour: `protein` blue for less, `fat` orange for more. Every explanation sits behind «Что это значит». In the light theme the figure is lighter, otherwise it would outweigh the numbers. The measurements are a short list in two columns, one when the text does not fit; a small grey difference stands only where it is larger than the error of the tape, and a tap opens the history of that place. «Записать замеры» is the lime button of the page unless the card about an outdated programme is there. «Настройки» has the account, the theme and one row per subject («Тренировка», «Пульс», «Пост», «Данные», «О приложении»), each with its present state under the name. When a rest signal may not arrive, the row says so in `fat` orange. Each subject is its own short screen made of `SettingsBlock`: heading, note, controls; neighbours alternate band and ground. The tab is only a list of subjects: five unrelated subjects unfolded in one feed could not be scanned.

## Colors

- **Graphite** (since 1.3.7) replaced a warm brown that looked dull: the ground is cold and nearly black, text is white. No warm greys anywhere, the skin of the muscle figure included.
- **Lime** marks what can be pressed as the main action, and the active tab with its label. It never decorates and never shows data.
- **Red** is only for the working muscle in drawings and on the muscle map. It never means an error.
- **Data colours**: protein blue, water teal, fat orange, carbs violet, fibre green. A nutrient has the same colour on every screen. Lines in lists (`NormRow`) are a step dimmer than the icon. Orange is also the "needs attention" text in settings.
- **Danger** is for a missed target or a destructive confirm inside a dialog.
- **`ivory`** (white; the name is historical) is for names, labels, numbers in text and the selected chip, `big` for figures of 32 sp and more. **Text-secondary** is for units, targets and notes, **text-hint** for the least important.
- The name of a value («Белок», «Вес») is white, its unit is grey. When both are grey there is nothing to scan.
- **`slab`** is a calm band, edge to edge. A screen with several subjects alternates ground and slab, one subject per block, each with its own heading (`titleLarge`): the edge of the band is what separates them. Two bands never touch. On «Главная» and «Питание» there is one, with the main answer; the meal panels below it use the same colour. Fields on it are `field`, bars are `fill` on `track`.
- Other surfaces lighter than the ground exist only for controls, sheets, dialogs and menus. Dialogs and sheets are `card`; fields inside them are `card-high`, so the field stays visible. Every sheet passes `scrimColor = Palette.Scrim`: with the standard one a slab under it gets the colour of the sheet and the edge disappears.

### Theme and layout

Two independent choices in «Профиль», «Настройки»:

- **«Тема»**: «Системная», «Светлая», «Тёмная». Colours only (`Look.dark`).
- **«Вид»**: «Карточки» (default) or «Ровный» (`Look.flat`). How the blocks stand apart.

They make four palettes in `Theme.kt`: `NightCards`, `NightShades` (flat dark), `DayShades` (light cards), `DaySheet` (flat light, a white sheet). Code asks `Look.flat` for shapes, gaps and bands and `Look.dark` only for colours; mixing them up breaks two of the four looks. Check a new screen in all four.

**«Карточки»**

- Light: ground `#E8EBEE`, white cards. Dark: cards one step lighter than the ground. Radius 24 dp, soft shadow, 12 dp from the screen edge and from each other, 18 dp inside. The text keeps the common left edge.
- The tab bar floats: a rounded panel over the list, the list runs under it and melts at the edge (`melt`, `fade`). No text stands bare on the ground next to cards: the header of a workout is a panel too (`WorkoutTop`), warnings and notes are blocks.
- Inside a card, sheet or dialog `LocalOnCard` is true: controls take `softFill()`, so a white button never lands on a white card.

**«Ровный»**

- The drawing described above: bands edge to edge, corners of 6 dp, thin rules, no shadows.

**Both**

- `Block` is padding or a card, `Slab` is a band or a card, `cardRow` joins the rows of a long list into one card, `PinnedBottom` is a strip or a floating panel. All in `ui/components/Panels.kt`. A new screen uses them and never draws its own card.
- In light colours bars and the selected bar of the week are black; data colours are brighter in bars than in text, where white needs a darker shade. The main button stays lime, the brighter `LimeFill`; lime as text or line is dark olive.
- Exercise drawings are recoloured to dark lines (`dayInk`), the muscle figure stays the same. A shared picture is drawn in the colours of the app: on white or on graphite.
- Never three layers of plate in one place (ground, card, rail, button): the selected part of a switch fills its whole segment, without an inset.

## Typography

One family: Sofia Sans Semi Condensed, with Russian letter forms (`localeList ru`) and tabular digits (`.tabular()`). The thin face stays only in the workout digest and shared pictures.

- One thing of 42–54 sp per screen and at most one near 32 sp; everything else is 23 sp or less. Weight 700 at most for figures: larger and heavier sizes were tried and felt airless.
- Large figures use `FigureText` and `capped()`: the system font scale enlarges them by 1.1 at most, and they shrink instead of being cut.
- Check every layout at font scale 1.0, 1.15 and 1.3. A name wraps; it does not end in "…" when there is room for another line.
- The font lacks U+2009 and U+202F: use an ordinary or a no-break space.

## Layout

- Air comes from size, not from fewer rows: a list row is at least 76 dp with 10 dp above and below, a new section starts 28–30 dp lower, a slab has 22–24 dp inside.
- Page margin 24 dp (`PagePad`). Text, buttons and rules share that edge.
- Names, headings and buttons share one left edge, 24 dp. A drawing in a list stands on the right, after the text, so the eye goes straight down the names. Values stand at the right edge (`FactLine`); only the plan in «Профиль» has a second column at 124 dp (`LabelColumn` = 100 dp).
- `Hairline` stands only between rows of one list, never between blocks: the same line inside and between makes one heap. Blocks are separated by the band, smaller sections by space and a heading. `SoftCard` is a section with a rule above it on inner screens.

## Shapes

Buttons, chips, fields: radius 6 dp, with cards 14 dp (`ControlShape`). Bars: 3–6 dp high, ends rounded by 2 dp. Circles only for calendar days and weekday choice; a done set or day is a plain tick.

## Components

- **Buttons.** One lime button per screen. Next to it a tonal button or a quiet text link.
- **Header buttons (`HeaderButton`).** An action beside a heading or a date that opens a screen («График», «Весь день и правка») stands on a filled plate, 38 dp high. Bare text there read as a caption, not as a button. `QuietLink` is left for rare and undo actions.
- **Panels that open (`MealRow`).** Only for items that unfold in place: each on its own `slab` plate with 8 dp between them, an arrow down when there is something inside and a plus when it is empty. The contents open inside the same plate, with rules between the entries. The plate is 12 dp wider than the page margin, so its text keeps the common left edge.
- **Rows (`ListRow`).** Title, a grey note under it, a value on the right, a small pale chevron (`Palette.Arrow`, 16 dp) if it opens something: it stands in almost every row and must not compete with the text.
- **Exercise rows (`DrawingRow`).** Name and note on the left, drawing 72 × 54 dp on the right, after it a value if there is one. Same in the day, the whole programme, the library, «Дальше» in a workout and «Сила растёт». Done exercises in a workout have no drawing.
- **Value rows (`FactLine`).** Label on the left, «31 из 187 г» on the right, under them a line in the colour of the value when there is a norm. When a large font leaves no room, the value moves to the next line.
- **Drawings.** `ExerciseThumb` in lists, `ExerciseDrawing` when large. In lists the lines are evened out to about 5:1 (`evenStrokes`): thinner than a pixel they fade next to text. Red is not boosted. Every exercise has two frames. Food drawings (`FoodArt`, `food_*.xml`) are small; numbers and names lead. They are flat, with muted natural colours on the food, dusty blue crockery and light outlines; no shading or volume, no bright colours, no lime.
- **Nutrients (`NutrientsPage`).** What is short comes first, five rows at most, the rest is folded under «Ещё N»; what is enough is one folded line with grey names. A blue line is less than the norm, a grey one is enough, as in the calendar. When the composition of the food is unknown the page says so and never says «мало». «День» and «Месяц» next to the date are words with a line under the chosen one: a full switch there would be heavy.
- **Sheets.** What a sheet shows is loaded before it opens. A sheet that grows while it slides in stays cut off at the bottom.
- **Amounts (`AmountRow`).** Minus, a field to type in, plus. Quick sizes stand under it as chips; any other number can be typed.
- **Month grid (`MonthGrid`).** One grid for all calendars: a filled circle for a workout or a supplement, a ring for water, a tinted cell with the difference for food. Today is marked without a mark too.
- **Section tabs (`SectionTabs`).** Sections of one screen («Программа», «Упражнения», «История»; «Дневник», «Что съесть», «Нутриенты»; «Обзор», «Календарь», «Советы»): fixed under the status bar. Flat: edge to edge, a line under the selected one. Cards: a rail with a raised thumb that fills the whole segment. Both follow the finger while the pages are swiped.
- **Choice (`SegmentedPills`).** A choice inside a page: what the calendar shows, a period. Two or three share the width equally, four and more by the length of the label, so the letters are one size. The filled part takes the whole segment, no inset, and slides to the pressed one. No ripple on switches, section tabs and rows with an on/off switch (`AppSwitch`): it is a rectangle and showed as a square next to the rounded fill. The label shrinks a little instead.
- **Press (`PressFade`).** Rows and links with no fill of their own answer a press by fading for a moment. The default Android ripple fills a rectangle and stuck out of the cards, so it is replaced for the whole app through `LocalIndication`. Buttons with a fill keep the ripple: it follows their shape.
- **Share sheet (`ShareCard`).** Format, picture, then pills with what is on it (light means visible) and a field for one's own words, then the buttons. The choice of what to hide is remembered, except body weight: it is hidden every time. The heading says «Тренировка», because «Верх Б» means nothing to a stranger. The licence of the figure is one tiny line: it may not be removed.
- **Deleting a record.** A quiet link at the very bottom of its page, then a dialog that names what goes away.
- **Tab bar (`TabBar`).** Five tabs, icon and label of one size. At rest the selected one has its colour and a short line, no plate under it. On a press the line swells into a pale plate, flows to the pressed tab (the front edge runs ahead, the back one catches up) and shrinks into the line there: one shape, about 0.4 s.
- **Weight.** The line of weigh-ins is the top edge of the slab, under it what changed and whether the pace fits the goal. No rulers, ticks or pointers anywhere: they look like a control to turn.
- **Week bars (`WeekBars`).** «Эта неделя» shows the total time as the figure and seven bars: height and the number above are minutes, a dashed outline is the next planned workout with its expected length, a low grey stub is a day without one. Today's name is bold. Bars grow from a common scale of at least 45 minutes, so one short workout does not look like a full one. The block always has the same height, with or without data. The streak is a quiet line under them.
- **Charts.** White line, grey axis, no fill colour of their own.
- **Muscle map.** Pink to dark red by number of sets, on a graphite figure. The skin tone is set twice, in `BodyModel.kt` and in `body.frag`: change both.

- **Similar exercises.** At the end of an exercise page and on top of the picker when replacing. Rows like in the library; a tap opens a sheet with what can be done: replace or add, in the workout or in the programme.
- **Day sheet (`DaySheet`).** A tap on any day of any month grid opens the whole day in a sheet: workouts with sets, food, water, supplements, weight.
- **Supplement advice.** Dose and time stand above the amount while an intake is being recorded. A missed daily supplement is one line in the «Спортпит» plate. The full list is folded at the end of the sheet.

### Motion

- 180 ms, in `Motion`; switches slide with `Motion.glide()`, fast at first and slowing into place. Tabs cross-fade, inner screens slide a little to the side, panels unfold from the top, strips at the bottom edge rise and sink. Sheets close with their own movement, then the action runs.
- Motion only answers a press. Nothing moves by itself.
- A screen that reads the database is drawn when the data has come («Главная», «Программа»): a first frame with zeros is shorter, makes the blocks jump and loses the scroll position.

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
- No gradients or all-caps labels. Shadows only under cards. The one exception to gradients is the melting edge of a list.

---
name: FORMA
description: Calm gym diary on a warm dark ground; one bright colour means "press here".
colors:
  ground: "#1A1714"
  nav-bar: "#211D19"
  card: "#25211C"
  card-high: "#2F2A24"
  card-highest: "#3A342D"
  divider: "#38322B"
  ivory: "#F5EFE6"
  text-secondary: "#B8B0A5"
  text-hint: "#968E83"
  lime: "#C5F82A"
  on-lime: "#1A1714"
  protein: "#8EC1F0"
  fat: "#F0B16E"
  carbs: "#BCA3F2"
  water: "#7CCFC9"
  danger: "#FF8A73"
typography:
  display:
    fontFamily: "Nunito"
    fontSize: "28sp"
    fontWeight: 800
    lineHeight: "34sp"
    letterSpacing: "-0.3sp"
  figure:
    fontFamily: "Nunito"
    fontSize: "40sp"
    fontWeight: 900
    lineHeight: "48sp"
    letterSpacing: "-0.6sp"
  screen-title:
    fontFamily: "Nunito"
    fontSize: "26sp"
    fontWeight: 800
    lineHeight: "32sp"
    letterSpacing: "-0.3sp"
  card-title:
    fontFamily: "Nunito"
    fontSize: "17sp"
    fontWeight: 700
    lineHeight: "24sp"
  item-title:
    fontFamily: "Nunito"
    fontSize: "15sp"
    fontWeight: 700
    lineHeight: "20sp"
  body:
    fontFamily: "Nunito"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "20sp"
  body-small:
    fontFamily: "Nunito"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "16sp"
  label:
    fontFamily: "Nunito"
    fontSize: "14sp"
    fontWeight: 700
    lineHeight: "18sp"
  axis:
    fontFamily: "Nunito"
    fontSize: "10sp"
    fontWeight: 500
    lineHeight: "12sp"
rounded:
  sm: "12dp"
  tile: "14dp"
  md: "16dp"
  card: "20dp"
  frame: "28dp"
  pill: "999dp"
spacing:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  xl: "20dp"
  xxl: "24dp"
  section: "32dp"
components:
  button-primary:
    backgroundColor: "{colors.lime}"
    textColor: "{colors.on-lime}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "14dp 22dp"
    height: "50dp"
  button-primary-disabled:
    backgroundColor: "{colors.card-high}"
    textColor: "{colors.text-hint}"
  button-tonal:
    backgroundColor: "{colors.card-highest}"
    textColor: "{colors.ivory}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "12dp 18dp"
    height: "44dp"
  card:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ivory}"
    rounded: "{rounded.card}"
    padding: "16dp"
  stat-tile:
    backgroundColor: "{colors.card-high}"
    textColor: "{colors.ivory}"
    rounded: "{rounded.tile}"
    padding: "10dp 12dp"
  chip-filter:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ivory}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "8dp 16dp"
  chip-filter-selected:
    backgroundColor: "{colors.ivory}"
    textColor: "{colors.ground}"
  choice-card:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ivory}"
    rounded: "{rounded.card}"
    padding: "16dp 20dp"
  choice-card-selected:
    backgroundColor: "{colors.card-high}"
    textColor: "{colors.ivory}"
  input-field:
    backgroundColor: "{colors.card}"
    textColor: "{colors.ivory}"
    typography: "{typography.item-title}"
    rounded: "{rounded.md}"
  nav-bar:
    backgroundColor: "{colors.nav-bar}"
    textColor: "{colors.text-secondary}"
  nav-item-active:
    textColor: "{colors.ivory}"
    iconColor: "{colors.lime}"
---

# Design System: FORMA

## Overview

FORMA is a training diary for the gym moment: a glance between sets, one hand, sweaty thumb. The visual world is a calm consumer app translated to dark. The ground is warm umber-black, not blue-black or neutral #0B0B0B. Content sits on soft tonal cards with no borders and no shadows. The type is a rounded humanist sans in sentence case. One saturated colour, acid lime, carries a single meaning: "this can be pressed".

The interface is Material 3 underneath: the navigation bar, text fields and touch targets behave as Android users expect. The brand lives in the details: the warm ground, the ivory text, the 20 dp card radius, pill-shaped actions and the lime that never decorates.

Key characteristics:
- One idea per card, 16 dp padding, a single scrolling column. Small type and quiet spacing inside, air between cards.
- Numbers are the content: the large ivory figure is the focal point of a card, with a plain-language caption beside it.
- Plain Russian labels; no kickers, no all caps, no meta strings joined with dots.

## Colors

### Primary
- **Lime** `#C5F82A`, used for the primary pill button and the active tab icon only. Text on lime is `#1A1714`.

### Neutral
- **Ground** `#1A1714`: page background and the window/splash colour.
- **Nav bar** `#211D19`: bottom navigation surface.
- **Card** `#25211C`, **Card high** `#2F2A24`, **Card highest** `#3A342D`: three tonal steps. Cards sit on Card; meter tracks, secondary buttons and the selected choice card use the higher steps.
- **Ivory** `#F5EFE6`: primary text, large figures and every *selection* state.
- **Text secondary** `#B8B0A5` and **Text hint** `#968E83`: warm greys tinted from ivory, never neutral grey.

### Data colours
- **Protein** `#8EC1F0`, **Fat** `#F0B16E`, **Carbs** `#BCA3F2`, **Water** `#7CCFC9`: muted, used only in meters and macro figures.
- **Danger** `#FF8A73`: the mistake bullets on the exercise screen and field errors.

### Named Rules
- **The One Meaning Rule.** Lime means "press here". It never colours data, headings, icons in lists or selected options. If two lime things appear on one screen, one of them is wrong (the active tab excepted).
- **The Ivory Selection Rule.** Selected segments, filter pills and choice cards turn ivory (fill or 2 dp border), so the selection never competes with the action.

## Typography

One family: **Nunito** variable (self-hosted at `res/font/nunito_variable.ttf`, weights 500–900, full Cyrillic). Its digits are tabular by default, so figures do not jitter when they change.

### Hierarchy
- **Figure** 40 sp Black / **Display** 28 sp ExtraBold: body weight, calories left on the nutrition screen, onboarding intro. Inside charts and rings the figure drops to 19–22 sp.
- **Screen title** 26 sp ExtraBold: top of each tab, with supporting text *below* in body secondary.
- **Card title** 17 sp Bold and **Item title** 15 sp Bold.
- **Body** 14 sp Medium, line height 20; **Body small** 12 sp for list subtitles, captions and tip text.
- **Label** 14 sp Bold for buttons, pills and segments; **Axis** 10 sp in hint colour for chart labels.
- The scale was reduced one step on 13.12.2026 after feedback that the interface felt too large: smaller type, tighter padding inside cards, the same 12 dp air between cards.
- A second density pass on 18.12.2026: actions moved inline. A card's action is a compact pill beside its text, not a full-width button under it; lists of days, sessions and settings are rows in one card divided by hairlines; secondary actions are quiet text links; long explanations are one short sentence in body small.

### Named Rules
- **Sentence case only.** No uppercase labels and no tracked-out caps anywhere.
- **Context goes under the heading.** A date or explanation follows the heading in secondary text; nothing sits above a heading as a kicker.

## Layout

A single column with 16 dp side margins, cards 12 dp apart, and 16 dp padding inside a card. The vertical rhythm uses an 8 dp module, and text line heights are multiples of 4. Section titles get 16 dp above and 4 dp below. Screens scroll under the status bar inset (applied once on the NavHost) and stop above the navigation bar.

## Elevation & Depth

Flat and tonal. Depth comes only from the three card steps over the ground. There are no shadows and no borders on cards. The one border in the system is the 2 dp ivory outline of a selected choice card.

## Shapes

- Cards and choice cards: 20 dp. The exercise frame: 28 dp. Fields and thumbnails: 16 dp. Stat tiles and the selected-day panel: 14 dp.
- Buttons, chips, segments, meters and day marks are fully round (pills and circles).

## Components

### Buttons
- **Primary pill**: lime fill, 48 dp tall, label in ExtraBold. One per screen. When disabled it drops to Card high with hint text, so it loses the lime. The **compact** variant (40 dp, "Начать", "Продолжить") sits at the right of a card's title block.
- **Tonal pill**: Card highest fill, ivory label, 42 dp, for secondary actions; compact variant 36 dp ("Изменить", "Записать", "Ещё 10").
- **Quiet link**: secondary-text label with no fill ("Вся программа", "Пересобрать", "Восстановить"). Destructive or rare actions use it, always behind a confirm dialog.
- **List row**: item title, body-small subtitle, optional fact pill, trailing value and a chevron; the whole row is the target.
- **Press feedback**: a soft spring to 97 % scale (no bounce) on cards, pills and choice cards. Entrances do not animate.

### Chips
- **Filter pill**: Card fill, ivory label; when selected it turns to an ivory fill with ground-colour text. It sits on the ground: inside a Soft card an unselected pill disappears, so pickers inside cards use Card highest fills.
- **Effort faces** («Легко», «Нормально», «Тяжело»): three bare Rounded sentiment icons (very satisfied, satisfied, dissatisfied), 24 dp in 40 dp targets, at the right end of a done exercise row. Unrated, all three are secondary text. After a choice the other two shrink away to the right and the chosen face stays, ivory; tapping it opens the three again (chosen ivory, others hint). No colour emoji and no pills.
- **Fact pill**: Card high, small label (reps, equipment, mechanic) on the exercise screen.

### Charts and numbers
- **Stat tile**: Card high, 14 dp radius, a 17 sp Bold value over a 12 sp caption. Two or three in a row replace label-value lines.
- **Bars**: rounded bars grow from zero; the norm is a dashed hint-coloured line with a 10 sp caption at its left end. Bars that reach the norm are full colour, the rest at 40–45 % alpha. Tapping a bar selects that day (a Card-high column behind it).
- **Delta bars**: food per day grows up (over) or down (under) from a dashed norm line; colour follows the ±10 % rule (blue under, ivory in range, orange over). Today is left out until the day ends.
- **Heatmap calendar**: food days are rounded 12 dp tiles tinted by the same rule, stronger for a bigger gap, with the delta in 9.5 sp under the date.
- **Weight chart**: ivory 7-day average line over hint-coloured raw dots, an ivory 14 % → transparent fill, three kg gridlines and three date labels. Dragging shows an ivory tooltip with the nearest weigh-in.
- **Exercise progress chart**: the weight chart's ivory line over the estimated one-rep max per session; deload and fasting sessions are hollow points and stay off the line's trend.
- **Calorie ring**: 9 dp stroke on Card high, ivory progress, danger red for anything over the norm; the remaining kcal sits in the centre.
- Lime never appears in a chart: it stays the colour of pressable things.

### Cards / Containers
- **Soft card**: Card fill, 20 dp radius, 16 dp padding, holding one idea. When it is tappable, the whole card is the target and springs on press.

### Inputs / Fields
- Filled `TextField` on Card, 16 dp radius, no indicator line, label in secondary text, lime cursor. The last field of a form uses `ImeAction.Done`.

### Navigation
- The Material 3 `NavigationBar` on Nav bar colour with five Rounded icons, with no indicator capsule. Labels stay on one line and shrink at a large system font instead of wrapping. The active item is a lime icon over an ivory label; inactive icons and labels are secondary text.

### Nutrition day
- One summary card: the fast line on fast days ("Ифтар в 15:58", time left on the right, a 4 dp ivory meter for the fasting hours), then calories left as a 28 sp figure with "X из Y" on the right, the kcal meter, four stacked macro meters in a row, and the water row: "Вода 0,8 из 2,8 л" over a teal meter and a "⋯" button; the whole row opens the water sheet. All volumes (250 мл included), a custom volume, the water calendar and "Убрать последнюю запись" (confirmed) live in a bottom sheet.
- Food search rows: a tap logs a portion, a bare pencil at the right edits the product itself (name, values per 100 g, piece weight, drink; "Убрать из списка" is a quiet confirmed link). "Свой продукт" and "Из JSON" are two compact pills over the list; the product dialog switches "Вручную / JSON" with segmented pills. JSON mode shows a monospace field with the template as placeholder, three quiet links (Шаблон, Копировать, Вставить) and a live line that names what was read or what is wrong.
- The entry dialog: grams (or pieces), "Во сколько" with a clock pill, and "Приём пищи" with a pill and a small chevron that opens a menu of that day's meals (on a fast day: Сухур, Ифтар, Поздний ужин; the current one has a check). At a large font the pill drops under its label instead of breaking it. Quiet links ("Поправить калории и БЖУ", "Удалить запись") wrap as whole words.
- **Diary tabs** under the summary: filter pills, "Все" pinned at the left, the meals of that day scrolling beside it (fast day: Сухур, Ифтар, Поздний ужин). Today opens on the meal whose time it is, other days on "Все". A meal tab shows its entries open; under it a compact tonal pill "Что съесть на ужин" opens the advice screen on that meal; plates and hints never sit in the diary itself.
- **Goal burst**: when water, protein, fibre or calories reach the day's norm, an ivory glint runs along that meter and small drops of its colour leap off and fade, 1.5 s, once a day per goal, with a confirm haptic. Water also keeps a teal check beside the figure. No confetti, no dialog. With system animations off only the check remains.
- Sports nutrition is the last row of the diary ("Спортпит"), collapsed to a list of names. "+" opens a bottom sheet with the supplement chips and dose panel; an entry shows its time and "до / во время / после тренировки" instead of grams, and kcal only when there are any.

### Workout
- A set row: the bare set number in secondary text (no circle), the weight and reps fields, and a **set check** at the right: an empty 28 dp ring (1.5 dp, hint colour) in a 44 dp target. Done, it fills ivory and a ground-colour check scales in; the fields drop their fill.
- A done exercise is one row: thumbnail, name and result in muted text, effort faces at the right; the row opens its sets.
- An exercise never folds by itself. Once its sets are ticked, "＋ Подход" stays at the left and "Завершить упражнение" becomes a lime compact pill at the right; pressing it folds the exercise into "Сделано".
- "Завершить тренировку" is the last item of the list, a compact tonal pill centred under the supplements. When every exercise is finished it is replaced by a card at the top of the list ("Все упражнения сделаны") with a full-width lime button that nudges three times; the list scrolls to it. Nothing is pinned to the bottom except the pause bar while paused and the small rest button.

### Profile
- The tab holds only who the user is: the profile card with "Изменить", then one list card at the end: "Пост", "Настройки", "О приложении", each a list row with a chevron.
- "Настройки" is a second-level screen (back arrow and title, no tab bar): rest between sets, workout signals, heart rate, the AI export and the backup. "О приложении" shows the mark, name and version, two short paragraphs on what the app does and where the data lives, and a "Новые версии" row that opens the releases page.

### Motivation
- **Body figure**: an anatomical model (Écorché, CC BY-SA 4.0), warm grey where nothing was trained, then light pink through red to dark red, like real muscle (the user's choice). The only place red does not mean danger. Load is shown by tone alone: no stripes, hatching or outlines on the body, except the ivory outline of a tapped muscle on the "Мышцы за неделю" map, with one line of text under the figure.
- **Workout digest** (signature): the result screen of any workout, new or old. The title is thin type, the date sits at its right end, and one body stands in the middle with hairlines running to the four to six main muscles: a percentage with the muscle name under it. The rest is one quiet line, "30 % ещё 5 мышц", and a tap lists them. Three figures follow, then up to a few rows under hairlines, then a note in hint colour. No cards or fills around any of it.
- **The figure turns.** The finger drags it like a real object, and vertical scrolling still works through it. The labels fade when the body moves and come back beside the muscles visible from that side. The intro plays once: the body makes half a turn while a ring of light passes from head to feet and the muscles take colour behind it. It draws only while something moves. If the phone cannot show it, a flat figure stands in its place, front half beside back half; shared pictures always use that split figure.
- **Thin technical type**: Sofia Sans 300–500 for the digest, the month picture and shared images only; Nunito everywhere else. Its Cyrillic needs a Russian locale, otherwise the letters are Bulgarian. No thin or narrow spaces: the font lacks them.
- **Shared pictures** come as Сторис 1080 × 1920 (default), Публикация 1080 × 1350 and Квадрат 1080 × 1080; the last choice is not remembered, so the default stays predictable. The sheet has segmented pills, a live preview, a lime "Поделиться" and a quiet "Сохранить". The author line of the model is always on the picture.
- **Achievement badges** (signature): enamel pins with a metal rim, 24 of them, each its own object with its own small motion (the kettlebell swings, the last link clicks shut, the whale flicks its tail). The metal shows how hard it was: copper, bronze, steel, gold, gold with platinum. Light on them follows the tilt of the phone. A new one rolls in with a turn and a single glint along the edge. Opened large, it spins under the finger; the date is engraved on the back. Not yet earned, a badge is bare unpolished metal without enamel, with "37 из 50" under its name. Badges stand on the ground or a card with no tile, ring or glow behind them. No points, coins or confetti.
- **Streak** counts weeks, not days, and is one quiet line under the week strip on Home. **Month goal** is a title, "12 из 16" and a 6 dp meter in the same card; it appears on Home only once set.
- **Strength level** is a fact pill on the strength rows and a card with a meter on the exercise progress screen.
- **Month picture**: ground fill, the month as the headline in thin type, four figures, the split muscle map and up to three rows under a hairline.
- With system animations off nothing plays: the figure and the badges appear in their final state and still turn under the finger.

### Averages under the calendar
- A second card, "В среднем", follows the calendar's mode (training, food, water, supplements): pills Неделя, Месяц, 3 месяца, Всё время, Свой период (a date range dialog; the pill then shows the dates). One figure in headline size with a delta pill against the norm, meters below, and a hint line naming the dates and how many days had records. Food and water leave out the unfinished today; days without food are "not logged", never zero.

### Week strip (signature)
- Seven circles for Monday to Sunday. Today has a 2 dp ivory ring. A finished day is "punched": an ivory fill with a ground-colour check mark.
- The same seven circles pick the weekly fasting days: Card highest when off, ivory with ground-colour text when on. The fast-day toggle is a "Пост" pill with a moon at the right end of the Nutrition date line (the title row holds the calendar and day arrows): Card with secondary text when off, ivory with ground-colour text on a fast day. Removing the mark asks first.

### Exercise frames (signature)
- The start and end images are stacked at one registered scale on a 4:3 Card, so the figure never jumps. "Движение" cross-fades them on a 2.6 s loop; "Начало" and "Конец" pin a frame. With system animations off, the start frame is shown.

## Do's and Don'ts

### Do:
- Keep lime for the one action a screen asks for, and the active tab.
- Show the real number big and explain it in a plain sentence next to it.
- Use Material Rounded icons from one family, without tiles behind them.
- Write labels the way a coach would say them: "Сколько тренировок в неделю?"

### Don't:
- Don't put labels above headings (kickers or eyebrows), use uppercase labels, or join meta strings with middle dots.
- Don't put icons on tinted squares, circles or capsules, anywhere: not in tips, warnings, section headers or the tab bar. An icon that carries meaning stands bare, 18 dp, on the first line of its title, like a glyph; tips keep their topic colour this way (protein blue, calories orange, water teal, sleep violet, training ivory). An icon that only decorates a section title is removed. Circles stay only where they are the control or the state itself: stepper buttons, week-strip days.
- Don't build pages from identical icon+title+text cards.
- Don't add borders or shadows to cards, or use more than one card radius.
- Don't colour data, selection or headings lime.
- Don't use emoji or text glyphs as icons.

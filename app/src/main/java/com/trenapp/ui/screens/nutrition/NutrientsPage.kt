package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.percent
import com.trenapp.i18n.plural
import com.trenapp.i18n.quoted
import com.trenapp.i18n.t
import com.trenapp.i18n.uncap
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.FoodEntity
import com.trenapp.data.db.FoodMicros
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.eatenAt
import com.trenapp.domain.DaySources
import com.trenapp.domain.FoodDraft
import com.trenapp.domain.FoodJson
import com.trenapp.domain.FoodJsonResult
import com.trenapp.domain.Micro
import com.trenapp.domain.MicroBook
import com.trenapp.domain.MicroLine
import com.trenapp.domain.MicroMonthLine
import com.trenapp.domain.Nutrients
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.Supplement
import com.trenapp.domain.SupplementCalc
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.OneLine
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.pressScale
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.screens.workout.SupplementEntryEditor
import com.trenapp.ui.screens.workout.SupplementsSheet
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Дата со стрелками и календарём: одна строка у «Дневника» и «Нутриентов». */
@Composable
internal fun DateRow(
    text: String,
    forward: Boolean,
    onCalendar: () -> Unit,
    onTurn: (Int) -> Unit,
    /** «день» или «месяц»: чем листают стрелки. */
    what: String = t("день"),
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val date: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.bleedStart(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCalendar) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = t("Выбрать день"), tint = Palette.Ivory, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = { onTurn(-1) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = t("Предыдущий {0}", what), tint = Palette.Ivory)
            }
            OneLine(text, MaterialTheme.typography.titleLarge, Palette.Ivory, Modifier.weight(1f, fill = false))
            IconButton(onClick = { if (forward) onTurn(1) }, enabled = forward) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = t("Следующий {0}", what),
                    tint = if (forward) Palette.Ivory else Palette.CardHighest,
                )
            }
        }
    }
    val top = if (Look.flat) 6.dp else 0.dp
    // На узком экране или с крупным шрифтом дата рядом с переключателем не поместилась бы.
    if (trailing != null && LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 340) {
        Column(Modifier.padding(top = top)) {
            date(Modifier.fillMaxWidth())
            Row(Modifier.align(Alignment.End)) { trailing() }
        }
    } else {
        Row(Modifier.padding(top = top), verticalAlignment = Alignment.CenterVertically) {
            date(Modifier.weight(1f))
            trailing?.invoke(this)
        }
    }
}

private val Ru get() = I18n.locale

/**
 * «Нутриенты»: витамины, минералы и омега-3 из записанной еды и добавок. Сверху то, чего мало, остальное свёрнуто.
 * День общий с «Дневником»; за месяц — среднее по дням, в которые записывали еду.
 */
@Composable
internal fun NutrientsPage(day: Long, today: Long, onDay: (Long) -> Unit) {
    val container = appContainer()
    val repo = container.nutrition
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val foods by repo.micros.collectAsStateWithLifecycle(initialValue = null)
    val current = YearMonth.from(LocalDate.ofEpochDay(today))
    var byMonth by rememberSaveable { mutableStateOf(false) }
    // Месяц числом «год × 12 + месяц», чтобы он переживал поворот экрана.
    var key by rememberSaveable { mutableIntStateOf(current.year * 12 + current.monthValue - 1) }
    val month = YearMonth.of(key / 12, key % 12 + 1)
    val range = if (byMonth) month.atDay(1).toEpochDay() to month.atEndOfMonth().toEpochDay() else day to day
    // Записи помнят, за какой они срок: пока новые читаются, на экране остаётся прежний вид, а не месяц под видом дня.
    val loaded by remember(range) { repo.mealsBetween(range.first, range.second).map { Loaded(range.first, range.second, it) } }
        .collectAsStateWithLifecycle(initialValue = null)
    var picking by rememberSaveable { mutableStateOf(false) }
    var sources by rememberSaveable { mutableStateOf<Micro?>(null) }
    var lacking by remember { mutableStateOf(false) }
    val book = remember(foods) { foods?.let(::MicroBook) }

    if (picking) profile?.let { p ->
        DayPicker(day, today, NutritionCalculator.targets(p).kcal, { byMonth = false; onDay(it) }, { picking = false })
    }
    val p = profile ?: return
    val now = loaded ?: return
    if (book == null) return
    val list = now.entries
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd())) {
        item(key = "day") {
            DateRow(
                text = if (byMonth) monthName(month, current) else shortDay(day, today),
                forward = if (byMonth) month < current else day < today,
                onCalendar = { picking = true },
                onTurn = { by -> if (byMonth) key += by else onDay(day + by) },
                what = if (byMonth) t("месяц") else t("день"),
            ) {
                PeriodSwitch(byMonth) { on ->
                    // Открываем тот месяц, на день которого смотрели.
                    if (on) YearMonth.from(LocalDate.ofEpochDay(day)).let { key = it.year * 12 + it.monthValue - 1 }
                    byMonth = on
                }
            }
        }
        if (now.month) {
            item(key = "month") { MonthBody(list, book, p, today, current = today <= now.to) { sources = it } }
        } else {
            item(key = "low") { DayBody(list, book, p, isToday = now.from == today) { sources = it } }
            item(key = "supplements") { VitaminsCard(now.from, list, book, p) }
        }
        item(key = "note") { PageNote(book.unknown(list), p.sex == Sex.FEMALE) { lacking = true } }
    }

    sources?.let { m -> MicroSheet(m, list, book, p, today, now.month) { sources = null } }
    if (lacking) LackingSheet(book.unknown(list)) { lacking = false }
}

private class Loaded(val from: Long, val to: Long, val entries: List<MealEntryEntity>) {
    val month: Boolean get() = from != to
}

/** «Декабрь», а у прошлых лет ещё и год. */
private fun monthName(month: YearMonth, current: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern(if (month.year == current.year) "LLLL" else "LLL yyyy", Ru)).cap()

/** «День» и «Месяц» словами с чертой под выбранным: рядом с датой полноценный переключатель был бы тяжёлым. */
@Composable
private fun PeriodSwitch(byMonth: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.selectableGroup()) {
        listOf(t("День") to false, t("Месяц") to true).forEach { (title, value) ->
            val selected = byMonth == value
            val source = remember { MutableInteractionSource() }
            val line by animateFloatAsState(if (selected) 1f else 0f, label = "line")
            Box(
                Modifier
                    .selectable(selected, source, indication = null, role = Role.RadioButton) { onChange(value) }
                    .scale(pressScale(source, 0.93f))
                    .heightIn(min = 48.dp)
                    .padding(start = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) Palette.Ivory else Palette.TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.drawBehind {
                        val w = size.width * line
                        drawRect(Palette.Ivory, Offset((size.width - w) / 2, size.height + 3.dp.toPx()), Size(w, 2.dp.toPx()))
                    },
                )
            }
        }
    }
}

/** Синяя — меньше нормы, как в календаре; спокойная — хватает. */
private val LowLine get() = Nutrient.PROTEIN.line

/** Раздел, который плавно растёт. Сама карточка шире строки списка, и анимация на ней срезала бы ей края. */
@Composable
private fun GrowBlock(top: Dp, bottom: Dp, cardTop: Dp = 14.dp, cardBottom: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) =
    Block(top = top, bottom = bottom, cardTop = cardTop, cardBottom = cardBottom) { Column(Modifier.animateContentSize(), content = content) }

@Composable
private fun DayBody(entries: List<MealEntryEntity>, book: MicroBook, p: UserProfile, isToday: Boolean, onOpen: (Micro) -> Unit) {
    val d = remember(entries, book, p) { Nutrients.day(entries, book, p) }
    if (entries.none(Nutrients::isMeal)) {
        val title = when {
            entries.isEmpty() -> if (isToday) t("Сегодня записей ещё нет") else t("В этот день записей нет")
            else -> if (isToday) t("Еда сегодня ещё не записана") else t("Еда в этот день не записана")
        }
        Block(top = 10.dp, bottom = 14.dp) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Text(
                t("Витамины, минералы и омега-3 считаются из еды, которую вы записали в «Дневнике»."),
                style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 4.dp),
            )
        }
        // Капсулы без еды: что они дали, видно и так.
        if (d.enough.isNotEmpty()) EnoughRows(d.enough, onOpen)
        return
    }
    if (d.low.isNotEmpty()) {
        GrowBlock(top = 10.dp, bottom = 6.dp, cardBottom = 6.dp) {
            Text(if (isToday) t("Сегодня пока мало") else t("Мало"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Spacer(Modifier.height(4.dp))
            Folded(d.low, { it.micro }) { MicroRow(it) { onOpen(it.micro) } }
        }
        if (Look.flat) Hairline()
    }
    if (d.unclear.isNotEmpty()) {
        val micros = d.unclear.map { it.micro }
        val known = remember(entries, book) { Nutrients.coverage(entries, book, micros) }
        val why = when {
            known < 100 -> t("Состав известен только у {0} % еды за день.", known)
            else -> t("У добавки не указана доза.")
        }
        UnclearCard(micros, why) {
            d.unclear.forEach { l ->
                val value = if (l.have > 0) t("не меньше {0}", l.micro.amountOf(l.have)) else t("неизвестно")
                ValueRow(l.micro.title, value, l.share, false, null) { onOpen(l.micro) }
            }
        }
    }
    if (d.enough.isNotEmpty()) EnoughRows(d.enough, onOpen)
}

@Composable
private fun EnoughRows(lines: List<MicroLine>, onOpen: (Micro) -> Unit) =
    EnoughCard(t("Хватает: {0}", lines.size), Nutrients.names(lines.map { it.micro })) { lines.forEach { MicroRow(it) { onOpen(it.micro) } } }

private const val SHOWN = 5

/** С утра мало почти всего: показываем самое важное, остальное по нажатию. */
@Composable
private fun <X> Folded(list: List<X>, micro: (X) -> Micro, row: @Composable (X) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    val fold = list.size > SHOWN + 1
    (if (fold && !all) list.take(SHOWN) else list).forEach { row(it) }
    if (fold) {
        FoldRow(if (all) t("Свернуть") else t("Ещё {0}", list.size - SHOWN), if (all) null else Nutrients.names(list.drop(SHOWN).map(micro)), all) { all = !all }
    }
}

/** То, за чем следить не нужно: свёрнуто, названия одной серой строкой. */
@Composable
private fun EnoughCard(title: String, note: String, rows: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    GrowBlock(top = 2.dp, bottom = 2.dp, cardTop = 4.dp, cardBottom = 4.dp) {
        FoldRow(title, if (open) null else note, open) { open = !open }
        if (open) rows()
    }
    if (Look.flat) Hairline()
}

/** О чём судить нельзя: это не «мало», поэтому спокойным цветом и свёрнуто. */
@Composable
private fun UnclearCard(names: List<Micro>, why: String?, rows: (@Composable () -> Unit)? = null) {
    val list = Nutrients.names(names)
    if (rows != null) {
        EnoughCard(t("Точно не посчитать: {0}", names.size), listOfNotNull(why, "$list.").joinToString(" "), rows)
        return
    }
    Block(top = 12.dp, bottom = 12.dp) {
        Text(t("Точно не посчитать: {0}", names.size), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight(500), color = Palette.Ivory)
        Text(listOfNotNull(why, "$list.").joinToString(" "), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
    if (Look.flat) Hairline()
}

@Composable
private fun FoldRow(title: String, note: String?, open: Boolean, onToggle: () -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    LineRow(title, note, Icons.Rounded.KeyboardArrowDown, turn, if (open) t("Свернуть") else t("Развернуть"), Modifier.semantics { stateDescription = if (open) t("Развёрнуто") else t("Свёрнуто") }, onToggle)
}

/** Строка с пояснением и значком справа: свёрнутый список или добавка. */
@Composable
private fun LineRow(
    title: String,
    note: String?,
    icon: ImageVector,
    turn: Float,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().wideClick(label = label, onClick = onClick).heightIn(min = 52.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight(500), color = Palette.Ivory)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        Icon(icon, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(22.dp).rotate(turn))
    }
}

/** Нутриент за день: сколько есть, линия и у недостающего — в чём его много. Нажатие открывает, откуда он пришёл. */
@Composable
private fun MicroRow(line: MicroLine, onClick: () -> Unit) = ValueRow(
    line.micro.title, line.micro.outOf(line.have, line.norm), line.share, !line.enough,
    if (!line.enough) t("Есть в {0}", line.micro.where) else null, onClick,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValueRow(title: String, value: String, share: Double, low: Boolean, note: String?, onClick: () -> Unit) {
    Column(Modifier.wideClick(label = t("Откуда пришло"), onClick = onClick).padding(vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight(500), color = Palette.Ivory,
                    modifier = Modifier.padding(end = 12.dp).alignByBaseline(),
                )
                Text(value, style = MaterialTheme.typography.bodySmall, color = Palette.Big, modifier = Modifier.alignByBaseline())
            }
            Spacer(Modifier.width(4.dp))
            OpenArrow()
        }
        QuietLine(share.toFloat(), if (low) LowLine else KcalLine, Modifier.padding(top = 7.dp))
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
private fun MonthBody(
    entries: List<MealEntryEntity>,
    book: MicroBook,
    p: UserProfile,
    today: Long,
    /** Месяц ещё идёт: записей может прибавиться. */
    current: Boolean,
    onOpen: (Micro) -> Unit,
) {
    val m = remember(entries, book, p, today) { Nutrients.month(entries, book, p, today) }
    if (m == null) {
        Block(top = 10.dp, bottom = 14.dp) {
            Text(t("В этом месяце еду не записывали"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            Text(
                t("Среднее за месяц появится после первого дня с записями."),
                style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 4.dp),
            )
        }
        return
    }
    val n = m.days.size
    val days = "$n ${plural(n, "день", "дня", "дней")}"
    val few = n < FEW_DAYS
    val head = when {
        few && current -> t("Пока с записями {0}: через неделю картина будет точнее", days)
        few -> t("С записями {0}: для выводов этого мало", days)
        else -> t("В среднем за день от нормы, {0} с записями", days)
    }
    val low = if (few) (if (current) t("Пока меньше нормы") else t("Меньше нормы")) else t("В среднем мало")
    val groups = listOf(low to m.low, t("Бывает по-разному") to m.varied).filter { it.second.isNotEmpty() }
    groups.forEachIndexed { i, (title, lines) ->
        GrowBlock(top = 10.dp, bottom = 6.dp, cardBottom = 6.dp) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
            if (i == 0) Text(head, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            Spacer(Modifier.height(4.dp))
            Folded(lines, { it.micro }) { MonthRow(it, low = lines === m.low) { onOpen(it.micro) } }
        }
        if (Look.flat) Hairline()
    }
    if (m.enough.isNotEmpty()) {
        EnoughCard(t("Обычно хватает: {0}", m.enough.size), Nutrients.names(m.enough.map { it.micro })) {
            m.enough.forEach { MonthRow(it, low = false) { onOpen(it.micro) } }
        }
    }
    if (m.unclear.isNotEmpty()) UnclearCard(m.unclear, t("Слишком часто в дневнике еда, состав которой неизвестен."))
}

private const val FEW_DAYS = 5

@Composable
private fun MonthRow(line: MicroMonthLine, low: Boolean, onClick: () -> Unit) {
    val percent = percent((line.share * 100).roundToInt())
    // С крупным шрифтом название и линия в одну строку не встают.
    if (LocalDensity.current.fontScale > 1.15f) {
        ValueRow(line.micro.title, percent, line.share, low, reachedText(line), onClick)
        return
    }
    Row(Modifier.wideClick(label = t("Откуда пришло"), onClick = onClick).padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
        Text(
            line.micro.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight(500), color = Palette.Ivory,
            modifier = Modifier.width(116.dp).padding(end = 10.dp),
        )
        Column(Modifier.weight(1f).padding(top = 8.dp)) {
            QuietLine(line.share.toFloat(), if (low) LowLine else KcalLine)
            Text(reachedText(line), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint, modifier = Modifier.padding(top = 3.dp))
        }
        Text(percent, style = MaterialTheme.typography.bodySmall, color = Palette.Big, textAlign = TextAlign.End, modifier = Modifier.width(56.dp).padding(top = 1.dp))
        Spacer(Modifier.width(4.dp))
        Box(Modifier.padding(top = 1.dp)) { OpenArrow() }
    }
}

private fun reachedText(line: MicroMonthLine): String =
    t("норма {0} из {1} {2}", line.reached, line.days, plural(line.days, "дня", "дней", "дней"))

/** Капсулы: отмечаются здесь и сразу засчитываются выше. */
@Composable
private fun VitaminsCard(day: Long, entries: List<MealEntryEntity>, book: MicroBook, p: UserProfile) {
    // Что открыто для записи: пусто — ничего, одна добавка — сразу её доза.
    var adding by remember { mutableStateOf<List<Supplement>>(emptyList()) }
    var editing by remember { mutableStateOf<MealEntryEntity?>(null) }
    val taken = entries.groupBy(book::capsule)
    val kinds = listOf(Supplement.OMEGA3, Supplement.VITAMIN_D) + Supplement.VITAMINS.filter { it in taken }
    val rest = Supplement.VITAMINS.filter { it !in taken }
    GrowBlock(top = 16.dp, bottom = 6.dp, cardBottom = 6.dp) {
        Text(t("Витамины и добавки"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(2.dp))
        kinds.forEachIndexed { i, s ->
            if (i > 0) Hairline()
            TakenRow(s, taken[s].orEmpty(), book, { adding = listOf(s) }, { editing = it })
        }
        if (rest.isNotEmpty()) {
            Hairline()
            LineRow(t("Другое"), rest.joinToString(", ") { it.title.uncap() }.cap(), Icons.Rounded.Add, 0f, t("Добавить")) { adding = rest }
        }
        val over = remember(entries, book, p) { Nutrients.tooMuch(entries, book, p) }
        over.forEach { (m, v) ->
            Hairline()
            Text(
                t("{0}: {1} за день{2}. Каждый день больше {3} — " +
                    "только с врачом.", m.title, m.amountOf(v), if (m.addedOnly) "" else t(" вместе с едой"), m.amountOf(m.limit(p) ?: 0.0)),
                style = MaterialTheme.typography.bodySmall, color = Palette.Fat, modifier = Modifier.padding(vertical = 10.dp),
            )
        }
    }
    if (adding.isNotEmpty()) {
        SupplementsSheet(
            day = day, onOther = null, onDismiss = { adding = emptyList() },
            title = adding.singleOrNull()?.title ?: t("Витамины и минералы"), kinds = adding,
        )
    }
    editing?.let { e -> SupplementEntryEditor(e, onEditPortion = null, onDismiss = { editing = null }) }
}


@Composable
private fun TakenRow(s: Supplement, entries: List<MealEntryEntity>, book: MicroBook, onAdd: () -> Unit, onEdit: (MealEntryEntity) -> Unit) {
    if (entries.isEmpty()) {
        val none = when (s) {
            Supplement.OMEGA3 -> t("Ещё не записана")
            else -> t("Ещё не записан")
        }
        LineRow(s.title, none, Icons.Rounded.Add, 0f, t("Добавить"), onClick = onAdd)
        return
    }
    var open by rememberSaveable(s) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    LineRow(s.title, entries.joinToString("; ") { takenText(s, it, counted = book.withoutDose(it).isEmpty()) }, Icons.Rounded.KeyboardArrowDown, turn, if (open) t("Свернуть") else t("Развернуть")) { open = !open }
    if (open) {
        entries.forEach { e ->
            Row(Modifier.fillMaxWidth().wideClick(label = t("Изменить запись")) { onEdit(e) }.heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(e.name, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.weight(1f))
                OpenArrow()
            }
        }
        HeaderButton(t("Добавить приём"), onAdd, Modifier.padding(top = 4.dp, bottom = 12.dp), icon = Icons.Rounded.Add)
    }
}

/** «2000 МЕ, записан в 9:10». Без дозы посчитать нечего, и об этом говорим сразу. */
private fun takenText(s: Supplement, e: MealEntryEntity, counted: Boolean): String {
    val at = e.eatenAt()?.let { t("в {0}", it.clock()) }
    val own = e.name.takeIf { e.foodId != null }
    if (!counted) {
        val what = listOfNotNull(own, at, t("доза не указана")).joinToString(", ").cap()
        return t("{0}: в расчёт не вошло", what)
    }
    val parts = SupplementCalc.parts(s, e.ruName, e.grams)
    return listOfNotNull(own ?: parts?.let { s.dose(it.powder * it.strength) }, at).joinToString(", ")
}

/** Чего расчёт не знает и на чём он стоит. */
@Composable
private fun PageNote(unknown: List<FoodMicros>, woman: Boolean, onFix: () -> Unit) {
    Column(Modifier.padding(top = 10.dp)) {
        if (unknown.isNotEmpty()) {
            val names = unknown.take(3).joinToString(", ") { quoted(it.name) } + if (unknown.size > 3) t(" и ещё {0}", unknown.size - 3) else ""
            Text(
                t("Витамины не указаны: {0}. На деле их может быть больше.", names),
                style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary,
            )
            HeaderButton(t("Дописать витамины"), onFix, Modifier.padding(top = 10.dp, bottom = 14.dp))
        }
        Text(
            t("Расчёт примерный, по средним таблицам USDA. Нормы: МР 2.3.1.0253-21, верхние пределы: EFSA") +
                (if (woman) t(", для беременных и кормящих они другие") else "") + t(". Нехватку подтверждают анализы и врач."),
            style = MaterialTheme.typography.bodySmall, color = Palette.TextHint,
        )
    }
}

/** Откуда пришёл нутриент: за день — продукты и приёмы, за месяц — в среднем за день. */
@Composable
private fun MicroSheet(m: Micro, entries: List<MealEntryEntity>, book: MicroBook, p: UserProfile, today: Long, byMonth: Boolean, onDismiss: () -> Unit) {
    val norm = m.norm(p)
    val got = remember(entries, book, m) { entries.associate { it.id to (book.of(it)[m] ?: 0.0) } }
    val value: (MealEntryEntity) -> Double = { got[it.id] ?: 0.0 }
    val hint = t("Есть в {0}.", m.where) + when (m) {
        Micro.D -> t(" Ещё его даёт солнце, но здесь только еда и капсулы.")
        Micro.A -> t(" Больше всего его в печени: чаще раза в месяц её лучше не есть, а беременным совсем нельзя.")
        else -> ""
    }
    val empty = t("В записанной еде этого почти нет.")
    if (byMonth) {
        val month = Nutrients.month(entries, book, p, today) ?: return
        val line = (month.low + month.varied + month.enough).firstOrNull { it.micro == m } ?: return
        val days = entries.filter { it.epochDay in line.on }
        SourcesSheet(
            m.title, t("В среднем за день {0}, {1}", m.outOf(line.average, norm), reachedText(line)), m.shownUnit,
            DaySources.average(days, line.days, norm * LEAST, value), empty, onDismiss, m::amountOf, hint,
        )
    } else {
        val plan = rememberMealPlan(entries.firstOrNull()?.epochDay ?: today)
        val sum = got.values.sum()
        val unclear = remember(entries, book, p, m) { Nutrients.day(entries, book, p).unclear.any { it.micro == m } }
        val summary = when {
            !unclear -> m.outOf(sum, norm)
            sum > 0 -> t("Не меньше {0}, норма {1}", m.amountOf(sum), m.amountOf(norm))
            else -> t("Норма {0}", m.amountOf(norm))
        }
        SourcesSheet(
            m.title, summary, m.shownUnit,
            DaySources.of(entries, { diaryTitle(plan.slot(it.mealType), plan).low() }, min = norm * LEAST, value = value),
            if (unclear) t("Посчитать нельзя: состав еды или доза добавки неизвестны.") else empty, onDismiss, m::amountOf, hint,
        )
    }
}

/** Доля нормы, меньше которой продукт в списке только мешал бы. */
private const val LEAST = 0.005

/** Продукты без витаминов: просьба для ИИ и место, куда вставить его ответ. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LackingSheet(eaten: List<FoodMicros>, onDismiss: () -> Unit) {
    val repo = appContainer().nutrition
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ids = remember { eaten.map { it.id } }
    var done by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val foods by produceState<List<FoodEntity>?>(null, done) { value = repo.withoutMicros(ids) }
    // Лист открывается уже со списком, иначе он вырос бы после открытия только наполовину.
    val list = foods ?: return
    AppSheet(onDismiss) {
        Text(t("Дописать витамины"), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(
            if (list.isEmpty()) t("Витамины есть у всех ваших продуктов.")
            else t("Посчитать их может любой ИИ. Скопируйте запрос, отправьте ему, а ответ скопируйте и вставьте сюда. Калории и БЖУ не изменятся."),
            style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        list.forEach { f ->
            Hairline()
            Text(f.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, modifier = Modifier.padding(vertical = 10.dp))
        }
        if (list.isNotEmpty()) {
            Hairline()
            FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderButton(t("Скопировать запрос"), {
                    val request = FoodJson.microRequest(list.map { FoodDraft(it.name, it.kcal, it.protein, it.fat, it.carbs) })
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("KuwatUp", request))
                    message = t("Запрос скопирован") to true
                })
                HeaderButton(t("Вставить ответ"), {
                    val text = context.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    when (val r = if (text.length > MAX_JSON) FoodJsonResult.Error(t("Слишком длинный текст. Скопируйте только ответ ИИ.")) else FoodJson.parse(text, onlyMicros = true)) {
                        is FoodJsonResult.Error -> message = r.message to false
                        is FoodJsonResult.Ok -> scope.launch {
                            val n = repo.addMicros(r.foods)
                            message = when {
                                r.foods.none { it.micros.isNotEmpty() } -> t("В тексте нет витаминов. Скопируйте ответ ИИ, а не запрос.") to false
                                n == 0 -> t("Дописывать нечего: таких названий нет или витамины у них уже есть.") to false
                                else -> (listOf(t("Готово: витамины есть ещё у {0} {1}.", n, plural(n, "продукта", "продуктов", "продуктов"))) + r.skipped).joinToString(" ") to r.skipped.isEmpty()
                            }
                            done++
                        }
                    }
                })
            }
        }
        message?.let { (text, good) ->
            Text(text, style = MaterialTheme.typography.bodySmall, color = if (good) Palette.TextSecondary else Palette.Fat, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

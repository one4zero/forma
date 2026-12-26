package com.trenapp.ui.screens.exercises

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.ui.theme.AxisStyle
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.PlateauStepEntity
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.ExerciseInsight
import com.trenapp.data.repo.isInterval
import com.trenapp.domain.repsText
import com.trenapp.domain.Effort
import com.trenapp.domain.ExerciseSession
import com.trenapp.domain.Plateau
import com.trenapp.domain.Progression
import com.trenapp.domain.StepKind
import com.trenapp.domain.Trend
import com.trenapp.domain.rangeBefore
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.InfoRow
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.screens.training.actionLabel
import com.trenapp.ui.screens.training.adviceText
import com.trenapp.ui.screens.training.stallLine
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ru get() = I18n.locale
private val dayMonth get() = DateTimeFormatter.ofPattern("d MMMM", ru)
private val shortDate get() = DateTimeFormatter.ofPattern("d MMM", ru)

private fun dateOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

/** Прогресс одного упражнения: состояние, график, рекорды, шаги при застое и все тренировки. */
@Composable
fun ExerciseProgressScreen(exerciseId: String, onBack: () -> Unit, onOpenTechnique: (String) -> Unit) {
    val container = appContainer()
    val exercise by remember(exerciseId) { container.exercises.exercise(exerciseId) }.collectAsStateWithLifecycle(initialValue = null)
    val sessions by remember(exerciseId) { container.plateau.history(exerciseId) }.collectAsStateWithLifecycle(initialValue = null)
    val insight by remember(exerciseId) { container.plateau.insight(exerciseId) }.collectAsStateWithLifecycle(initialValue = null)
    val steps by remember(exerciseId) {
        container.plateau.steps.map { list -> list.filter { it.exerciseId == exerciseId || (it.kind == StepKind.VARIANT.name && it.toValue == exerciseId) } }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Palette.Ground)) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
            }
            Spacer(Modifier.weight(1f))
            HeaderButton(t("Техника"), { onOpenTechnique(exerciseId) }, Modifier.padding(end = 12.dp))
        }
        val e = exercise ?: return@Column
        val list = sessions ?: return@Column
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = PagePad),
            verticalArrangement = Arrangement.spacedBy(onSheet(12.dp)),
        ) {
            Text(e.name, style = MaterialTheme.typography.headlineMedium, color = Palette.Ivory, modifier = Modifier.padding(bottom = 12.dp - onSheet(12.dp)))
            if (list.isEmpty()) {
                SoftCard {
                    Text(t("Тренировок с этим упражнением пока нет"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Text(
                        t("После первой здесь появятся рабочие веса, рекорды и подсказки, если прогресс встанет."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                    )
                }
                return@Column
            }
            StatusCard(
                e, list, insight,
                pending = steps.lastOrNull { it.kind == StepKind.DELOAD.name && it.closedAt == null },
                onApply = { i -> scope.launch { container.plateau.apply(i) } },
                onHold = { i -> scope.launch { container.plateau.apply(i, StepKind.HOLD) } },
                onCancel = { s -> scope.launch { container.plateau.cancel(s) } },
            )
            LevelCard(e, list)
            val kg = remember(list) { inKg(e, list) }
            val points = remember(list) { chartPoints(e, list, kg) }
            if (points.size >= 2) ChartCard(e, points, kg)
            RecordsCard(e, list)
            val shownSteps = steps.filter { it.kind != StepKind.WEEK_SKIP.name }
            if (shownSteps.isNotEmpty()) StepsCard(shownSteps)
            SessionsCard(e, list)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusCard(
    e: Exercise,
    sessions: List<ExerciseSession>,
    insight: ExerciseInsight?,
    pending: PlateauStepEntity?,
    onApply: (ExerciseInsight) -> Unit,
    onHold: (ExerciseInsight) -> Unit,
    onCancel: (PlateauStepEntity) -> Unit,
) {
    var confirmCancel by remember { mutableStateOf(false) }
    SoftCard {
        val status = insight?.status
        val (title, text) = when {
            e.trackType == TrackType.CARDIO -> t("Кардио") to t("{0} {1}. Сравнивать по весу здесь нечего: смотрите время и пульс в истории.", sessions.size, plural(sessions.size, "тренировка", "тренировки", "тренировок"))
            // Интервалы по весу и повторам не сравнить, как и кардио.
            e.isInterval -> t("Интервалы") to t("{0} {1}. Рост здесь не считаем: смотрите время в истории.", sessions.size, plural(sessions.size, "тренировка", "тренировки", "тренировок"))
            status == null && sessions.last().startedAt < System.currentTimeMillis() - 16 * Plateau.WEEK ->
                t("Давно не было") to t("За последние 16 недель тренировок с этим упражнением нет.")
            // Ещё считается.
            status == null -> " " to " "
            status.trend == Trend.NEW -> t("Пока мало данных") to t("Нужно хотя бы две обычные тренировки, чтобы сравнивать.")
            status.trend == Trend.RISING -> t("Растёт") to risingText(e, status)
            status.trend == Trend.HOLDING -> t("Держится") to holdingText(status, insight.deficit)
            else -> t("Прогресс встал") to stallLine(insight)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        if (pending != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t("Разгрузка назначена на следующую тренировку с этим упражнением."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Ivory,
                    modifier = Modifier.weight(1f),
                )
                QuietLink(t("Отменить"), { confirmCancel = true })
            }
        } else if (insight != null && insight.stalled && insight.advice != null) {
            Spacer(Modifier.height(8.dp))
            Text(adviceText(insight), style = MaterialTheme.typography.bodySmall, color = Palette.Ivory)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TonalButton(actionLabel(insight), { onApply(insight) }, compact = true)
                Spacer(Modifier.weight(1f))
                QuietLink(if (insight.deficit) t("Понятно") else t("Скрыть"), { onHold(insight) })
            }
        }
    }
    if (confirmCancel && pending != null) {
        ConfirmDialog(
            title = t("Отменить разгрузку?"),
            text = t("Следующая тренировка пойдёт с обычными весами."),
            confirm = t("Отменить разгрузку"),
            dismiss = t("Оставить"),
            onConfirm = {
                confirmCancel = false
                onCancel(pending)
            },
            onDismiss = { confirmCancel = false },
        )
    }
}

/** Уровень силы относительно веса тела и сколько до следующего; для упражнений без нормативов карточки нет. */
@Composable
private fun LevelCard(e: Exercise, sessions: List<ExerciseSession>) {
    val profile = appContainer().profileStore.profile.collectAsStateWithLifecycle(initialValue = null).value ?: return
    // Как и застой, по последним 16 неделям: уровень — про сегодняшнюю силу, а не про давний рекорд.
    val from = System.currentTimeMillis() - 16 * Plateau.WEEK
    val sets = sessions.filter { it.startedAt >= from }.flatMap { s -> s.sets.map { it.weight to it.reps } }
    val s = com.trenapp.domain.StrengthLevels.standing(e, sets, profile.weightKg, profile.sex) ?: return
    var open by remember { mutableStateOf(false) }
    if (open) com.trenapp.ui.screens.progress.ExerciseLevelsSheet(e, s, profile) { open = false }
    fun amount(v: Double) = if (s.reps) repsText(v.roundToInt()) else t("{0} кг", kotlin.math.ceil(v - 1e-9).toInt())
    SoftCard {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(t("Уровень силы"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Text(s.level?.title ?: t("Начало~~ниже первого уровня силы"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        }
        Spacer(Modifier.height(10.dp))
        com.trenapp.ui.components.Meter(s.fraction, Palette.Ivory, height = 6.dp)
        Spacer(Modifier.height(8.dp))
        val now = if (s.reps) t("Лучший подход {0}", repsText(s.value.roundToInt())) else t("Расчётный максимум {0} кг", com.trenapp.ui.screens.progress.ownResult(s.value, s.next))
        val next = s.next
        Text(
            if (next == null) t("{0}. Выше уровней нет.", now) else t("{0}, для уровня «{1}» нужно {2}.", now, s.nextLevel?.title, amount(next)),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
        )
        Text(
            if (s.reps) t("Ступени по числу повторов в подходе.") else t("Относительно веса тела {0} кг. Ступени посчитаны по результатам соревнований.", formatKg(profile.weightKg)),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextHint,
        )
        Hairline(Modifier.padding(top = 12.dp))
        ListRow(t("Все уровни"), onClick = { open = true })
    }
}

/** Рост за то же время, за которое его и считали: последние 16 недель после последнего большого перерыва. */
internal fun risingText(e: Exercise, status: com.trenapp.domain.ExerciseStatus): String {
    val first = status.first
    val last = status.last
    val days = ((status.lastAt - status.firstAt) / Plateau.DAY).toInt()
    val period = when {
        days < 14 -> t("за {0} {1}", days.coerceAtLeast(1), plural(days.coerceAtLeast(1), "день", "дня", "дней"))
        else -> t("за {0} {1}", days / 7, plural(days / 7, "неделю", "недели", "недель"))
    }
    if (first == null || last == null) return t("Последняя тренировка лучше прежних.")
    return when {
        e.trackType == TrackType.TIME ->
            if (last.e1rm.roundToInt() > first.e1rm.roundToInt()) {
                t("С {0} до {1} сек {2}.", first.e1rm.roundToInt(), last.e1rm.roundToInt(), period)
            } else {
                t("Последняя тренировка лучше прежних: в сумме дольше.")
            }
        last.top > first.top && first.top > 0 -> t("Рабочий вес с {0} до {1} кг {2}.", formatKg(first.top), formatKg(last.top), period)
        last.top > first.top -> t("Последняя тренировка лучше прежних: с отягощением {0} кг.", formatKg(last.top))
        last.top < first.top -> t("Последняя тренировка лучше прежних: больше повторов с меньшим весом.")
        last.top <= 0 -> t("Последняя тренировка лучше прежних: больше повторов.")
        else -> t("Последняя тренировка лучше прежних: больше повторов на том же весе.")
    }
}

private fun holdingText(status: com.trenapp.domain.ExerciseStatus, deficit: Boolean): String {
    val without = status.without
    // Верх плана: ждать подсказки о застое незачем, расти надо другим способом.
    if (status.full) return t("Верх плана держится. Чтобы расти дальше, поднимите его в программе или возьмите вариант сложнее.")
    val base = t("{0} {1} без роста.", without, plural(without, "тренировка", "тренировки", "тренировок"))
    return if (deficit) t("{0} В дефиците калорий удержание — нормально.", base) else t("{0} Если так будет ещё раз-другой, подскажем, что сделать.", base)
}

private data class Point(val day: Long, val value: Double, val irregular: Boolean)

/** Подтягивания то с весом, то без: на одной линии повторы с килограммами не смешиваем. */
private fun inKg(e: Exercise, sessions: List<ExerciseSession>): Boolean =
    e.trackType == TrackType.WEIGHT_REPS || (e.trackType == TrackType.BODYWEIGHT_REPS && sessions.takeLast(30).all { s -> s.sets.any { it.weight > 0 } })

private fun chartPoints(e: Exercise, sessions: List<ExerciseSession>, kg: Boolean): List<Point> = sessions.takeLast(30).mapNotNull { s ->
    val v = when (e.trackType) {
        TrackType.CARDIO -> s.sets.sumOf { it.durationSec } / 60.0
        TrackType.TIME -> s.sets.maxOf { it.durationSec }.toDouble()
        else -> if (kg && s.sets.maxOf { it.weight } > 0) s.sets.maxOf { Plateau.e1rm(it.weight, it.reps) } else s.sets.maxOf { it.reps }.toDouble()
    }
    if (v <= 0) null else Point(dateOf(s.startedAt).toEpochDay(), v, !s.regular)
}

private fun chartTitle(e: Exercise, points: List<Point>, kg: Boolean): Pair<String, String> {
    val hollow = if (points.any { it.irregular }) t(" Пустые точки — разгрузка или пост.") else ""
    return when (e.trackType) {
        TrackType.CARDIO -> t("Время, мин") to t("Сколько длилось кардио в каждой тренировке.{0}", hollow)
        TrackType.TIME -> t("Лучшее время, сек") to t("Лучший подход в каждой тренировке.{0}", hollow)
        else -> if (!kg) {
            t("Лучший подход, повторы") to t("Больше всего повторов за подход.{0}", hollow)
        } else {
            t("Расчётный максимум, кг") to t("Сколько вы подняли бы на один раз: из веса и повторов по формуле Эпли.{0}", hollow)
        }
    }
}

@Composable
private fun ChartCard(e: Exercise, points: List<Point>, kg: Boolean) {
    val measurer = rememberTextMeasurer()
    var touched by remember(points) { mutableStateOf<Int?>(null) }
    val (title, note) = chartTitle(e, points, kg)
    val lo = points.minOf { it.value }.let { it - (points.maxOf { p -> p.value } - it).coerceAtLeast(2.0) * 0.15 }
    val hi = points.maxOf { it.value }.let { it + (it - points.minOf { p -> p.value }).coerceAtLeast(2.0) * 0.15 }
    val d0 = points.first().day
    val span = (points.last().day - d0).coerceAtLeast(1)
    val axis = AxisStyle
    SoftCard {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .semantics { contentDescription = t("{0}: от {1} до {2}", title, fmt(points.first().value), fmt(points.last().value)) }
                .pointerInput(points) {
                    val left = 34.dp.toPx()
                    detectTapGestures { o ->
                        val day = d0 + ((o.x - left) / (size.width - left) * span).roundToInt()
                        touched = points.indices.minBy { abs(points[it].day - day) }
                    }
                },
        ) {
            val left = 34.dp.toPx()
            val bottom = size.height - 18.dp.toPx()
            val top = 22.dp.toPx()
            val w = size.width - left
            fun x(day: Long) = left + (day - d0) / span.toFloat() * w
            fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
            listOf(lo, (lo + hi) / 2, hi).forEach { v ->
                val yy = y(v)
                drawLine(Palette.Divider, Offset(left, yy), Offset(size.width, yy), strokeWidth = 1.dp.toPx())
                val label = measurer.measure(fmt(v), axis)
                drawText(label, topLeft = Offset(0f, yy - label.size.height / 2f))
            }
            listOf(d0, d0 + span).forEachIndexed { i, day ->
                val label = measurer.measure(LocalDate.ofEpochDay(day).format(shortDate), axis)
                drawText(label, topLeft = Offset(if (i == 0) left else size.width - label.size.width, bottom + 4.dp.toPx()))
            }
            val regular = points.filter { !it.irregular }
            if (regular.size >= 2) {
                val line = Path()
                regular.forEachIndexed { i, p -> if (i == 0) line.moveTo(x(p.day), y(p.value)) else line.lineTo(x(p.day), y(p.value)) }
                drawPath(line, Palette.Ivory, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            points.forEach { p ->
                val c = Offset(x(p.day), y(p.value))
                if (p.irregular) {
                    drawCircle(Palette.TextSecondary, radius = 4.dp.toPx(), center = c, style = Stroke(1.5.dp.toPx()))
                } else {
                    drawCircle(Palette.Ivory, radius = 3.5.dp.toPx(), center = c)
                }
            }
            touched?.let { i ->
                val p = points[i]
                val text = measurer.measure(
                    "${fmt(p.value)}, ${LocalDate.ofEpochDay(p.day).format(shortDate)}",
                    AxisStyle.copy(color = Palette.Ground),
                )
                val bw = text.size.width + 16.dp.toPx()
                val bx = (x(p.day) - bw / 2).coerceIn(left, size.width - bw)
                drawRoundRect(
                    Palette.Ivory,
                    topLeft = Offset(bx, 0f),
                    size = androidx.compose.ui.geometry.Size(bw, text.size.height + 8.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                )
                drawText(text, topLeft = Offset(bx + 8.dp.toPx(), 4.dp.toPx()))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
    }
}

private fun fmt(v: Double): String = if (v >= 20) v.roundToInt().toString() else formatKg((v * 10).roundToInt() / 10.0)

@Composable
private fun RecordsCard(e: Exercise, sessions: List<ExerciseSession>) {
    val all = sessions.filter { !it.deload }
    val sets = all.flatMap { s -> s.sets.map { it to s.startedAt } }
    if (sets.isEmpty()) return
    SoftCard(padding = PaddingValues(vertical = 6.dp)) {
        when (e.trackType) {
            TrackType.CARDIO -> {
                val longest = all.maxBy { s -> s.sets.sumOf { it.durationSec } }
                InfoRow(t("Дольше всего"), t("{0} мин, {1}", (longest.sets.sumOf { it.durationSec } + 30) / 60, dateOf(longest.startedAt).format(dayMonth)))
                InfoRow(t("Тренировок"), "${sessions.size}")
            }
            TrackType.TIME -> {
                val (best, at) = sets.maxBy { it.first.durationSec }
                InfoRow(t("Дольше всего"), t("{0} сек, {1}", best.durationSec, dateOf(at).format(dayMonth)))
                InfoRow(t("Тренировок"), "${sessions.size}")
            }
            else -> {
                val (heavy, heavyAt) = sets.maxWith(compareBy({ it.first.weight }, { it.first.reps }))
                if (heavy.weight > 0) {
                    InfoRow(t("Лучший вес"), t("{0} кг × {1}, {2}", formatKg(heavy.weight), heavy.reps, dateOf(heavyAt).format(dayMonth)))
                    val (bestE, _) = sets.maxBy { Plateau.e1rm(it.first.weight, it.first.reps) }
                    InfoRow(t("Расчётный максимум"), t("{0} кг", formatKg(Plateau.e1rm(bestE.weight, bestE.reps).let { (it * 2).roundToInt() / 2.0 })))
                }
                val (most, mostAt) = sets.maxWith(compareBy({ it.first.reps }, { it.first.weight }))
                InfoRow(
                    t("Больше всего повторов"),
                    (if (most.weight > 0) t("{0} кг × {1}", formatKg(most.weight), most.reps) else "${most.reps}") + ", ${dateOf(mostAt).format(dayMonth)}",
                )
                if (heavy.weight > 0) {
                    val vol = all.maxBy { s -> s.sets.sumOf { it.weight * it.reps } }
                    InfoRow(t("Лучший объём"), t("{0} кг, {1}", formatKg(vol.sets.sumOf { it.weight * it.reps }.roundToInt().toDouble()), dateOf(vol.startedAt).format(dayMonth)))
                }
            }
        }
    }
}

@Composable
private fun StepsCard(steps: List<PlateauStepEntity>) {
    SoftCard {
        Text(t("Что пробовали при застое"), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        steps.reversed().forEach { s ->
            val date = dateOf(s.appliedAt).format(dayMonth)
            val text = when (s.kind) {
                StepKind.DELOAD.name -> t("Разгрузка, {0}", date) + if (s.closedAt == null) t(", ещё впереди") else ""
                StepKind.RANGE.name -> t("Диапазон {0} вместо {1}, с {2}", s.toValue.replace('-', '–'), s.rangeBefore.replace('-', '–'), date)
                StepKind.VARIANT.name -> t("Замена упражнения, {0}", date)
                StepKind.HOLD.name -> t("Решили держать вес, {0}", date)
                StepKind.WEEK.name -> t("Лёгкая неделя, {0}", date)
                else -> date
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(vertical = 3.dp))
        }
    }
}

@Composable
private fun SessionsCard(e: Exercise, sessions: List<ExerciseSession>) {
    var shown by remember { mutableIntStateOf(10) }
    val list = sessions.reversed()
    SoftCard(padding = PaddingValues(top = 12.dp, bottom = 6.dp)) {
        Text(t("Все тренировки"), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
        list.take(shown).forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(color = Palette.Divider)
            val tags = listOfNotNull(
                t("разгрузка").takeIf { s.deload },
                t("в пост").takeIf { s.fasting },
                s.effort?.let { effortWord(it) },
            )
            ListRow(
                title = dateOf(s.startedAt).format(dayMonth).cap(),
                subtitle = (listOf(sessionLine(e, s)) + tags.joinToString(", ").takeIf { it.isNotEmpty() }?.cap().let { listOfNotNull(it) })
                    .joinToString("\n"),
                chevron = false,
            )
        }
        if (list.size > shown) {
            QuietLink(t("Ещё {0}", minOf(10, list.size - shown)), { shown += 10 })
        }
    }
}

private fun effortWord(e: Effort) = when (e) {
    Effort.EASY -> t("было легко")
    Effort.OK -> t("нормально")
    Effort.HARD -> t("было тяжело")
}

private fun sessionLine(e: Exercise, s: ExerciseSession): String = when (e.trackType) {
    TrackType.CARDIO -> s.sets.joinToString(", ") { t("{0} мин", (it.durationSec + 30) / 60) + (it.hrAvg?.let { hr -> t(", пульс {0}", hr) } ?: "") }
    TrackType.TIME -> s.sets.joinToString(", ") { t("{0} сек", it.durationSec) }
    else -> Progression.describe(s.sets, e.trackType == TrackType.BODYWEIGHT_REPS)
}

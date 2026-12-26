package com.trenapp.ui.screens.workout

import com.trenapp.i18n.I18n
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import com.trenapp.ui.components.CardGap
import com.trenapp.ui.components.melt
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.ExerciseResult
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.domain.Cooldown
import com.trenapp.domain.Progression
import com.trenapp.domain.WorkoutDigest
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Look
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong
import com.trenapp.ui.components.ConfirmDialog
import com.trenapp.ui.components.QuietLink
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

private val dateFormat get() = DateTimeFormatter.ofPattern(I18n.fullDate, I18n.locale)

fun formatDate(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormat)

/** Только число и месяц: «24 декабря». */
fun formatDay(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("d MMMM", I18n.locale))

fun formatVolume(kg: Double): String {
    val v = kg.roundToLong()
    // Число и «кг» не должны расходиться по разным строкам.
    val number = if (v >= 10_000) DigestFacts.grouped(kg) else "$v"
    return t("{0} кг", number).replace(' ', '\u00a0')
}

/**
 * Итоги тренировки. justFinished = true — показывается сразу после завершения,
 * иначе это просмотр из истории.
 */
@Composable
fun WorkoutResultScreen(
    sessionId: Long,
    justFinished: Boolean,
    onDone: () -> Unit,
    onAddFood: (com.trenapp.data.model.MealType, Long) -> Unit,
    onOpenProgress: (String) -> Unit = {},
) {
    val container = appContainer()
    var result by remember { mutableStateOf<WorkoutResult?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(sessionId) { result = container.workouts.result(sessionId) }
    var fresh by rememberSaveable { mutableStateOf(listOf<String>()) }
    var achievements by remember { mutableStateOf<List<com.trenapp.domain.Achievement>>(emptyList()) }
    LaunchedEffect(sessionId) {
        if (!justFinished || !com.trenapp.BuildConfig.ACHIEVEMENTS) return@LaunchedEffect
        // Новые запоминаем: после поворота или возврата на экран карточка должна остаться.
        achievements = container.motivation.freshAchievements(known = fresh)
        fresh = achievements.map { it.id }
    }

    var sharing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf<Job?>(null) }
    val r = result
    if (r == null) {
        Box(Modifier.fillMaxSize().background(Palette.Ground))
        return
    }
    // Оценки упражнений меняют result, но не нагрузку: фигуру из-за них не перерисовываем.
    val digest = remember(sessionId) { WorkoutDigest.of(r) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        val width = minOf(maxWidth - PagePad * 2, 440.dp)
        val figureHeight = figureHeight(maxHeight, width, DigestFacts.rows(r).size, note = DigestFacts.note(r) != null, wraps = digestTitleWraps(r, maxWidth - PagePad * 2))
        // Отступ под клавиатуру внутри, а не снаружи: иначе от неё сжималась бы фигура.
        Column(Modifier.fillMaxSize().imePadding()) {
            // Не ленивый список: фигура и её поворот не должны пересоздаваться, когда их прокрутили за край.
            Column(
                Modifier.weight(1f).melt().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(onSheet(12.dp)),
            ) {
                WorkoutDigestBlock(r, digest, width, figureHeight)
                Spacer(Modifier.height(onSheet(4.dp)))
                if (achievements.isNotEmpty()) com.trenapp.ui.screens.motivation.FreshAchievementsCard(achievements)
                if (justFinished) {
                    CooldownCard(
                        load = Cooldown.load(r.exercises.map { Triple(it.exercise.primary, it.exercise.secondary, it.sets.size) }),
                        done = r.session.cooldownDone,
                        expandWhen = true,
                        onDone = {
                            result = r.copy(session = r.session.copy(cooldownDone = true))
                            scope.launch { container.workouts.setCooldownDone(sessionId, true) }
                        },
                        home = r.home,
                    )
                }
                WorkoutSupplementsCard(
                    session = r.session,
                    defaultTiming = com.trenapp.domain.IntakeTiming.AFTER,
                    onOther = onAddFood,
                )
                if (justFinished && r.exercises.any { it.exercise.trackType != TrackType.CARDIO && it.sets.none { s -> s.rpe != null } }) {
                    Text(
                        t("Отметьте, как прошли упражнения: от этого зависит, сколько прибавить в следующий раз."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(top = 12.dp - onSheet(12.dp), bottom = 12.dp - onSheet(12.dp)),
                    )
                }
                Block(cardTop = 8.dp, cardBottom = 8.dp, verticalArrangement = Arrangement.spacedBy(if (Look.flat) 12.dp else 4.dp)) { r.exercises.forEach { ex ->
                    ResultRow(
                        ex,
                        onOpen = { onOpenProgress(ex.exercise.id) },
                        onEffort = { eff ->
                            val order = ex.sets.firstOrNull()?.exerciseOrder ?: return@ResultRow
                            result = r.copy(
                                exercises = r.exercises.map { x ->
                                    if (x === ex) x.copy(sets = x.sets.map { it.copy(rpe = eff?.rpe) }) else x
                                },
                            )
                            scope.launch { container.workouts.setEffort(sessionId, order, eff) }
                        },
                    )
                } }
                // Тихо и в самом низу: сюда доходят, только если ищут.
                if (!justFinished) QuietLink(t("Удалить тренировку"), { deleting = true }, Modifier.align(Alignment.CenterHorizontally))
            }
            Row(
                Modifier.padding(horizontal = if (Look.flat) PagePad else CardGap, vertical = 12.dp).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!digest.isEmpty) TonalButton(t("Поделиться"), { sharing = true }, Modifier.weight(1f).fillMaxHeight())
                // Старую тренировку только смотрят: звать лаймом некуда, и он спорил бы с красным на фигуре.
                if (justFinished) PillButton(t("Готово"), onDone, Modifier.weight(1f).fillMaxHeight())
                else TonalButton(t("Назад"), onDone, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
    if (deleting) ConfirmDialog(
        title = t("Удалить тренировку?"),
        text = t("{0}, {1}: {2}\u00a0{3}. " +
            "Рекорды и графики пересчитаются без неё. Вернуть тренировку не получится.", r.session.title, formatDate(r.session.startedAt), r.sets, plural(r.sets, "подход", "подхода", "подходов")),
        confirm = t("Удалить"),
        destructive = true,
        onConfirm = {
            deleting = false
            scope.launch {
                container.workouts.delete(sessionId)
                onDone()
            }
        },
        onDismiss = { deleting = false },
        dismiss = t("Оставить"),
    )
    if (sharing) ShareDigestSheet(
        r, digest,
        onNote = { text ->
            result = result?.let { it.copy(session = it.session.copy(note = text)) }
            saving?.cancel()
            // Запись не должна оборваться, если экран сразу закроют.
            saving = container.appScope.launch {
                delay(400)
                container.workouts.setNote(sessionId, text)
            }
        },
        onDismiss = { sharing = false },
    )
}

/** Фигуре достаётся всё, что не заняли заголовок, числа, строки и кнопки: дайджест виден целиком без прокрутки. */
@Composable
private fun figureHeight(screen: Dp, width: Dp, rows: Int, note: Boolean, wraps: Boolean): Dp {
    val density = LocalDensity.current
    fun text(sp: Int) = with(density) { sp.sp.toDp() }
    val head = 16.dp + text(32) + 14.dp + if (wraps) text(18) else 0.dp
    val under = text(21) + 18.dp + text(26) + 10.dp + (text(20) + 17.dp) * minOf(rows, 2) + if (note && rows < 2) text(17) + 10.dp else 0.dp
    val buttons = 72.dp
    // Если числа стоят на карточке, у неё свои поля, а край списка тает: карточка должна закончиться выше.
    val card = if (Look.flat) 0.dp else 58.dp
    return (screen - head - under - buttons - 10.dp - card).coerceIn(400.dp, maxOf(400.dp, width * 1.62f))
}

@Composable
private fun ResultRow(e: ExerciseResult, onOpen: () -> Unit, onEffort: (com.trenapp.domain.Effort?) -> Unit) {
    val text = when (e.exercise.trackType) {
        TrackType.CARDIO -> e.sets.joinToString(", ") {
            val params = com.trenapp.domain.CardioFields.describe(it, com.trenapp.domain.CardioFields.of(e.exercise.id))
            t("{0} мин", (it.durationSec + 30) / 60) + if (params.isNotEmpty()) ", $params" else ""
        }
        TrackType.TIME -> e.sets.joinToString(", ") { t("{0} сек", it.durationSec) }
        TrackType.BODYWEIGHT_REPS -> Progression.describe(e.sets, bodyweight = true)
        TrackType.WEIGHT_REPS -> Progression.describe(e.sets, bodyweight = false)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .clickable(onClick = onOpen)
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.exercise.name, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
            if (e.exercise.trackType != TrackType.CARDIO) {
                EffortFaces(com.trenapp.domain.Effort.of(e.sets.mapNotNull { it.rpe }.maxOrNull()), onEffort, Modifier.padding(start = 4.dp))
            }
        }
    }
}

package com.trenapp.ui.screens.progress

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.low
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.AppContainer
import com.trenapp.data.db.DayKcal
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.domain.BodyMeasure
import com.trenapp.domain.BodySite
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.NutritionTargets
import com.trenapp.domain.SessionSpan
import com.trenapp.domain.formatKg
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.minutesCount
import com.trenapp.ui.screens.workout.formatVolume
import com.trenapp.ui.screens.workout.intakeTiming
import com.trenapp.ui.screens.workout.setsSummary
import com.trenapp.ui.setsCount
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val dayTitle get() = DateTimeFormatter.ofPattern("EEEE, d MMMM", I18n.locale)

private const val DAY_MS = 24 * 60 * 60 * 1000L

/** Всё, что записано за один день. */
private class DayInfo(
    val workouts: List<WorkoutResult>,
    val food: DayKcal?,
    val waterMl: Int,
    val intakes: List<String>,
    val weight: Double?,
    val tape: BodyMeasure?,
    val targets: NutritionTargets,
) {
    val empty: Boolean get() = workouts.isEmpty() && food == null && waterMl == 0 && intakes.isEmpty() && weight == null && tape == null
}

private suspend fun load(c: AppContainer, day: Long): DayInfo {
    val zone = ZoneId.systemDefault()
    val date = LocalDate.ofEpochDay(day)
    val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
    val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    // Приём «после тренировки» бывает и за полночь: тренировки для связи берём с запасом.
    val spans = c.workouts.sessionsBetween(from - DAY_MS, to + DAY_MS).first().map { SessionSpan(it.startedAt, it.finishedAt) }
    return DayInfo(
        workouts = c.workouts.finishedBetween(from, to).first().mapNotNull { c.workouts.result(it.id) },
        food = c.nutrition.kcalByDay(day, day).first().firstOrNull(),
        waterMl = c.nutrition.waterByDay(day, day).first().sumOf { it.ml },
        intakes = c.nutrition.supplementsBetween(day, day).first().map { "${it.name}, ${it.intakeTiming(spans, zone).title.low()}" },
        weight = c.body.weights.first().firstOrNull { it.epochDay == day }?.weight,
        tape = c.body.measures.first().firstOrNull { it.day == day },
        targets = NutritionCalculator.targets(c.profileStore.profile.first()),
    )
}

/** Подробности дня из календаря: тренировка по упражнениям, еда, вода, добавки и вес. Чего не записали, того нет. */
@Composable
internal fun DaySheet(day: Long, onDismiss: () -> Unit, onOpenSession: (Long) -> Unit, onOpenDiary: (Long) -> Unit) {
    val container = appContainer()
    val info by produceState<DayInfo?>(null, day) { value = load(container, day) }
    // Шторка выезжает сразу с содержимым, а не растёт на глазах.
    val d = info ?: return
    val today = LocalDate.now().toEpochDay()
    AppSheet(onDismiss) { close ->
        Text(
            LocalDate.ofEpochDay(day).format(dayTitle).cap() + if (day == today) t(", сегодня") else "",
            style = MaterialTheme.typography.titleLarge,
            color = Palette.Ivory,
        )
        if (d.empty) {
            Text(
                if (day > today) t("Этот день ещё впереди") else t("За этот день ничего не записано"),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            )
        }
        d.workouts.forEach { w -> Workout(w) { close { onOpenSession(w.session.id) } } }
        d.food?.let { f -> Food(f, d.targets, unfinished = day == today) }
        if (d.waterMl > 0) {
            val left = d.targets.waterMl - d.waterMl
            Group(t("Вода")) {
                ValueWithDelta(
                    t("{0} мл", formatThousands(d.waterMl)),
                    if (left <= 0) t("норма") else "−${formatThousands(left)}",
                    if (left <= 0) Palette.Water else Palette.TextSecondary,
                )
            }
        }
        if (d.intakes.isNotEmpty()) {
            Group(t("Добавки")) { d.intakes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory) } }
        }
        d.weight?.let { kg -> Group(t("Вес")) { Text(t("{0} кг", formatKg(kg)), style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory) } }
        d.tape?.let { t ->
            Group(t("Замеры, см")) {
                Text(
                    BodySite.entries.mapNotNull { s -> t.cm[s]?.let { "${s.title.low()}\u00A0${formatKg(it)}" } }.joinToString(", ").cap(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Ivory,
                )
            }
        }
        if (day <= today) {
            HeaderButton(t("Дневник питания за этот день"), { close { onOpenDiary(day) } }, Modifier.padding(top = 18.dp).fillMaxWidth())
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Hairline(Modifier.padding(bottom = 12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary, modifier = Modifier.padding(bottom = 4.dp))
        content()
    }
}

@Composable
private fun Workout(w: WorkoutResult, onOpen: () -> Unit) = Group(t("Тренировка")) {
    Text(w.session.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
    Text(
        listOfNotNull(minutesCount(w.durationMin), setsCount(w.sets), formatVolume(w.volume).takeIf { w.volume > 0 }).joinToString(", "),
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextSecondary,
    )
    w.exercises.forEach { e ->
        Column(Modifier.padding(top = 10.dp)) {
            Text(e.exercise.name + if (e.isRecord) t(", рекорд") else "", style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
            Text(setsSummary(e.exercise, e.sets), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
    Spacer(Modifier.height(14.dp))
    HeaderButton(t("Итоги тренировки"), onOpen, Modifier.fillMaxWidth())
}

@Composable
private fun Food(f: DayKcal, t: NutritionTargets, unfinished: Boolean) = Group(t("Питание")) {
    val kcal = f.kcal.roundToInt()
    val delta = kcal - t.kcal
    ValueWithDelta(
        t("{0} ккал", formatThousands(kcal)),
        (if (delta > 0) "+" else if (delta < 0) "−" else "") + formatThousands(abs(delta)),
        if (unfinished) Palette.TextSecondary else kcalColor(delta.toFloat(), t.kcal),
    )
    Text(
        t("Белок {0}, жиры {1}, углеводы {2} г. Норма {3} ккал", f.protein.roundToInt(), f.fat.roundToInt(), f.carbs.roundToInt(), formatThousands(t.kcal)) +
            if (unfinished) t(", день ещё идёт") else "",
        style = MaterialTheme.typography.bodySmall,
        color = Palette.TextSecondary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

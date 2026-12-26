package com.trenapp.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.ExerciseInsight
import com.trenapp.domain.OverallStrength
import com.trenapp.domain.StrengthArea
import com.trenapp.domain.StrengthLevel
import com.trenapp.domain.StrengthLevels
import com.trenapp.domain.StrengthStanding
import com.trenapp.domain.formatKg
import com.trenapp.domain.ruPlural
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.BackBar
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.Slab
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.theme.Palette
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Сделанные подходы упражнения: вес и повторы. */
internal fun ExerciseInsight.doneSets(): List<Pair<Double, Int>> = sessions.flatMap { s -> s.sets.map { it.weight to it.reps } }

internal fun overall(lifts: List<ExerciseInsight>, p: UserProfile): OverallStrength =
    OverallStrength.of(lifts.map { it.exercise to it.doneSets() }, p.weightKg, p.sex)

/**
 * Свой результат для показа. Норматив округляется вверх, поэтому недобранный до него килограмм не должен выглядеть взятым.
 * @param need ближайший норматив рядом с этим числом
 */
internal fun ownResult(now: Double, need: Double?): Int {
    val near = now.roundToInt()
    return if (need != null && now < need - 1e-9 && near >= ceil(need - 1e-9)) floor(now).toInt() else near
}

/** Сколько ещё нужно: «12 кг», «3 повтора». Сходится с числами рядом. */
private fun left(now: Double, need: Double, reps: Boolean): String {
    val v = (ceil(need - 1e-9).toInt() - ownResult(now, need)).coerceAtLeast(1)
    return if (reps) "$v\u00A0${ruPlural(v, "повтор", "повтора", "повторов")}" else "$v\u00A0кг"
}

private fun amount(v: Double, reps: Boolean): String {
    val n = ceil(v - 1e-9).toInt()
    return if (reps) "$n\u00A0${ruPlural(n, "повтор", "повтора", "повторов")}" else "$n\u00A0кг"
}

/** Что сделать, чтобы уровень появился или вырос. */
private fun nextStep(o: OverallStrength): String {
    if (!o.known) {
        val need = OverallStrength.ENOUGH - o.areas.size
        return "Общий уровень появится, когда будут подходы ещё по $need ${if (need == 1) "группе" else "группам"}. Подойдут любые: " +
            o.missing.joinToString(", ") { it.inText } + "."
    }
    val next = o.next ?: return "Выше уровней нет."
    val done = ((o.score - o.score.toInt()) * 100).toInt()
    val behind = o.behind ?: return "До «${next.of}» пройдено $done\u00A0%."
    val lag = if (behind.area.single) "Отстаёт ${behind.area.inText}: с ней" else "Отстают ${behind.area.inText}: с ними"
    return "До «${next.of}» пройдено $done\u00A0%. $lag общий уровень вырастет быстрее всего."
}

private fun levelTitle(o: OverallStrength): String = if (o.known) o.level?.title ?: "Начало" else "Пока мало данных"

/** Пять ступеней подряд: пройденные залиты, на текущей видно, сколько пройдено до следующего уровня. */
@Composable
private fun Ladder(score: Double, modifier: Modifier = Modifier) {
    val fill = Palette.Ivory
    val track = Palette.Divider
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val gap = 4.dp.toPx()
        val w = (size.width - gap * 4) / 5
        val r = CornerRadius(size.height / 2)
        repeat(5) { i ->
            val x = i * (w + gap)
            drawRoundRect(track, Offset(x, 0f), Size(w, size.height), r)
            val part = (score - i).coerceIn(0.0, 1.0).toFloat()
            if (part > 0f) {
                val step = Path().apply { addRoundRect(RoundRect(x, 0f, x + w, size.height, r)) }
                clipPath(step) { drawRect(fill, Offset(x, 0f), Size(w * part, size.height)) }
            }
        }
    }
}

/** Общий уровень в «Прогрессе»: название, ступени и что дальше. */
@Composable
internal fun LevelBlock(o: OverallStrength, onOpen: () -> Unit) {
    Block(top = 20.dp, bottom = 22.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Уровень силы", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
            HeaderButton("Все уровни", onOpen, Modifier.padding(start = 10.dp))
        }
        Text(levelTitle(o), style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory, modifier = Modifier.padding(top = 6.dp))
        Ladder(if (o.known) o.score else 0.0, Modifier.padding(top = 10.dp, bottom = 10.dp))
        Text(nextStep(o), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
    }
}

/** Уровень силы: где вы сейчас, из каких упражнений он сложился и что нужно для каждого уровня. */
@Composable
fun LevelScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val container = appContainer()
    val insights by container.plateau.insights.collectAsStateWithLifecycle(initialValue = null)
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val exercises by container.exercises.exercises.collectAsStateWithLifecycle(initialValue = null)
    var open by remember { mutableStateOf<StrengthLevel?>(null) }
    Column(Modifier.fillMaxSize()) {
        BackBar(onBack)
        val p = profile ?: return@Column
        val lifts = insights ?: return@Column
        val byId = exercises?.associateBy { it.id } ?: return@Column
        val o = remember(lifts, p) { overall(lifts, p) }
        LazyColumn(contentPadding = PaddingValues(start = PagePad, end = PagePad, bottom = listEnd())) {
            item(key = "now") {
                Text("Уровень силы", style = MaterialTheme.typography.headlineLarge, color = Palette.Ivory)
                Text(
                    "По лучшим подходам за 16 недель и вашему весу ${formatKg(p.weightKg)}\u00A0кг",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                )
                Slab(top = 18.dp, bottom = 20.dp) {
                    Text(levelTitle(o), style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory)
                    Ladder(if (o.known) o.score else 0.0, Modifier.padding(top = 12.dp, bottom = 10.dp))
                    Text(nextStep(o), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
                }
            }
            item(key = "areas") {
                Block(top = 22.dp, bottom = 10.dp, cardBottom = 6.dp) {
                    Text("Из чего сложился", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
                    StrengthArea.entries.forEachIndexed { i, area ->
                        if (i > 0) Hairline()
                        val a = o.areas.firstOrNull { it.area == area }
                        if (a == null) {
                            val names = area.exercises.take(2).mapNotNull { byId[it]?.name?.replaceFirstChar(Char::lowercase) }
                            ListRow(area.title, subtitle = "Подойдут ${names.joinToString(", ")}", trailing = "нет данных")
                        } else {
                            val s = a.standing
                            val next = s.next
                            ListRow(
                                title = area.title,
                                subtitle = a.exercise.name + if (next == null) "" else ", до «${s.nextLevel?.of}» ещё ${left(s.value, next, s.reps)}",
                                trailing = s.level?.title ?: "Начало",
                                onClick = { onOpen(a.exercise.id) },
                            )
                        }
                    }
                }
            }
            item(key = "levels") {
                Slab(top = 22.dp, bottom = 10.dp) {
                    Text("Все уровни", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory, modifier = Modifier.padding(bottom = 4.dp))
                    StrengthLevel.entries.forEachIndexed { i, level ->
                        if (i > 0) Hairline()
                        ListRow(
                            title = level.title,
                            subtitle = level.about,
                            trailing = if (o.known && o.level == level) "вы здесь" else null,
                            onClick = { open = level },
                        )
                    }
                }
            }
            item(key = "how") {
                Text(
                    "Килограммы на этом экране — максимум на один раз. Приложение считает его по вашим подходам до 15 повторов. " +
                        "Нормативы по таблицам strengthlevel.com, для тренажёров их нет.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
        open?.let { LevelSheet(it, o, byId, p) { open = null } }
    }
}

/** Что нужно для одного уровня: сначала то, что вы делаете, и по одному упражнению на группу, где подходов ещё нет. */
@Composable
private fun LevelSheet(level: StrengthLevel, o: OverallStrength, byId: Map<String, Exercise>, p: UserProfile, onDismiss: () -> Unit) {
    val rows = StrengthArea.entries.flatMap { a -> a.exercises.filter { it in o.standings }.ifEmpty { a.exercises.take(1) } }.mapNotNull { byId[it] }
    AppSheet(onDismiss) {
        Text(level.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(level.about, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 4.dp))
        Text(
            "Сколько нужно при вашем весе ${formatKg(p.weightKg)}\u00A0кг, за один раз. У гантелей вес одной.",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
        )
        rows.forEach { e ->
            val need = StrengthLevels.steps(e.id, p.weightKg, p.sex)?.get(level.ordinal) ?: return@forEach
            val reps = e.id == StrengthLevels.PULL_UP
            val now = o.standings[e.id]?.value
            Hairline()
            ListRow(
                title = e.name,
                subtitle = when {
                    now == null -> "Подходов пока нет"
                    now >= need - 1e-9 -> "Есть, у вас ${shown(now, need, reps)}"
                    else -> "У вас ${shown(now, need, reps)}, осталось ${left(now, need, reps)}"
                },
                trailing = amount(need, reps),
            )
        }
    }
}

private fun shown(now: Double, need: Double?, reps: Boolean): String = amount(ownResult(now, need).toDouble(), reps)

/** Все уровни одного упражнения: сколько нужно на каждый и где вы сейчас. */
@Composable
internal fun ExerciseLevelsSheet(e: Exercise, s: StrengthStanding, p: UserProfile, onDismiss: () -> Unit) {
    val steps = StrengthLevels.steps(e.id, p.weightKg, p.sex) ?: return
    AppSheet(onDismiss) {
        Text("Уровни", style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(
            if (s.reps) "${e.name}: повторов за подход. У вас ${shown(s.value, s.next, true)}." else "${e.name}: максимум на один раз при вашем весе ${formatKg(p.weightKg)}\u00A0кг. У вас ${shown(s.value, s.next, false)}.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
        )
        StrengthLevel.entries.forEachIndexed { i, level ->
            Hairline()
            ListRow(
                title = level.title,
                subtitle = when {
                    level == s.level -> "Вы здесь"
                    s.value >= steps[i] - 1e-9 -> "Пройден"
                    else -> "Осталось ${left(s.value, steps[i], s.reps)}"
                },
                trailing = amount(steps[i], s.reps),
            )
        }
    }
}

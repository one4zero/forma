package com.trenapp.ui.screens.exercises

import com.trenapp.i18n.low
import com.trenapp.i18n.t
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.repo.ActiveProgram
import com.trenapp.data.repo.ActiveWorkout
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.PlannedExercise
import com.trenapp.data.repo.ProgramDayView
import com.trenapp.data.repo.WorkoutExercise
import com.trenapp.domain.SimilarExercise
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.components.ListRow
import com.trenapp.ui.components.Motion
import com.trenapp.ui.components.SheetAction
import com.trenapp.ui.exercisesCount
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** «Гантели, те же основные мышцы» или «Тренажёр: грудь, передняя дельта», если основные мышцы совпадают не все. */
internal fun similarNote(s: SimilarExercise): String =
    if (s.sameMuscles) t("{0}, те же основные мышцы", s.exercise.equipment.title) else "${s.exercise.equipment.title}: ${s.exercise.primary.joinToString(", ") { it.title.low() }}"

/** Место, где упражнение стоит сейчас и где его можно заменить. */
internal sealed interface Place {
    data class Workout(val sessionId: Long, val we: WorkoutExercise) : Place
    data class Planned(val day: ProgramDayView, val planned: PlannedExercise) : Place

    fun open(id: String, onPlanned: (Long, String) -> Unit, onWorkout: (Long, Int, String) -> Unit) = when (this) {
        is Workout -> onWorkout(sessionId, we.order, id)
        is Planned -> onPlanned(planned.item.id, id)
    }
}

/** Идущая тренировка и своя программа: куда упражнение можно добавить и где заменить. */
internal class TrainingNow(val workout: ActiveWorkout?, val program: ActiveProgram?) {
    val canAdd: Boolean get() = workout != null || program != null
    val addLabel: String get() = if (workout != null) t("Добавить") else t("В программу")

    fun inWorkout(id: String): WorkoutExercise? = workout?.exercises?.firstOrNull { it.exercise.id == id }

    fun places(id: String): List<Place> = buildList {
        // Все подходы уже сделаны: заменять в этой тренировке нечего.
        workout?.exercises?.firstOrNull { it.exercise.id == id && !it.isComplete }?.let { add(Place.Workout(workout.session.id, it)) }
        program?.days?.forEach { d -> d.exercises.filter { it.exercise.id == id }.forEach { add(Place.Planned(d, it)) } }
    }
}

/** null — ещё читается. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun rememberTrainingNow(): TrainingNow? {
    val container = appContainer()
    val flow = remember {
        val workout = container.workouts.unfinished.flatMapLatest { s -> if (s == null) flowOf(null) else container.workouts.observe(s.id) }
        combine(workout, container.programs.active, ::TrainingNow)
    }
    val now by flow.collectAsStateWithLifecycle(initialValue = null)
    return now
}

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

@Composable
private fun SheetTitle(text: String, note: String?) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
    if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun SheetGroup(text: String) {
    Hairline(Modifier.padding(top = 6.dp))
    Text(text, style = MaterialTheme.typography.titleSmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
}

/** Упражнение стоит в нескольких местах: где именно его заменить. */
@Composable
internal fun ReplaceWhereSheet(e: Exercise, now: TrainingNow, onDismiss: () -> Unit, onPick: (Place) -> Unit) {
    AppSheet(onDismiss) { close ->
        SheetTitle(t("Где заменить?"), e.name)
        now.places(e.id).forEach { p ->
            when (p) {
                is Place.Workout -> SheetAction(Icons.Rounded.SwapHoriz, t("В текущей тренировке"), t("Программа останется прежней")) { close { onPick(p) } }
                is Place.Planned -> SheetAction(Icons.Rounded.SwapHoriz, t("В программе"), p.day.day.name) { close { onPick(p) } }
            }
        }
    }
}

/**
 * Что сделать с упражнением: добавить в идущую тренировку или в день программы. Если пришли из похожих,
 * им можно сразу заменить [insteadOf] — отдельно в тренировке и отдельно в программе.
 */
@Composable
internal fun AddExerciseSheet(
    e: Exercise,
    insteadOf: Exercise?,
    now: TrainingNow,
    onDismiss: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenWorkout: (Long) -> Unit,
) {
    val container = appContainer()
    val context = LocalContext.current
    // Не в области экрана: он может закрыться раньше, чем запишется.
    val save: (suspend (com.trenapp.data.prefs.UserProfile) -> Unit) -> Unit = { block ->
        container.appScope.launch { block(container.profileStore.profile.first()) }
    }
    val places = insteadOf?.let { now.places(it.id) }.orEmpty()
    AppSheet(onDismiss) { close ->
        SheetTitle(e.name, (listOf(e.equipment.title) + e.primary.map { it.title.low() }).joinToString(", "))
        if (insteadOf != null) {
            SheetAction(Icons.AutoMirrored.Rounded.MenuBook, t("Техника выполнения")) { close { onOpenExercise(e.id) } }
        }
        val w = now.workout
        if (w != null) {
            SheetGroup(t("Текущая тренировка"))
            if (now.inWorkout(e.id) != null) {
                Text(t("Это упражнение в ней уже есть"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(vertical = 10.dp))
            } else {
                places.filterIsInstance<Place.Workout>().firstOrNull()?.let { p ->
                    SheetAction(
                        Icons.Rounded.SwapHoriz,
                        t("Поставить вместо «{0}»", insteadOf?.name),
                        if (p.we.doneSets > 0) t("Сделанные подходы сохранятся") else t("Программа останется прежней"),
                    ) {
                        close {
                            save { container.workouts.replaceExercise(p.sessionId, p.we.order, e.id, it) }
                            onOpenWorkout(p.sessionId)
                        }
                    }
                }
                SheetAction(Icons.Rounded.Add, t("Добавить в тренировку"), t("Встанет последним")) {
                    close {
                        save { container.workouts.addExercise(w.session.id, e.id, it) }
                        toast(context, t("Добавлено в тренировку"))
                    }
                }
            }
        }
        val program = now.program
        if (program != null) {
            SheetGroup(t("Программа"))
            places.filterIsInstance<Place.Planned>().filter { p -> p.day.exercises.none { it.exercise.id == e.id } }.forEach { p ->
                SheetAction(Icons.Rounded.SwapHoriz, t("Поставить вместо «{0}»", insteadOf?.name), p.day.day.name) {
                    close {
                        save { container.programs.replaceExercise(p.planned.item.id, e.id, it) }
                        toast(context, t("Программа изменена"))
                    }
                }
            }
            // Дни сразу на виду, если больше выбирать не из чего.
            var days by remember { mutableStateOf(insteadOf == null && w == null) }
            if (!days) SheetAction(Icons.Rounded.Add, t("Добавить в программу"), t("Выбрать день")) { days = true }
            AnimatedVisibility(days, enter = Motion.open, exit = Motion.close) {
                Column {
                    Text(t("Добавить в день"), style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                    program.days.forEachIndexed { i, d ->
                        if (i > 0) Hairline()
                        val has = d.exercises.any { it.exercise.id == e.id }
                        ListRow(
                            d.day.name,
                            subtitle = if (has) t("Уже есть в этом дне") else exercisesCount(d.exercises.size),
                            onClick = if (has) null else ({
                                close {
                                    save {
                                        val added = container.programs.addExercise(d.day.id, e.id, it)
                                        toast(context, if (added) t("Добавлено в день «{0}»", d.day.name) else t("Этого дня уже нет: программа сменилась"))
                                    }
                                }
                            }),
                        )
                    }
                }
            }
        }
    }
}

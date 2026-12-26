package com.trenapp.ui.screens.training

import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.ProgramFit
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Программа собрана под прежние данные, и что с ней делать, ещё не решили. */
internal class Outdated(val profile: UserProfile, val program: ProgramEntity, /** Отложенная для этого места. */ val back: ProgramEntity?, val changes: List<String>, val fingerprint: String)

/** null — всё в порядке, человек решил оставить как есть или данные ещё читаются. */
@Composable
internal fun rememberOutdated(): Outdated? {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val active by container.programs.active.collectAsStateWithLifecycle(initialValue = null)
    val kept by container.profileStore.keptProgram.collectAsStateWithLifecycle(initialValue = null)
    // null — ещё читается; пустой список — отложенной программы нет.
    val saved by remember { container.programs.saved.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val pr = profile ?: return null
    val program = active?.program ?: return null
    val k = kept ?: return null
    val back = (saved ?: return null).firstOrNull { ProgramFit.placeOf(it) == pr.place }
    val changes = ProgramFit.changes(program, pr, active?.exerciseIds.orEmpty())
    val fingerprint = ProgramFit.fingerprint(program, pr)
    return if (changes.isEmpty() || fingerprint == k) null else Outdated(pr, program, back, changes, fingerprint)
}

/**
 * Данные профиля поменялись (цель, опыт, число тренировок, перерыв, место), а программа
 * собрана под старые. Предлагаем пересобрать; если человек решил оставить — больше не спрашиваем.
 */
@Composable
fun ProgramOutdatedCard(onRebuilt: () -> Unit, modifier: Modifier = Modifier) {
    // До выхода из функции: иначе с исчезнувшей карточкой оборвалась бы и пересборка.
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val container = appContainer()
    val o = rememberOutdated() ?: return
    val pr = o.profile
    val back = o.back

    SoftCard(modifier) {
        Text(t("Данные профиля изменились"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            o.changes.joinToString("; ").cap() + ". " + when {
                back != null -> t("Прежняя программа {0} сохранена вместе с вашими правками: «{1}». Новая займёт её место.", forPlace(pr.place), back.name)
                ProgramFit.placeOf(o.program) != pr.place -> t("Собрать программу {0}? Нынешняя не пропадёт: её можно будет вернуть.", forPlace(pr.place))
                else -> t("Пересобрать под новые данные? История тренировок останется, ручные замены упражнений в программе сбросятся.")
            },
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        val run: (suspend () -> Unit) -> Unit = { change ->
            busy = true
            scope.launch {
                change()
                busy = false
                onRebuilt()
            }
        }
        val keep: () -> Unit = { scope.launch { container.profileStore.setKeptProgram(o.fingerprint) } }
        if (back != null) {
            PillButton(t("Вернуть прежнюю"), { run { container.programs.bringBack(back) } }, Modifier.fillMaxWidth(), enabled = !busy)
            Spacer(Modifier.height(8.dp))
            TonalButton(t("Собрать новую"), { run { container.programs.generate(pr) } }, Modifier.fillMaxWidth(), enabled = !busy)
            QuietLink(t("Оставить как есть"), keep, Modifier.padding(top = 4.dp).offset(x = (-6).dp))
        } else {
            PillButton(t("Пересобрать"), { run { container.programs.generate(pr) } }, Modifier.fillMaxWidth(), enabled = !busy)
            QuietLink(t("Оставить как есть"), keep, Modifier.padding(top = 4.dp).offset(x = (-6).dp))
        }
    }
}

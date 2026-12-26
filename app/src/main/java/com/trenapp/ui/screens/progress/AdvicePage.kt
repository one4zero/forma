package com.trenapp.ui.screens.progress

import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.ProfileAdvice
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PagePad
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.TipRow
import com.trenapp.ui.components.tipKey
import com.trenapp.ui.components.toTip
import com.trenapp.ui.components.Block
import com.trenapp.ui.components.listEnd
import com.trenapp.ui.components.onSheet
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Советы под цель и анкету. Прочитанный можно убрать, убранные — вернуть. */
@Composable
internal fun AdvicePage() {
    val container = appContainer()
    val store = container.profileStore
    val scope = rememberCoroutineScope()
    val profile by store.profile.collectAsStateWithLifecycle(initialValue = null)
    // null — ещё читается; пустой список — программы нет.
    val programs by remember { container.programs.active.map { listOfNotNull(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val hidden by store.hiddenTips.collectAsStateWithLifecycle(initialValue = null)
    val p = profile ?: return
    val program = programs ?: return
    val gone = hidden ?: return
    val advice = ProfileAdvice.forProfile(p, NutritionCalculator.targets(p), reentryDaysLeft = program.firstOrNull()?.reentryDaysLeft)
    val shown = advice.filter { tipKey(it.title) !in gone }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, top = onSheet(8.dp), bottom = listEnd(28.dp))) { Block(cardTop = 2.dp, cardBottom = 4.dp) {
        if (shown.isEmpty()) {
            Text(
                t("Все советы прочитаны и убраны."),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.TextSecondary,
                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
            )
        } else {
            shown.forEachIndexed { i, a ->
                if (i > 0) HorizontalDivider(thickness = 1.dp, color = Palette.Divider)
                val tip = a.toTip()
                TipRow(tip, onHide = { scope.launch { store.hideTip(tipKey(tip.title)) } })
            }
        }
        val count = advice.size - shown.size
        if (count > 0) QuietLink(t("Вернуть убранные: {0}", count), { scope.launch { store.showHiddenTips() } }, color = Palette.TextHint)
    } }
}

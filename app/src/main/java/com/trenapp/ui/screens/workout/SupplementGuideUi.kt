package com.trenapp.ui.screens.workout

import com.trenapp.i18n.t
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.db.DayTotals
import com.trenapp.domain.IntakeGuide
import com.trenapp.domain.BodyAssessor
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.Supplement
import com.trenapp.domain.SupplementAdvice
import com.trenapp.domain.SupplementGuide
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.Motion
import com.trenapp.ui.components.TipRow
import com.trenapp.ui.components.toTip
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.screens.fasting.rememberFastSettings
import com.trenapp.ui.theme.Palette
import java.time.LocalDate
import kotlin.math.roundToInt

/** Добавки, которые пьют каждый день, а сегодня ещё не отметили. */
@Composable
fun rememberDueSupplements(): List<Supplement> {
    val container = appContainer()
    val repo = container.nutrition
    val today = LocalDate.now().toEpochDay()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val adult = (profile?.age ?: 0) >= BodyAssessor.ADULT
    val entries by remember(today) { repo.supplementsBetween(today - 7, today) }.collectAsStateWithLifecycle(initialValue = emptyList())
    return remember(entries, today, adult) {
        val taken = entries
            .mapNotNull { e -> Supplement.byName(e.supplement)?.let { it to e.epochDay } }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.toSet() }
        SupplementGuide.due(taken, today, adult)
    }
}

/** Сколько и когда принимать выбранную добавку, с учётом того, что в этот день уже записано. */
@Composable
internal fun rememberIntakeGuide(s: Supplement, day: Long): IntakeGuide? {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val totals by remember(day) { container.nutrition.totals(day) }.collectAsStateWithLifecycle(initialValue = null as DayTotals?)
    val taken by remember(day) { container.nutrition.supplementsBetween(day, day) }.collectAsStateWithLifecycle(initialValue = null)
    val fastDay = rememberFastSettings().isFastDay(day)
    val p = profile ?: return null
    val t = totals ?: return null
    val creatine = (taken ?: return null)
        .filter { it.supplement == Supplement.CREATINE.name }
        .sumOf { SupplementGuide.creatineGrams(it.ruName, it.grams) }
    return SupplementGuide.of(s, p, NutritionCalculator.targets(p).protein - t.protein.roundToInt(), creatine, fastDay)
}

/** «Какие добавки нужны»: свёрнутый список под выбором, место занимает только по просьбе. */
@Composable
internal fun SupplementTips() {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = null)
    val today = LocalDate.now().toEpochDay()
    val week by remember(today) { container.nutrition.kcalByDay(today - 7, today - 1) }.collectAsStateWithLifecycle(initialValue = emptyList())
    // Белок в среднем по дням, когда еду записывали полностью (от 800 ккал), если таких дней хотя бы 3.
    val avgProtein = week.filter { it.kcal >= 800 }.takeIf { it.size >= 3 }?.map { it.protein }?.average()
    val p = profile ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(thickness = 1.dp, color = Palette.Divider)
        Row(
            Modifier.fillMaxWidth().wideClick(label = if (open) t("Свернуть") else t("Развернуть")) { open = !open }.heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(t("Какие добавки нужны"), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.rotate(turn))
        }
        AnimatedVisibility(open, enter = Motion.open, exit = Motion.close) {
            Column {
                SupplementAdvice.tips(p, NutritionCalculator.targets(p).protein, avgProtein).forEach { tip ->
                    HorizontalDivider(thickness = 1.dp, color = Palette.Divider)
                    TipRow(tip.toTip())
                }
                Text(
                    t("Это справка, а не назначение. При беременности, кормлении грудью, болезнях и постоянных лекарствах сначала спросите врача."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextHint,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
            }
        }
    }
}

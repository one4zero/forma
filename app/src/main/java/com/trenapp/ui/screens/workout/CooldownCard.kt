package com.trenapp.ui.screens.workout

import com.trenapp.i18n.t
import com.trenapp.ui.components.wideClick
import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trenapp.data.model.Muscle
import com.trenapp.domain.Cooldown
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.theme.Palette

/**
 * Заминка после тренировки: спокойная ходьба и растяжка мышц, которые сегодня работали.
 * Раскрывается сама, когда все подходы сделаны.
 *
 * @param load нагрузка на мышцы за тренировку, см. [Cooldown.load]
 * @param expandWhen раскрыть карточку, когда это станет true (например, все подходы сделаны)
 * @param home дома ни дорожки, ни велотренажёра нет
 */
@Composable
fun CooldownCard(
    load: Map<Muscle, Double>,
    done: Boolean,
    expandWhen: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    home: Boolean = false,
) {
    var expanded by rememberSaveable { mutableStateOf(expandWhen) }
    LaunchedEffect(expandWhen) { if (expandWhen) expanded = true }
    if (done) return
    SoftCard(modifier, padding = PaddingValues(0.dp), animated = true) {
        StepHeader(t("Заминка"), t("5–10 минут после последнего подхода"), expanded, { expanded = !expanded }, onDone)
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            Cooldown.steps(load, home).forEachIndexed { i, step ->
                Row(Modifier.padding(top = 6.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.bodySmall, color = Palette.TextHint, modifier = Modifier.width(20.dp))
                    Text(step, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** Разминка и заминка: строка, которая раскрывает шаги, и рядом «Сделана». */
@Composable
internal fun StepHeader(title: String, note: String, expanded: Boolean, onToggle: () -> Unit, onDone: () -> Unit) {
    val turn by androidx.compose.animation.core.animateFloatAsState(
        if (expanded) 180f else 0f,
        androidx.compose.animation.core.tween(com.trenapp.ui.components.Motion.FAST),
        label = "arrow",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).wideClick(label = if (expanded) t("Свернуть") else t("Показать шаги"), onClick = onToggle).heightIn(min = 60.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = Palette.TextHint,
                modifier = Modifier.padding(horizontal = 8.dp).rotate(turn),
            )
        }
        Spacer(Modifier.width(10.dp))
        TonalButton(t("Сделана"), onDone, compact = true)
    }
}

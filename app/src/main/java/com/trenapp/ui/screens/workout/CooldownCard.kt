package com.trenapp.ui.screens.workout

import androidx.compose.animation.animateContentSize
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
 */
@Composable
fun CooldownCard(
    load: Map<Muscle, Double>,
    done: Boolean,
    expandWhen: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(expandWhen) }
    LaunchedEffect(expandWhen) { if (expandWhen) expanded = true }
    if (done) {
        Surface(color = Palette.Card, shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
            Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Palette.TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Заминка сделана", style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            }
        }
        return
    }
    SoftCard(modifier.animateContentSize(), padding = PaddingValues(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Protein.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, tint = Palette.Protein, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Заминка", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                Text("5–10 минут после последнего подхода", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Как делать заминку",
                tint = Palette.TextHint,
                modifier = Modifier.padding(end = 8.dp).rotate(if (expanded) 180f else 0f),
            )
        }
        if (expanded) {
            Spacer(Modifier.height(6.dp))
            Cooldown.steps(load).forEachIndexed { i, step ->
                Row(Modifier.padding(end = 8.dp, top = 6.dp)) {
                    Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Palette.TextHint, modifier = Modifier.width(20.dp))
                    Text(step, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            TonalButton("Заминка сделана", onDone, Modifier.padding(end = 8.dp).fillMaxWidth(), icon = Icons.Rounded.Check)
        }
    }
}

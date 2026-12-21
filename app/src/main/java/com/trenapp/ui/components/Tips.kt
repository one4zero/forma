package com.trenapp.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.WaterDrop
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trenapp.domain.Advice
import com.trenapp.domain.AdviceTopic
import com.trenapp.domain.CoachHint
import com.trenapp.domain.CoachKind
import com.trenapp.ui.theme.Palette

/** Совет для списка: значок в цветном круге показывает тему, текст раскрывается по нажатию. */
data class Tip(val icon: ImageVector, val tint: Color, val title: String, val text: String)

/**
 * Ключ скрытого совета: заголовок без цифр. Совет «Белок 187 г в день» не вернётся, когда норма
 * станет 188 г, а другой совет — появится.
 */
fun tipKey(title: String): String = title.filter { !it.isDigit() }.replace(Regex("\\s+"), " ").trim()

fun Advice.toTip(): Tip {
    val (icon, tint) = when (topic) {
        AdviceTopic.PROTEIN -> Icons.Rounded.Restaurant to Palette.Protein
        AdviceTopic.CALORIES -> Icons.Rounded.LocalFireDepartment to Palette.Fat
        AdviceTopic.SCALE -> Icons.Rounded.MonitorWeight to Palette.Ivory
        AdviceTopic.STRENGTH -> Icons.Rounded.FitnessCenter to Palette.Ivory
        AdviceTopic.ROUTINE -> Icons.Rounded.CalendarMonth to Palette.Ivory
        AdviceTopic.TECHNIQUE -> Icons.AutoMirrored.Rounded.MenuBook to Palette.Ivory
        AdviceTopic.SLEEP -> Icons.Rounded.Bedtime to Palette.Carbs
        AdviceTopic.EASY -> Icons.Rounded.SelfImprovement to Palette.Water
    }
    return Tip(icon, tint, title, text)
}

fun com.trenapp.domain.SupplementTip.toTip(): Tip {
    val (icon, tint) = when (kind) {
        com.trenapp.domain.SupplementKind.PROTEIN -> Icons.Rounded.Restaurant to Palette.Protein
        com.trenapp.domain.SupplementKind.CREATINE -> Icons.Rounded.FitnessCenter to Palette.Ivory
        com.trenapp.domain.SupplementKind.CAFFEINE -> Icons.Rounded.LocalCafe to Palette.Fat
        com.trenapp.domain.SupplementKind.VITAMIN_D -> Icons.Rounded.WbSunny to Palette.Fat
        com.trenapp.domain.SupplementKind.OMEGA3 -> Icons.Rounded.SetMeal to Palette.Water
        com.trenapp.domain.SupplementKind.ELECTROLYTES -> Icons.Rounded.WaterDrop to Palette.Water
        com.trenapp.domain.SupplementKind.SKIP -> Icons.Rounded.Block to Palette.TextSecondary
        com.trenapp.domain.SupplementKind.DOCTOR -> Icons.Rounded.MedicalServices to Palette.Danger
    }
    return Tip(icon, tint, title, text)
}

fun CoachHint.toTip(): Tip {
    val (icon, tint) = when (kind) {
        CoachKind.MEAL -> Icons.Rounded.Restaurant to Palette.Protein
        CoachKind.YESTERDAY -> Icons.Rounded.History to Palette.Fat
        CoachKind.WATER -> Icons.Rounded.WaterDrop to Palette.Water
        CoachKind.FIBER -> Icons.Rounded.Eco to Palette.Fiber
    }
    return Tip(icon, tint, title, text)
}

/** Несколько советов одной карточкой, строки разделены тонкой линией. */
@Composable
fun TipsCard(title: String?, tips: List<Tip>, modifier: Modifier = Modifier, onHide: ((Tip) -> Unit)? = null) {
    SoftCard(modifier, padding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Ivory,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
            )
        }
        tips.forEachIndexed { i, tip ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 64.dp, end = 16.dp), thickness = 1.dp, color = Palette.Divider)
            TipRow(tip, onHide = onHide?.let { hide -> { hide(tip) } })
        }
    }
}

@Composable
fun TipRow(tip: Tip, modifier: Modifier = Modifier, onHide: (() -> Unit)? = null) {
    var expanded by rememberSaveable(tip.title) { mutableStateOf(false) }
    var overflows by remember(tip.text) { mutableStateOf(false) }
    // Скрываемый совет раскрывается всегда: внизу полного текста — «Понятно, скрыть».
    val canExpand = overflows || expanded || onHide != null
    Row(
        modifier
            .fillMaxWidth()
            .then(if (canExpand) Modifier.clickable { expanded = !expanded } else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .animateContentSize(),
        verticalAlignment = Alignment.Top,
    ) {
        // Знак без подложки, на строке заголовка: цвет говорит, о чём совет.
        Icon(tip.icon, contentDescription = null, tint = tip.tint, modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(tip.title, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
            Spacer(Modifier.height(2.dp))
            Text(
                tip.text,
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextSecondary,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
            )
            if (expanded && onHide != null) {
                QuietLink("Понятно, скрыть", onHide, Modifier.padding(top = 2.dp).offset(x = (-6).dp))
            }
        }
        if (canExpand) {
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Показать полностью",
                tint = Palette.TextHint,
                modifier = Modifier.padding(start = 4.dp).size(20.dp).rotate(if (expanded) 180f else 0f),
            )
        }
    }
}

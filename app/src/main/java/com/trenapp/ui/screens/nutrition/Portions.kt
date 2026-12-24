package com.trenapp.ui.screens.nutrition

import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Единица порции из её названия: «1 шт» → «шт», «1 стакан» → «стакан». */
fun servingUnit(servingName: String): String = servingName.trim().removePrefix("1 ").trim().ifEmpty { "порция" }

/**
 * Подпись «3 шт» или «2 × стакан» для записи дневника. Пусто, если граммы не делятся
 * на порции ровно (до половинки): тогда честнее показать только граммы.
 */
fun portionLabel(grams: Double, servingName: String, servingGrams: Double): String {
    if (servingGrams <= 0 || servingName.isBlank()) return ""
    val count = grams / servingGrams
    val halves = count * 2
    if (count < 0.5 || abs(halves - halves.roundToInt()) > 0.02) return ""
    val n = fmt1(halves.roundToInt() / 2.0)
    val unit = servingUnit(servingName)
    return if (unit == "шт") "$n шт" else "$n × $unit"
}

/** Штуки рядом с граммами: «− 3 шт +». Меняет граммы на целое число порций. */
@Composable
fun PiecesStepper(servingName: String, servingGrams: Double, grams: Double?, onGrams: (String) -> Unit) {
    val unit = servingUnit(servingName)
    val count = (grams ?: 0.0) / servingGrams
    val exact = abs(count * 2 - (count * 2).roundToInt()) < 0.02
    val shown = when {
        grams == null || grams <= 0 -> "0"
        exact -> fmt1((count * 2).roundToInt() / 2.0)
        else -> "≈ " + fmt1(count)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (unit == "шт") "Штуки" else "Порции: $unit", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
            Text("1 $unit — ${fmt1(servingGrams)} г", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        RoundIcon(Icons.Rounded.Remove, "Меньше на одну") {
            if (count > 1.001) {
                val next = (ceil(count - 0.001) - 1).coerceAtLeast(1.0)
                onGrams(fmt1(next * servingGrams))
            }
        }
        Box(Modifier.widthIn(min = 56.dp), contentAlignment = Alignment.Center) {
            Text(shown, style = MaterialTheme.typography.headlineSmall, color = Palette.Ivory, textAlign = TextAlign.Center)
        }
        RoundIcon(Icons.Rounded.Add, "Больше на одну") {
            val next = floor(count + 0.001) + 1
            onGrams(fmt1(next * servingGrams))
        }
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = ControlShape, color = Palette.CardHighest, modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = Palette.Ivory)
        }
    }
    Spacer(Modifier.width(0.dp))
}

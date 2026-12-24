package com.trenapp.ui.components

import com.trenapp.ui.theme.ControlShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette

/** Строка «подпись, минус, значение, плюс». Кнопка гаснет на краю диапазона. */
@Composable
fun StepperRow(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    canMinus: Boolean = true,
    canPlus: Boolean = true,
    valueWidth: Dp = 76.dp,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.weight(1f))
        StepButton(Icons.Rounded.Remove, "$label: меньше", onMinus, canMinus)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            color = Palette.Ivory,
            modifier = Modifier.width(valueWidth),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        StepButton(Icons.Rounded.Add, "$label: больше", onPlus, canPlus)
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit, enabled: Boolean) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ControlShape,
        color = if (enabled) Palette.CardHighest else Palette.CardHigh,
        modifier = Modifier.size(46.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = if (enabled) Palette.Ivory else Palette.TextHint.copy(alpha = 0.5f))
        }
    }
}


package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.percent
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trenapp.domain.DaySource
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.Hairline
import com.trenapp.ui.theme.Palette
import kotlin.math.roundToInt

/**
 * Из чего набралось число дня: продукты по вкладу, больший сверху.
 * @param amount как написать вклад вместе с единицей; [hint] — строка под списком
 */
@Composable
fun SourcesSheet(
    title: String,
    summary: String,
    unit: String,
    sources: List<DaySource>,
    empty: String,
    onDismiss: () -> Unit,
    amount: (Double) -> String = { "${rounded(it)} $unit" },
    hint: String? = null,
) {
    AppSheet(onDismiss) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
        Text(summary, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        Spacer(Modifier.height(12.dp))
        if (sources.isEmpty()) {
            Hairline()
            Text(empty, style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary, modifier = Modifier.padding(vertical = 14.dp))
        }
        val total = sources.sumOf { it.value }
        sources.forEach { s ->
            Hairline()
            Row(
                Modifier.fillMaxWidth().padding(vertical = 9.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 14.dp)) {
                    Text(s.name, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(s.note, style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(amount(s.value), style = MaterialTheme.typography.titleSmall, color = Palette.Ivory)
                    Text(share(s.value, total), style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
                }
            }
        }
        if (hint != null) {
            Hairline()
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

/** Мелкие числа с десятыми, иначе вместо 0,4 г стоял бы ноль. */
private fun rounded(v: Double): String = if (v < 10) fmt1(v) else "${v.roundToInt()}"

internal fun share(value: Double, total: Double): String {
    val p = if (total > 0) (value * 100 / total).roundToInt() else 0
    return if (p < 1) t("меньше 1 %") else percent(p)
}

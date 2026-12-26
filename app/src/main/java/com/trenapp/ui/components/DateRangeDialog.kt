package com.trenapp.ui.components

import com.trenapp.i18n.I18n
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ru get() = I18n.locale
private val dayMonth get() = DateTimeFormatter.ofPattern("d MMMM", ru)

private fun Long.toDay(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun Long.dayToMillis(): Long = LocalDate.ofEpochDay(this).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

/**
 * Выбор отрезка дат: первый и последний день (один день — нажать один раз). Всегда по-русски.
 * @param lastDay последний день, который можно выбрать; null — без ограничения
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(
    title: String,
    confirm: String,
    onPick: (from: Long, to: Long) -> Unit,
    onDismiss: () -> Unit,
    lastDay: Long? = null,
    initial: Pair<Long, Long>? = null,
) {
    val state = remember {
        DateRangePickerState(
            locale = ru,
            initialSelectedStartDateMillis = initial?.first?.dayToMillis(),
            initialSelectedEndDateMillis = initial?.second?.dayToMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = lastDay == null || utcTimeMillis <= lastDay.dayToMillis()
            },
        )
    }
    OnCard {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                val a = state.selectedStartDateMillis
                val b = state.selectedEndDateMillis ?: a
                TextButton(
                    onClick = {
                        if (a != null && b != null) {
                            val d1 = a.toDay().toEpochDay()
                            val d2 = b.toDay().toEpochDay()
                            onPick(minOf(d1, d2), maxOf(d1, d2))
                        }
                    },
                    enabled = a != null,
                ) { Text(confirm, color = if (a != null) Palette.Lime else Palette.TextHint) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(t("Отмена"), color = Palette.TextSecondary) } },
            colors = DatePickerDefaults.colors(containerColor = Palette.CardHigh),
        ) {
            DateRangePicker(
                state = state,
                showModeToggle = false,
                title = {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge,
                        color = Palette.TextSecondary,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                    )
                },
                headline = {
                    val a = state.selectedStartDateMillis?.toDay()
                    val b = state.selectedEndDateMillis?.toDay()
                    Text(
                        when {
                            a == null -> t("Первый день")
                            b == null -> t("{0} — последний день", a.format(dayMonth))
                            else -> "${a.format(dayMonth)} – ${b.format(dayMonth)}"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.Ivory,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                    )
                },
                modifier = Modifier.heightIn(max = 520.dp),
            )
        }
    }
}

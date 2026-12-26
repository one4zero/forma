package com.trenapp.ui.components

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trenapp.ui.theme.Palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ru get() = I18n.locale
private val shortDate get() = DateTimeFormatter.ofPattern("d MMM", ru)
private val longDate get() = DateTimeFormatter.ofPattern(I18n.fullDate, ru)

/** За какой день запись: сегодня, вчера или дата из календаря, но не из будущего. @param title заголовок календаря */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPills(day: LocalDate, onDay: (LocalDate) -> Unit, title: String, modifier: Modifier = Modifier) {
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val earlier = day.isBefore(today.minusDays(1))
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterPill(t("Сегодня"), day == today, { onDay(today) })
        FilterPill(t("Вчера"), day == today.minusDays(1), { onDay(today.minusDays(1)) })
        FilterPill(if (earlier) day.format(shortDate) else t("Дата"), earlier, { picking = true })
    }
    if (picking) {
        // Календарь всегда по-русски и с понедельника, даже если язык телефона другой.
        val state = remember {
            DatePickerState(
                locale = ru,
                initialSelectedDateMillis = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        utcTimeMillis <= today.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
                },
            )
        }
        OnCard {
            DatePickerDialog(
                onDismissRequest = { picking = false },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { onDay(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                        picking = false
                    }) { Text(t("Выбрать"), color = Palette.Lime) }
                },
                dismissButton = { TextButton(onClick = { picking = false }) { Text(t("Отмена"), color = Palette.TextSecondary) } },
                colors = DatePickerDefaults.colors(containerColor = Palette.CardHigh),
            ) {
                run {
                    DatePicker(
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
                            val picked = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                            Text(
                                picked?.format(longDate)?.cap() ?: t("Выберите день"),
                                style = MaterialTheme.typography.headlineSmall,
                                color = Palette.Ivory,
                                modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

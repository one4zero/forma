package com.trenapp.ui.screens.nutrition

import com.trenapp.i18n.t
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.AppSheet
import com.trenapp.ui.components.HeaderButton
import com.trenapp.ui.screens.progress.CalendarMode
import com.trenapp.ui.screens.progress.Legend
import com.trenapp.ui.screens.progress.MonthGrid
import com.trenapp.ui.screens.progress.MonthHeader
import com.trenapp.ui.screens.progress.MonthMarks
import com.trenapp.ui.screens.progress.swipeMonths
import java.time.LocalDate
import java.time.YearMonth

/** Быстрый выбор дня дневника: тот же месяц, что в «Прогрессе», с разницей калорий по дням. */
@Composable
internal fun DayPicker(day: Long, today: Long, kcalTarget: Int, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val container = appContainer()
    val current = YearMonth.from(LocalDate.ofEpochDay(today))
    val start = YearMonth.from(LocalDate.ofEpochDay(day))
    // Месяц числом «год × 12 + месяц», чтобы он переживал поворот экрана.
    var key by rememberSaveable { mutableIntStateOf(start.year * 12 + start.monthValue - 1) }
    val month = YearMonth.of(key / 12, key % 12 + 1)
    val turn: (Int) -> Unit = { by -> if (by < 0 || month < current) key += by }
    val rows by remember(month) { container.nutrition.kcalByDay(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    AppSheet(onDismiss) { close ->
        MonthHeader(month, canForward = month < current, onTurn = turn)
        MonthGrid(
            month,
            LocalDate.ofEpochDay(today),
            MonthMarks(CalendarMode.FOOD, kcal = rows.associate { it.epochDay to it.kcal }, kcalTarget = kcalTarget),
            selected = day,
            onSelect = { picked -> close { onPick(picked) } },
            modifier = Modifier.swipeMonths(turn),
            // Шторка стоит на нижнем краю: без этого стрелки прыгали бы от месяца к месяцу.
            steady = true,
            lastDay = today,
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(CalendarMode.FOOD, Modifier.weight(1f))
            if (day != today || month != current) HeaderButton(t("Сегодня"), { close { onPick(today) } })
        }
    }
}

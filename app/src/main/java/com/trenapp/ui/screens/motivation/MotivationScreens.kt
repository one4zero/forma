package com.trenapp.ui.screens.motivation

import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trenapp.domain.MonthReport
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ShareCard
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.AppSwitch
import com.trenapp.ui.theme.Palette
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))

/** Итоги месяца готовой картинкой: посмотреть, отправить или сохранить. */
@Composable
fun MonthReportScreen(onBack: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val now = YearMonth.now()
    var key by rememberSaveable { mutableIntStateOf(now.year * 12 + now.monthValue - 1) }
    val month = YearMonth.of(key / 12, key % 12 + 1)
    // Вес — личное: на картинку попадает, только если включить.
    var showWeight by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<MonthReport?>(null) }
    LaunchedEffect(month) { report = container.motivation.report(month) }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        Header("Итоги месяца", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.format(monthFormat).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Ivory,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                IconButton(onClick = { key -= 1 }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Предыдущий месяц", tint = Palette.Ivory)
                }
                IconButton(onClick = { if (month < now) key += 1 }, enabled = month < now) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Следующий месяц",
                        tint = if (month < now) Palette.Ivory else Palette.CardHighest,
                    )
                }
            }
            val r = report ?: return@Column
            if (r.isEmpty) {
                SoftCard {
                    Text("В этом месяце записей нет", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Text("Выберите другой месяц стрелками выше.", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
                return@Column
            }
            ShareCard(
                name = "KuwatUp-итоги-$month",
                title = "Поделиться итогами",
                description = "Итоги месяца: тренировок ${r.workouts}, подходов ${r.sets}",
                content = r to showWeight,
                draw = { format, shades -> MonthCardImage.draw(context, r, showWeight, format, shades) },
                options = {
                    if (r.weight != null) {
                        val source = remember { MutableInteractionSource() }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(showWeight, source, indication = null, role = Role.Switch, onValueChange = { showWeight = it })
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Показать вес тела", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
                            AppSwitch(showWeight, onChange = null, source)
                        }
                    }
                },
            )
        }
    }
}

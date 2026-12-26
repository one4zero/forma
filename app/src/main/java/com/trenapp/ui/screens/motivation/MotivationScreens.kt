package com.trenapp.ui.screens.motivation

import com.trenapp.i18n.I18n
import com.trenapp.i18n.cap
import com.trenapp.i18n.t
import com.trenapp.ui.components.PagePad
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.trenapp.domain.MonthReport
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.ShareCard
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.SharePart
import com.trenapp.ui.theme.Palette
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Назад"), tint = Palette.Ivory)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
    }
}

private val monthFormat get() = DateTimeFormatter.ofPattern("LLLL yyyy", I18n.locale)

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
    val stored = container.profileStore.shareHidden.collectAsState(null).value?.let(SharePart::of)
    val scope = rememberCoroutineScope()
    var words by rememberSaveable(month.toString()) { mutableStateOf("") }
    var report by remember { mutableStateOf<MonthReport?>(null) }
    LaunchedEffect(month) { report = container.motivation.report(month) }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding().imePadding()) {
        Header(t("Итоги месяца"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = PagePad, end = PagePad, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.format(monthFormat).cap(),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Ivory,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                IconButton(onClick = { key -= 1 }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = t("Предыдущий месяц"), tint = Palette.Ivory)
                }
                IconButton(onClick = { if (month < now) key += 1 }, enabled = month < now) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = t("Следующий месяц"),
                        tint = if (month < now) Palette.Ivory else Palette.CardHighest,
                    )
                }
            }
            val r = report ?: return@Column
            if (stored == null) return@Column
            if (r.isEmpty) {
                SoftCard {
                    Text(t("В этом месяце записей нет"), style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                    Text(t("Выберите другой месяц стрелками выше."), style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                }
                return@Column
            }
            val hidden = if (showWeight) stored else stored + SharePart.WEIGHT
            ShareCard(
                name = t("KuwatUp-итоги-{0}", month),
                title = t("Поделиться итогами"),
                description = t("Итоги месяца: тренировок {0}, подходов {1}", r.workouts, r.sets),
                content = r,
                draw = { format, shades, text -> MonthCardImage.draw(context, r, format, shades, hidden, text) },
                parts = {
                    listOfNotNull(
                        SharePart.MONTH,
                        SharePart.RECORDS.takeIf { r.records.isNotEmpty() },
                        SharePart.WEIGHT.takeIf { r.weight != null },
                    )
                },
                hidden = hidden,
                onHide = { part, hide ->
                    if (part == SharePart.WEIGHT) showWeight = !hide else scope.launch { container.profileStore.setShareHidden(part.name, hide) }
                },
                text = words,
                onText = { words = it },
            )
        }
    }
}

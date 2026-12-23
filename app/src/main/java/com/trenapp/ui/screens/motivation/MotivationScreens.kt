package com.trenapp.ui.screens.motivation

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trenapp.domain.Achievement
import com.trenapp.domain.AchievementGroup
import com.trenapp.domain.MonthReport
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.PillButton
import com.trenapp.ui.components.QuietLink
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.screens.nutrition.switchColors
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = Palette.Ivory)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Ivory)
    }
}

/** Все достижения по группам: сначала полученные, потом ближайшие. */
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val container = appContainer()
    var list by remember { mutableStateOf<List<Achievement>?>(null) }
    LaunchedEffect(Unit) { list = container.motivation.achievements() }
    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        Header("Достижения", onBack)
        val all = list ?: return@Column
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Получено ${all.count { it.unlocked }} из ${all.size}. Считаются по вашим записям, старые тоже в счёт.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            AchievementGroup.entries.forEach { g ->
                val rows = all.filter { it.group == g }
                if (rows.isEmpty()) return@forEach
                item(key = g.name) {
                    SoftCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(g.title, style = MaterialTheme.typography.titleMedium, color = Palette.Ivory, modifier = Modifier.weight(1f))
                            Text("${rows.count { it.unlocked }} из ${rows.size}", style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
                        }
                        Spacer(Modifier.height(2.dp))
                        rows.sortedByDescending { it.unlocked }.forEachIndexed { i, a ->
                            if (i > 0) HorizontalDivider(color = Palette.Divider)
                            AchievementRow(a)
                        }
                    }
                }
            }
        }
    }
}

private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))

/** Итоги месяца готовой картинкой: посмотреть, отправить или сохранить. */
@Composable
fun MonthReportScreen(onBack: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = YearMonth.now()
    var key by rememberSaveable { mutableIntStateOf(now.year * 12 + now.monthValue - 1) }
    val month = YearMonth.of(key / 12, key % 12 + 1)
    // Вес — личное: на картинку попадает, только если включить.
    var showWeight by rememberSaveable { mutableStateOf(false) }
    var report by remember { mutableStateOf<MonthReport?>(null) }
    var image by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(month) { report = container.motivation.report(month) }
    LaunchedEffect(report, showWeight) {
        val r = report ?: return@LaunchedEffect
        image = withContext(Dispatchers.Default) { MonthCardImage.draw(context, r, showWeight) }
    }
    val fileName = "FORMA-итоги-$month.png"
    fun Bitmap.write(out: OutputStream) = out.use { compress(Bitmap.CompressFormat.PNG, 100, it) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bmp = image
        if (uri != null && bmp != null) {
            scope.launch {
                status = withContext(Dispatchers.IO) {
                    runCatching {
                        bmp.write(context.contentResolver.openOutputStream(uri, "wt") ?: error("файл не открылся"))
                        "Картинка сохранена"
                    }.getOrElse { "Не удалось сохранить: ${it.message ?: "ошибка записи"}" }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Palette.Ground).navigationBarsPadding()) {
        Header("Итоги месяца", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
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
            image?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = "Итоги месяца: тренировок ${r.workouts}, подходов ${r.sets}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(MonthCardImage.W / MonthCardImage.H.toFloat())
                        .clip(RoundedCornerShape(20.dp)),
                )
            }
            if (r.weight != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .toggleable(showWeight, role = Role.Switch, onValueChange = { showWeight = it })
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Показать вес тела", style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory, modifier = Modifier.weight(1f))
                    Switch(checked = showWeight, onCheckedChange = null, colors = switchColors())
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillButton("Поделиться", {
                    val bmp = image ?: return@PillButton
                    scope.launch {
                        status = null
                        runCatching {
                            val file = withContext(Dispatchers.IO) {
                                File(context.cacheDir, "export").apply { mkdirs() }.resolve(fileName).also { bmp.write(it.outputStream()) }
                            }
                            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                            val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            send.clipData = ClipData.newRawUri(file.name, uri)
                            context.startActivity(Intent.createChooser(send, "Поделиться итогами"))
                        }.onFailure { status = "Не удалось подготовить картинку: ${it.message ?: "ошибка"}" }
                    }
                }, icon = Icons.Rounded.Share, compact = true)
                Spacer(Modifier.weight(1f))
                QuietLink("Сохранить", { save.launch(fileName) })
            }
            status?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
            }
        }
    }
}

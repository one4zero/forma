package com.trenapp.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.ui.appContainer
import com.trenapp.ui.components.BrandMark
import com.trenapp.ui.components.InfoRow
import com.trenapp.ui.components.ScreenHeader
import com.trenapp.ui.components.SegmentedPills
import com.trenapp.ui.components.SoftCard
import com.trenapp.ui.components.ConfirmDialog
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.trenapp.ui.components.TonalButton
import com.trenapp.ui.components.ValueLabel
import com.trenapp.ui.screens.onboarding.OnboardingViewModel
import com.trenapp.ui.screens.onboarding.daysWord
import com.trenapp.ui.theme.Palette
import kotlinx.coroutines.launch

private val restOptions = listOf(60, 90, 120, 180)

private fun restLabel(sec: Int) = if (sec % 60 == 0) "${sec / 60} мин" else "${sec / 60}:${"%02d".format(sec % 60)}"

@Composable
fun ProfileScreen(onEditProfile: () -> Unit, onOpenOverview: () -> Unit) {
    val container = appContainer()
    val profile by container.profileStore.profile.collectAsStateWithLifecycle(initialValue = UserProfile())
    val t = NutritionCalculator.targets(profile)
    val scope = rememberCoroutineScope()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader("Профиль", Modifier.padding(start = 4.dp)) }
        item { com.trenapp.ui.screens.training.ProgramOutdatedCard(onRebuilt = onOpenOverview) }
        item {
            SoftCard {
                Text(
                    profile.name.ifBlank { "Без имени" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.Ivory,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${if (profile.sex == Sex.MALE) "Мужчина" else "Женщина"}, ${profile.age} ${yearsWord(profile.age)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(20.dp))
                Row {
                    ValueLabel("${profile.heightCm} см", "рост", Modifier.weight(1f))
                    ValueLabel("${OnboardingViewModel.formatWeight(profile.weightKg)} кг", "вес", Modifier.weight(1f))
                    ValueLabel("${t.kcal}", "ккал в день", Modifier.weight(1f))
                }
                Spacer(Modifier.height(20.dp))
                TonalButton("Изменить данные и цель", onEditProfile, Modifier.fillMaxWidth(), icon = Icons.Rounded.Edit)
            }
        }
        item {
            SoftCard(padding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                InfoRow("Цель", profile.goal.title)
                HorizontalDivider(color = Palette.Divider)
                InfoRow("Опыт", profile.experience.title)
                HorizontalDivider(color = Palette.Divider)
                InfoRow("График", "${profile.daysPerWeek} ${daysWord(profile.daysPerWeek)} в неделю")
                HorizontalDivider(color = Palette.Divider)
                InfoRow("Схема", ProgramAdvisor.splitName(profile.daysPerWeek))
                HorizontalDivider(color = Palette.Divider)
                InfoRow("Активность", profile.activity.title)
                HorizontalDivider(color = Palette.Divider)
                InfoRow("Белки, жиры, углеводы", "${t.protein}, ${t.fat} и ${t.carbs} г")
            }
        }
        item {
            SoftCard {
                Text("Отдых между подходами", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Для свободных тренировок. В программе отдых задан у каждого упражнения, таймер запускается сам после отмеченного подхода.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.TextSecondary,
                )
                Spacer(Modifier.height(16.dp))
                SegmentedPills(
                    options = restOptions.map(::restLabel),
                    selected = restOptions.indexOf(profile.restTimerSec).coerceAtLeast(0),
                    onSelect = { i -> scope.launch { container.profileStore.setRestTimer(restOptions[i]) } },
                    container = Palette.CardHigh,
                )
            }
        }
        item { SignalsCard() }
        item { PulseCard() }
        item { AiExportCard() }
        item { BackupCard() }
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandMark(size = 32.dp)
                Spacer(Modifier.height(8.dp))
                val context = androidx.compose.ui.platform.LocalContext.current
                val version = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
                }
                Text("FORMA, версия $version", style = MaterialTheme.typography.bodySmall, color = Palette.TextHint)
            }
        }
    }
}

private val exportPeriods = listOf(30 to "30 дней", 90 to "90 дней", 365 to "Год", null to "Всё")

/**
 * Все данные одним текстовым файлом для анализа в чате с ИИ. Файл уходит через
 * системное «Поделиться»: можно сразу выбрать ChatGPT, Claude, Gemini или мессенджер.
 */
@Composable
private fun AiExportCard() {
    val container = appContainer()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var period by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(1) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pendingText by remember { mutableStateOf<String?>(null) }

    val save = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val text = pendingText
        pendingText = null
        if (uri != null && text != null) {
            scope.launch {
                status = runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) }
                            ?: error("нет доступа к файлу")
                    }
                    "Файл сохранён"
                }.getOrElse { "Не удалось сохранить файл: ${it.message ?: "ошибка записи"}" }
            }
        }
    }

    fun withText(block: suspend (String) -> Unit) {
        if (busy) return
        busy = true
        status = null
        scope.launch {
            try {
                block(container.aiExport.build(exportPeriods[period].first))
            } catch (e: Exception) {
                status = "Не удалось собрать данные: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                busy = false
            }
        }
    }

    SoftCard {
        Text("Данные для анализа в ИИ", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Тренировки по подходам, питание со временем приёмов, вода, вес, замеры, спортпит и программа одним файлом. " +
                "Отправьте его в ChatGPT, Claude или другой чат с ИИ: в начале файла уже написано, что проанализировать.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        SegmentedPills(
            options = exportPeriods.map { it.second },
            selected = period,
            onSelect = { period = it },
            container = Palette.CardHigh,
        )
        Spacer(Modifier.height(12.dp))
        TonalButton(
            "Отправить в чат с ИИ",
            {
                withText { text ->
                    val file = container.aiExport.writeShareFile(text)
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        .putExtra(android.content.Intent.EXTRA_SUBJECT, "FORMA: мои данные")
                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    send.clipData = android.content.ClipData.newRawUri(file.name, uri)
                    context.startActivity(android.content.Intent.createChooser(send, "Куда отправить данные"))
                    status = "Файл ${file.name}, ${kb(text)}"
                }
            },
            Modifier.fillMaxWidth(),
            enabled = !busy,
            icon = Icons.Rounded.Share,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TonalButton(
                "Сохранить",
                {
                    withText { text ->
                        pendingText = text
                        save.launch(container.aiExport.fileName())
                    }
                },
                Modifier.weight(1f),
                enabled = !busy,
            )
            TonalButton(
                "Скопировать",
                {
                    withText { text ->
                        if (text.length > 400_000) {
                            status = "Данных слишком много для буфера обмена (${kb(text)}). Отправьте файлом или выберите период короче."
                        } else {
                            val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("FORMA", text))
                            status = "Скопировано ${kb(text)}: вставьте в чат с ИИ"
                        }
                    }
                },
                Modifier.weight(1f),
                enabled = !busy,
            )
        }
        status?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
        }
    }
}

private fun kb(text: String): String {
    val bytes = text.toByteArray().size
    return if (bytes < 1024) "$bytes Б" else "${(bytes + 512) / 1024} КБ"
}

private fun yearsWord(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> "год"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "года"
    else -> "лет"
}

/**
 * Резервная копия. Автоматически данные уходят в аккаунт Google средствами Android,
 * вручную — в файл, который можно положить на Google Диск.
 */
@Composable
private fun BackupCard() {
    val container = appContainer()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<android.net.Uri?>(null) }

    val save = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                status = container.backup.export(uri) ?: "Копия сохранена"
                busy = false
            }
        }
    }
    val open = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> pending = uri }

    val exportCsv = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                status = container.export.exportWorkouts(uri).fold(
                    onSuccess = { n -> if (n == 0) "Пока нет завершённых тренировок: файл пустой" else "Выгружено подходов: $n" },
                    onFailure = { "Не удалось сохранить файл: ${it.message ?: "ошибка записи"}" },
                )
                busy = false
            }
        }
    }

    SoftCard {
        Text("Резервная копия", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Android сам сохраняет данные приложения в ваш аккаунт Google раз в сутки, если в настройках телефона " +
                "включено резервное копирование. После переустановки или на новом телефоне с тем же аккаунтом всё вернётся.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Копию можно сделать и вручную: в окне сохранения выберите Google Диск или любую папку.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        TonalButton(
            "Сохранить копию",
            { save.launch("FORMA-копия-${java.time.LocalDate.now()}.zip") },
            Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        Spacer(Modifier.height(8.dp))
        TonalButton(
            "Восстановить из копии",
            { open.launch(arrayOf("application/zip", "application/octet-stream")) },
            Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        Spacer(Modifier.height(16.dp))
        Text("Таблица тренировок", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Все подходы одной таблицей CSV: дата, упражнение, вес, повторы, время, отдых, пульс на кардио. Открывается в Excel и Google Таблицах.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        TonalButton(
            "Выгрузить тренировки",
            { exportCsv.launch("FORMA-тренировки-${java.time.LocalDate.now()}.csv") },
            Modifier.fillMaxWidth(),
            enabled = !busy,
            icon = Icons.Rounded.TableChart,
        )
        status?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory)
        }
    }

    pending?.let { uri ->
        ConfirmDialog(
            title = "Восстановить из копии?",
            text = "Тренировки, программа, питание и профиль заменятся данными из файла. Приложение перезапустится.",
            confirm = "Восстановить",
            destructive = true,
            onConfirm = {
                pending = null
                busy = true
                scope.launch {
                    val error = container.backup.import(uri)
                    if (error == null) {
                        (context as? android.app.Activity)?.let { container.backup.restart(it) }
                    } else {
                        status = error
                        busy = false
                    }
                }
            },
            onDismiss = { pending = null },
        )
    }
}

/** Звук и вибрация в конце отдыха и когда вышло время планки. */
@Composable
private fun SignalsCard() {
    val container = appContainer()
    val signals by container.profileStore.signals.collectAsStateWithLifecycle(initialValue = true to true)
    val scope = rememberCoroutineScope()
    val status = rememberSignalStatus()

    SoftCard(padding = PaddingValues(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
        Text("Сигналы на тренировке", style = MaterialTheme.typography.titleMedium, color = Palette.Ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            "Когда отдых закончился и когда вышло время планки. Если приложение свёрнуто или экран погашен, придёт уведомление, " +
                "а идущая тренировка с обратным отсчётом отдыха видна на экране блокировки.",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.TextSecondary,
        )
        Spacer(Modifier.height(4.dp))
        SwitchRow("Звук", "Короткий сигнал, за 10 секунд — тихий", signals.first) { on -> scope.launch { container.profileStore.setSound(on) } }
        HorizontalDivider(color = Palette.Divider)
        SwitchRow("Вибрация", null, signals.second) { on -> scope.launch { container.profileStore.setVibration(on) } }
        HorizontalDivider(color = Palette.Divider)
        if (status.overlay) {
            val capsule by container.profileStore.capsuleOn.collectAsStateWithLifecycle(initialValue = true)
            SwitchRow("Таймер у камеры", "Капсула с отдыхом, пока FORMA свёрнута", capsule) { on -> scope.launch { container.profileStore.setCapsule(on) } }
            HorizontalDivider(color = Palette.Divider)
        }
        Spacer(Modifier.height(4.dp))
        Text("Чтобы сигнал точно пришёл", style = MaterialTheme.typography.titleSmall, color = Palette.Ivory, modifier = Modifier.padding(top = 8.dp))
        SignalChecklist(status)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Palette.Ivory)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = Palette.Ground,
                checkedTrackColor = Palette.Ivory,
                uncheckedThumbColor = Palette.TextSecondary,
                uncheckedTrackColor = Palette.CardHighest,
                uncheckedBorderColor = Palette.CardHighest,
            ),
        )
    }
}

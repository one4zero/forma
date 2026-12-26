package com.trenapp.ui.components

import com.trenapp.i18n.k
import com.trenapp.i18n.low
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.ui.theme.ControlShape
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.trenapp.ui.theme.Palette
import com.trenapp.ui.theme.Shades
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

/**
 * Куда пойдёт картинка. Высоты разные, ширина одна.
 * @param safe сколько сверху и снизу закроют кнопки приложения: текст туда не ставим
 */
enum class ShareFormat(private val ruTitle: String, val height: Int, val safe: Int, private val ruFile: String) {
    STORY(k("Сторис"), 1920, 250, k("сторис")),
    POST(k("Публикация"), 1350, 0, k("публикация")),
    SQUARE(k("Квадрат"), 1080, 0, k("квадрат")),
    ;

    val title: String get() = tr(ruTitle)
    val file: String get() = tr(ruFile)


    val width: Int get() = 1080
}

/** Отдаёт нарисованную картинку в другое приложение или сохраняет в файл, который выберет человек. */
class ImageShare internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val draw: suspend () -> Bitmap?,
    private val pickFile: () -> Unit,
) {
    /** Чем закончилась попытка, если об этом стоит сказать. */
    var status by mutableStateOf<String?>(null)
        private set

    fun share(fileName: String, title: String) {
        scope.launch {
            status = null
            runCatching {
                val bmp = draw() ?: error(t("она ещё рисуется"))
                val file = withContext(Dispatchers.IO) {
                    File(context.cacheDir, "export").apply { mkdirs() }.resolve(fileName).also { bmp.write(it.outputStream()) }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(file.name, uri)
                context.startActivity(Intent.createChooser(send, title))
            }.onFailure { status = t("Не удалось подготовить картинку: {0}", it.message ?: t("ошибка")) }
        }
    }

    fun save() {
        runCatching(pickFile).onFailure { status = t("На телефоне нет приложения для выбора файлов") }
    }

    internal fun saveTo(uri: Uri) {
        scope.launch {
            status = runCatching {
                val bmp = draw() ?: error(t("картинка ещё рисуется"))
                withContext(Dispatchers.IO) { bmp.write(context.contentResolver.openOutputStream(uri, "wt") ?: error(t("файл не открылся"))) }
                t("Картинка сохранена")
            }.getOrElse { t("Не удалось сохранить: {0}", it.message ?: t("ошибка записи")) }
        }
    }

    private fun Bitmap.write(out: OutputStream) = out.use { compress(Bitmap.CompressFormat.PNG, 100, it) }
}

/** @param draw готовая картинка; вызывается по нажатию, поэтому рисовать её заранее не нужно */
@Composable
fun rememberImageShare(fileName: String, draw: suspend () -> Bitmap?): ImageShare {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(draw)
    val name by rememberUpdatedState(fileName)
    // Ссылки друг на друга: выбор файла запускает кнопка, а результат возвращается сюда же.
    val holder = remember { arrayOfNulls<ImageShare>(1) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) holder[0]?.saveTo(uri)
    }
    return remember { ImageShare(context, scope, { current() }, { picker.launch(name) }).also { holder[0] = it } }
}

/**
 * Картинка, которой делятся: выбор формата, предпросмотр и две кнопки. Сначала всегда сторис.
 *
 * @param name начало имени файла
 * @param title заголовок системного окна «Поделиться»
 * @param content от чего зависит картинка: изменилось — рисуем заново
 * @param draw рисует картинку нужного формата в цветах темы и со своими словами человека; вызывается не в главном потоке
 * @param parts что на картинке такого формата можно скрыть
 * @param hidden что скрыто сейчас; [onHide] просит скрыть или вернуть
 * @param text свои слова на картинке
 */
@Composable
fun ShareCard(
    name: String,
    title: String,
    description: String,
    content: Any?,
    draw: suspend (ShareFormat, Shades, String) -> Bitmap,
    parts: (ShareFormat) -> List<SharePart>,
    hidden: Set<SharePart>,
    onHide: (SharePart, Boolean) -> Unit,
    text: String,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var format by rememberSaveable { mutableStateOf(ShareFormat.STORY) }
    val painter by rememberUpdatedState(draw)
    val shades = Palette.now
    var image by remember { mutableStateOf<Drawn?>(null) }
    var failed by remember { mutableStateOf(false) }
    val wanted by rememberUpdatedState(Wish(format, content, hidden, shades, text.trim()))
    LaunchedEffect(wanted) {
        val wish = wanted
        failed = false
        // Пока человек пишет, не рисуем на каждую букву.
        if (image != null && image?.wish?.text != wish.text) delay(TYPING_MS)
        val bmp = orNull { withContext(Dispatchers.Default) { painter(wish.format, wish.shades, wish.text) } }
        if (bmp == null) failed = true else image = Drawn(wish, bmp)
    }
    val fileName = "$name-${format.file}.png"
    // Пока новая картинка рисуется, прежнюю не отдаём: на ней мог быть вес, который только что скрыли.
    // Если её попросили раньше, чем она готова (экран открылся заново), ждём.
    val share = rememberImageShare(fileName) {
        snapshotFlow { failed to image?.takeIf { it.wish == wanted }?.bitmap }
            .first { (no, bmp) -> no || bmp != null }.second ?: error(t("телефону не хватает памяти"))
    }

    Column(modifier) {
        SegmentedPills(ShareFormat.entries.map { it.title }, format.ordinal, { format = ShareFormat.entries[it] })
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(previewHeight()), contentAlignment = Alignment.Center) {
            if (failed) Text(t("Картинку не нарисовать: телефону не хватает памяти"), style = MaterialTheme.typography.bodyMedium, color = Palette.TextSecondary)
            image?.takeIf { !failed }?.let { (wish, bmp) ->
                val f = wish.format
                Image(
                    bmp.asImageBitmap(),
                    contentDescription = t("{0}. Формат: {1}", description, f.title.low()),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(f.width / f.height.toFloat(), matchHeightConstraintsFirst = f == ShareFormat.STORY)
                        .clip(ControlShape)
                        .border(1.dp, Palette.CardHighest, ControlShape),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        SharePills(parts(format), hidden, onHide)
        Spacer(Modifier.height(8.dp))
        ShareWordsField(text, onText)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillButton(t("Поделиться"), { share.share(fileName, title) }, icon = Icons.Rounded.Share, compact = true)
            Spacer(Modifier.weight(1f))
            QuietLink(t("Сохранить"), share::save)
        }
        share.status?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.TextSecondary)
        }
    }
}

/** От чего зависит картинка: изменилось — рисуем заново. */
private data class Wish(val format: ShareFormat, val content: Any?, val hidden: Set<SharePart>, val shades: Shades, val text: String)

private data class Drawn(val wish: Wish, val bitmap: Bitmap)

private const val TYPING_MS = 250L

/** Высота предпросмотра: сторис целиком, настройки и кнопки под ней помещаются на экран без прокрутки. */
@Composable
private fun previewHeight(): Dp {
    val screen = LocalConfiguration.current
    return (screen.screenHeightDp - 484 - (screen.fontScale - 1) * 200).coerceIn(300f, 430f).dp
}

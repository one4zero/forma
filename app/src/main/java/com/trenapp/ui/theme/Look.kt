package com.trenapp.ui.theme

import com.trenapp.i18n.k
import com.trenapp.i18n.tr
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Какое оформление выбрал человек. */
enum class LookMode(private val ruTitle: String) {
    SYSTEM(k("Системная")),
    LIGHT(k("Светлая")),
    DARK(k("Тёмная")),
    ;

    val title: String get() = tr(ruTitle)
}

/** Как лежат разделы: карточками с тенью или прямо на листе, разделённые полосами. */
enum class LookStyle(private val ruTitle: String) {
    CARDS(k("Карточки")),
    FLAT(k("Ровный")),
    ;

    val title: String get() = tr(ruTitle)
}

/**
 * Светлая сейчас тема или тёмная и как лежат разделы. Выбор лежит отдельно от остальных настроек: он нужен раньше первого кадра и
 * относится к этому телефону, поэтому в резервную копию не идёт.
 */
object Look {
    private const val FILE = "look"
    private const val MODE = "mode"
    private const val STYLE = "style"

    var mode by mutableStateOf(LookMode.SYSTEM)
        private set
    var style by mutableStateOf(LookStyle.CARDS)
        private set
    private var systemDark by mutableStateOf(true)

    val dark: Boolean
        get() = when (mode) {
            LookMode.SYSTEM -> systemDark
            LookMode.LIGHT -> false
            LookMode.DARK -> true
        }

    /** Разделы лежат на листе, без карточек. Это про форму; цвета зависят от [dark]. */
    val flat: Boolean get() = style == LookStyle.FLAT

    fun load(context: Context) {
        val saved = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        mode = saved.getString(MODE, null).let { m -> LookMode.entries.firstOrNull { it.name == m } } ?: LookMode.SYSTEM
        style = saved.getString(STYLE, null).let { s -> LookStyle.entries.firstOrNull { it.name == s } } ?: LookStyle.CARDS
        follow(context.resources.configuration)
    }

    fun pick(context: Context, next: LookMode) {
        if (next == mode) return
        mode = next
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(MODE, next.name).apply()
        // Заставку при запуске рисует система: с Android 12 ей можно сказать, какая тема выбрана.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(
                when (next) {
                    LookMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    LookMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    LookMode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        }
    }

    fun pick(context: Context, next: LookStyle) {
        if (next == style) return
        style = next
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(STYLE, next.name).apply()
    }

    /** Система сменила день на ночь или обратно. */
    fun follow(config: Configuration) {
        systemDark = config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }
}

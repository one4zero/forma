package com.trenapp.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/** Языки приложения. [own] — как язык называет себя сам, поэтому не переводится. */
enum class Lang(val tag: String, val own: String) {
    RU("ru", "Русский"),
    EN("en", "English"),
    TR("tr", "Türkçe"),
}

/**
 * Перевод. Ключ — русский текст: он стоит прямо в коде, а словари лежат в assets/i18n. Так же переводится то, что
 * записано в базу по-русски (названия упражнений, продуктов, дней программы), поэтому база, копии и синхронизация
 * от языка не зависят. Чего в словаре нет — например, своё название продукта — показывается как есть.
 *
 * Полноту словарей проверяет I18nTest, собирает недостающее tools/i18n/keys.py.
 */
object I18n {
    private const val FILE = "lang"
    private const val PICKED = "picked"

    @Volatile
    var lang: Lang = Lang.RU
        private set

    @Volatile
    private var words: Map<String, String> = emptyMap()

    /** Язык дат, чисел и смены регистра. */
    val locale: Locale get() = LOCALES[lang.ordinal]

    /** Знак перед дробной частью. */
    val comma: Char get() = if (lang == Lang.EN) '.' else ','

    /** «24 декабря, четверг», «Thursday, 24 December». */
    val fullDate: String get() = if (lang == Lang.EN) "EEEE, d MMMM" else "d MMMM, EEEE"

    /** Чем отделены тысячи: «9 870», «9,870», «9.870». */
    val thousands: String get() = when (lang) {
        Lang.EN -> ","
        Lang.TR -> "."
        else -> "\u00a0"
    }

    /** Дата в файлах: 05.12 в английском прочтут как 12 мая, поэтому там год впереди. */
    val fileDate: String get() = if (lang == Lang.EN) "yyyy-MM-dd" else "dd.MM.yyyy"

    /** Чем делить столбцы таблицы: запятая занята там, где ею пишут дроби. */
    val listSeparator: String get() = if (lang == Lang.EN) "," else ";"

    private val LOCALES = Lang.entries.map { Locale.forLanguageTag(it.tag) }

    /** Русский, турецкий или английский — смотря что стоит у телефона раньше; если ничего из этого — английский. */
    fun of(tags: List<String>): Lang =
        tags.firstNotNullOfOrNull { t -> Lang.entries.firstOrNull { it.tag == t.lowercase(Locale.ROOT).substringBefore('-') } } ?: Lang.EN

    /** Что выбрал человек; null — как в телефоне. */
    fun picked(context: Context): Lang? {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // С Android 13 язык приложения меняют и в настройках телефона, поэтому выбор хранит система.
            context.getSystemService(LocaleManager::class.java)?.applicationLocales?.takeIf { !it.isEmpty }?.get(0)?.language
        } else {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(PICKED, null)
        }
        return Lang.entries.firstOrNull { it.tag == tag }
    }

    /** Меняет язык. С Android 13 система сама пересоздаёт экран, до него это делает [redraw]. */
    fun pick(context: Context, next: Lang?, redraw: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (next == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(next.tag)
        } else {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(PICKED, next?.tag).commit()
            redraw()
        }
    }

    /** Языки телефона по порядку. У самого окна список бывает уже подменён выбранным языком, поэтому спрашиваем систему. */
    private fun phone(context: Context, config: Configuration): List<String> {
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.systemLocales ?: config.locales
        } else {
            config.locales
        }
        return (0 until list.size()).map { list[it].toLanguageTag() }
    }

    /** Ставит язык по выбору человека или по телефону. @return true — язык сменился */
    fun load(context: Context, config: Configuration = context.resources.configuration): Boolean {
        val next = picked(context) ?: of(phone(context, config))
        if (next == lang && (next == Lang.RU || words.isNotEmpty())) return false
        val read = if (next == Lang.RU) emptyMap() else context.assets.open("i18n/${next.tag}.tsv").bufferedReader().useLines(::parse)
        val changed = next != lang
        words = read
        lang = next
        return changed
    }

    /** Окну нужен тот же язык, что и тексту: по нему говорят системные подписи и календарь. */
    fun wrap(base: Context): Context {
        load(base)
        if (base.resources.configuration.locales[0].language == lang.tag) return base
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    internal fun parse(lines: Sequence<String>): Map<String, String> = lines.filter { '\t' in it }.associate { l ->
        val at = l.indexOf('\t')
        l.substring(0, at).unescape() to l.substring(at + 1).unescape()
    }

    private fun String.unescape() = if ('\\' in this) replace("\\n", "\n") else this

    /** Для проверок: словарь без телефона. */
    internal fun use(next: Lang, dict: Map<String, String>) {
        words = dict
        lang = next
    }

    internal fun find(ru: String): String? = words[ru]

    /** «{0} из {1}» → «3 из 5». */
    internal fun fill(text: String, args: Array<out Any?>): String {
        if (args.isEmpty()) return text
        val out = StringBuilder(text.length + 16)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '{') {
                val end = text.indexOf('}', i)
                val n = if (end > i) text.substring(i + 1, end).toIntOrNull() else null
                if (n != null && n < args.size) {
                    out.append(args[n])
                    i = end + 1
                    continue
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }
}

/** Текст на языке приложения. [ru] пишется строкой прямо в вызове, подстановки — {0}, {1}. */
fun t(ru: String, vararg args: Any?): String =
    I18n.fill(I18n.find(ru).takeIf { I18n.lang != Lang.RU } ?: ru.substringBefore(MARK), args)

/** «в {0}~~приём пищи»: одинаковые по-русски слова с разным переводом. Пометка на экран не попадает. */
private const val MARK = "~~"

/**
 * Помечает русский текст, который переведут позже: он уходит в базу или считается один раз при загрузке класса.
 * Показывать его нужно через [tr].
 */
fun k(ru: String): String = ru

/** Перевод текста, который пришёл не из кода, а из базы: [ru] — готовая русская строка или то, что вписал человек. */
fun tr(ru: String): String = if (I18n.lang == Lang.RU || ru.isEmpty()) ru else I18n.find(ru) ?: numbered(ru) ?: pieces(ru) ?: ru

private val NUMBER = Regex("\\d+(?:[.,]\\d+)?")

/** В базе дробь через запятую: «2,5 шт». */
private fun String.decimal() = replace(',', I18n.comma)

/** «2 шт» ищется как «{0} шт». */
private fun numbered(ru: String): String? {
    val found = NUMBER.findAll(ru).map { it.value.decimal() }.toList().ifEmpty { return null }
    var n = 0
    return I18n.find(NUMBER.replace(ru) { "{${n++}}" })?.let { I18n.fill(it, found.toTypedArray()) }
}

/**
 * Составной текст: «Верх / низ, 4 дня в неделю», «2 × стакан». Годится, только если перевелись все части: иначе это
 * своё название человека, и половина перевода его испортит.
 */
private fun pieces(ru: String): String? {
    for (sep in SEPARATORS) {
        if (sep !in ru) continue
        val done = ru.split(sep).map { p -> if (p.none(Char::isLetter)) p.decimal() else I18n.find(p) ?: numbered(p) ?: pieces(p) ?: return@map null }
        if (null !in done) return done.joinToString(sep)
    }
    return null
}

private val SEPARATORS = listOf(". ", ", ", " × ")

/** Слово после числа: 1 подход, 2 подхода, 5 подходов. В словаре лежит под ключом «подход|подхода|подходов». */
fun plural(n: Int, one: String, few: String, many: String): String {
    if (I18n.lang != Lang.RU) {
        val forms = I18n.find("$one|$few|$many")?.split('|')
        if (forms != null) return if (n == 1) forms.first() else forms.last()
    }
    return ruForm(n, one, few, many)
}

/** Русское склонение, какой бы язык ни стоял: для текста, который уходит в базу. */
fun ruForm(n: Int, one: String, few: String, many: String): String {
    val n100 = n % 100
    val n10 = n % 10
    return when {
        n100 in 11..14 -> many
        n10 == 1 -> one
        n10 in 2..4 -> few
        else -> many
    }
}

/** Строчными буквами по правилам языка: в турецком I и İ — разные буквы. */
fun String.low(): String = lowercase(I18n.locale)

/** С большой буквы. */
fun String.cap(): String = replaceFirstChar { it.titlecase(I18n.locale) }

/** Дата или «Сегодня» внутри фразы: в английском и турецком дни и месяцы всегда с большой буквы. */
fun String.uncapDate(): String = if (I18n.lang == Lang.RU) uncap() else this

/** С маленькой буквы, но не «eGFR», «BCAA», «T-bar» и не «Romanian»: от названий стран прилагательные там с большой. */
fun String.uncap(): String = when {
    length < 2 -> replaceFirstChar { it.lowercase(I18n.locale) }
    // «D vitamini»: по-турецки буква стоит впереди. По-русски «В обед» должно стать «в обед».
    this[1] == ' ' && I18n.lang == Lang.TR -> this
    this[1] != ' ' && !this[1].isLowerCase() || substringBefore(' ') in PROPER -> this
    else -> replaceFirstChar { it.lowercase(I18n.locale) }
}

private val PROPER = setOf("Romanian", "Bulgarian", "Greek", "Turkish", "Romen", "Bulgar", "Yunan", "Türk", "Rus")

/** «18 %», «18%», «%18»: место знака зависит от языка. */
fun percent(n: Any): String = when (I18n.lang) {
    Lang.RU -> "$n\u00a0%"
    Lang.EN -> "$n%"
    Lang.TR -> "%$n"
}

/** Название в кавычках своего языка. */
fun quoted(name: String): String = if (I18n.lang == Lang.RU) "«$name»" else "“$name”"

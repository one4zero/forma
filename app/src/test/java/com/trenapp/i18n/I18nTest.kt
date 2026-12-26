package com.trenapp.i18n

import com.trenapp.data.model.Accent
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrainPlace
import com.trenapp.domain.BodyAssessor
import com.trenapp.domain.Catalog
import com.trenapp.domain.ConditioningLimits
import com.trenapp.domain.Liquid
import com.trenapp.domain.Micro
import com.trenapp.domain.ProgramGenerator
import com.trenapp.domain.Setup
import com.trenapp.domain.Supplement
import com.trenapp.domain.SupplementCalc
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Перевод полон: всё, что есть в коде и в данных, переведено на оба языка. Недостающее собирает tools/i18n/keys.py. */
class I18nTest {
    private val main = listOf("src/main", "app/src/main").map(::File).first { File(it, "assets").exists() }
    private val dicts = listOf(Lang.EN, Lang.TR).associateWith { l -> File(main, "assets/i18n/${l.tag}.tsv").useLines { I18n.parse(it) } }

    @After
    fun back() = I18n.use(Lang.RU, emptyMap())

    private fun <T> inEach(body: (Lang) -> T) = dicts.forEach { (l, d) ->
        I18n.use(l, d)
        body(l)
    }

    private fun assertTranslated(where: String, text: String) = assertFalse("$where: $text", CYRILLIC.containsMatchIn(text))

    /** Текст строки Kotlin с позиции [at], вместе с тем, что приклеено плюсом. */
    private fun literal(s: String, at: Int): Pair<String, Int> {
        val out = StringBuilder()
        var i = at
        while (true) {
            if (s.startsWith("\"\"\"", i)) {
                val end = s.indexOf("\"\"\"", i + 3)
                out.append(s, i + 3, end)
                i = end + 3
            } else {
                i++
                while (s[i] != '"') {
                    if (s[i] != '\\') {
                        out.append(s[i++])
                        continue
                    }
                    when (val c = s[i + 1]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'u' -> out.append(s.substring(i + 2, i + 6).toInt(16).toChar()).also { i += 4 }
                        else -> out.append(c)
                    }
                    i += 2
                }
                i++
            }
            val more = PLUS.matchAt(s, i) ?: return out.toString() to i
            i = more.range.last + 1
        }
    }

    private fun keysOfCode(): Map<String, String> {
        val keys = LinkedHashMap<String, String>()
        File(main, "java").walk().filter { it.extension == "kt" && it.name != "I18n.kt" }.forEach { f ->
            val s = f.readText().replace("\r\n", "\n").replace(COMMENT) { m -> m.value.replace(Regex("[^\n]"), " ") }
            CALL.findAll(s).forEach { m ->
                if (s.substring(s.lastIndexOf('\n', m.range.first) + 1, m.range.first).trimStart().startsWith("//")) return@forEach
                val (text, _) = literal(s, m.range.last + 1)
                if (CYRILLIC.containsMatchIn(text)) keys.putIfAbsent(text, f.name)
            }
            PLURAL.findAll(s).forEach { m ->
                var i = m.range.last + 1
                val forms = List(3) { literal(s, s.indexOf('"', i)).also { r -> i = r.second }.first }
                keys.putIfAbsent(forms.joinToString("|"), f.name)
            }
        }
        return keys
    }

    @Test
    fun `everything in the code is translated`() {
        val keys = keysOfCode()
        assertTrue("нашлось ${keys.size}", keys.size > 2000)
        dicts.forEach { (lang, d) ->
            assertEquals("$lang: нет перевода", emptyList<String>(), keys.filterKeys { it !in d }.map { "${it.value}: ${it.key}" }.take(20))
        }
    }

    @Test
    fun `exercises and foods are translated`() = inEach { lang ->
        Catalog.all.forEach { e ->
            (listOf(e.name) + e.steps + e.tips + e.mistakes + e.cautions).forEach { assertTranslated("$lang ${e.id}", tr(it)) }
        }
        val foods = org.json.JSONObject(File(main, "assets/data/foods.json").readText()).getJSONArray("foods")
        (0 until foods.length()).map { foods.getJSONObject(it) }.forEach { f ->
            val unit = f.optString("sn").removePrefix("1 ")
            listOf(f.getString("name"), f.getString("cat"), f.optString("sn"), "2,5 × $unit", unit).filter { it.any(Char::isLetter) }
                .forEach { assertTranslated("$lang ${f.getString("key")}", tr(it)) }
        }
    }

    @Test
    fun `translations keep the holes and have no Russian left`() = dicts.forEach { (lang, d) ->
        d.forEach { (ru, text) ->
            assertTrue("$lang пусто: $ru", text.isNotBlank())
            assertTranslated("$lang $ru", text)
            val holes = HOLE.findAll(ru).map { it.value }.toSet()
            assertEquals("$lang $ru → $text", holes, HOLE.findAll(text).map { it.value }.toSet())
            if ('|' in ru && !ru.startsWith('|')) assertEquals("$lang $ru → $text", 2, text.split('|').size)
            assertFalse("$lang пометка на экране: $text", "~~" in text)
        }
    }

    @Test
    fun `any generated program reads in every language and is stored in Russian`() {
        val setups = Accent.entries.flatMap { a ->
            listOf(Setup(accent = a)) + listOf(emptySet(), HomeGear.entries.toSet()).map { Setup(TrainPlace.HOME, it, a) } + HomeGear.entries.map { Setup(TrainPlace.HOME, setOf(it), a) }
        }
        fun texts(): Map<String, List<String>> = buildMap {
            for (g in Goal.entries) for (x in Experience.entries) for (days in 2..6) for (s in setups) {
                val p = ProgramGenerator.generate(g, x, days, Catalog.all, ConditioningLimits(), s)
                put("$g $x $days $s", listOf(p.name, p.description) + p.days.flatMap { listOf(it.name, it.focus) })
            }
        }
        val ru = texts()
        inEach { lang ->
            assertEquals("в базу всегда уходит русский текст", ru, texts())
            ru.values.flatten().toSet().forEach { assertTranslated("$lang", tr(it)) }
        }
    }

    @Test
    fun `supplement doses are stored in Russian and shown in the app language`() {
        fun doses(s: Supplement) = listOf(1, 2, 5).flatMap { n ->
            val liquids = if (s.isCapsule || s.isReadyDrink) listOf(null) else listOf(Liquid.WATER, Liquid.MILK).filter { it in s.liquids }
            liquids.flatMap { l -> listOf(0, 250).map { ml -> SupplementCalc.dose(s, n, l, if (s.isReadyDrink) 330 else ml, s.strengthDefault) } }
        }
        val ru = Supplement.entries.associateWith { s -> doses(s).map { it.name } }
        inEach { lang ->
            Supplement.entries.forEach { s ->
                doses(s).forEachIndexed { i, d ->
                    assertEquals("$lang", ru.getValue(s)[i], d.name)
                    assertNotNull("$lang ${d.name}", SupplementCalc.parts(s, d.name, d.grams))
                    assertTranslated("$lang", SupplementCalc.shown(s.name, d.name, d.grams))
                }
            }
        }
        I18n.use(Lang.EN, dicts.getValue(Lang.EN))
        val two = SupplementCalc.dose(Supplement.OMEGA3, 2, null, 0, 300)
        assertEquals("Omega-3, 2 capsules, 300 mg each", SupplementCalc.shown("OMEGA3", two.name, two.grams))
    }

    @Test
    fun `names of muscles and nutrients are translated`() = inEach { lang ->
        Muscle.entries.forEach { assertTranslated("$lang", it.title) }
        Micro.entries.forEach { assertTranslated("$lang", it.title + it.short) }
    }

    @Test
    fun `language follows the phone`() {
        assertEquals(Lang.RU, I18n.of(listOf("ru-RU", "en-US")))
        assertEquals(Lang.TR, I18n.of(listOf("tr-TR")))
        assertEquals(Lang.EN, I18n.of(listOf("de-DE", "fr-FR")))
        // Второй язык телефона человек тоже понимает: он лучше английского.
        assertEquals(Lang.RU, I18n.of(listOf("kk-KZ", "ru-RU")))
        assertEquals(Lang.EN, I18n.of(emptyList()))
    }

    @Test
    fun `own names stay as they are`() = inEach {
        listOf("Мой день", "Жим у Васи, 5 раз", "Bench 80", "").forEach { assertEquals(it, tr(it)) }
    }

    @Test
    fun `numbers percents and quotes follow the language`() {
        assertEquals("18\u00a0%", percent(18))
        assertEquals("«А»", quoted("А"))
        I18n.use(Lang.EN, dicts.getValue(Lang.EN))
        assertEquals("18% “A” 1 day 2 days", "${percent(18)} ${quoted("A")} 1 ${plural(1, "день", "дня", "дней")} 2 ${plural(2, "день", "дня", "дней")}")
        assertEquals("Romanian deadlift, bench press, T-bar row", listOf("Romanian deadlift", "Bench press", "T-bar row").joinToString { it.uncap() })
        assertEquals("2.5 pcs", tr("2,5 шт"))
        I18n.use(Lang.TR, dicts.getValue(Lang.TR))
        assertEquals("%18 ılık İyi", "${percent(18)} ${"ILIK".low()} ${"iyi".cap()}")
    }

    @Test
    fun `policy and licences exist in every language`() {
        Lang.entries.forEach { l ->
            val text = File(main, "assets/legal/privacy.${l.tag}.txt").readText()
            assertTrue("$l", "{contact}" in text)
            assertEquals("$l: разделы", File(main, "assets/legal/privacy.ru.txt").readLines().count { it.startsWith("# ") }, text.lines().count { it.startsWith("# ") })
            assertTrue("$l: возраст", Regex("\\b${BodyAssessor.YOUNGEST}\\b") in text)
            if (l != Lang.RU) assertTranslated("$l", text)
        }
        assertTrue("почта для связи", Regex("[\\w.]+@[\\w.]+\\w") matches File(main, "assets/legal/contact.txt").readText().trim())
        listOf("figure", "usda", "libraries").forEach { assertTranslated(it, File(main, "assets/licenses/$it.en.txt").readText()) }
    }

    private companion object {
        val CYRILLIC = Regex("[А-Яа-яЁё]")
        val HOLE = Regex("\\{\\d+\\}")
        val CALL = Regex("(?<![\\w.])[tk]\\(\\s*(?=\")")
        val PLURAL = Regex("(?<![\\w.])plural\\([^\"]*?(?=\")")
        val PLUS = Regex("\\s*\\+\\s*(?=\")")
        val COMMENT = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL)
    }
}

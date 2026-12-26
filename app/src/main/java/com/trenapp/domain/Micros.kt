package com.trenapp.domain

import com.trenapp.i18n.I18n
import com.trenapp.i18n.Lang
import com.trenapp.i18n.cap
import com.trenapp.i18n.k
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.data.db.FoodMicros
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile

/** Норма фолатов дана для еды, а фолиевая кислота из таблеток усваивается лучше: 0,6 мкг заменяют 1 мкг. */
private const val FOLIC = 0.6

/**
 * Витамины, минералы и омега-3, которые считаем по дневнику.
 *
 * Йода и селена здесь нет намеренно: йода нет в базе USDA, а селен зависит от почвы, и американские числа завысили бы его.
 *
 * @param code короткое имя, под которым число хранится у продукта: не переименовывать
 * @param short имя в строке через запятую: «A, B1, кальций»
 * @param unit единица, в которой число хранится и показывается; у витамина D на экране МЕ, см. [shown]
 * @param men норма на день, взрослые мужчины; [women] — женщины. Нормы из МР 2.3.1.0253-21, кроме [ALA]: в ней нормы
 * нет, взята американская (европейская такая же: 0,5 % калорий). Подростки и старше 65 — в [norm]
 * @param limit верхний допустимый уровень на день для взрослых, EFSA (август 2025); у витамина C — американский.
 * null — предел не установлен. Считать ли в нём еду, решает [addedOnly]
 * @param where в каких продуктах его много, после «Есть в»
 */
enum class Micro(
    val code: String,
    private val ruTitle: String,
    private val ruShort: String,
    private val ruUnit: String,
    private val men: Double,
    private val women: Double,
    val limit: Double?,
    private val ruWhere: String) {
    OMEGA3("epa", k("Омега-3"), k("омега-3"), k("мг"), 250.0, 250.0, 5000.0, k("скумбрии, лососе, хеке")),
    ALA("ala", k("Омега-3 из растений"), k("омега-3 из растений"), k("г"), 1.6, 1.1, null, k("грецком орехе, семенах чиа, льняном масле")),
    A("a", k("Витамин A"), "A", k("мкг"), 900.0, 800.0, 3000.0, k("моркови, шпинате, кураге")),
    B1("b1", k("Витамин B1"), "B1", k("мг"), 1.5, 1.5, null, k("чечевице, семечках, овсянке")),
    B2("b2", k("Витамин B2"), "B2", k("мг"), 1.8, 1.8, null, k("яйцах, твороге, миндале")),
    B6("b6", k("Витамин B6"), "B6", k("мг"), 2.0, 2.0, 12.0, k("курице, индейке, лососе")),
    B9("b9", k("Фолаты (B9)"), "B9", k("мкг"), 400.0, 400.0, 1000.0 / FOLIC, k("шпинате, семечках, арахисе")),
    B12("b12", k("Витамин B12"), "B12", k("мкг"), 3.0, 3.0, null, k("скумбрии, говядине, твороге")),
    C("c", k("Витамин C"), "C", k("мг"), 100.0, 100.0, 2000.0, k("болгарском перце, киви, брокколи")),
    D("d", k("Витамин D"), "D", k("мкг"), 15.0, 15.0, 100.0, k("скумбрии, лососе, яйцах")),
    E("e", k("Витамин E"), "E", k("мг"), 15.0, 15.0, 300.0, k("семечках, миндале, подсолнечном масле")),
    K("k", k("Витамин K"), "K", k("мкг"), 120.0, 120.0, null, k("шпинате, салате, брокколи")),
    PP("pp", k("Витамин PP"), "PP", k("мг"), 20.0, 20.0, null, k("курице, индейке, арахисе")),
    CALCIUM("ca", k("Кальций"), k("кальций"), k("мг"), 1000.0, 1000.0, 2500.0, k("сыре, твороге, молоке")),
    MAGNESIUM("mg", k("Магний"), k("магний"), k("мг"), 420.0, 420.0, 250.0, k("гречке, миндале, семечках")),
    IRON("fe", k("Железо"), k("железо"), k("мг"), 10.0, 18.0, 40.0, k("чечевице, говядине, гречке")),
    ZINC("zn", k("Цинк"), k("цинк"), k("мг"), 12.0, 12.0, 25.0, k("говядине, сыре, кешью")),
    POTASSIUM("kal", k("Калий"), k("калий"), k("мг"), 3500.0, 3500.0, null, k("картофеле, кураге, фасоли")),
    ;

    val title: String get() = tr(ruTitle)
    /** Витамин PP так зовут только в русских таблицах, в остальных он B3. */
    val short: String get() = if (this == PP && I18n.lang != Lang.RU) "B3" else tr(ruShort)
    val unit: String get() = tr(ruUnit)
    val where: String get() = tr(ruWhere)


    fun norm(p: UserProfile): Double {
        val woman = p.sex == Sex.FEMALE
        val other = when {
            p.age < 15 -> AT_14[this]
            p.age < 18 -> AT_15_17[this]
            p.age > 65 -> OVER_65[this]
            else -> null
        } ?: return if (woman) women else men
        return if (woman) other.second else other.first
    }

    /**
     * Предел задан только для добавленного: магний из орехов и фолаты из зелени сверх меры не бывают. У витамина A он
     * считается и с печенью, но в еде печень не отличить от моркови, а каротин безвреден, поэтому о печени сказано словами.
     */
    val addedOnly: Boolean get() = this == A || this == B9 || this == MAGNESIUM || this == OMEGA3

    /** Верхний уровень для этого возраста: подросткам меньше. */
    fun limit(p: UserProfile): Double? = (if (p.age < 18) LIMIT_TEEN[this] else null) ?: limit

    /** Витамин D на упаковках пишут в МЕ: 1 мкг — это 40 МЕ. */
    private val factor: Double get() = if (this == D) IU_PER_MCG else 1.0
    val shownUnit: String get() = if (this == D) t("МЕ") else unit
    fun shown(v: Double): Double = v * factor

    /** «620 из 900 мкг», «0,3 из 1,5 мг». */
    fun outOf(have: Double, norm: Double): String = t("{0} из {1} {2}", amount(shown(have)), amount(shown(norm)), shownUnit)
    fun amountOf(v: Double): String = "${amount(shown(v))} $shownUnit"

    /** Больше этого на 100 г еды не бывает: печень трески, семена и сушёные ягоды укладываются с запасом. */
    val most: Double get() = when (this) {
        ALA -> 60.0
        OMEGA3 -> 100_000.0
        else -> men * 100
    }

    /** За чем следят чаще всего. Остальные при обычной еде набираются сами и в списке идут следом. */
    val main: Boolean get() = this !in SECOND

    val isVitamin: Boolean get() = ordinal in A.ordinal..PP.ordinal

    companion object {
        /** Сколько считается за 100 % на упаковке витаминов: у этикеток нормы свои (ТР ТС 022/2011, приложение 2), витамина K среди них нет.
         * С лета 2028 года действует новое приложение (решение Совета ЕЭК № 145 от 25.11.2026), числа в нём другие. */
        val ON_LABEL: Map<Micro, Double> = mapOf(
            A to 800.0, B1 to 1.4, B2 to 1.6, B6 to 2.0, B9 to 200.0 / FOLIC, B12 to 1.0, C to 60.0, D to 5.0, E to 10.0, PP to 18.0,
        )
        const val IU_PER_MCG = 40.0
        private val SECOND = setOf(ALA, B1, B2, B6, PP, K)

        // Где норма по возрасту отличается от взрослой: юноши и девушки, та же МР 2.3.1.0253-21.
        private val AT_14: Map<Micro, Pair<Double, Double>> = mapOf(
            A to (1000.0 to 800.0), B1 to (1.3 to 1.3), B2 to (1.5 to 1.5), B6 to (1.7 to 1.6), C to (70.0 to 60.0), E to (12.0 to 12.0),
            K to (80.0 to 70.0), PP to (18.0 to 18.0), CALCIUM to (1200.0 to 1200.0), MAGNESIUM to (300.0 to 300.0),
            IRON to (12.0 to 15.0), POTASSIUM to (2500.0 to 2500.0), B9 to (350.0 to 350.0),
        )
        private val AT_15_17: Map<Micro, Pair<Double, Double>> = mapOf(
            A to (1000.0 to 800.0), B1 to (1.5 to 1.3), B2 to (1.8 to 1.5), B6 to (2.0 to 1.6), C to (90.0 to 70.0),
            K to (120.0 to 100.0), PP to (20.0 to 18.0), CALCIUM to (1200.0 to 1200.0), MAGNESIUM to (400.0 to 400.0),
            IRON to (15.0 to 18.0), POTASSIUM to (3200.0 to 3200.0),
        )
        private val LIMIT_TEEN: Map<Micro, Double> = mapOf(
            A to 2600.0, B6 to 10.7, B9 to 800.0 / FOLIC, E to 260.0, ZINC to 22.0, IRON to 35.0,
        )
        private val OVER_65: Map<Micro, Pair<Double, Double>> = mapOf(D to (20.0 to 20.0), CALCIUM to (1200.0 to 1200.0))

        val byCode: Map<String, Micro> = entries.associateBy { it.code }

        /** Число без лишних знаков: 1234, 62, 1,8, 0,04. */
        fun amount(v: Double): String = when {
            v <= 0 -> "0"
            v >= 10 -> "${Math.round(v)}"
            v >= 1 -> trim(v, 10)
            v >= 0.01 -> trim(v, 100)
            else -> t("меньше 0,01")
        }

        private fun trim(v: Double, by: Int): String {
            val r = Math.round(v * by) / by.toDouble()
            return if (r % 1.0 == 0.0) "${r.toLong()}" else "$r".replace('.', I18n.comma)
        }
    }
}

/**
 * Витамины продукта одной строкой, на 100 г: «a=42 b1=0.038 …». Так они лежат в базе: столбец один, а список можно
 * дополнять. Чего в строке нет, того мы не знаем; ноль записан явно.
 */
object MicroText {
    fun read(text: String): Map<Micro, Double> {
        if (text.isBlank()) return emptyMap()
        val out = LinkedHashMap<Micro, Double>()
        text.split(' ').forEach { part ->
            val micro = Micro.byCode[part.substringBefore('=')] ?: return@forEach
            val v = part.substringAfter('=', "").toDoubleOrNull() ?: return@forEach
            if (v.isFinite() && v >= 0) out[micro] = v
        }
        return out
    }

    fun write(values: Map<Micro, Double>): String =
        Micro.entries.mapNotNull { m -> values[m]?.let { "${m.code}=${number(it)}" } }.joinToString(" ")

    private fun number(v: Double): String {
        val r = Math.round(v * 1000) / 1000.0
        return if (r % 1.0 == 0.0) "${r.toLong()}" else "$r"
    }
}

/** Состав всех продуктов: по нему записи дневника превращаются в витамины. Считается при показе, поэтому старые записи тоже участвуют. */
class MicroBook(foods: List<FoodMicros>) {
    private val food = foods.associateBy { it.id }
    private val read = HashMap<Long, Map<Micro, Double>>()
    private val milk = foods.firstOrNull { it.seedKey == MILK }

    private fun per100(f: FoodMicros): Map<Micro, Double> = read.getOrPut(f.id) { MicroText.read(f.micros) }

    /** Сколько чего в записи. Пустой ответ — в ней ничего нет или состав неизвестен, см. [unknown]. */
    fun of(e: MealEntryEntity): Map<Micro, Double> {
        val f = e.foodId?.let(food::get)
        if (f != null) return per100(f).mapValues { it.value * e.grams / 100 }
        val s = Supplement.byName(e.supplement) ?: return emptyMap()
        val parts = SupplementCalc.parts(s, e.ruName, e.grams) ?: return emptyMap()
        if (parts.liquid == Liquid.MILK && milk != null) return per100(milk).mapValues { it.value * parts.ml / 100 }
        return s.micros(parts.powder * parts.strength.toDouble())
    }

    /** Известно ли, сколько [m] в записанной еде. */
    fun knows(e: MealEntryEntity, m: Micro): Boolean = e.foodId?.let(food::get)?.let { m in per100(it) } ?: false

    /** Какая это капсула. Свой продукт («Магний B6») узнаём по названию: до версии 1.5 вид у него не записывался. */
    fun capsule(e: MealEntryEntity): Supplement? =
        (Supplement.byName(e.supplement) ?: if (e.mealType == "SUPPLEMENTS") Supplement.detect(e.ruName) else null)?.takeIf { it.isCapsule }

    /** Записанные капсулы, у которых не указали дозу: что они дали, не посчитать. У своего продукта её взять негде. */
    fun withoutDose(e: MealEntryEntity): Set<Micro> {
        val s = capsule(e) ?: return emptySet()
        val gives = s.micros(s.strengthDefault.toDouble()).keys
        e.foodId?.let(food::get)?.let { return gives - per100(it).keys }
        val strength = SupplementCalc.parts(s, e.ruName, e.grams)?.strength ?: 0
        return if (strength > 0) emptySet() else gives
    }

    /**
     * Продукт записан, а его состава у нас нет. Спортпит не в счёт: его состав зависит от марки, и строка «неизвестно»
     * висела бы у всех, кто пьёт протеин. Вода и напитки без калорий тоже: дописывать там нечего.
     */
    fun unknown(entries: List<MealEntryEntity>): List<FoodMicros> = entries
        .filter { it.supplement.isEmpty() && it.kcal >= 5 }
        .mapNotNull { e -> e.foodId?.let(food::get) }
        .filter { it.micros.isBlank() && it.ruCategory != SPORT }
        .distinctBy { it.id }

    companion object {
        private const val MILK = "milk_25"
        const val SPORT = "Спортивное питание"
    }
}

/**
 * Один нутриент за день против нормы.
 *
 * @param sure состав известен почти у всей еды. Иначе [have] — это «не меньше», и говорить «мало» нельзя.
 */
data class MicroLine(val micro: Micro, val have: Double, val norm: Double, val sure: Boolean = true) {
    val share: Double get() = if (norm > 0) have / norm else 0.0
    val enough: Boolean get() = share >= Nutrients.ENOUGH
}

/**
 * @param low чего мало: сначала главное ([Micro.main]), самое недостающее сверху
 * @param unclear нормы не видно, но и данных о еде мало
 * @param enough остальное, в обычном порядке
 */
data class MicroDay(val low: List<MicroLine>, val unclear: List<MicroLine>, val enough: List<MicroLine>)

/**
 * @param on дни, в которые этот нутриент известен почти у всей еды: по ним и среднее
 * @param reached в скольких из них норма набрана
 */
data class MicroMonthLine(val micro: Micro, val average: Double, val norm: Double, val reached: Int, val on: Set<Long>) {
    val days: Int get() = on.size
    val share: Double get() = if (norm > 0) average / norm else 0.0
}

/** @param unclear о чём судить нельзя: в эти дни ели то, чьего состава мы не знаем */
data class MicroMonth(
    val days: Set<Long>,
    val low: List<MicroMonthLine>,
    val varied: List<MicroMonthLine>,
    val enough: List<MicroMonthLine>,
    val unclear: List<Micro>,
)

object Nutrients {
    /** От какой доли нормы считаем, что хватает: нормы даны с запасом, чтобы их хватило почти каждому. */
    const val ENOUGH = 0.8

    /** У какой доли калорий должен быть известен состав, чтобы говорить «мало». */
    private const val COVERED = 0.8

    /** Норма почти каждый день: реже — «бывает по-разному». */
    private const val STEADY = 0.7

    fun total(entries: List<MealEntryEntity>, book: MicroBook): Map<Micro, Double> {
        val sum = HashMap<Micro, Double>()
        entries.forEach { e -> book.of(e).forEach { (m, v) -> sum[m] = (sum[m] ?: 0.0) + v } }
        return sum
    }

    /** Доля калорий дня, для которой [m] известен. Добавки не в счёт: о капсулах без дозы — отдельно. */
    private fun covered(entries: List<MealEntryEntity>, known: (MealEntryEntity) -> Boolean): Double {
        val food = entries.filter { it.supplement.isEmpty() }
        val all = food.sumOf { it.kcal }
        return if (all <= 0) 1.0 else food.filter(known).sumOf { it.kcal } / all
    }

    private fun sure(entries: List<MealEntryEntity>, book: MicroBook, m: Micro): Boolean =
        entries.none { m in book.withoutDose(it) } && covered(entries) { book.knows(it, m) } >= COVERED

    /** Для скольких процентов еды, по калориям, известны все [micros]. */
    fun coverage(entries: List<MealEntryEntity>, book: MicroBook, micros: List<Micro>): Int =
        (covered(entries) { e -> micros.all { book.knows(e, it) } } * 100).toInt()

    fun day(entries: List<MealEntryEntity>, book: MicroBook, p: UserProfile): MicroDay {
        val sum = total(entries, book)
        val (enough, rest) = Micro.entries.map { MicroLine(it, sum[it] ?: 0.0, it.norm(p), sure(entries, book, it)) }.partition { it.enough }
        val (low, unclear) = rest.partition { it.sure }
        return MicroDay(low.sortedWith(compareBy({ !it.micro.main }, { it.share })), unclear, enough)
    }

    /**
     * Среднее по дням, в которые записывали еду: день с одной капсулой омеги — это «еду не записал», а не «не ел».
     * Сегодняшний день ещё идёт и считается, только если других нет.
     *
     * @return null — в этом месяце еду не записывали
     */
    fun month(entries: List<MealEntryEntity>, book: MicroBook, p: UserProfile, today: Long): MicroMonth? {
        val byDay = entries.groupBy { it.epochDay }.filterValues { day -> day.any(::isMeal) }
        val days = byDay.filterKeys { it != today }.ifEmpty { byDay }
        if (days.isEmpty()) return null
        val sums = days.mapValues { total(it.value, book) }
        val unclear = ArrayList<Micro>()
        val lines = Micro.entries.mapNotNull { m ->
            val norm = m.norm(p)
            // День, где состава половины еды мы не знаем, занизил бы среднее. Но если норма видна и так — он годится.
            val got = sums.mapValues { it.value[m] ?: 0.0 }.filter { (day, v) -> v >= norm * ENOUGH || sure(days.getValue(day), book, m) }
            // По одному-двум хорошим дням из многих неизвестных судить нельзя.
            if (got.size * 2 < days.size) {
                unclear += m
                return@mapNotNull null
            }
            MicroMonthLine(m, got.values.average(), norm, got.values.count { it >= norm * ENOUGH }, got.keys)
        }
        val low = lines.filter { it.share < ENOUGH }.sortedWith(compareBy({ !it.micro.main }, { it.share }))
        val (enough, varied) = (lines - low.toSet()).partition { it.reached >= it.days * STEADY }
        return MicroMonth(days.keys, low, varied.sortedBy { it.reached.toDouble() / it.days }, enough, unclear)
    }

    /** Еда, а не вода и не капсула: без неё «мало» означало бы только «не записали». */
    fun isMeal(e: MealEntryEntity): Boolean = e.mealType != "SUPPLEMENTS" && !(e.waterMl > 0 && e.kcal < 10) && e.kcal >= 1

    /**
     * Чего вместе с капсулами вышло больше верхнего уровня. О еде без капсул молчим: уровень задан для ежедневного
     * приёма, и один день ничего не решает.
     */
    fun tooMuch(entries: List<MealEntryEntity>, book: MicroBook, p: UserProfile): List<Pair<Micro, Double>> {
        val pills = total(entries.filter { it.foodId == null && Supplement.byName(it.supplement)?.isCapsule == true }, book)
        val all = total(entries, book)
        return pills.keys.sorted().mapNotNull { m ->
            val v = (if (m.addedOnly) pills[m] else all[m]) ?: 0.0
            val limit = m.limit(p)
            if (limit != null && v > limit * 1.001) m to v else null
        }
    }

    /** «A, B1, B2, кальций, железо» с большой буквы. */
    fun names(list: List<Micro>): String {
        val vitamins = list.filter { it.isVitamin }
        val rest = list.filter { !it.isVitamin }.map { it.short }
        val head = when (vitamins.size) {
            0 -> null
            1 -> t("витамин {0}", vitamins[0].short)
            else -> t("витамины {0}", vitamins.joinToString(", ") { it.short })
        }
        return (listOfNotNull(head) + rest).joinToString(", ").cap()
    }
}

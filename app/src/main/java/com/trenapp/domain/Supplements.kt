package com.trenapp.domain

import com.trenapp.i18n.I18n
import com.trenapp.i18n.Lang
import com.trenapp.i18n.k
import com.trenapp.i18n.low
import com.trenapp.i18n.plural
import com.trenapp.i18n.ruForm
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** Чем разводят порошок. Значения на 100 мл; [water] — доля воды, которая идёт в норму воды. */
enum class Liquid(private val ruTitle: String, internal val ruInName: String, val kcal: Double, val protein: Double, val fat: Double, val carbs: Double, val water: Double) {
    WATER(k("Вода"), k("на воде"), 0.0, 0.0, 0.0, 0.0, 1.0),
    MILK(k("Молоко 2,5%"), k("на молоке"), 52.0, 2.8, 2.5, 4.7, 0.89),
    ;

    val title: String get() = tr(ruTitle)
}

/**
 * Добавка для быстрой записи. Порошок задан на 100 г, готовый напиток ([powderDefault] = 0)
 * на 100 мл. У капсул ([capsuleG] > 0) «порошок» означает число капсул, а пищевая
 * ценность задана на 100 г капсул.
 * Имена элементов хранятся в базе (столбец supplement): не переименовывать.
 */
enum class Supplement(
    /** Название по-русски: с него начинается запись в дневнике. */
    internal val ruTitle: String,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val powderDefault: Int,
    val powderStep: Int,
    val powderMax: Int,
    val liquidDefault: Int,
    val liquids: List<Liquid>,
    /** Доля воды в готовом напитке; для порошков не используется. */
    val drinkWater: Double = 0.0,
    /** Вес одной капсулы, г. 0 — не капсулы. */
    val capsuleG: Double = 0.0,
    /** Сколько действующего вещества в капсуле: с этого начинается выбор. 0 — не указываем. */
    val strengthDefault: Int = 0,
    val strengthStep: Int = 1,
    val strengthMax: Int = 0,
    internal val ruStrengthUnit: String = k("мг"),
    /** Чего именно: на упаковке рядом стоит и вес соли, и вес масла. */
    private val ruStrengthOf: String = "",
    val tablet: Boolean = false,
) {
    PROTEIN(k("Протеин"), 375.0, 75.0, 5.0, 8.0, 30, 5, 120, 250, listOf(Liquid.WATER, Liquid.MILK)),
    GAINER(k("Гейнер"), 380.0, 20.0, 3.2, 70.0, 100, 10, 300, 300, listOf(Liquid.WATER, Liquid.MILK)),
    CREATINE(k("Креатин"), 0.0, 0.0, 0.0, 0.0, 5, 1, 20, 250, listOf(Liquid.WATER)),
    BCAA("BCAA", 410.0, 90.0, 0.0, 8.0, 10, 1, 30, 400, listOf(Liquid.WATER)),
    PREWORKOUT(k("Предтреник"), 93.0, 0.0, 0.0, 25.0, 10, 1, 30, 300, listOf(Liquid.WATER)),
    ISOTONIC(k("Изотоник"), 24.0, 0.0, 0.0, 6.0, 0, 0, 0, 500, emptyList(), drinkWater = 0.94),
    OMEGA3(
        k("Омега-3"), 900.0, 0.0, 100.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 1.0,
        strengthDefault = 300, strengthStep = 50, strengthMax = 2000, ruStrengthOf = k("EPA и DHA вместе"),
    ),
    VITAMIN_D(
        k("Витамин D"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 0.3,
        strengthDefault = 1000, strengthStep = 500, strengthMax = 50_000, ruStrengthUnit = k("МЕ"),
    ),
    MULTIVITAMIN(
        k("Мультивитамины"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 1.0, tablet = true,
        strengthDefault = 100, strengthStep = 10, strengthMax = 500, ruStrengthUnit = k("% нормы"), ruStrengthOf = k("в среднем по витаминам"),
    ),
    MAGNESIUM(
        k("Магний"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 1.0, tablet = true,
        strengthDefault = 100, strengthStep = 50, strengthMax = 1000, ruStrengthOf = k("самого магния, а не цитрата"),
    ),
    ZINC(
        k("Цинк"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 0.5, tablet = true,
        strengthDefault = 10, strengthStep = 5, strengthMax = 100, ruStrengthOf = k("самого цинка, а не соли"),
    ),
    IRON(
        k("Железо"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 0.5, tablet = true,
        strengthDefault = 14, strengthStep = 1, strengthMax = 200, ruStrengthOf = k("самого железа, а не соли"),
    ),
    CALCIUM(
        k("Кальций"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 1.0, tablet = true,
        strengthDefault = 500, strengthStep = 100, strengthMax = 2000, ruStrengthOf = k("самого кальция, а не карбоната"),
    ),
    VITAMIN_C(
        k("Витамин C"), 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 1.0, tablet = true,
        strengthDefault = 100, strengthStep = 100, strengthMax = 3000,
    ),
    ;

    val title: String get() = tr(ruTitle)
    val strengthUnit: String get() = tr(ruStrengthUnit)

    /** «300 мг», «100 % нормы»: место знака процента зависит от языка. */
    fun dose(n: Int): String = if (this == MULTIVITAMIN) t("{0} % нормы", n) else "$n $strengthUnit"
    val strengthOf: String get() = tr(ruStrengthOf)
    val isReadyDrink: Boolean get() = powderDefault == 0
    /** «капсулы» или «таблетки» после числа, на языке приложения. */
    fun pieces(n: Int): String = if (tablet) plural(n, "таблетка", "таблетки", "таблеток") else plural(n, "капсула", "капсулы", "капсул")

    val isCapsule: Boolean get() = capsuleG > 0
    val strengthRange: IntRange get() = 0..strengthMax

    /** Сколько чего даёт приём, если действующего вещества в нём всего [amount] своих единиц. */
    fun micros(amount: Double): Map<Micro, Double> = if (amount <= 0) emptyMap() else when (this) {
        OMEGA3 -> mapOf(Micro.OMEGA3 to amount)
        VITAMIN_D -> mapOf(Micro.D to amount / Micro.IU_PER_MCG)
        MAGNESIUM -> mapOf(Micro.MAGNESIUM to amount)
        ZINC -> mapOf(Micro.ZINC to amount)
        IRON -> mapOf(Micro.IRON to amount)
        CALCIUM -> mapOf(Micro.CALCIUM to amount)
        VITAMIN_C -> mapOf(Micro.C to amount)
        // Минералов в таблетке почти нет, их записывают отдельно.
        MULTIVITAMIN -> Micro.ON_LABEL.mapValues { it.value * amount / 100 }
        else -> emptyMap()
    }

    /** Сколько порошка или капсул можно записать за раз: число вписывают и сами, не только шагами. */
    val powderRange: IntRange get() = 1..powderMax

    /** Сколько жидкости, мл. Креатин можно выпить и без воды. */
    val liquidRange: IntRange get() = (if (isReadyDrink) 1 else 0)..LIQUID_MAX

    companion object {
        const val LIQUID_STEP = 50
        const val LIQUID_MAX = 3000

        /** Вокруг тренировки. Имён в этом списке много, поэтому остальное живёт на странице «Нутриенты». */
        val SPORT = listOf(PROTEIN, GAINER, CREATINE, BCAA, PREWORKOUT, ISOTONIC, OMEGA3, VITAMIN_D)
        val VITAMINS = listOf(MULTIVITAMIN, MAGNESIUM, ZINC, IRON, CALCIUM, VITAMIN_C)

        val QUICK_VOLUMES = listOf(200, 250, 300, 330, 400, 500)

        /** Готовые позиции спортпита из базы продуктов. Батончик — это еда, не добавка. */
        private val SEED_KEYS = mapOf(
            "whey" to PROTEIN,
            "whey_water" to PROTEIN,
            "whey_milk" to PROTEIN,
            "gainer_water" to GAINER,
            "creatine" to CREATINE,
            "bcaa" to BCAA,
            "preworkout" to PREWORKOUT,
            "isotonic" to ISOTONIC,
        )

        fun forSeedKey(key: String?): Supplement? = key?.let { SEED_KEYS[it] }

        /**
         * Узнаёт добавку по названию своего продукта: «Креатин моногидрат» — креатин.
         * Название должно начинаться с имени добавки целым словом.
         */
        fun detect(name: String): Supplement? {
            val n = com.trenapp.data.repo.searchKey(name.trim())
            return entries.firstOrNull { s ->
                aliases.getValue(s).any { a -> n == a || (n.startsWith(a) && !n[a.length].isLetterOrDigit()) }
            }
        }

        private val aliases: Map<Supplement, List<String>> by lazy {
            entries.associateWith { listOf(it.title.low().replace('ё', 'е')) } +
                mapOf(
                    OMEGA3 to listOf("омега-3", "омега 3", "омега3", "рыбий жир", "omega-3", "omega 3", "omega3", "fish oil", "balik yagi"),
                    VITAMIN_D to listOf("витамин d", "витамин д", "витамин d3", "витамин д3", "vitamin d", "vitamin d3", "d vitamini", "d3 vitamini"),
                    VITAMIN_C to listOf("витамин c", "витамин с", "аскорбиновая кислота", "аскорбинка", "vitamin c", "ascorbic acid", "c vitamini"),
                    MULTIVITAMIN to listOf("мультивитамины", "мультивитамин", "поливитамины", "multivitamin", "multivitamins"),
                    PREWORKOUT to listOf("предтреник", "предтренировочный", "preworkout", "pre-workout"),
                    BCAA to listOf("bcaa", "аминокислоты bcaa"),
                    PROTEIN to listOf("протеин", "protein powder", "whey protein", "whey", "protein tozu"),
                    GAINER to listOf("гейнер", "gainer", "mass gainer"),
                    CREATINE to listOf("креатин", "creatine", "kreatin"),
                    ISOTONIC to listOf("изотоник", "isotonic", "sports drink", "izotonik"),
                    MAGNESIUM to listOf("магний", "magnesium", "magnezyum"),
                    ZINC to listOf("цинк", "zinc", "cinko"),
                    IRON to listOf("железо", "iron", "demir"),
                    CALCIUM to listOf("кальций", "calcium", "kalsiyum"),
                )
        }

        fun byName(name: String): Supplement? = entries.firstOrNull { it.name == name }
    }
}

data class SupplementDose(
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val waterMl: Double,
)

/** Из чего собрана порция: граммы порошка или число капсул, чем развели и сколько миллилитров. */
data class DoseParts(
    val powder: Int,
    val liquid: Liquid?,
    val ml: Int,
    /** Сколько действующего вещества в одной капсуле; 0 — не указали. */
    val strength: Int = 0,
)

object SupplementCalc {
    private val capsuleName = Regex("^, (\\d+) (?:капсул|таблет)\\S*(?:(?:,| по) (\\d+) (?:мг|МЕ|% нормы))?(?:, вода (\\d+) мл)?$")
    private val drinkName = Regex("^ (\\d+) мл$")
    private val powderName = Regex("^ (\\d+) г(?: (на \\S+) (\\d+) мл)?$")

    /**
     * Порция по названию записи, которое собрал [dose]. null — запись сделана не так: это продукт из базы
     * или у неё уже меняли общий вес [grams].
     */
    fun parts(s: Supplement, name: String, grams: Double): DoseParts? {
        if (!name.startsWith(s.ruTitle)) return null
        val rest = name.removePrefix(s.ruTitle)
        val parts = when {
            s.isCapsule -> capsuleName.find(rest)?.groupValues?.let {
                DoseParts(it[1].toIntOrNull() ?: 0, Liquid.WATER, it[3].toIntOrNull() ?: 0, it[2].toIntOrNull() ?: 0)
            }
            s.isReadyDrink -> drinkName.find(rest)?.groupValues?.let { DoseParts(0, null, it[1].toIntOrNull() ?: 0) }
            else -> powderName.find(rest)?.groupValues?.let { g ->
                DoseParts(g[1].toIntOrNull() ?: 0, s.liquids.firstOrNull { it.ruInName == g[2] } ?: s.liquids.first(), g[3].toIntOrNull() ?: 0)
            }
        } ?: return null
        val again = dose(s, parts.powder, parts.liquid, parts.ml, parts.strength)
        return parts.takeIf { again.name == name && kotlin.math.abs(again.grams - grams) < 0.6 }
    }

    /**
     * Название записи на языке приложения. В базе оно русское: по нему читается доза, и оно одинаково у всех телефонов
     * одного аккаунта.
     * @param supplement имя добавки из столбца supplement; пусто — обычный продукт
     */
    fun shown(supplement: String, ruName: String, grams: Double): String {
        if (I18n.lang == Lang.RU) return ruName
        val s = Supplement.byName(supplement) ?: return tr(ruName)
        val p = parts(s, ruName, grams) ?: return tr(ruName)
        val water = if (p.ml > 0) t(", вода {0} мл", p.ml) else ""
        if (s.isCapsule) {
            val strength = when {
                p.strength <= 0 -> ""
                p.powder == 1 -> ", " + s.dose(p.strength)
                else -> t(" по {0}", s.dose(p.strength))
            }
            return "${s.title}, ${p.powder} ${s.pieces(p.powder)}$strength$water"
        }
        if (s.isReadyDrink) return t("{0} {1} мл", s.title, p.ml)
        val base = t("{0} {1} г", s.title, p.powder)
        return if (p.ml > 0) base + if (p.liquid == Liquid.MILK) t(" на молоке, {0} мл", p.ml) else t(" на воде, {0} мл", p.ml) else base
    }

    /**
     * Порция из порошка и жидкости. Миллилитр жидкости считаем за грамм:
     * для воды и молока разница меньше 3%.
     *
     * @param strength сколько действующего вещества в капсуле. Отдельного столбца у него нет: доза стоит в названии
     *   («Витамин D, 1 капсула, 2000 МЕ») и оттуда же читается обратно, см. [parts]
     */
    fun dose(s: Supplement, powderG: Int, liquid: Liquid?, liquidMl: Int, strength: Int = 0): SupplementDose {
        if (s.isCapsule) {
            val g = powderG * s.capsuleG
            val k = g / 100.0
            val l = liquid ?: Liquid.WATER
            val lk = liquidMl / 100.0
            return SupplementDose(
                name = buildString {
                    val word = if (s.tablet) ruForm(powderG, "таблетка", "таблетки", "таблеток") else ruForm(powderG, "капсула", "капсулы", "капсул")
                    append("${s.ruTitle}, $powderG $word")
                    if (strength > 0) append("${if (powderG == 1) "," else " по"} $strength ${s.ruStrengthUnit}")
                    if (liquidMl > 0) append(", вода $liquidMl мл")
                },
                grams = g + liquidMl,
                kcal = s.kcal * k + l.kcal * lk,
                protein = s.protein * k + l.protein * lk,
                fat = s.fat * k + l.fat * lk,
                carbs = s.carbs * k + l.carbs * lk,
                waterMl = l.water * liquidMl,
            )
        }
        if (s.isReadyDrink) {
            val k = liquidMl / 100.0
            return SupplementDose(
                name = "${s.ruTitle} $liquidMl мл",
                grams = liquidMl.toDouble(),
                kcal = s.kcal * k,
                protein = s.protein * k,
                fat = s.fat * k,
                carbs = s.carbs * k,
                waterMl = s.drinkWater * liquidMl,
            )
        }
        val pk = powderG / 100.0
        val l = liquid ?: s.liquids.first()
        val lk = liquidMl / 100.0
        val name = buildString {
            append("${s.ruTitle} $powderG г")
            if (liquidMl > 0) append(" ${l.ruInName} $liquidMl мл")
        }
        return SupplementDose(
            name = name,
            grams = (powderG + liquidMl).toDouble(),
            kcal = s.kcal * pk + l.kcal * lk,
            protein = s.protein * pk + l.protein * lk,
            fat = s.fat * pk + l.fat * lk,
            carbs = s.carbs * pk + l.carbs * lk,
            waterMl = l.water * liquidMl,
        )
    }

    /** «120 ккал, белок 24 г, +250 мл к воде». */
    // Как в дневнике: там числа хранятся до десятых, и без этого порция и запись расходились бы на единицу.
    fun summary(d: SupplementDose): String = summary(tenth(d.kcal), tenth(d.protein), tenth(d.waterMl))

    private fun tenth(v: Double): Double = (v * 10).roundToInt() / 10.0

    fun summary(kcal: Double, protein: Double, waterMl: Double): String = buildList {
        add(t("{0} ккал", kcal.roundToInt()))
        if (protein >= 1) add(t("белок {0} г", protein.roundToInt()))
        if (waterMl >= 1) add(t("+{0} мл к воде", waterMl.roundToInt()))
    }.joinToString(", ")
}

/** Когда приняли добавку относительно тренировки. Имена хранятся в базе (столбец timing). */
enum class IntakeTiming(private val ruTitle: String, private val ruLabel: String) {
    BEFORE(k("до тренировки"), k("До тренировки")),
    DURING(k("во время тренировки"), k("Во время")),
    AFTER(k("после тренировки"), k("После тренировки")),
    NONE(k("без тренировки"), k("Без тренировки")),
    ;

    val title: String get() = tr(ruTitle)
    val label: String get() = tr(ruLabel)
}

/** Тренировка как отрезок времени, мс. [end] = null — тренировка ещё идёт. */
data class SessionSpan(val start: Long, val end: Long?)

/**
 * Связь приёма с тренировкой. Если время приёма выбрали явно, берём его. Иначе считаем
 * по времени записи: во время тренировки, за [WINDOW_MS] до начала или в течение
 * [WINDOW_MS] после конца. Так креатин, отмеченный дома за час до зала, сам станет
 * «до тренировки», когда тренировка начнётся.
 */
object IntakeLink {
    const val WINDOW_MS = 3 * 60 * 60 * 1000L

    /**
     * Незавершённую тренировку считаем идущей не дольше 5 часов: если её забыли
     * завершить, завтрашний креатин не должен стать «во время тренировки».
     */
    const val MAX_OPEN_MS = 5 * 60 * 60 * 1000L

    /** Явно выбранное время приёма; null — не выбирали. */
    fun explicit(stored: String): IntakeTiming? = IntakeTiming.entries.firstOrNull { it.name == stored }

    fun byTime(at: Long, sessions: List<SessionSpan>): IntakeTiming {
        var best = IntakeTiming.NONE
        var bestGap = Long.MAX_VALUE
        for (s in sessions) {
            val end = s.end ?: (s.start + MAX_OPEN_MS)
            if (at >= s.start && at <= end) return IntakeTiming.DURING
            val gap = if (at < s.start) s.start - at else at - end
            if (gap <= WINDOW_MS && gap < bestGap) {
                bestGap = gap
                best = if (at < s.start) IntakeTiming.BEFORE else IntakeTiming.AFTER
            }
        }
        return best
    }

    /**
     * @param epochDay день, в который запись попала в дневник
     * @param at когда сделали запись. Если запись сделана в другой день (например, вчерашний
     *   приём отметили сегодня), по времени её не связываем.
     */
    fun resolve(stored: String, at: Long, epochDay: Long, sessions: List<SessionSpan>, zone: ZoneId): IntakeTiming {
        explicit(stored)?.let { return it }
        val sameDay = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay() == epochDay
        return if (sameDay) byTime(at, sessions) else IntakeTiming.NONE
    }

    /**
     * Относится ли приём к этой тренировке. Приём, отмеченный в другой день (забытый,
     * дописанный позже), относится к тренировкам своего дня, если время выбрано явно.
     * Иначе «до» должно быть записано до конца тренировки, «после» — после её начала,
     * а остальное определяется по времени.
     */
    fun belongsTo(stored: String, at: Long, epochDay: Long, session: SessionSpan, sessionDay: Long, zone: ZoneId): Boolean {
        val explicit = explicit(stored)
        val sameDay = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay() == epochDay
        if (!sameDay) return explicit != null && explicit != IntakeTiming.NONE && epochDay == sessionDay
        val end = session.end ?: (session.start + MAX_OPEN_MS)
        return when (explicit) {
            IntakeTiming.NONE -> false
            IntakeTiming.BEFORE -> at >= session.start - WINDOW_MS && at <= end
            IntakeTiming.AFTER -> at >= session.start && at <= end + WINDOW_MS
            IntakeTiming.DURING -> at >= session.start - WINDOW_MS && at <= end + WINDOW_MS
            null -> byTime(at, listOf(session)) != IntakeTiming.NONE
        }
    }

    /**
     * Приём отмечают после тренировки. «До тренировки», записанное в десять вечера, по времени записи к ней уже
     * не отнести, поэтому ставим время самой тренировки. У давней тренировки запись идёт в её день и находится по нему.
     * @return день и момент записи; null — записать обычным образом
     */
    fun placeAfter(timing: IntakeTiming?, session: SessionSpan, sessionDay: Long, today: Long, now: Long, zone: ZoneId): Pair<Long, Long>? {
        val end = session.end ?: return null
        val recent = now <= end + WINDOW_MS
        if (!recent && sessionDay != today) return null
        return when (timing) {
            IntakeTiming.BEFORE -> sessionDay to session.start
            IntakeTiming.DURING, IntakeTiming.AFTER -> if (recent) null else Instant.ofEpochMilli(end).atZone(zone).toLocalDate().toEpochDay() to end
            else -> null
        }
    }

    /**
     * У записанного приёма поменяли «до» или «после»: если по времени записи он к этой тренировке уже не относится,
     * возвращает момент, с которым останется при ней. null — двигать не нужно или некуда.
     */
    fun fit(timing: IntakeTiming, at: Long, epochDay: Long, session: SessionSpan, sessionDay: Long, zone: ZoneId): Long? {
        if (timing == IntakeTiming.NONE || belongsTo(timing.name, at, epochDay, session, sessionDay, zone)) return null
        val moment = if (timing == IntakeTiming.BEFORE) session.start else session.end
        return moment?.takeIf { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() == epochDay }
    }

    /** Время приёма, которое предложить по умолчанию, если отмечают сейчас. */
    fun suggest(now: Long, sessions: List<SessionSpan>): IntakeTiming = when (byTime(now, sessions)) {
        IntakeTiming.DURING -> IntakeTiming.DURING
        IntakeTiming.AFTER -> IntakeTiming.AFTER
        // Тренировки, которые начнутся позже, ещё нет в базе: «до» здесь не угадать.
        else -> IntakeTiming.NONE
    }
}

/** Сколько дней подряд был приём, считая от сегодня. Если сегодня ещё не принимали, считаем от вчера. */
fun intakeStreak(days: Set<Long>, today: Long): Int {
    var d = if (today in days) today else today - 1
    var n = 0
    while (d in days) {
        n++
        d--
    }
    return n
}

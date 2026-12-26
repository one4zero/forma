package com.trenapp.domain

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/** Чем разводят порошок. Значения на 100 мл; [water] — доля воды, которая идёт в норму воды. */
enum class Liquid(val title: String, val inName: String, val kcal: Double, val protein: Double, val fat: Double, val carbs: Double, val water: Double) {
    WATER("Вода", "на воде", 0.0, 0.0, 0.0, 0.0, 1.0),
    MILK("Молоко 2,5%", "на молоке", 52.0, 2.8, 2.5, 4.7, 0.89),
}

/**
 * Добавка для быстрой записи. Порошок задан на 100 г, готовый напиток ([powderDefault] = 0)
 * на 100 мл. У капсул ([capsuleG] > 0) «порошок» означает число капсул, а пищевая
 * ценность задана на 100 г капсул.
 * Имена элементов хранятся в базе (столбец supplement): не переименовывать.
 */
enum class Supplement(
    val title: String,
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
) {
    PROTEIN("Протеин", 375.0, 75.0, 5.0, 8.0, 30, 5, 120, 250, listOf(Liquid.WATER, Liquid.MILK)),
    GAINER("Гейнер", 380.0, 20.0, 3.2, 70.0, 100, 10, 300, 300, listOf(Liquid.WATER, Liquid.MILK)),
    CREATINE("Креатин", 0.0, 0.0, 0.0, 0.0, 5, 1, 20, 250, listOf(Liquid.WATER)),
    BCAA("BCAA", 410.0, 90.0, 0.0, 8.0, 10, 1, 30, 400, listOf(Liquid.WATER)),
    PREWORKOUT("Предтреник", 93.0, 0.0, 0.0, 25.0, 10, 1, 30, 300, listOf(Liquid.WATER)),
    ISOTONIC("Изотоник", 24.0, 0.0, 0.0, 6.0, 0, 0, 0, 500, emptyList(), drinkWater = 0.94),
    OMEGA3("Омега-3", 900.0, 0.0, 100.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 1.0),
    VITAMIN_D("Витамин D", 0.0, 0.0, 0.0, 0.0, 1, 1, 10, 0, listOf(Liquid.WATER), capsuleG = 0.3),
    ;

    val isReadyDrink: Boolean get() = powderDefault == 0
    val isCapsule: Boolean get() = capsuleG > 0

    /** Сколько порошка или капсул можно записать за раз: число вписывают и сами, не только шагами. */
    val powderRange: IntRange get() = 1..powderMax

    /** Сколько жидкости, мл. Креатин можно выпить и без воды. */
    val liquidRange: IntRange get() = (if (isReadyDrink) 1 else 0)..LIQUID_MAX

    companion object {
        const val LIQUID_STEP = 50
        const val LIQUID_MAX = 3000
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
            val n = name.trim().lowercase().replace('ё', 'е')
            val aliases = entries.associateWith { listOf(it.title.lowercase().replace('ё', 'е')) } +
                mapOf(
                    OMEGA3 to listOf("омега-3", "омега 3", "омега3", "рыбий жир"),
                    VITAMIN_D to listOf("витамин d", "витамин д", "витамин d3", "витамин д3"),
                    PREWORKOUT to listOf("предтреник", "предтренировочный"),
                    BCAA to listOf("bcaa", "аминокислоты bcaa"),
                )
            return entries.firstOrNull { s ->
                aliases.getValue(s).any { a -> n == a || (n.startsWith(a) && !n[a.length].isLetterOrDigit()) }
            }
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
data class DoseParts(val powder: Int, val liquid: Liquid?, val ml: Int)

object SupplementCalc {
    private val capsuleName = Regex("^, (\\d+) капсул\\S*(?:, вода (\\d+) мл)?$")
    private val drinkName = Regex("^ (\\d+) мл$")
    private val powderName = Regex("^ (\\d+) г(?: (на \\S+) (\\d+) мл)?$")

    /**
     * Порция по названию записи, которое собрал [dose]. null — запись сделана не так: это продукт из базы
     * или у неё уже меняли общий вес [grams].
     */
    fun parts(s: Supplement, name: String, grams: Double): DoseParts? {
        if (!name.startsWith(s.title)) return null
        val rest = name.removePrefix(s.title)
        val parts = when {
            s.isCapsule -> capsuleName.find(rest)?.groupValues?.let { DoseParts(it[1].toIntOrNull() ?: 0, Liquid.WATER, it[2].toIntOrNull() ?: 0) }
            s.isReadyDrink -> drinkName.find(rest)?.groupValues?.let { DoseParts(0, null, it[1].toIntOrNull() ?: 0) }
            else -> powderName.find(rest)?.groupValues?.let { g ->
                DoseParts(g[1].toIntOrNull() ?: 0, s.liquids.firstOrNull { it.inName == g[2] } ?: s.liquids.first(), g[3].toIntOrNull() ?: 0)
            }
        } ?: return null
        val again = dose(s, parts.powder, parts.liquid, parts.ml)
        return parts.takeIf { again.name == name && kotlin.math.abs(again.grams - grams) < 0.6 }
    }

    /**
     * Порция из порошка и жидкости. Миллилитр жидкости считаем за грамм:
     * для воды и молока разница меньше 3%.
     */
    fun dose(s: Supplement, powderG: Int, liquid: Liquid?, liquidMl: Int): SupplementDose {
        if (s.isCapsule) {
            val g = powderG * s.capsuleG
            val k = g / 100.0
            val l = liquid ?: Liquid.WATER
            val lk = liquidMl / 100.0
            return SupplementDose(
                name = buildString {
                    append("${s.title}, $powderG ${ruPlural(powderG, "капсула", "капсулы", "капсул")}")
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
                name = "${s.title} $liquidMl мл",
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
            append("${s.title} $powderG г")
            if (liquidMl > 0) append(" ${l.inName} $liquidMl мл")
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
        add("${kcal.roundToInt()} ккал")
        if (protein >= 1) add("белок ${protein.roundToInt()} г")
        if (waterMl >= 1) add("+${waterMl.roundToInt()} мл к воде")
    }.joinToString(", ")
}

/** Когда приняли добавку относительно тренировки. Имена хранятся в базе (столбец timing). */
enum class IntakeTiming(val title: String, val label: String) {
    BEFORE("до тренировки", "До тренировки"),
    DURING("во время тренировки", "Во время"),
    AFTER("после тренировки", "После тренировки"),
    NONE("без тренировки", "Без тренировки"),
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

package com.trenapp.domain

import com.trenapp.i18n.t
import com.trenapp.data.model.Muscle

/**
 * Заминка после тренировки: 5–10 минут. Пульс и дыхание успокаиваются, потом лёгкая
 * растяжка тех мышц, которые сегодня работали больше всего.
 */
object Cooldown {

    val CALM: String get() = t("3–5 минут спокойной ходьбы или лёгкого велосипеда, пока дыхание не успокоится.")
    val CALM_HOME: String get() = t("3–5 минут спокойной ходьбы по комнате, пока дыхание не успокоится.")
    val HOLD: String get() = t("Каждую растяжку держите 20–30 секунд и дышите ровно. Тяните до лёгкого натяжения, не до боли.")

    /** Сколько растяжек предлагать: больше пяти за заминку обычно не делают. */
    const val MAX_STRETCHES = 5

    private val CHEST: String get() = t("Грудные: встаньте в дверной проём, предплечья на косяки, мягко шагните вперёд.")
    private val LATS: String get() = t("Широчайшие: возьмитесь за опору на уровне пояса и отведите таз назад, спина длинная.")
    private val UPPER_BACK: String get() = t("Верх спины: сцепите руки перед собой и потянитесь ими вперёд, округляя спину.")
    private val LOWER_BACK: String get() = t("Поясница: лёжа на спине, подтяните колени к груди.")
    private val FRONT_DELTS: String get() = t("Передняя дельта: сцепите руки за спиной и мягко поднимите их, плечи разверните.")
    private val SHOULDERS: String get() = t("Плечи: прямую руку поперёк груди, другой рукой прижмите её выше локтя.")
    private val BICEPS: String get() = t("Бицепс: ладонь на стену на уровне плеча, пальцы назад, медленно поворачивайтесь от стены.")
    private val TRICEPS: String get() = t("Трицепс: заведите локоть за голову, другой рукой мягко потяните его к центру.")
    private val FOREARMS: String get() = t("Предплечья: прямую руку вперёд, другой рукой мягко потяните пальцы на себя.")
    private val QUADS: String get() = t("Передняя поверхность бедра: стоя, возьмитесь за стопу и подтяните пятку к ягодице, колени рядом.")
    private val HAMSTRINGS: String get() = t("Задняя поверхность бедра: прямую ногу на низкую опору, наклон вперёд с прямой спиной.")
    private val GLUTES: String get() = t("Ягодицы: лёжа, положите лодыжку на колено другой ноги и подтяните ноги к себе.")
    private val ADDUCTORS: String get() = t("Внутренняя поверхность бедра: сидя, стопы вместе, колени мягко опустите в стороны.")
    private val ABDUCTORS: String get() = t("Внешняя поверхность бедра: стоя, заведите одну ногу за другую и наклонитесь в сторону.")
    private val CALVES: String get() = t("Икры: руки на стену, одна нога сзади прямая, пятка прижата к полу.")
    private val ABS: String get() = t("Пресс: лёжа на животе, приподнимите грудь на прямых руках, таз на полу.")
    private val OBLIQUES: String get() = t("Косые мышцы: стоя, одна рука вверх, плавный наклон в другую сторону.")

    private val byMuscle: Map<Muscle, String> = mapOf(
        Muscle.CHEST to CHEST,
        Muscle.LATS to LATS,
        Muscle.UPPER_BACK to UPPER_BACK,
        Muscle.TRAPS to UPPER_BACK,
        Muscle.LOWER_BACK to LOWER_BACK,
        Muscle.FRONT_DELTS to FRONT_DELTS,
        Muscle.SIDE_DELTS to SHOULDERS,
        Muscle.REAR_DELTS to SHOULDERS,
        Muscle.BICEPS to BICEPS,
        Muscle.TRICEPS to TRICEPS,
        Muscle.FOREARMS to FOREARMS,
        Muscle.QUADS to QUADS,
        Muscle.HAMSTRINGS to HAMSTRINGS,
        Muscle.GLUTES to GLUTES,
        Muscle.ADDUCTORS to ADDUCTORS,
        Muscle.ABDUCTORS to ABDUCTORS,
        Muscle.CALVES to CALVES,
        Muscle.ABS to ABS,
        Muscle.OBLIQUES to OBLIQUES,
    )

    /** После одного кардио растягиваем ноги: они работали больше всего. */
    private val afterCardio = listOf(QUADS, HAMSTRINGS, CALVES)

    /**
     * Растяжки под сегодняшнюю нагрузку: сначала для самых нагруженных мышц.
     * @param load нагрузка на мышцу, например число подходов (у вспомогательных мышц половина)
     */
    fun stretches(load: Map<Muscle, Double>): List<String> {
        val list = load.filterValues { it > 0 }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Muscle, Double>> { it.value }.thenBy { it.key.ordinal })
            .mapNotNull { byMuscle[it.key] }
            .distinct()
            .take(MAX_STRETCHES)
        return list.ifEmpty { afterCardio }
    }

    /** Нагрузка на мышцы: подход основной мышцы — 1, вспомогательной — 0,5. */
    fun load(items: List<Triple<List<Muscle>, List<Muscle>, Int>>): Map<Muscle, Double> {
        val m = HashMap<Muscle, Double>()
        items.forEach { (primary, secondary, sets) ->
            primary.forEach { m.merge(it, sets.toDouble(), Double::plus) }
            secondary.forEach { m.merge(it, sets * 0.5, Double::plus) }
        }
        return m
    }

    /** Шаги заминки целиком: успокоиться, растяжки, как держать. */
    fun steps(load: Map<Muscle, Double>, home: Boolean = false): List<String> = listOf(if (home) CALM_HOME else CALM) + stretches(load) + HOLD
}

package com.trenapp.domain

import com.trenapp.data.model.Muscle

/**
 * Заминка после тренировки: 5–10 минут. Пульс и дыхание успокаиваются, потом лёгкая
 * растяжка тех мышц, которые сегодня работали больше всего.
 */
object Cooldown {

    const val CALM = "3–5 минут спокойной ходьбы или лёгкого велосипеда, пока дыхание не успокоится."
    const val CALM_HOME = "3–5 минут спокойной ходьбы по комнате, пока дыхание не успокоится."
    const val HOLD = "Каждую растяжку держите 20–30 секунд и дышите ровно. Тяните до лёгкого натяжения, не до боли."

    /** Сколько растяжек предлагать: больше пяти за заминку обычно не делают. */
    const val MAX_STRETCHES = 5

    private const val CHEST = "Грудные: встаньте в дверной проём, предплечья на косяки, мягко шагните вперёд."
    private const val LATS = "Широчайшие: возьмитесь за опору на уровне пояса и отведите таз назад, спина длинная."
    private const val UPPER_BACK = "Верх спины: сцепите руки перед собой и потянитесь ими вперёд, округляя спину."
    private const val LOWER_BACK = "Поясница: лёжа на спине, подтяните колени к груди."
    private const val FRONT_DELTS = "Передняя дельта: сцепите руки за спиной и мягко поднимите их, плечи разверните."
    private const val SHOULDERS = "Плечи: прямую руку поперёк груди, другой рукой прижмите её выше локтя."
    private const val BICEPS = "Бицепс: ладонь на стену на уровне плеча, пальцы назад, медленно поворачивайтесь от стены."
    private const val TRICEPS = "Трицепс: заведите локоть за голову, другой рукой мягко потяните его к центру."
    private const val FOREARMS = "Предплечья: прямую руку вперёд, другой рукой мягко потяните пальцы на себя."
    private const val QUADS = "Передняя поверхность бедра: стоя, возьмитесь за стопу и подтяните пятку к ягодице, колени рядом."
    private const val HAMSTRINGS = "Задняя поверхность бедра: прямую ногу на низкую опору, наклон вперёд с прямой спиной."
    private const val GLUTES = "Ягодицы: лёжа, положите лодыжку на колено другой ноги и подтяните ноги к себе."
    private const val ADDUCTORS = "Внутренняя поверхность бедра: сидя, стопы вместе, колени мягко опустите в стороны."
    private const val ABDUCTORS = "Внешняя поверхность бедра: стоя, заведите одну ногу за другую и наклонитесь в сторону."
    private const val CALVES = "Икры: руки на стену, одна нога сзади прямая, пятка прижата к полу."
    private const val ABS = "Пресс: лёжа на животе, приподнимите грудь на прямых руках, таз на полу."
    private const val OBLIQUES = "Косые мышцы: стоя, одна рука вверх, плавный наклон в другую сторону."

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

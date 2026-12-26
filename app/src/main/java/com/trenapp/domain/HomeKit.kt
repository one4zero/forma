package com.trenapp.domain

import com.trenapp.data.model.Accent
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise

/** Под что собирается программа: место, снаряжение, акцент. */
data class Setup(
    val place: TrainPlace = TrainPlace.GYM,
    val gear: Set<HomeGear> = emptySet(),
    val accent: Accent = Accent.EVEN,
) {
    val home: Boolean get() = place == TrainPlace.HOME

    /** Гантелей нет: упражнения с ними делают без веса. */
    val noDumbbells: Boolean get() = home && HomeGear.DUMBBELLS !in gear

    /** [e] сейчас делают без веса, хотя обычно с гантелями. */
    fun noWeight(e: Exercise): Boolean = noDumbbells && e.equipment == Equipment.DUMBBELL

    companion object {
        /** В зале есть всё, поэтому домашнее снаряжение там ни на что не влияет. */
        fun of(p: UserProfile) = Setup(p.place, if (p.place == TrainPlace.HOME) p.gear else emptySet(), p.accent)
    }
}

/**
 * Что можно делать дома и с чем. [Exercise.equipment] этого не говорит: «свой вес» — это и подтягивания, которым нужен
 * турник, и брусья, а выпадам с гантелями на стул гантели не обязательны.
 */
object HomeKit {
    /** Упражнение — что для него нужно; null — хватает стула, стены и рюкзака. Чего здесь нет, того дома не сделать. */
    private val needs: Map<String, HomeGear?> = buildMap {
        listOf(
            "bodyweight_squat", "reverse_lunge", "bulgarian_split_squat", "single_leg_deadlift", "glute_bridge", "heels_elevated_bridge",
            "single_leg_hip_thrust", "sliding_leg_curl", "single_leg_calf_raise", "side_lying_leg_raise",
            "incline_push_up", "push_up", "pike_push_up", "backpack_row", "prone_swimmer", "plank", "side_plank", "crunch",
            "brisk_walk", "low_impact_burpee", "mountain_climber", "burpee", "high_knees", "jumping_jack", "jump_squat",
        ).forEach { put(it, null) }
        listOf(
            "goblet_squat", "walking_lunge", "dumbbell_romanian_deadlift", "dumbbell_row", "seated_dumbbell_press", "lateral_raise",
            "rear_delt_fly", "dumbbell_curl", "hammer_curl", "overhead_dumbbell_extension", "dumbbell_shrug",
        ).forEach { put(it, HomeGear.DUMBBELLS) }
        listOf("pull_up", "negative_pull_up", "hanging_leg_raise").forEach { put(it, HomeGear.BAR) }
        listOf("band_row", "band_pulldown").forEach { put(it, HomeGear.BAND) }
    }

    val ids: Set<String> get() = needs.keys

    /** Придуманы для дома: в зале на то же самое есть снаряд лучше, и в замены там они не лезут. */
    val homeOnly = setOf(
        "bodyweight_squat", "reverse_lunge", "single_leg_deadlift", "glute_bridge", "heels_elevated_bridge", "single_leg_hip_thrust",
        "sliding_leg_curl", "single_leg_calf_raise", "side_lying_leg_raise", "incline_push_up", "pike_push_up", "backpack_row",
        "prone_swimmer", "band_row", "band_pulldown", "negative_pull_up", "brisk_walk",
    )

    fun fits(e: Exercise, setup: Setup): Boolean = !setup.home || e.isCustom || has(e.id, setup.gear)

    /** Дома с этим снаряжением упражнение сделать есть чем. */
    fun has(id: String, gear: Set<HomeGear>): Boolean {
        if (id !in needs) return false
        val need = needs[id]
        return need == null || need in gear
    }

    /** Чем заменить [instead]: дома — только тем, что есть, в зале — без домашних упражнений. */
    fun swaps(instead: Exercise, all: List<Exercise>, setup: Setup): List<Exercise> = when {
        setup.home -> all.filter { fits(it, setup) }
        instead.id in homeOnly -> all
        else -> all.filter { it.id !in homeOnly }
    }

    /** Только своей рукой: резинка вокруг стоп может сорваться в лицо, и сама программа такого не ставит. */
    val byHand = setOf("band_row")

    /** От лёгкого к трудному: без блинов нагрузка растёт сменой упражнения. */
    private val ladders = listOf(
        listOf("incline_push_up", "push_up"),
        listOf("bodyweight_squat", "reverse_lunge", "bulgarian_split_squat"),
        listOf("glute_bridge", "single_leg_hip_thrust"),
        listOf("heels_elevated_bridge", "sliding_leg_curl"),
        listOf("band_pulldown", "negative_pull_up", "pull_up"),
    )

    /**
     * Следующая ступень, которая есть чем сделать; null — выше некуда.
     * @param here что уже стоит в этот же день. Через ступень не прыгаем: она окажется не по силам
     */
    fun harder(id: String, all: List<Exercise>, setup: Setup, here: Set<String> = emptySet()): Exercise? {
        val ladder = ladders.firstOrNull { id in it } ?: return null
        val byId = all.associateBy { it.id }
        return ladder.drop(ladder.indexOf(id) + 1).firstNotNullOfOrNull { next -> byId[next]?.takeIf { fits(it, setup) } }?.takeIf { it.id !in here }
    }

    /** Все ступени этого упражнения. Кто застрял, тому ни шаг назад, ни шаг вперёд не замена. */
    fun ladder(id: String): Set<String> = ladders.firstOrNull { id in it }?.toSet().orEmpty()

    /** Подход делают по очереди на каждую сторону: он вдвое дольше. */
    val sided = setOf(
        "reverse_lunge", "bulgarian_split_squat", "single_leg_deadlift", "single_leg_hip_thrust", "single_leg_calf_raise",
        "side_lying_leg_raise", "side_plank", "dumbbell_row",
    )
}

/** Что человеку пока не по силам: вместо этого программа берёт следующее упражнение того же места. */
object Reach {
    /** Столько подтягиваний подряд нужно, чтобы они уже были упражнением, а не попыткой. */
    private const val PULL_UPS = 5

    /**
     * Гриф тяжелее ориентира или подтягивания, которых ещё нет. По своим записям судим точнее, чем по анкете: подтягивается
     * — значит, можно.
     * @param pullUps лучший записанный подход подтягиваний; null — их не делали
     * @param lifted что уже поднимали с весом хотя бы на пять повторов: этот гриф человеку по силам
     */
    fun tooMuch(e: Exercise, p: UserProfile, pullUps: Int?, lifted: Set<String> = emptySet()): Boolean = when (e.id) {
        "pull_up" -> if (pullUps != null) pullUps < PULL_UPS else !likelyPullUps(p)
        in lifted -> false
        else -> StartingWeights.barTooHeavy(e, p)
    }

    /** Женщины подтягиваются 5 раз обычно только с большим опытом, а при ИМТ от 30 тяжело и мужчинам. */
    private fun likelyPullUps(p: UserProfile): Boolean =
        (p.sex == Sex.MALE || p.experience == Experience.ADVANCED) && Bmi.of(p.weightKg, p.heightCm) < 30
}

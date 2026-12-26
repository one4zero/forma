package com.trenapp.domain

import com.trenapp.i18n.k
import com.trenapp.data.model.Accent
import com.trenapp.data.model.Goal

/** Место в дне: берётся первое упражнение из списка, которое есть и ещё не стоит в этот день. */
internal class Slot(vararg val ids: String, val beginner: List<String>? = null)

/** Что нагружает день: от этого зависит, какие интервалы ставить в конец. */
internal enum class DayKind { UPPER, LOWER, FULL }

/**
 * @param lower что добавить в этот день при акценте на ноги и ягодицы, по порядку
 * @param upper то же при акценте на верх
 */
internal class DayTemplate(
    val name: String,
    val focus: String,
    val slots: List<Slot>,
    val kind: DayKind,
    val lower: List<String> = emptyList(),
    val upper: List<String> = emptyList(),
) {
    fun extra(accent: Accent): List<String> = when (accent) {
        Accent.EVEN -> emptyList()
        Accent.LOWER -> lower
        Accent.UPPER -> upper
    }
}

/** Дни для зала. */
internal object GymDays {
    private fun s(vararg ids: String) = Slot(*ids)
    private fun s(ids: List<String>, beginner: List<String>) = Slot(*ids.toTypedArray(), beginner = beginner)

    private val fullA = DayTemplate(
        k("Всё тело А"), k("Ноги, грудь, спина, плечи"),
        listOf(
            s(listOf("barbell_back_squat", "leg_press"), beginner = listOf("goblet_squat", "leg_press")),
            s("barbell_bench_press", "dumbbell_bench_press", "machine_chest_press"),
            s("lat_pulldown", "pull_up"),
            s("seated_dumbbell_press"),
            s("lying_leg_curl", "seated_leg_curl"),
            s("triceps_pushdown"),
            s("plank"),
        ),
        DayKind.FULL,
        lower = listOf("hip_thrust", "hip_abduction"),
        upper = listOf("lateral_raise", "dumbbell_curl"),
    )
    private val fullB = DayTemplate(
        k("Всё тело Б"), k("Задняя поверхность бедра, спина, грудь"),
        listOf(
            s("romanian_deadlift", "dumbbell_romanian_deadlift"),
            s("incline_dumbbell_press", "incline_barbell_press"),
            s("seated_cable_row", "dumbbell_row"),
            s("leg_press", "hack_squat"),
            s("lateral_raise"),
            s("dumbbell_curl", "hammer_curl"),
            s("cable_crunch", "crunch"),
        ),
        DayKind.FULL,
        lower = listOf("bulgarian_split_squat", "hip_abduction"),
        upper = listOf("triceps_pushdown", "face_pull"),
    )
    private val fullC = DayTemplate(
        k("Всё тело В"), k("Ноги, ягодицы, спина, грудь"),
        listOf(
            s(listOf("hack_squat", "leg_press"), beginner = listOf("leg_press")),
            s("dumbbell_row", "chest_supported_row"),
            s("machine_chest_press", "dumbbell_bench_press"),
            s("hip_thrust", "glute_bridge"),
            s("face_pull"),
            s("hammer_curl"),
            s("hanging_leg_raise", "crunch"),
        ),
        DayKind.FULL,
        lower = listOf("bulgarian_split_squat", "hip_abduction", "seated_leg_curl"),
        upper = listOf("lateral_raise", "triceps_pushdown"),
    )

    private val upperA = DayTemplate(
        k("Верх А"), k("Грудь, спина, плечи, руки"),
        listOf(
            s("barbell_bench_press", "dumbbell_bench_press"),
            s(listOf("barbell_row", "chest_supported_row"), beginner = listOf("chest_supported_row", "seated_cable_row")),
            s("lat_pulldown"),
            s("seated_dumbbell_press"),
            s("lateral_raise"),
            s("barbell_curl", "dumbbell_curl"),
            s("triceps_pushdown"),
        ),
        DayKind.UPPER,
        upper = listOf("triceps_pushdown", "cable_crossover"),
    )
    private val lowerA = DayTemplate(
        k("Низ А"), k("Квадрицепс, задняя поверхность бедра, икры"),
        listOf(
            s(listOf("barbell_back_squat", "leg_press"), beginner = listOf("leg_press", "goblet_squat")),
            s("romanian_deadlift", "dumbbell_romanian_deadlift"),
            s(listOf("leg_press", "hack_squat"), beginner = listOf("goblet_squat")),
            s("lying_leg_curl", "seated_leg_curl"),
            s("standing_calf_raise"),
            s("hanging_leg_raise", "crunch"),
            s("leg_extension"),
        ),
        DayKind.LOWER,
        lower = listOf("hip_thrust", "hip_abduction", "hip_adduction"),
    )
    private val upperB = DayTemplate(
        k("Верх Б"), k("Спина, грудь, плечи, руки"),
        listOf(
            s("incline_dumbbell_press", "incline_barbell_press"),
            s(listOf("pull_up", "lat_pulldown"), beginner = listOf("lat_pulldown")),
            s("seated_cable_row", "dumbbell_row"),
            s("machine_chest_press", "dumbbell_bench_press"),
            s("face_pull", "rear_delt_fly"),
            s("hammer_curl"),
            s("overhead_dumbbell_extension", "skull_crusher"),
        ),
        DayKind.UPPER,
        upper = listOf("overhead_dumbbell_extension", "lateral_raise"),
    )
    private val lowerB = DayTemplate(
        k("Низ Б"), k("Ягодицы, задняя поверхность бедра, квадрицепс"),
        listOf(
            s("hip_thrust", "glute_bridge"),
            s("bulgarian_split_squat", "walking_lunge"),
            s("leg_extension"),
            s("seated_leg_curl", "lying_leg_curl"),
            s("seated_calf_raise", "standing_calf_raise"),
            s("plank"),
            s("hip_abduction"),
        ),
        DayKind.LOWER,
        lower = listOf("hip_abduction", "leg_press", "hip_adduction"),
    )

    private val push = DayTemplate(
        k("Толкай"), k("Грудь, плечи, трицепс"),
        listOf(
            s("barbell_bench_press", "dumbbell_bench_press"),
            s("incline_dumbbell_press"),
            s(listOf("overhead_press", "seated_dumbbell_press"), beginner = listOf("seated_dumbbell_press")),
            s("lateral_raise"),
            s("cable_crossover", "pec_deck"),
            s("triceps_pushdown"),
            s("overhead_dumbbell_extension"),
        ),
        DayKind.UPPER,
        upper = listOf("overhead_dumbbell_extension", "pec_deck", "close_grip_bench_press"),
    )
    private val pull = DayTemplate(
        k("Тяни"), k("Спина, задняя дельта, бицепс"),
        listOf(
            s(listOf("pull_up", "lat_pulldown"), beginner = listOf("lat_pulldown")),
            s(listOf("barbell_row", "chest_supported_row"), beginner = listOf("chest_supported_row")),
            s("seated_cable_row", "dumbbell_row"),
            s("face_pull"),
            s("barbell_curl", "dumbbell_curl"),
            s("rear_delt_fly", "reverse_pec_deck"),
            s("hammer_curl"),
        ),
        DayKind.UPPER,
        upper = listOf("rear_delt_fly", "hammer_curl", "straight_arm_pulldown"),
    )
    private val legs = DayTemplate(
        k("Ноги"), k("Квадрицепс, ягодицы, задняя поверхность бедра"),
        listOf(
            s(listOf("barbell_back_squat", "leg_press"), beginner = listOf("leg_press")),
            s("romanian_deadlift", "dumbbell_romanian_deadlift"),
            s("leg_press", "hack_squat"),
            s("lying_leg_curl", "seated_leg_curl"),
            s("standing_calf_raise"),
            s("leg_extension"),
            s("hanging_leg_raise", "crunch"),
        ),
        DayKind.LOWER,
        lower = listOf("hip_thrust", "hip_abduction", "hip_adduction"),
    )
    private val pushB = DayTemplate(
        k("Толкай Б"), k("Плечи, грудь, трицепс"),
        listOf(
            s(listOf("overhead_press", "seated_dumbbell_press"), beginner = listOf("seated_dumbbell_press")),
            s("incline_barbell_press", "incline_dumbbell_press"),
            s("dumbbell_bench_press", "machine_chest_press"),
            s("cable_lateral_raise", "lateral_raise"),
            s("pec_deck", "dumbbell_fly"),
            s("skull_crusher", "overhead_dumbbell_extension"),
            s("chest_dips", "push_up"),
        ),
        DayKind.UPPER,
        upper = listOf("triceps_pushdown", "push_up", "overhead_dumbbell_extension"),
    )
    private val pullB = DayTemplate(
        k("Тяни Б"), k("Спина, трапеции, бицепс"),
        listOf(
            s(listOf("deadlift", "t_bar_row"), beginner = listOf("chest_supported_row")),
            s("lat_pulldown"),
            s("dumbbell_row", "seated_cable_row"),
            s("reverse_pec_deck", "rear_delt_fly"),
            s("incline_dumbbell_curl", "dumbbell_curl"),
            s("preacher_curl", "dumbbell_curl", "hammer_curl"),
            s("dumbbell_shrug"),
        ),
        DayKind.UPPER,
        upper = listOf("hammer_curl", "face_pull", "straight_arm_pulldown"),
    )
    private val legsB = DayTemplate(
        k("Ноги Б"), k("Ягодицы, квадрицепс, икры"),
        listOf(
            s(listOf("front_squat", "hack_squat"), beginner = listOf("hack_squat", "leg_press")),
            s("hip_thrust", "glute_bridge"),
            s("bulgarian_split_squat", "walking_lunge"),
            s("seated_leg_curl", "lying_leg_curl"),
            s("seated_calf_raise"),
            s("cable_crunch", "plank"),
            s("hip_adduction"),
        ),
        DayKind.LOWER,
        lower = listOf("hip_abduction", "leg_press", "hip_adduction"),
    )

    fun of(days: Int, accent: Accent, goal: Goal): List<DayTemplate> = when {
        days <= 2 -> listOf(fullA, fullB)
        days == 3 -> listOf(fullA, fullB, fullC)
        days == 4 -> listOf(upperA, lowerA, upperB, lowerB)
        // «Ноги» почти повторяют «Низ А». С акцентом вместо них день ягодиц, но силе нужен второй присед за неделю.
        days == 5 -> listOf(upperA, lowerA, push, pull, if (accent == Accent.LOWER && goal != Goal.STRENGTH) lowerB else legs)
        else -> listOf(push, pull, legs, pushB, pullB, legsB)
    }
}

/**
 * Дни для дома. Без снаряжения тяги всего две, поэтому «тяни — толкай» здесь не складывается: только всё тело или верх и
 * низ. В каждом месте сначала вариант с весом, в конце тот, которому не нужно ничего. Мест с запасом: что не нашлось чем
 * сделать, уступает следующему. Резинку вокруг стоп программа сама не ставит: сорвавшись, она бьёт в лицо.
 */
internal object HomeDays {
    private fun s(vararg ids: String) = Slot(*ids)
    private fun s(ids: List<String>, beginner: List<String>) = Slot(*ids.toTypedArray(), beginner = beginner)

    private val squat = s(listOf("goblet_squat", "bulgarian_split_squat"), beginner = listOf("goblet_squat", "bodyweight_squat"))
    private val split = s(listOf("bulgarian_split_squat", "goblet_squat"), beginner = listOf("goblet_squat", "bodyweight_squat"))
    private val push = s(listOf("push_up"), beginner = listOf("incline_push_up"))
    private val row = s("dumbbell_row", "backpack_row")
    private val hinge = s(listOf("dumbbell_romanian_deadlift", "single_leg_deadlift"), beginner = listOf("dumbbell_romanian_deadlift", "heels_elevated_bridge"))
    private val overhead = s(listOf("seated_dumbbell_press", "pike_push_up"), beginner = listOf("seated_dumbbell_press", "prone_swimmer"))
    private val pull = s(
        listOf("pull_up", "negative_pull_up", "band_pulldown", "dumbbell_row", "backpack_row"),
        beginner = listOf("negative_pull_up", "band_pulldown", "dumbbell_row", "backpack_row"),
    )
    private val glutes = s(listOf("single_leg_hip_thrust"), beginner = listOf("glute_bridge"))
    private val fillers = arrayOf(s("side_plank"), s("crunch"), s("plank"))

    val fullA = DayTemplate(
        k("Всё тело А"), k("Ноги, грудь, спина, плечи"),
        listOf(squat, push, row, hinge, overhead, s("single_leg_calf_raise"), s("plank")),
        DayKind.FULL,
        lower = listOf("single_leg_hip_thrust", "glute_bridge", "side_lying_leg_raise"),
        upper = listOf("lateral_raise", "prone_swimmer", "incline_push_up"),
    )
    val fullB = DayTemplate(
        k("Всё тело Б"), k("Ноги, спина, грудь, ягодицы"),
        listOf(s("reverse_lunge"), pull, push, glutes, s("lateral_raise", "prone_swimmer"), s("sliding_leg_curl"), s("side_plank")),
        DayKind.FULL,
        lower = listOf("side_lying_leg_raise", "heels_elevated_bridge"),
        upper = listOf("dumbbell_curl", "pike_push_up", "prone_swimmer", "incline_push_up"),
    )
    val fullC = DayTemplate(
        k("Всё тело В"), k("Задняя поверхность бедра, грудь, спина"),
        listOf(
            s(listOf("single_leg_deadlift"), beginner = listOf("dumbbell_romanian_deadlift", "heels_elevated_bridge")),
            push, row, split, s("side_lying_leg_raise"), s("dumbbell_curl", "prone_swimmer"), s("hanging_leg_raise", "crunch"),
        ),
        DayKind.FULL,
        lower = listOf("single_leg_hip_thrust", "glute_bridge", "sliding_leg_curl"),
        upper = listOf("overhead_dumbbell_extension", "pike_push_up", "prone_swimmer"),
    )
    val upperA = DayTemplate(
        k("Верх А"), k("Грудь, спина, плечи, руки"),
        listOf(
            push, row, overhead, s(listOf("pull_up", "negative_pull_up", "band_pulldown", "prone_swimmer"), beginner = listOf("negative_pull_up", "band_pulldown", "prone_swimmer")),
            s("lateral_raise", "side_plank"), s("dumbbell_curl", "crunch"), s("overhead_dumbbell_extension", "plank"), *fillers,
        ),
        DayKind.UPPER,
        upper = listOf("rear_delt_fly", "overhead_dumbbell_extension", "incline_push_up", "prone_swimmer"),
    )
    val lowerA = DayTemplate(
        k("Низ А"), k("Квадрицепс, задняя поверхность бедра, икры"),
        listOf(
            squat, hinge, s("reverse_lunge"), s(listOf("sliding_leg_curl"), beginner = listOf("glute_bridge")),
            s("single_leg_calf_raise"), s("plank"), s("side_lying_leg_raise"),
        ),
        DayKind.LOWER,
        lower = listOf("single_leg_hip_thrust", "side_lying_leg_raise", "heels_elevated_bridge"),
    )
    val upperB = DayTemplate(
        k("Верх Б"), k("Спина, грудь, плечи, руки"),
        listOf(
            pull, push, s("rear_delt_fly", "prone_swimmer"), s("dumbbell_row"), overhead, s(listOf("incline_push_up"), beginner = emptyList()),
            s("hammer_curl"), s("overhead_dumbbell_extension"), *fillers,
        ),
        DayKind.UPPER,
        upper = listOf("lateral_raise", "backpack_row", "prone_swimmer"),
    )
    val lowerB = DayTemplate(
        k("Низ Б"), k("Ягодицы, задняя поверхность бедра, квадрицепс"),
        listOf(
            glutes, s(listOf("bulgarian_split_squat"), beginner = listOf("reverse_lunge")),
            s(listOf("single_leg_deadlift"), beginner = listOf("dumbbell_romanian_deadlift", "heels_elevated_bridge")),
            s("side_lying_leg_raise"), s("single_leg_calf_raise"), s("hanging_leg_raise", "crunch"), s("sliding_leg_curl"),
        ),
        DayKind.LOWER,
        lower = listOf("sliding_leg_curl", "goblet_squat", "bodyweight_squat", "reverse_lunge"),
    )
    val upperC = DayTemplate(
        k("Верх В"), k("Плечи, спина, грудь"),
        listOf(
            overhead, row, push, s("lateral_raise", "side_plank"), s("band_pulldown", "rear_delt_fly", "prone_swimmer"),
            s("dumbbell_curl", "crunch"), s("plank"), *fillers,
        ),
        DayKind.UPPER,
        upper = listOf("hammer_curl", "incline_push_up", "prone_swimmer"),
    )
    val lowerC = DayTemplate(
        k("Низ В"), k("Ягодицы, задняя поверхность бедра, икры"),
        listOf(
            // Третий день ног за неделю: полегче, без ещё одной тяги, иначе на ягодицы выходит больше тридцати подходов.
            glutes, s(listOf("sliding_leg_curl"), beginner = listOf("dumbbell_romanian_deadlift", "heels_elevated_bridge")), s("side_lying_leg_raise"),
            s("single_leg_calf_raise"), s("side_plank"), s("crunch"), s("plank"),
        ),
        DayKind.LOWER,
        lower = listOf("reverse_lunge", "bodyweight_squat"),
    )

    fun of(days: Int, accent: Accent): List<DayTemplate> = when {
        days <= 2 -> listOf(fullA, fullB)
        days == 3 -> listOf(fullA, fullB, fullC)
        days == 4 -> listOf(upperA, lowerA, upperB, lowerB)
        // Пятый день — тому, что в акценте; без него верху: ногам дома и так достаётся больше работы.
        days == 5 -> listOf(upperA, lowerA, upperB, lowerB, if (accent == Accent.LOWER) lowerC else upperC)
        else -> listOf(upperA, lowerA, upperB, lowerB, upperC, lowerC)
    }
}

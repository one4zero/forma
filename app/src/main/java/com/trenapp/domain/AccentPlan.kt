package com.trenapp.domain

import com.trenapp.data.model.Accent
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.repo.Exercise

/** @param more упражнение, которому в этот день достаётся на подход больше */
internal class AccentWeek(val days: List<List<Exercise>>, val more: List<String?>)

/**
 * Акцент: по одному упражнению на нужную половину тела в день, а чтобы тренировка не разрослась, уходит одно изолирующее
 * на другую половину: из этого же дня, а при делении на верх и низ — из дня другой половины. Базовые не убираем никогда,
 * и ни одна мышца не остаётся без поддерживающего объёма.
 *
 * @param sets сколько подходов у упражнения в плане
 */
internal class AccentPlan(private val accent: Accent, private val sets: (Exercise) -> Int) {

    /**
     * @param extra что добавить в каждый день, по порядку
     * @param own в какие дни акцент вообще просится
     */
    fun apply(days: List<List<Exercise>>, extra: List<List<Exercise>>, own: List<Boolean>): AccentWeek {
        val plan = days.map { it.toMutableList() }
        val more = MutableList<String?>(days.size) { null }
        plan.forEachIndexed { i, day ->
            if (!own[i]) return@forEachIndexed
            val add = extra[i].firstOrNull { e -> e !in day && !tooManyGlutes(plan, e) }
            if (add == null) {
                // Новичку без снаряжения добавить бывает нечего: тогда лишний подход тому, что уже стоит.
                // Подход «на каждую ногу» — это уже два, их не трогаем.
                more[i] = day.firstOrNull { it.bodyPart in mine && it.id !in HomeKit.sided && !tooManyGlutes(plan, it) }?.id
                return@forEachIndexed
            }
            // Базовое — пока есть силы, сразу после первого; изолирующее — после остальных.
            if (add.mechanic == Mechanic.COMPOUND) day.add(1.coerceAtMost(day.size), add) else day.add(add)
        }
        plan.forEachIndexed { i, day ->
            if (own[i] && day.size == days[i].size) return@forEachIndexed
            day.lastOrNull { it.mechanic == Mechanic.ISOLATION && it.bodyPart in other && kept(plan, it) }?.let(day::remove)
        }
        return AccentWeek(plan, more)
    }

    private val mine = if (accent == Accent.LOWER) LOWER else UPPER
    private val other = if (accent == Accent.LOWER) UPPER else LOWER

    /** Без [e] его мышцам всё ещё хватает подходов в неделю. */
    private fun kept(plan: List<List<Exercise>>, e: Exercise): Boolean {
        val week = Cooldown.load(plan.flatten().map { Triple(it.primary, it.secondary, sets(it)) })
        return e.primary.all { (week[it] ?: 0.0) - sets(e) >= KEEP }
    }

    /** Больше двадцати с небольшим прямых подходов в неделю мышце уже не помогают, только дольше восстанавливаться. */
    private fun tooManyGlutes(plan: List<List<Exercise>>, e: Exercise): Boolean =
        Muscle.GLUTES in e.primary && plan.flatten().filter { Muscle.GLUTES in it.primary }.sumOf(sets) + sets(e) > ENOUGH

    private companion object {
        val LOWER = setOf(BodyPart.LEGS, BodyPart.GLUTES)
        val UPPER = setOf(BodyPart.CHEST, BodyPart.BACK, BodyPart.SHOULDERS, BodyPart.ARMS)
        const val KEEP = 4.0
        const val ENOUGH = 21
    }
}

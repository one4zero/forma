package com.trenapp.ui

import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.model.MealType
import com.trenapp.domain.DoseParts
import com.trenapp.domain.FastTimes
import com.trenapp.domain.Liquid
import com.trenapp.domain.MealPlan
import com.trenapp.domain.Supplement
import com.trenapp.domain.SupplementCalc
import com.trenapp.ui.screens.nutrition.diaryMeals
import com.trenapp.ui.screens.nutrition.forWhat
import com.trenapp.ui.screens.nutrition.into
import java.time.LocalTime
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BlocksTest {
    private val fast = MealPlan.fasting(FastTimes(LocalTime.of(6, 5), LocalTime.of(8, 0), LocalTime.of(15, 11)))

    private fun entry(meal: MealType) = MealEntryEntity(
        epochDay = 1, mealType = meal.name, foodId = null, ruName = "Финики", grams = 30.0,
        kcal = 80.0, protein = 0.5, fat = 0.0, carbs = 20.0, createdAt = 0,
    )

    @Test
    fun `fast day has a snack between iftar and late dinner`() {
        val empty = diaryMeals(fast, emptyList())
        assertEquals(
            listOf("Сухур", "Ифтар", "Перекус", "Поздний ужин"),
            empty.filter { it != MealType.SUPPLEMENTS }.map(fast::title),
        )
        assertEquals("на перекус", MealType.FAST_SNACK.forWhat(fast))
        assertEquals("в перекус", MealType.FAST_SNACK.into(fast))
        // Поздний ужин остаётся там, где его записывали раньше.
        assertEquals(MealType.SNACK, fast.slot("SNACK"))
        assertEquals("в поздний ужин", MealType.SNACK.into(fast))
    }

    @Test
    fun `snack of a fast day stays a snack when the fast is off`() {
        val list = listOf(entry(MealType.FAST_SNACK))
        val rows = diaryMeals(MealPlan.NORMAL, list)
        assertEquals(listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK, MealType.SUPPLEMENTS), rows)
        assertEquals(MealType.SNACK, MealPlan.NORMAL.slot(list.first().mealType))
        assertEquals(MealType.FAST_SNACK, fast.slot(list.first().mealType))
        // Неизвестный приём из чужой копии не пропадает из дневника.
        assertEquals(MealType.SNACK, MealPlan.NORMAL.slot("BRUNCH"))
    }

    @Test
    fun `lunch shows on a fast day only when something is in it`() {
        assertEquals(false, MealType.LUNCH in diaryMeals(fast, emptyList()))
        assertEquals(true, MealType.LUNCH in diaryMeals(fast, listOf(entry(MealType.LUNCH))))
    }

    @Test
    fun `portion is read back from the entry it made`() {
        val cases = listOf(
            Triple(Supplement.PROTEIN, DoseParts(35, Liquid.MILK, 330), "Протеин 35 г на молоке 330 мл"),
            Triple(Supplement.CREATINE, DoseParts(3, Liquid.WATER, 0), "Креатин 3 г"),
            Triple(Supplement.ISOTONIC, DoseParts(0, null, 720), "Изотоник 720 мл"),
            Triple(Supplement.OMEGA3, DoseParts(2, Liquid.WATER, 0), "Омега-3, 2 капсулы"),
            Triple(Supplement.VITAMIN_D, DoseParts(1, Liquid.WATER, 150), "Витамин D, 1 капсула, вода 150 мл"),
        )
        cases.forEach { (s, parts, name) ->
            val d = SupplementCalc.dose(s, parts.powder, parts.liquid, parts.ml)
            assertEquals(name, d.name)
            assertEquals(name, parts, SupplementCalc.parts(s, d.name, d.grams))
        }
    }

    @Test
    fun `portion of a changed or foreign entry is not guessed`() {
        // Вес уже правили отдельно: название больше не говорит, сколько было на самом деле.
        assertNull(SupplementCalc.parts(Supplement.PROTEIN, "Протеин 30 г на воде 250 мл", 400.0))
        assertNull(SupplementCalc.parts(Supplement.PROTEIN, "Протеин Optimum", 30.0))
        assertNull(SupplementCalc.parts(Supplement.ISOTONIC, "Изотоник 500 мл лимон", 500.0))
    }

    @Test
    fun `any volume can be typed`() {
        assertEquals(true, 333 in Supplement.PROTEIN.liquidRange)
        assertEquals(true, 0 in Supplement.CREATINE.liquidRange)
        assertEquals(false, 0 in Supplement.ISOTONIC.liquidRange)
        assertEquals(true, 3 in Supplement.PROTEIN.powderRange)
        assertEquals(false, 200 in Supplement.CREATINE.powderRange)
    }

    @Test
    fun `preview says the same numbers the diary will show`() {
        // В дневнике числа лежат до десятых и потом округляются ещё раз.
        fun stored(v: Double) = (v * 10).roundToInt() / 10.0
        for (powder in 1..60) for (ml in 0..600 step 7) for (liquid in Supplement.PROTEIN.liquids) {
            val d = SupplementCalc.dose(Supplement.PROTEIN, powder, liquid, ml)
            assertEquals(d.name, SupplementCalc.summary(stored(d.kcal), stored(d.protein), stored(d.waterMl)), SupplementCalc.summary(d))
        }
    }
}

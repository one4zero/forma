package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodJsonTest {

    private fun ok(text: String) = (FoodJson.parse(text) as FoodJsonResult.Ok).foods
    private fun error(text: String) = (FoodJson.parse(text) as FoodJsonResult.Error).message

    @Test
    fun templateParses() {
        val f = ok(FoodJson.TEMPLATE).single()
        assertEquals("Творог 5%", f.name)
        assertEquals(121.0, f.kcal, 1e-9)
        assertEquals(17.2, f.protein, 1e-9)
        assertEquals(200.0, f.grams!!, 1e-9)
        // То, что копируется для ИИ, тоже читается: текст до JSON пропускается.
        assertEquals("Творог 5%", ok(FoodJson.PROMPT).single().name)
    }

    @Test
    fun aiAnswerWithFenceAndRussianKeys() {
        val text = """
            Вот ваши продукты:
            ```json
            {"products": [
              {"название": "гречка варёная", "ккал": "110", "белки": "4,2", "жиры": 1.1, "углеводы": 21.3, "клетчатка": 2.7},
              {"name": "Сок апельсиновый", "kcal": 45, "protein": 0.7, "fat": 0.2, "carbs": 10.4, "drink": true, "grams": "250 мл"}
            ]}
            ```
        """.trimIndent()
        val foods = ok(text)
        assertEquals(2, foods.size)
        assertEquals("Гречка варёная", foods[0].name)
        assertEquals(4.2, foods[0].protein, 1e-9)
        assertEquals(2.7, foods[0].fiber, 1e-9)
        assertNull(foods[0].grams)
        assertTrue(foods[1].drink)
        assertEquals(250.0, foods[1].grams!!, 1e-9)
    }

    @Test
    fun clearErrors() {
        assertTrue(error("просто текст").startsWith("Не нашёл JSON"))
        assertTrue(error("""{"name": "Хлеб" "kcal" 250}""").contains("не читается"))
        assertTrue(error("""{"name": "Хлеб", "kcal": 250, "protein": 8, "fat": 3}""").contains("carbs"))
        assertTrue(error("""{"kcal": 250, "protein": 8, "fat": 3, "carbs": 48}""").contains("названия"))
        assertTrue(error("""{"name": "X", "kcal": 250, "protein": 80, "fat": 30, "carbs": 48}""").contains("больше 100"))
        assertTrue(error("""[{"name": "A", "kcal": 1, "protein": 0, "fat": 0, "carbs": 0}, 5]""").startsWith("Продукт 2"))
        assertTrue(error("[]").contains("пустой"))
    }

    @Test
    fun optionalFields() {
        val f = ok("""{"name": "Яйцо", "kcal": 157, "protein": 12.7, "fat": 11.5, "carbs": 0.7, "piece_g": 55, "grams": 0, "fiber": null}""").single()
        assertEquals(55.0, f.pieceGrams!!, 1e-9)
        assertNull(f.grams) // 0 г — значит не записывать в дневник
        assertEquals(0.0, f.fiber, 1e-9)
    }
}

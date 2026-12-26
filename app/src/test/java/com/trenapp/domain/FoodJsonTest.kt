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

    private fun micros(inner: String) = ok("""{"name": "X", "kcal": 100, "protein": 1, "fat": 1, "carbs": 1, $inner}""").single().micros

    @Test
    fun vitaminsFromTemplate() {
        val m = ok(FoodJson.PROMPT).single().micros
        assertEquals(Micro.entries.toSet(), m.keys)
        assertEquals(144.0, m.getValue(Micro.CALCIUM), 1e-9)
        assertEquals(0.02, m.getValue(Micro.ALA), 1e-9)
        assertEquals(0.8, m.getValue(Micro.B12), 1e-9)
    }

    @Test
    fun vitaminsInDifferentWords() {
        val m = micros(
            """"vitamins": {"A": 42, "Vitamin B-12": "2.5 мкг", "витамин С": "0,05 г", "vitamin_d_iu": 400, "B 1": 0.1, "folate (µg DFE)": 30, "K": 5},
               "минералы": {"Кальций, мг": 120, "Mg": 25, "iron_mcg": 1500, "zinc": null, "selenium": 3}""",
        )
        assertEquals(42.0, m.getValue(Micro.A), 1e-9)
        assertEquals(2.5, m.getValue(Micro.B12), 1e-9)
        assertEquals(50.0, m.getValue(Micro.C), 1e-9)
        assertEquals(10.0, m.getValue(Micro.D), 1e-9)
        assertEquals(0.1, m.getValue(Micro.B1), 1e-9)
        assertEquals(30.0, m.getValue(Micro.B9), 1e-9)
        assertEquals(5.0, m.getValue(Micro.K), 1e-9)
        assertEquals(120.0, m.getValue(Micro.CALCIUM), 1e-9)
        assertEquals(25.0, m.getValue(Micro.MAGNESIUM), 1e-9)
        assertEquals(1.5, m.getValue(Micro.IRON), 1e-9)
        assertTrue("null — это «не знаю», а не ноль", Micro.ZINC !in m)
        assertEquals(10, m.size)
    }

    @Test
    fun vitaminsNextToMacros() {
        // Одинокая «c» рядом с КБЖУ — это углеводы, а «витамин C» — витамин.
        val f = ok("""{"name": "X", "kcal": 100, "p": 10, "f": 2, "c": 30, "vitamin C": 12, "b1_mg": 0.2, "calcium": 90, "g": 150, "mg": 5}""").single()
        assertEquals(30.0, f.carbs, 1e-9)
        assertEquals(150.0, f.grams!!, 1e-9)
        assertEquals(mapOf(Micro.C to 12.0, Micro.B1 to 0.2, Micro.CALCIUM to 90.0), f.micros)
    }

    @Test
    fun plainOmegaIsAmbiguous() {
        assertTrue(micros(""""omega3_g": 9""").isEmpty())
        assertEquals(1800.0, micros(""""micro": {"epa_dha_g": 1.8}""").getValue(Micro.OMEGA3), 1e-9)
    }

    @Test
    fun wrongUnitsAreNoticed() {
        val e = error("""{"name": "Печень", "kcal": 127, "protein": 18, "fat": 3, "carbs": 5, "micro": {"b12_mg": 60}}""")
        assertTrue(e, e.contains("B12") && e.contains("единицы"))
    }

    @Test
    fun potassiumAmongMinerals() {
        val split = micros(""""vitamins": {"C": 13, "K": 2.5}, "minerals": {"Ca": 10, "K": 420}""")
        assertEquals(2.5, split.getValue(Micro.K), 1e-9)
        assertEquals(420.0, split.getValue(Micro.POTASSIUM), 1e-9)
        assertEquals(mapOf(Micro.POTASSIUM to 420.0), micros(""""micro": {"K_mg": 420}"""))
        assertEquals(mapOf(Micro.POTASSIUM to 420.0), micros(""""микроэлементы": {"К": "420 мг"}"""))
        assertEquals(mapOf(Micro.K to 5.0), micros(""""micro": {"витамин K": "5 мкг"}"""))
    }

    @Test
    fun unitsAfterNumbers() {
        fun one(value: String, key: String) = micros(""""micro": {"$key": "$value"}""")
        assertEquals(1.0, one("40 МЕ/100 г", "витамин D").getValue(Micro.D), 1e-9)
        assertEquals(1800.0, one("1,8 г/100 г", "EPA+DHA").getValue(Micro.OMEGA3), 1e-9)
        assertEquals(1200.0, one("1 200 мг", "калий").getValue(Micro.POTASSIUM), 1e-9)
        assertEquals(12.5, one("12,5 (мг)", "витамин C").getValue(Micro.C), 1e-9)
        assertEquals(12.5, one("12.5 миллиграмма", "витамин C").getValue(Micro.C), 1e-9)
        assertEquals(12.5, one("12.5 на 100 г", "витамин C").getValue(Micro.C), 1e-9)
        // «20 %» — это доля чьей-то нормы, а не 20 мкг.
        assertTrue(one("20%", "витамин B12").isEmpty())
        assertTrue(one("20 % нормы", "витамин B12").isEmpty())
    }

    @Test
    fun oneBadFoodDoesNotSpoilTheAnswer() {
        val long = "Очень длинное название ".repeat(6).trim()
        val text = """[{"name": "Роллы", "kcal": 700, "protein": 30, "fat": 25, "carbs": 90, "micro": {"c_mg": 3}},
            {"name": "$long", "micro": {"c_mg": 4}}, {"name": "Печень", "micro": {"b12_mg": 60}}]"""
        val r = FoodJson.parse(text, onlyMicros = true) as FoodJsonResult.Ok
        assertEquals(listOf("Роллы", long), r.foods.map { it.name })
        assertEquals(1, r.skipped.size)
        assertTrue(r.skipped.single(), "Печень" in r.skipped.single())
        assertTrue("обычный импорт проверяет всё", FoodJson.parse(text) is FoodJsonResult.Error)
        assertTrue(FoodJson.parse("""{"name": "Печень", "micro": {"b12_mg": 60}}""", onlyMicros = true) is FoodJsonResult.Error)
    }

    @Test
    fun requestForVitaminsReadsBack() {
        val text = FoodJson.microRequest(listOf(FoodDraft("Сырники \"домашние\"", 230.0, 14.5, 10.0, 20.0), FoodDraft("Плов", 180.0, 7.0, 6.0, 24.0)))
        val back = ok(text)
        assertEquals(listOf("Сырники \"домашние\"", "Плов"), back.map { it.name })
        assertTrue(back.all { it.micros.isEmpty() })
    }
}

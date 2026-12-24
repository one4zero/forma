package com.trenapp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodArtTest {
    @Test
    fun kindByName() {
        mapOf(
            "Куриное филе, сырое" to FoodKind.PLATE,
            "Печень говяжья, сырая" to FoodKind.PLATE,
            "Печенье овсяное" to FoodKind.SWEET,
            "Протеиновый батончик" to FoodKind.SWEET,
            "Минтай, сырой" to FoodKind.FISH,
            "Сыр твёрдый" to FoodKind.DAIRY,
            "Картофель, сырой" to FoodKind.BOWL,
            "Рис белый, варёный" to FoodKind.GRAIN,
            "Гречка, варёная" to FoodKind.GRAIN,
            "Гречневая каша" to FoodKind.GRAIN,
            "Рисовая каша на молоке" to FoodKind.BOWL,
            "Греческий салат" to FoodKind.SALAD,
            "Арахисовая паста" to FoodKind.NUTS,
            "Макароны, варёные" to FoodKind.PASTA,
            "Кофе с молоком" to FoodKind.DRINK,
            "Протеин на молоке 2,5%: 30 г порошка и 250 мл молока" to FoodKind.JAR,
            "Плов с курицей" to FoodKind.PLATE,
            "Борщ" to FoodKind.SOUP,
            "Яйцо куриное" to FoodKind.EGG,
            "Банан" to FoodKind.FRUIT,
        ).forEach { (name, kind) -> assertEquals(name, kind, FoodArt.kind(name)) }
        assertNull(FoodArt.kind("Масло оливковое"))
        assertNull(FoodArt.kind("Масло подсолнечное"))
        assertNull(FoodArt.kind("Xyz"))
    }

    @Test
    fun mealPicture() {
        assertEquals(FoodKind.BOWL, FoodArt.ofMeal(listOf("Овсянка на воде" to 300.0, "Банан" to 100.0)))
        assertEquals(FoodKind.PLATE, FoodArt.ofMeal(listOf("Гречка, варёная" to 220.0, "Куриное филе, гриль" to 165.0, "Масло оливковое" to 180.0)))
        assertEquals(FoodKind.PLATE, FoodArt.ofMeal(emptyList()))
        assertEquals(FoodKind.DRINK, FoodArt.ofMeal(listOf("Чай без сахара" to 0.0)))
    }

    @Test
    fun captionIsShort() {
        assertEquals("Куриное филе, гречка", FoodArt.caption(listOf("Куриное филе, варёное", "Гречка, варёная", "Гречка, сухая")))
        assertEquals("Аминокислоты BCAA", FoodArt.caption(listOf("Аминокислоты BCAA, 10 г в 400 мл воды")))
        assertEquals("", FoodArt.caption(emptyList()))
    }
}

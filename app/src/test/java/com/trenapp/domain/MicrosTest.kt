package com.trenapp.domain

import com.trenapp.data.db.FoodMicros
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MicrosTest {
    private val man = UserProfile()
    private val milk = FoodMicros(1, "milk_25", "Молоко 2,5%", "Яйца и молочное", "ca=117 b2=0.18")
    private val fish = FoodMicros(2, "salmon_raw", "Лосось", "Рыба", "epa=1966 d=11")
    private val home = FoodMicros(3, null, "Сырники домашние", "Мои продукты", "")
    private val bar = FoodMicros(4, "protein_bar", "Батончик", MicroBook.SPORT, "")
    /** Состав известен целиком: чего нет, там честный ноль. */
    private val full = FoodMicros(5, "full", "Лосось", "Рыба", MicroText.write(Micro.entries.associateWith { 0.0 } + mapOf(Micro.OMEGA3 to 1966.0, Micro.D to 11.0)))
    private val zero = FoodMicros(6, "zero", "Рис", "Крупы", MicroText.write(Micro.entries.associateWith { 0.0 }))
    private val book = MicroBook(listOf(milk, fish, home, bar, full, zero))

    private fun eat(food: FoodMicros, grams: Double, day: Long = 100, kcal: Double = 200.0) =
        MealEntryEntity(epochDay = day, mealType = "LUNCH", foodId = food.id, ruName = food.name, grams = grams, kcal = kcal, protein = 0.0, fat = 0.0, carbs = 0.0, createdAt = 0)

    private fun take(s: Supplement, n: Int, strength: Int, day: Long = 100, liquid: Liquid = Liquid.WATER, ml: Int = 0): MealEntryEntity {
        val d = SupplementCalc.dose(s, n, liquid, ml, strength)
        return MealEntryEntity(
            epochDay = day, mealType = "SUPPLEMENTS", foodId = null, ruName = d.name, grams = d.grams, kcal = d.kcal, protein = 0.0, fat = 0.0, carbs = 0.0,
            createdAt = 0, supplement = s.name, waterMl = d.waterMl,
        )
    }

    @Test
    fun `строка читается обратно, неизвестное не становится нулём`() {
        val v = mapOf(Micro.A to 42.0, Micro.B1 to 0.038, Micro.C to 0.0)
        assertEquals("a=42 b1=0.038 c=0", MicroText.write(v))
        assertEquals(v, MicroText.read(MicroText.write(v)))
        assertNull(MicroText.read("a=42")[Micro.C])
        // Код, которого эта версия не знает, и мусор пропускаются.
        assertEquals(mapOf(Micro.D to 1.0), MicroText.read("se=5 d=1 a=x k=-3 b1 e=NaN"))
        assertTrue(MicroText.read("").isEmpty())
    }

    @Test
    fun `витамины считаются по весу порции и складываются с капсулами`() {
        val sum = Nutrients.total(listOf(eat(fish, 150.0), eat(milk, 200.0), take(Supplement.OMEGA3, 2, 300), take(Supplement.VITAMIN_D, 1, 2000)), book)
        assertEquals(1966 * 1.5 + 600, sum[Micro.OMEGA3]!!, 1e-6)
        assertEquals(11 * 1.5 + 50, sum[Micro.D]!!, 1e-6)
        assertEquals(234.0, sum[Micro.CALCIUM]!!, 1e-6)
    }

    @Test
    fun `протеин на молоке даёт кальций молока`() {
        assertEquals(117 * 3.0, book.of(take(Supplement.PROTEIN, 30, 0, liquid = Liquid.MILK, ml = 300))[Micro.CALCIUM]!!, 1e-6)
        assertTrue(book.of(take(Supplement.PROTEIN, 30, 0, ml = 300)).isEmpty())
    }

    @Test
    fun `доза живёт в названии записи`() {
        fun name(s: Supplement, n: Int, strength: Int, ml: Int = 0) = SupplementCalc.dose(s, n, Liquid.WATER, ml, strength).name
        assertEquals("Витамин D, 1 капсула, 2000 МЕ", name(Supplement.VITAMIN_D, 1, 2000))
        assertEquals("Омега-3, 2 капсулы по 300 мг", name(Supplement.OMEGA3, 2, 300))
        assertEquals("Мультивитамины, 1 таблетка, 100 % нормы", name(Supplement.MULTIVITAMIN, 1, 100))
        assertEquals("Магний, 5 таблеток по 100 мг, вода 200 мл", name(Supplement.MAGNESIUM, 5, 100, 200))
        // Записи прежних версий без дозы читаются как раньше.
        assertEquals("Омега-3, 2 капсулы", name(Supplement.OMEGA3, 2, 0))
        Supplement.entries.filter { it.isCapsule }.forEach { s ->
            listOf(0, 1, s.strengthDefault, s.strengthMax).forEach { strength ->
                listOf(1, 2, 5, 10).forEach { n ->
                    listOf(0, 250).forEach { ml ->
                        val d = SupplementCalc.dose(s, n, Liquid.WATER, ml, strength)
                        assertEquals(d.name, DoseParts(n, Liquid.WATER, ml, strength), SupplementCalc.parts(s, d.name, d.grams))
                    }
                }
            }
        }
        // Без дозы не гадаем.
        assertTrue(book.of(take(Supplement.VITAMIN_D, 1, 0)).isEmpty())
    }

    @Test
    fun `мультивитамины считаются по процентам с упаковки`() {
        val got = book.of(take(Supplement.MULTIVITAMIN, 1, 50))
        assertEquals(30.0, got[Micro.C]!!, 1e-6)
        assertNull(got[Micro.ZINC])
        // 100 мкг фолиевой кислоты из таблетки — это 167 мкг фолатов.
        assertEquals(166.7, got[Micro.B9]!!, 0.1)
    }

    @Test
    fun `каждая добавка с дозой что-то даёт`() {
        (Supplement.VITAMINS + Supplement.OMEGA3 + Supplement.VITAMIN_D).forEach { s ->
            assertTrue(s.title, s.strengthDefault in 1..s.strengthMax)
            assertTrue(s.title, s.micros(s.strengthDefault.toDouble()).isNotEmpty())
            assertTrue(s.title, s.isCapsule)
        }
        assertEquals(Supplement.entries.toSet(), (Supplement.SPORT + Supplement.VITAMINS).toSet())
    }

    @Test
    fun `день делится на мало и хватает, нормы зависят от пола`() {
        val d = Nutrients.day(listOf(eat(full, 150.0)), book, man)
        assertTrue(Micro.OMEGA3 in d.enough.map { it.micro })
        assertTrue(Micro.D in d.enough.map { it.micro })
        assertEquals(Micro.entries.size, d.low.size + d.enough.size)
        assertTrue(d.unclear.isEmpty())
        val (main, second) = d.low.partition { it.micro.main }
        assertEquals("главное сверху, внутри — от самого недостающего", main.sortedBy { it.share } + second.sortedBy { it.share }, d.low)
        assertTrue(Micro.IRON.norm(man.copy(sex = Sex.FEMALE)) > Micro.IRON.norm(man))
    }

    @Test
    fun `неизвестный состав виден, а протеиновый батончик не мешает`() {
        val list = listOf(eat(home, 100.0), eat(home, 50.0), eat(bar, 60.0), eat(fish, 100.0), take(Supplement.PROTEIN, 30, 0))
        assertEquals(listOf(home), book.unknown(list))
    }

    @Test
    fun `месяц — среднее по дням с едой, сегодня не в счёт`() {
        val list = listOf(
            eat(full, 100.0, day = 100), eat(zero, 100.0, day = 101), take(Supplement.VITAMIN_D, 1, 1000, day = 101),
            take(Supplement.VITAMIN_D, 1, 4000, day = 102), // В этот день только капсула.
            eat(full, 900.0, day = 110),
        )
        val m = Nutrients.month(list, book, man, today = 110)!!
        assertEquals(setOf(100L, 101L), m.days)
        val d = (m.low + m.varied + m.enough).first { it.micro == Micro.D }
        assertEquals((11.0 + 25.0) / 2, d.average, 1e-6)
        assertEquals(1, d.reached)
        assertTrue("одного дня из двух мало для «хватает»", d in m.varied)
        // Первый день месяца: кроме сегодняшнего считать нечего.
        assertEquals(setOf(110L), Nutrients.month(list.filter { it.epochDay == 110L }, book, man, 110)!!.days)
        assertNull(Nutrients.month(listOf(take(Supplement.VITAMIN_D, 1, 1000)), book, man, 110))
    }

    @Test
    fun `о пределе говорим, только если были капсулы`() {
        assertTrue(Nutrients.tooMuch(listOf(eat(fish, 2000.0)), book, man).isEmpty())
        assertTrue(Nutrients.tooMuch(listOf(take(Supplement.VITAMIN_D, 1, 4000)), book, man).isEmpty())
        // Вместе с рыбой уже больше: уровень для витамина D считают из всего.
        assertEquals(listOf(Micro.D), Nutrients.tooMuch(listOf(eat(fish, 100.0), take(Supplement.VITAMIN_D, 1, 4000)), book, man).map { it.first })
        // Подростку меньше.
        val zinc = listOf(take(Supplement.ZINC, 1, 24))
        assertTrue(Nutrients.tooMuch(zinc, book, man).isEmpty())
        assertEquals(listOf(Micro.ZINC), Nutrients.tooMuch(zinc, book, man.copy(birthYear = java.time.LocalDate.now().year - 16)).map { it.first })
        // Магний из еды в предел не входит.
        val nuts = MicroBook(listOf(FoodMicros(9, "nuts", "Орехи", "", "mg=300")))
        assertTrue(Nutrients.tooMuch(listOf(MealEntryEntity(1, 100, "LUNCH", 9, "Орехи", 100.0, 600.0, 0.0, 0.0, 0.0, createdAt = 0), take(Supplement.MAGNESIUM, 1, 200)), nuts, man).isEmpty())
        assertEquals(listOf(Micro.D to 125.0), Nutrients.tooMuch(listOf(take(Supplement.VITAMIN_D, 1, 5000)), book, man))
    }

    @Test
    fun `без состава еды не говорим «мало»`() {
        // Половина калорий — своё блюдо без витаминов.
        val d = Nutrients.day(listOf(eat(full, 100.0), eat(home, 100.0)), book, man)
        assertTrue(d.low.isEmpty())
        assertTrue(Micro.OMEGA3 in d.enough.map { it.micro })
        assertTrue(Micro.IRON in d.unclear.map { it.micro })
        assertEquals(50, Nutrients.coverage(listOf(eat(full, 100.0), eat(home, 100.0)), book, Micro.entries))
        // Состав известен, но не весь: объяснение должно относиться к тем, о ком судить нельзя.
        assertEquals(0, Nutrients.coverage(listOf(eat(milk, 100.0)), book, listOf(Micro.K)))
        assertEquals(100, Nutrients.coverage(listOf(eat(milk, 100.0)), book, listOf(Micro.CALCIUM)))
        // Пятая часть и меньше картину не меняет.
        assertTrue(Micro.IRON in Nutrients.day(listOf(eat(full, 100.0, kcal = 900.0), eat(home, 100.0)), book, man).low.map { it.micro })
        // Запись, продукт которой не нашёлся, — тоже неизвестность.
        assertTrue(Nutrients.day(listOf(eat(full, 100.0), eat(full, 100.0).copy(foodId = null)), book, man).low.isEmpty())
        // У продукта нет одного числа, остальные считаются.
        val chia = FoodMicros(7, "chia", "Чиа", "", MicroText.write(Micro.entries.associateWith { 0.0 } - Micro.B6))
        val one = Nutrients.day(listOf(eat(chia, 100.0)), MicroBook(listOf(chia)), man)
        assertEquals(listOf(Micro.B6), one.unclear.map { it.micro })
    }

    @Test
    fun `капсула без дозы — «не посчитать», а не «мало»`() {
        val d = Nutrients.day(listOf(eat(zero, 100.0), take(Supplement.VITAMIN_D, 1, 0)), book, man)
        assertEquals(listOf(Micro.D), d.unclear.map { it.micro })
        assertTrue(Micro.D !in d.low.map { it.micro })
        assertTrue(Nutrients.day(listOf(eat(zero, 100.0), take(Supplement.VITAMIN_D, 1, 400)), book, man).unclear.isEmpty())
    }

    @Test
    fun `дни без состава не портят среднее за месяц`() {
        val list = (1L..4L).map { eat(full, 200.0, day = it) } + eat(home, 500.0, day = 5)
        val m = Nutrients.month(list, book, man, today = 40)!!
        assertEquals(5, m.days.size)
        val d = m.enough.first { it.micro == Micro.D }
        assertEquals(22.0, d.average, 1e-6)
        assertEquals(4 to 4, d.reached to d.days)
        assertTrue(m.unclear.isEmpty())
        // Своей еды без состава большинство: судить нельзя ни о чём.
        val blind = Nutrients.month((1L..4L).map { eat(home, 200.0, day = it) } + eat(zero, 100.0, day = 5), book, man, 40)!!
        assertEquals(Micro.entries, blind.unclear)
        assertTrue(blind.low.isEmpty())
    }

    @Test
    fun `нормы по возрасту`() {
        val year = java.time.LocalDate.now().year
        fun p(age: Int, sex: Sex = Sex.MALE) = man.copy(sex = sex, birthYear = year - age)
        assertEquals(listOf(1200.0, 1200.0, 1000.0, 1000.0, 1200.0), listOf(14, 16, 30, 65, 70).map { Micro.CALCIUM.norm(p(it)) })
        assertEquals(listOf(12.0, 15.0, 10.0, 10.0), listOf(14, 16, 30, 70).map { Micro.IRON.norm(p(it)) })
        assertEquals(listOf(15.0, 18.0, 18.0, 18.0), listOf(14, 16, 30, 70).map { Micro.IRON.norm(p(it, Sex.FEMALE)) })
        assertEquals(350.0, Micro.B9.norm(p(14)), 0.0)
        assertEquals(20.0, Micro.D.norm(p(70)), 0.0)
        assertEquals(15.0, Micro.D.norm(p(16)), 0.0)
    }

    @Test
    fun `числа читаются`() {
        assertEquals("0,3 из 1,5 мг", Micro.B1.outOf(0.3, 1.5))
        assertEquals("620 из 900 мкг", Micro.A.outOf(620.4, 900.0))
        assertEquals("2000 из 600 МЕ", Micro.D.outOf(50.0, 15.0))
        assertEquals("0,04", Micro.amount(0.038))
        assertEquals("меньше 0,01", Micro.amount(0.004))
        assertEquals("0", Micro.amount(0.0))
        assertEquals("Витамины A, C, кальций", Nutrients.names(listOf(Micro.A, Micro.C, Micro.CALCIUM)))
        assertEquals("Витамин D, цинк", Nutrients.names(listOf(Micro.D, Micro.ZINC)))
        assertEquals("Омега-3, калий", Nutrients.names(listOf(Micro.OMEGA3, Micro.POTASSIUM)))
    }

    @Test
    fun `за месяц продукт складывается, добавка с разной дозой тоже`() {
        val list = listOf(eat(milk, 100.0, day = 1), eat(milk, 300.0, day = 2), take(Supplement.VITAMIN_D, 1, 1000, day = 1), take(Supplement.VITAMIN_D, 1, 3000, day = 2))
        val d = DaySources.average(list, 4, 0.01) { book.of(it)[Micro.D] ?: 0.0 }.single()
        assertEquals(DaySource("Витамин D", "2 дня из 4", 25.0), d)
        assertEquals(117.0, DaySources.average(list, 4, 0.01) { book.of(it)[Micro.CALCIUM] ?: 0.0 }.single().value, 1e-6)
    }

    @Test
    fun `капсула своим продуктом — это неизвестно, а не ноль`() {
        val own = FoodMicros(7, null, "Магний B6", "Мои продукты", "")
        val counted = FoodMicros(8, null, "Омега-3 Solgar", "Мои продукты", "epa=30000")
        val b = MicroBook(listOf(full, own, counted))
        fun pill(f: FoodMicros, supplement: String) = eat(f, 1.0, kcal = 0.0).copy(mealType = "SUPPLEMENTS", supplement = supplement)
        // Так запись сделана в 1.5 и так — раньше, когда вид не определялся.
        listOf("MAGNESIUM", "").forEach { kind ->
            val e = pill(own, kind)
            assertEquals(Supplement.MAGNESIUM, b.capsule(e))
            assertEquals(setOf(Micro.MAGNESIUM), b.withoutDose(e))
            val d = Nutrients.day(listOf(eat(full, 100.0), e), b, man)
            assertEquals(listOf(Micro.MAGNESIUM), d.unclear.map { it.micro })
        }
        // Если витамины у него указаны, считается как еда.
        assertEquals(emptySet<Micro>(), b.withoutDose(pill(counted, "OMEGA3")))
        assertEquals(300.0, b.of(pill(counted, "OMEGA3"))[Micro.OMEGA3]!!, 1e-9)
        // Еда с похожим названием — не капсула.
        assertNull(b.capsule(eat(own, 1.0)))
    }

    @Test
    fun `день без еды узнаётся`() {
        assertFalse(Nutrients.isMeal(take(Supplement.OMEGA3, 1, 300)))
        assertFalse(Nutrients.isMeal(eat(zero, 500.0, kcal = 0.0)))
        assertTrue(Nutrients.isMeal(eat(zero, 100.0)))
    }

    @Test
    fun `продукт базы узнаётся после переименования базой, но не человеком`() {
        assertTrue(SeedFood.same("Пицца, в среднем", 250.0, "Пицца с сыром", 266.0))
        assertTrue(SeedFood.same("Пельмени, варёные", 275.0, "Пельмени с говядиной, варёные", 275.0))
        assertFalse(SeedFood.same("Сырники", 121.0, "Творог 5%", 121.0))
        assertFalse(SeedFood.same("Творог 5%", 200.0, "Творог 5%", 121.0))
    }

    @Test
    fun `норма витамина D в совете та же, что на странице`() {
        val year = java.time.LocalDate.now().year
        fun dose(age: Int) = SupplementGuide.of(Supplement.VITAMIN_D, man.copy(birthYear = year - age), 0, 0, false)
        assertEquals("600–2000 МЕ в день", dose(30).dose)
        assertEquals("800–2000 МЕ в день", dose(70).dose)
        assertTrue(dose(70).text.contains("800 МЕ — норма"))
    }

    /** Встроенная база: состав есть, числа в разумных пределах, запрещённого нет. */
    @Test
    fun `состав встроенных продуктов`() {
        val file = listOf("src/main/assets/data/foods.json", "app/src/main/assets/data/foods.json").map(::File).first { it.exists() }
        val foods = JSONObject(file.readText()).getJSONArray("foods").let { a -> (0 until a.length()).map(a::getJSONObject) }
        assertEquals(118, foods.size)
        val banned = Regex("свин|сало|бекон|ветчин|пиво|вино(?!град)|водк|коньяк|алког", RegexOption.IGNORE_CASE)
        foods.forEach { f ->
            val name = f.getString("name")
            assertFalse(name, banned.containsMatchIn(name))
            val n = f.optJSONObject("n") ?: return@forEach
            val gaps = mapOf("chia" to setOf("b6", "k"), "dark_chocolate" to setOf("b9"))[f.getString("key")].orEmpty()
            assertEquals(name, Micro.entries.map { it.code }.toSet() - gaps, n.keys().asSequence().toSet())
            Micro.entries.filter { it.code !in gaps }.forEach { m -> assertTrue("$name: ${m.title}", n.getDouble(m.code) in 0.0..m.most) }
        }
        val without = foods.filter { !it.has("n") }.map { it.getString("key") }.toSet()
        assertEquals(setOf("whey", "whey_water", "whey_milk", "protein_bar", "gainer_water", "bcaa", "preworkout", "isotonic", "mineral_water"), without)
        // Подсказка «Есть в …» не должна расходиться с базой: у каждого нутриента есть продукт хотя бы с десятой нормы на 100 г.
        Micro.entries.forEach { m -> assertTrue(m.title, foods.any { (it.optJSONObject("n")?.optDouble(m.code, 0.0) ?: 0.0) >= m.norm(man) * 0.1 }) }
    }
}

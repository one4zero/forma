package com.trenapp.domain

import com.trenapp.data.db.DayKcal
import com.trenapp.data.db.PlateauStepEntity
import com.trenapp.data.db.ProgramExerciseEntity
import com.trenapp.data.db.WorkoutSessionEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Level
import com.trenapp.data.model.Mechanic
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.TrackType
import com.trenapp.data.repo.Exercise
import com.trenapp.data.repo.ExerciseResult
import com.trenapp.data.repo.WorkoutResult
import com.trenapp.ui.screens.exercises.risingText
import com.trenapp.ui.screens.training.planLabel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

/** Ошибки, найденные перед 1.3.6. */
class Fixes136Test {
    private val now = LocalDate.of(2026, 12, 26).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun ex(track: TrackType = TrackType.WEIGHT_REPS, equipment: Equipment = Equipment.BARBELL, step: Double = 2.5) = Exercise(
        id = "x", name = "x", bodyPart = BodyPart.CHEST, primary = listOf(Muscle.CHEST), secondary = emptyList(),
        equipment = equipment, mechanic = Mechanic.COMPOUND, level = Level.BEGINNER, trackType = track,
        repsMin = 8, repsMax = 12, weightStep = step, steps = emptyList(), tips = emptyList(), mistakes = emptyList(),
        isCustom = false,
    )

    private fun sets(w: Double, vararg reps: Int) = reps.mapIndexed { i, r ->
        WorkoutSetEntity(sessionId = 1, exerciseId = "x", exerciseOrder = 0, setIndex = i, weight = w, reps = r, isDone = true)
    }

    private fun held(vararg sec: Int) = sec.mapIndexed { i, s ->
        WorkoutSetEntity(sessionId = 1, exerciseId = "x", exerciseOrder = 0, setIndex = i, durationSec = s, isDone = true)
    }

    private fun session(daysAgo: Int, sets: List<WorkoutSetEntity>) = ExerciseSession(daysAgo.toLong(), now - daysAgo * Plateau.DAY, sets, false)

    @Test
    fun `одинаковые границы пишутся одним числом`() {
        assertEquals("5", rangeText(5, 5))
        assertEquals("8–12", rangeText(8, 12))
        assertEquals("5 × 5, отдых 2 мин", planLabel(TrackType.WEIGHT_REPS, 5, 5, 5, 120))
        assertEquals("21 минута", planLabel(TrackType.CARDIO, 1, 21, 21, 0))
        assertEquals("3 × 30–60 секунд", planLabel(TrackType.TIME, 3, 30, 60, 60))
    }

    @Test
    fun `на блоке с весом в один шаг не предлагаем ноль`() {
        val cable = ex(equipment = Equipment.CABLE)
        val last = sets(2.5, 12, 12, 12)
        fun weight(ctx: ProgressionContext, s: List<WorkoutSetEntity> = last) = Progression.suggest(cable, 3, 8, 12, s, false, ctx = ctx).weight!!
        assertEquals(2.5, weight(ProgressionContext(deload = DeloadKind.EXERCISE)), 1e-9)
        assertEquals(2.5, weight(ProgressionContext(gapDays = 60)), 1e-9)
        assertEquals(2.5, weight(ProgressionContext(), sets(2.5, 5, 4, 4)), 1e-9)
        // Подтягивания с 2,5 кг: без отягощения — это как раз облегчение.
        val pull = Progression.suggest(ex(TrackType.BODYWEIGHT_REPS), 3, 8, 12, last, false, ctx = ProgressionContext(deload = DeloadKind.EXERCISE))
        assertEquals(0.0, pull.weight!!, 1e-9)
    }

    @Test
    fun `после блока 5–8 возвращаемся к 8–12 с посильным весом`() {
        val heavy = session(3, sets(90.0, 6, 6, 5))
        val block = PlateauStepEntity(
            exerciseId = "x", kind = StepKind.RANGE.name, appliedAt = now - 35 * Plateau.DAY, closedAt = now - Plateau.DAY,
            programExerciseId = 7, fromValue = "8-12", toValue = "5-8", weight = 87.5,
        )
        val back = Plateau.rangeStart(ex(), listOf(block), heavy, 8, 12)!!
        assertTrue(back.back)
        assertEquals(82.5, back.weight, 1e-9)
        val s = Progression.suggest(ex(), 3, 8, 12, heavy.sets, false, ctx = ProgressionContext(rangeStart = back.weight, rangeBack = true))
        assertEquals("Снова 8–12: начните с 82,5 кг", s.message)
        // Решили оставить 5–8 или уже позанимались после возврата — обычная прогрессия.
        assertNull(Plateau.rangeStart(ex(), listOf(block), heavy, 5, 8))
        assertNull(Plateau.rangeStart(ex(), listOf(block), session(0, sets(82.5, 8, 8, 8)), 8, 12))
        // Блок только начался: стартовый вес из шага, и только для дня, где диапазон поменяли.
        val open = block.copy(appliedAt = now - Plateau.DAY, closedAt = null)
        assertEquals(RangeStart(87.5, false), Plateau.rangeStart(ex(), listOf(open), heavy, 5, 8))
        assertNull(Plateau.rangeStart(ex(), listOf(open), heavy, 8, 12))
    }

    @Test
    fun `вернуть предлагаем, только если есть что возвращать`() {
        val step = PlateauStepEntity(
            exerciseId = "x", kind = StepKind.RANGE.name, appliedAt = 0, untilAt = now - 1, programExerciseId = 7, fromValue = "8-12", toValue = "5-8",
        )
        fun item(id: Long, exercise: String) = ProgramExerciseEntity(id, 1, exercise, 0, 3, 5, 8, 120)
        assertEquals(1, Plateau.dueReturns(listOf(step), listOf(item(7, "x")), now).size)
        assertEquals(0, Plateau.dueReturns(listOf(step), listOf(item(8, "x")), now).size) // программу пересобрали
        assertEquals(0, Plateau.dueReturns(listOf(step), listOf(item(7, "y")), now).size) // упражнение заменили
        // Блок поменял повторы в двух днях, из первого упражнение убрали: во втором вернуть всё ещё можно.
        val two = step.copy(fromValue = "8-12|7,9")
        assertEquals("8-12", two.rangeBefore)
        assertEquals(setOf(7L, 9L), two.rowIds)
        assertEquals(1, Plateau.dueReturns(listOf(two), listOf(item(9, "x")), now).size)
        assertEquals(setOf(7L), step.rowIds)
        val swap = step.copy(kind = StepKind.VARIANT.name, fromValue = "x", toValue = "y")
        assertEquals(1, Plateau.dueReturns(listOf(swap), listOf(item(7, "y")), now).size)
        assertEquals(0, Plateau.dueReturns(listOf(swap.copy(closedAt = 5)), listOf(item(7, "y")), now).size)
    }

    @Test
    fun `план до замены хранится вместе с упражнением`() {
        val back = SwapBack("bench-press", listOf(SwapBack.Plan(7, 4, 6, 180), SwapBack.Plan(12, 8, 12, 90)))
        assertEquals(back, SwapBack.parse(back.encode()))
        assertEquals(SwapBack("bench-press", emptyList()), SwapBack.parse("bench-press"))
    }

    @Test
    fun `рост описан за своё время и без ложного роста веса`() {
        // Год назад было 50 кг, потом перерыв: сравниваем только последние восемь недель.
        val h = listOf(session(364, sets(50.0, 10, 10)), session(56, sets(55.0, 10, 10)), session(28, sets(57.5, 10, 10)), session(0, sets(60.0, 10, 10)))
        val st = Plateau.status(TrackType.WEIGHT_REPS, h, now = now)
        assertEquals(Trend.RISING, st.trend)
        assertTrue(risingText(ex(), st), risingText(ex(), st).endsWith("до 60 кг за 4 недели.") || risingText(ex(), st) == "Рабочий вес с 55 до 60 кг за 8 недель.")
        val lighter = Plateau.status(TrackType.WEIGHT_REPS, listOf(session(6, sets(85.0, 7, 7, 7)), session(2, sets(72.5, 10, 10, 10))), now = now)
        assertEquals(Trend.RISING, lighter.trend)
        assertTrue(risingText(ex(), lighter).contains("с меньшим весом"))
        val plank = Plateau.status(TrackType.TIME, listOf(session(6, held(40, 30, 30)), session(2, held(40, 38, 36))), now = now)
        assertEquals(Trend.RISING, plank.trend)
        assertTrue(risingText(ex(TrackType.TIME), plank).contains("в сумме дольше"))
        val full = Plateau.status(TrackType.TIME, listOf(session(6, held(60, 60)), session(2, held(60, 60))), now = now, ceiling = 60)
        assertTrue(full.full)
    }

    @Test
    fun `совет о весе не спорит с направлением`() {
        fun advice(goal: Goal, week: Double) = WeightTrend.advice(goal, WeightTrend.verdict(goal, 80.0, week))
        assertTrue(advice(Goal.FAT_LOSS, 0.3).startsWith("Вес растёт, а цель похудеть."))
        assertTrue(advice(Goal.FAT_LOSS, -0.2).startsWith("Вес уходит медленнее цели."))
        assertTrue(advice(Goal.MUSCLE_GAIN, -0.3).startsWith("Вес падает, а цель набрать массу."))
        assertTrue(advice(Goal.MUSCLE_GAIN, 0.02).startsWith("Масса растёт медленнее цели."))
    }

    private val foods: List<Pair<String, String>> by lazy {
        val file = listOf("src/main/assets/data/foods.json", "app/src/main/assets/data/foods.json").map(::File).first { it.exists() }
        val list = JSONObject(file.readText()).getJSONArray("foods")
        List(list.length()) { list.getJSONObject(it).let { o -> o.getString("name") to o.optString("cat") } }
    }

    private fun find(q: String) = WordSearch.find(foods, q, { it.first }, { it.second }).map { it.first }

    @Test
    fun `еда находится по словам в любой форме`() {
        assertEquals("Гречка, варёная", find("гречка вареная").first())
        assertEquals("Рис белый, варёный", find("рис варёный").first())
        assertEquals("Макароны, варёные", find("макароны вареные").first())
        assertTrue("Куриное филе, варёное" in find("куриное филе вареное"))
        listOf(
            "курица" to "Куриное филе, сырое", "индейка" to "Филе индейки, сырое", "яйца" to "Яйцо куриное", "помидоры" to "Помидор",
            "огурцы" to "Огурец", "орехи" to "Грецкий орех", "картошка" to "Картофель, варёный", "свинина" to "Свиная вырезка, сырая",
            "бананы" to "Банан", "говядина" to "Говядина постная, сырая", "курица вареная" to "Куриное филе, варёное",
        ).forEach { (q, name) -> assertTrue("$q: ${find(q)}", name in find(q)) }
        assertFalse("Курага" in find("курица"))
        listOf("перцы" to "Перец болгарский", "тунца" to "Тунец в собственном соку", "творожок" to "Творог 5%", "куриная грудка" to "Куриное филе, сырое")
            .forEach { (q, name) -> assertTrue("$q: ${find(q)}", name in find(q)) }
        listOf("гречку", "гречки", "греча").forEach { q -> assertTrue("$q: ${find(q)}", find(q).isNotEmpty() && find(q).all { it.startsWith("Гречка") }) }
        // Похожее начало — ещё не та еда.
        listOf("варенье", "сало", "суши", "сырок", "морс").forEach { q -> assertTrue("$q: ${find(q)}", find(q).isEmpty()) }
        assertEquals(2, WordSearch.rank("куриные грудки", "Куриная грудка"))
        // По названию нет, но есть такая категория.
        assertTrue("Лосось, сырой" in find("рыба"))
        // Набирают по буквам: как и раньше, начало названия выше остальных.
        assertEquals("Творог 5%", find("творог 5").first())
        assertEquals(listOf("Молоко 2,5%", "Кефир 2,5%"), find("2,5%").take(2))
        assertTrue(find("ананас").isEmpty())
    }

    @Test
    fun `упражнение находится без ё и в любом порядке слов`() {
        assertEquals(2, WordSearch.rank("жим лежа", "Жим штанги лёжа"))
        assertEquals(0, WordSearch.rank("подъем", "Подъём штанги на бицепс"))
        assertNull(WordSearch.rank("присед", "Жим штанги лёжа"))
    }

    @Test
    fun `новые дни поста не меняют прошлое`() {
        val monday = LocalDate.of(2026, 12, 21).toEpochDay()
        val on = FastWeekPlan.change(emptyList(), setOf(DayOfWeek.MONDAY), monday)
        val s = FastSettings(weekdays = setOf(DayOfWeek.MONDAY), weekPlans = on)
        assertFalse(s.isFastDay(monday - 7))
        assertTrue(s.isFastDay(monday))
        assertTrue(s.isFastDay(monday + 7))
        // Выключили через три недели: прошлые понедельники остаются постом, сегодняшний — уже нет.
        val off = FastSettings(weekPlans = FastWeekPlan.change(on, emptySet(), monday + 21))
        assertTrue(off.isFastDay(monday + 14))
        assertFalse(off.isFastDay(monday + 21))
        assertFalse(off.anyFasting)
        // Нажали и передумали в тот же день — лишней записи нет.
        val again = FastWeekPlan.change(FastWeekPlan.change(on, setOf(DayOfWeek.FRIDAY), monday + 3), setOf(DayOfWeek.MONDAY), monday + 3)
        assertEquals(on, again)
        on.forEach { assertEquals(it, FastWeekPlan.decode(it.encode())) }
        assertEquals(FastWeekPlan(5, emptySet()), FastWeekPlan.decode(FastWeekPlan(5, emptySet()).encode()))
    }

    @Test
    fun `несколько кусков JSON подряд складываются`() {
        val rice = """{"name": "Рис", "kcal": 116, "protein": 2.2, "fat": 0.5, "carbs": 24.9}"""
        val meat = """{"name": "Курица", "kcal": 165, "protein": 31, "fat": 3.6, "carbs": 0}"""
        fun names(t: String) = (FoodJson.parse(t) as FoodJsonResult.Ok).foods.map { it.name }
        assertEquals(listOf("Рис", "Курица"), names("$rice\n$meat"))
        assertEquals(listOf("Рис", "Курица"), names("Завтрак:\n```json\n[$rice]\n```\nОбед:\n```json\n{\"products\": [$meat]}\n```"))
        assertEquals(listOf("Рис"), names("Значения [на 100 г]:\n$rice\nИсточник [1]."))
        assertEquals(listOf("Рис [белый]"), names(rice.replace("Рис", "Рис [белый]")))
        // Скобки и итог после списка — не продукты.
        assertEquals(listOf("Рис"), names("[$rice]\nМогу добавить поле {fiber}, если нужно."))
        assertEquals(listOf("Рис"), names("[$rice]\n{\"kcal\": 1500, \"protein\": 120, \"fat\": 50, \"carbs\": 150}"))
        assertTrue(FoodJson.parse("{\"kcal\": 1500, \"protein\": 12, \"fat\": 5, \"carbs\": 15}") is FoodJsonResult.Error)
        // Испорченный кусок не пропускаем молча.
        assertTrue(FoodJson.parse("$rice\n{\"name\": \"Курица\" \"kcal\" 165}") is FoodJsonResult.Error)
        assertTrue(FoodJson.parse("[$rice, {\"name\": \"Кур") is FoodJsonResult.Error)
    }

    @Test
    fun `последний день месяца засчитывается в цель по калориям`() {
        val t = NutritionCalculator.targets(com.trenapp.data.prefs.UserProfile())
        val last = LocalDate.of(2026, 12, 31).toEpochDay()
        fun done(today: Long) = MonthGoals.progress(
            MonthGoal(GoalType.KCAL, 20), today, emptyList(), listOf(today - 1, today).map { DayKcal(it, t.kcal.toDouble(), 0.0) }, emptyList(), t,
        ).done
        assertEquals(1, done(last - 5))
        assertEquals(2, done(last))
        // Сегодня уже засчитали: ещё одного дня в запасе нет.
        fun lastDay(before: Int) = MonthGoals.progress(
            MonthGoal(GoalType.KCAL, 20), last, emptyList(), (last - before..last).map { DayKcal(it, t.kcal.toDouble(), 0.0) }, emptyList(), t,
        )
        assertEquals(19, lastDay(18).done)
        assertFalse(lastDay(18).reachable)
        assertTrue(lastDay(19).reached)
    }

    @Test
    fun `добавка, отмеченная поздно вечером, остаётся у своей тренировки`() {
        val zone = ZoneOffset.UTC
        val day = LocalDate.of(2026, 12, 26).toEpochDay()
        fun at(h: Int) = LocalDate.ofEpochDay(day).atTime(h, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val s = SessionSpan(at(9), at(10))
        listOf(IntakeTiming.BEFORE, IntakeTiming.DURING, IntakeTiming.AFTER).forEach { t ->
            listOf(11, 22).forEach { h ->
                val (d, moment) = IntakeLink.placeAfter(t, s, day, day, at(h), zone) ?: (day to at(h))
                assertTrue("$t в $h", IntakeLink.belongsTo(t.name, moment, d, s, day, zone))
            }
        }
        // Уже записанный приём поправили на «до»: он не должен пропасть из списка.
        assertEquals(at(9), IntakeLink.fit(IntakeTiming.BEFORE, at(11), day, s, day, zone))
        assertNull(IntakeLink.fit(IntakeTiming.AFTER, at(11), day, s, day, zone))
        assertNull(IntakeLink.fit(IntakeTiming.NONE, at(11), day, s, day, zone))
        // Идущая тренировка и давняя: записываем как обычно.
        assertNull(IntakeLink.placeAfter(IntakeTiming.BEFORE, SessionSpan(at(9), null), day, day, at(10), zone))
        assertNull(IntakeLink.placeAfter(IntakeTiming.BEFORE, s, day, day + 3, at(9) + 3 * Plateau.DAY, zone))
        // Тренировка перешла за полночь: «до» относится к дню, когда она началась.
        val night = SessionSpan(at(23), at(23) + 2 * 3_600_000L)
        assertEquals(day to night.start, IntakeLink.placeAfter(IntakeTiming.BEFORE, night, day, day + 1, night.end!! + 60_000, zone))
    }

    @Test
    fun `отдых после последнего подхода не портит средний`() {
        val e = ex()
        val done = sets(60.0, 10, 10, 10).mapIndexed { i, s -> s.copy(completedAt = now + i * 200_000L, restSec = if (i == 2) 900 else 100) }
        val r = WorkoutResult(WorkoutSessionEntity(title = "", startedAt = now), listOf(ExerciseResult(e, done, false)))
        assertEquals(100, r.avgRestSec)
        val one = WorkoutResult(WorkoutSessionEntity(title = "", startedAt = now), listOf(ExerciseResult(e, done.takeLast(1), false)))
        assertNull(one.avgRestSec)
    }
}

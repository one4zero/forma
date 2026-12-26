package com.trenapp.domain

import com.trenapp.data.db.ProgramEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.Accent
import com.trenapp.data.model.BodyPart
import com.trenapp.data.model.Equipment
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.HomeGear
import com.trenapp.data.model.Level
import com.trenapp.data.model.Muscle
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Тренировки дома, акцент и то, что пока не по силам. */
class HomeTest {
    private val byId = Catalog.byId
    private val gears = (0 until 8).map { bits -> HomeGear.entries.filterIndexed { i, _ -> bits and (1 shl i) != 0 }.toSet() }

    private class Case(val goal: Goal, val exp: Experience, val days: Int, val setup: Setup, val p: GeneratedProgram) {
        override fun toString() = "$goal $exp $days $setup"
    }

    private fun build(goal: Goal, exp: Experience, days: Int, setup: Setup, tooMuch: (Exercise) -> Boolean = { false }) =
        Case(goal, exp, days, setup, ProgramGenerator.generate(goal, exp, days, Catalog.all, ConditioningLimits(exp != Experience.BEGINNER), setup, tooMuch))

    private fun cases(setups: List<Setup>): List<Case> = buildList {
        for (goal in Goal.entries) for (exp in Experience.entries) for (days in 2..6) for (s in setups) add(build(goal, exp, days, s))
    }

    private val home by lazy { cases(gears.flatMap { g -> Accent.entries.map { Setup(TrainPlace.HOME, g, it) } }) }
    private val gym by lazy { cases(Accent.entries.map { Setup(accent = it) }) }

    private fun load(c: Case): Map<Muscle, Double> =
        // Ходьба и интервалы мышцам не объём.
        Cooldown.load(
            c.p.days.flatMap { it.items }.filter { byId.getValue(it.exerciseId).bodyPart != BodyPart.CARDIO }
                .map { i -> byId.getValue(i.exerciseId).let { Triple(it.primary, it.secondary, i.sets) } },
        )

    private fun strength(d: PlannedDay) = d.items.map { byId.getValue(it.exerciseId) }.filter { it.bodyPart != BodyPart.CARDIO }

    @Test
    fun `every exercise has two pictures and home ids are real`() {
        assertEquals(emptySet<String>(), HomeKit.ids - byId.keys)
        assertEquals(emptySet<String>(), HomeKit.homeOnly - HomeKit.ids)
        assertEquals(emptySet<String>(), HomeKit.sided - byId.keys)
        val dir = listOf("src/main/assets/exercises", "app/src/main/assets/exercises").map(::File).first { it.exists() }
        val missing = Catalog.all.filter { e -> (1..2).any { !File(dir, "${e.id}_$it.webp").exists() } }.map { it.id }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun `home programs use only what is there and never leave a day short`() {
        for (c in home) {
            val slots = when (c.exp) { Experience.BEGINNER -> 5; Experience.INTERMEDIATE -> 6; Experience.ADVANCED -> 7 }
            assertEquals("$c", c.days, c.p.days.size)
            c.p.days.forEach { d ->
                val ids = d.items.map { it.exerciseId }
                assertEquals("$c ${d.name}: $ids", ids.size, ids.toSet().size)
                assertTrue("$c ${d.name}", ids.all { HomeKit.fits(byId.getValue(it), c.setup) })
                assertTrue("$c ${d.name}: $ids", strength(d).size in (if (c.setup.accent == Accent.EVEN) slots..slots else slots - 1..slots + 1))
                assertFalse("$c ${d.name}: резинка вокруг стоп сама не ставится", "band_row" in ids)
                assertTrue("$c ${d.name}: прыжки", ids.none { byId.getValue(it).highImpact })
                if (c.exp == Experience.BEGINNER) assertTrue("$c ${d.name}: $ids", strength(d).all { it.level == Level.BEGINNER || it.id == "sliding_leg_curl" })
            }
        }
    }

    @Test
    fun `every home week pushes, pulls and works the legs`() {
        for (c in home) {
            val w = load(c)
            fun sets(vararg m: Muscle) = m.maxOf { w[it] ?: 0.0 }
            assertTrue("$c грудь ${sets(Muscle.CHEST)}", sets(Muscle.CHEST) >= 4)
            assertTrue("$c спина $w", sets(Muscle.LATS, Muscle.UPPER_BACK) >= 4)
            assertTrue("$c квадрицепс $w", sets(Muscle.QUADS) >= 4)
            assertTrue("$c задняя поверхность $w", sets(Muscle.HAMSTRINGS) >= 3)
            assertTrue("$c ягодицы $w", sets(Muscle.GLUTES) in 4.0..36.0)
        }
    }

    @Test
    fun `home workouts take a sensible time`() {
        val cardio = Catalog.all.filter { it.trackType == TrackType.CARDIO }.map { it.id }.toSet()
        val timed = Catalog.all.filter { it.trackType == TrackType.TIME }.map { it.id }.toSet()
        val worst = home.flatMap { c -> c.p.days.map { ProgramGenerator.estimateMinutes(it.items, cardio, timed, home = true) to "$c ${it.name}" } }
        assertTrue("${worst.minBy { it.first }} ${worst.maxBy { it.first }}", worst.all { it.first in 25..100 })
    }

    @Test
    fun `accent gives its half more and never strips the other`() {
        for (c in gym + home) {
            if (c.setup.accent == Accent.EVEN) continue
            val even = build(c.goal, c.exp, c.days, c.setup.copy(accent = Accent.EVEN))
            val a = load(c); val b = load(even)
            val lower = listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.ABDUCTORS, Muscle.ADDUCTORS, Muscle.CALVES)
            val upper = listOf(Muscle.CHEST, Muscle.LATS, Muscle.UPPER_BACK, Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS, Muscle.BICEPS, Muscle.TRICEPS)
            fun sum(w: Map<Muscle, Double>, m: List<Muscle>) = m.sumOf { w[it] ?: 0.0 }
            val (mine, other) = if (c.setup.accent == Accent.LOWER) lower to upper else upper to lower
            assertTrue("$c: ${sum(a, mine)} против ${sum(b, mine)}", if (c.setup.accent == Accent.LOWER) sum(a, mine) >= sum(b, mine) else sum(a, mine) > sum(b, mine))
            if (c.setup.accent == Accent.LOWER) {
                // У опытных ягодицам и без акцента достаётся столько, что больше не нужно.
                val hips = listOf(Muscle.GLUTES, Muscle.ABDUCTORS)
                assertTrue("$c ягодицы: ${sum(a, hips)} против ${sum(b, hips)}", sum(a, hips) > sum(b, hips) || sum(b, hips) >= 24)
            }
            // Другая половина худеет, но не пропадает.
            assertTrue("$c: другая ${sum(a, other)} против ${sum(b, other)}", sum(a, other) >= sum(b, other) * 0.5)
            c.p.days.forEach { d -> assertEquals("$c ${d.name}", d.items.size, d.items.map { it.exerciseId }.toSet().size) }
            assertTrue("$c: ${c.p.days.map { strength(it).size }}", c.p.days.all { strength(it).size <= 8 })
        }
    }

    @Test
    fun `gym programs never contain home exercises unless the gym has nothing else`() {
        for (c in gym) {
            val ids = c.p.days.flatMap { d -> d.items.map { it.exerciseId } }
            assertEquals("$c", emptyList<String>(), ids.filter { it in HomeKit.homeOnly })
        }
    }

    @Test
    fun `too heavy a bar is replaced and pull-ups are earned`() {
        val woman = UserProfile(sex = Sex.FEMALE, birthYear = 1996, heightCm = 165, weightKg = 58.0, experience = Experience.BEGINNER)
        val man = UserProfile(sex = Sex.MALE, birthYear = 1996, heightCm = 180, weightKg = 85.0, experience = Experience.INTERMEDIATE)
        fun hard(p: UserProfile, pullUps: Int? = null) = Catalog.all.filter { Reach.tooMuch(it, p, pullUps) }.map { it.id }.toSet()
        assertTrue("${hard(woman)}", setOf("barbell_bench_press", "overhead_press", "pull_up").all { it in hard(woman) })
        // Гантели и тренажёры подъёмны всегда, а чего мы не знаем, о том молчим.
        assertTrue(hard(woman).all { byId.getValue(it).equipment in setOf(Equipment.BARBELL, Equipment.EZ_BAR) || it == "pull_up" })
        assertEquals(emptySet<String>(), hard(man))
        // Записи важнее анкеты.
        assertFalse("pull_up" in hard(woman, pullUps = 6))
        assertTrue("pull_up" in hard(man, pullUps = 3))
        assertTrue("pull_up" in hard(man.copy(weightKg = 110.0)))
        assertFalse(Reach.tooMuch(byId.getValue("overhead_press"), woman, null, lifted = setOf("overhead_press")))
        for (goal in Goal.entries) for (exp in Experience.entries) for (days in 2..6) {
            val p = woman.copy(experience = exp)
            val c = build(goal, exp, days, Setup()) { Reach.tooMuch(it, p, null) }
            val left = c.p.days.flatMap { d -> d.items.map { byId.getValue(it.exerciseId) } }.filter { Reach.tooMuch(it, p, null) }.map { it.id }.toSet()
            // Остаётся только то, чему в этом месте замены нет.
            assertTrue("$c: $left", left.isEmpty() || left.all { it in setOf("deadlift", "front_squat", "close_grip_bench_press") })
            assertTrue("$c", c.p.days.all { strength(it).size == when (exp) { Experience.BEGINNER -> 5; Experience.INTERMEDIATE -> 6; Experience.ADVANCED -> 7 } })
        }
    }

    @Test
    fun `swaps respect the place`() {
        val none = Setup(TrainPlace.HOME)
        val bands = Setup(TrainPlace.HOME, setOf(HomeGear.BAND))
        fun similar(id: String, s: Setup) = byId.getValue(id).let { e -> Similar.of(e, HomeKit.swaps(e, Catalog.all, s)).map { it.exercise.id } }
        assertTrue("backpack_row" in similar("barbell_row", none))
        assertTrue(similar("barbell_row", none).all { HomeKit.fits(byId.getValue(it), none) })
        assertTrue("band_row" in similar("backpack_row", bands))
        Catalog.all.filter { it.id !in HomeKit.homeOnly }.forEach { e ->
            assertTrue(e.id, similar(e.id, Setup()).none { it in HomeKit.homeOnly })
        }
        // Своё упражнение доступно везде: снаряд для него человек знает сам.
        assertTrue(HomeKit.fits(byId.getValue("leg_press").copy(isCustom = true), none))
    }

    @Test
    fun `ladders go only up`() {
        val none = Setup(TrainPlace.HOME)
        val bar = Setup(TrainPlace.HOME, setOf(HomeGear.BAR))
        assertEquals("push_up", HomeKit.harder("incline_push_up", Catalog.all, none)?.id)
        assertNull(HomeKit.harder("push_up", Catalog.all, none))
        assertNull(HomeKit.harder("band_pulldown", Catalog.all, none))
        assertEquals("negative_pull_up", HomeKit.harder("band_pulldown", Catalog.all, bar)?.id)
        val stuck = byId.getValue("bulgarian_split_squat")
        val next = Plateau.variantFor(stuck, HomeKit.swaps(stuck, Catalog.all, none), emptySet())
        assertTrue("${next?.id}", next == null || next.id !in setOf("bodyweight_squat", "reverse_lunge"))
        // Следующая ступень уже стоит в этом же дне: заменять на неё нечего, а прыгать через неё рано.
        assertNull(HomeKit.harder("incline_push_up", Catalog.all, none, here = setOf("incline_push_up", "push_up")))
        assertNull(HomeKit.harder("bodyweight_squat", Catalog.all, none, here = setOf("reverse_lunge")))
        // Застрявшему на лёгкой ступени трудная не замена, а резинку вокруг стоп программа сама не ставит.
        fun variant(id: String, s: Setup) = byId.getValue(id).let { Plateau.variantFor(it, HomeKit.swaps(it, Catalog.all, s), emptySet())?.id }
        assertNull(variant("negative_pull_up", bar))
        assertFalse(variant("incline_push_up", none) == "push_up")
        assertFalse(variant("prone_swimmer", Setup(TrainPlace.HOME, setOf(HomeGear.BAND))) == "band_row")
    }

    private fun sets(vararg reps: Int, kg: Double = 0.0) = reps.mapIndexed { i, r ->
        WorkoutSetEntity(sessionId = 1, exerciseId = "x", exerciseOrder = 0, setIndex = i, weight = kg, reps = r, isDone = true)
    }

    private fun suggest(id: String, last: List<WorkoutSetEntity>, max: Int, ctx: ProgressionContext, min: Int = 8) =
        Progression.suggest(byId.getValue(id), 3, min, max, last, false, null, ctx)

    @Test
    fun `without weights progress is reps, then a harder exercise`() {
        val top = sets(20, 20, 20)
        val once = suggest("incline_push_up", top, 20, ProgressionContext(harder = "Отжимания от пола"))
        assertEquals(0.0, once.weight!!, 0.0)
        assertTrue(once.message, "ещё раз" in once.message)
        val twice = suggest("incline_push_up", top, 20, ProgressionContext(harder = "Отжимания от пола", previous = top))
        assertTrue(twice.message, "пора заменить на «Отжимания от пола»" in twice.message)
        assertTrue(suggest("incline_push_up", top, 20, ProgressionContext(harder = "Отжимания от пола", effort = Effort.EASY)).message.contains("пора заменить"))
        // Выше ступени нет, а прибавлять нечего.
        val last = suggest("pike_push_up", sets(15, 15, 15), 15, ProgressionContext())
        assertTrue(last.message, "3 секунды" in last.message)
        val band = suggest("band_row", sets(25, 25, 25, kg = 10.0), 25, ProgressionContext())
        assertEquals(10.0, band.weight!!, 0.0)
        assertTrue(band.message, "резинку" in band.message)
    }

    @Test
    fun `a dumbbell exercise without dumbbells goes by reps`() {
        val ctx = ProgressionContext(noWeight = true, home = true)
        val first = Progression.suggest(byId.getValue("bulgarian_split_squat"), 3, 8, 20, emptyList(), false, 12.0, ctx)
        assertNull(first.weight)
        val next = suggest("bulgarian_split_squat", sets(12, 12, 11), 20, ctx)
        assertEquals(0.0, next.weight!!, 0.0)
        assertEquals(listOf(13, 13, 12), next.reps)
        // Раньше в зале был вес: дома без гантелей его не предлагаем.
        val gym = ctx.copy(carried = true)
        val away = suggest("bulgarian_split_squat", sets(10, 10, 10, kg = 16.0), 20, gym)
        assertEquals(0.0, away.weight!!, 0.0)
        assertEquals(listOf(20, 20, 20), away.reps)
        // После перерыва и в лёгкую неделю до двадцати не гоним.
        assertEquals(listOf(8, 8, 8), suggest("bulgarian_split_squat", sets(10, 10, 10, kg = 16.0), 20, gym.copy(gapDays = 200)).reps)
        assertEquals(listOf(8, 8, 8), suggest("bulgarian_split_squat", sets(10, 10, 10, kg = 16.0), 20, gym.copy(deload = DeloadKind.WEEK)).reps)
        // Верх взят: надеваем рюкзак. Вес рюкзака остаётся и растёт дальше.
        assertTrue("рюкзак" in suggest("bulgarian_split_squat", sets(20, 20, 20), 20, ctx).message)
        val bag = suggest("bulgarian_split_squat", sets(12, 12, 12, kg = 8.0), 20, ctx.copy(previous = sets(11, 11, 11, kg = 8.0)))
        assertEquals(8.0, bag.weight!!, 0.0)
        assertEquals(listOf(13, 13, 13), bag.reps)
        assertEquals(10.0, suggest("bulgarian_split_squat", sets(20, 20, 20, kg = 8.0), 20, ctx).weight!!, 0.0)
        // А без отметки «дома» ноль — это незаписанный вес, как и раньше.
        assertTrue("не был записан" in suggest("bulgarian_split_squat", sets(12, 12, 11), 20, ProgressionContext()).message)
    }

    @Test
    fun `light dumbbells are not jumped over and deload keeps them`() {
        val easy = suggest("lateral_raise", sets(20, 20, 20, kg = 6.0), 20, ProgressionContext(effort = Effort.EASY))
        assertEquals(6.0 + byId.getValue("lateral_raise").weightStep, easy.weight!!, 0.0)
        val heavy = suggest("barbell_bench_press", sets(10, 10, 10, kg = 80.0), 10, ProgressionContext(effort = Effort.EASY))
        assertEquals(85.0, heavy.weight!!, 0.0)
        val rest = suggest("lateral_raise", sets(15, 15, 15, kg = 4.0), 20, ProgressionContext(deload = DeloadKind.EXERCISE), min = 12)
        assertEquals(4.0, rest.weight!!, 0.0)
        assertEquals(listOf(10, 10, 10), rest.reps)
    }

    /** Тренировка: место, вес, повторы, были ли дома гантели. */
    private class Was(val home: Boolean, val kg: Double, val reps: Int, val bells: Boolean = false, val deload: Boolean = false)

    private fun gym(kg: Double, reps: Int, deload: Boolean = false) = Was(false, kg, reps, deload = deload)
    /** Дома с гантелями и дома без них: тогда вес — это рюкзак. */
    private fun bells(kg: Double, reps: Int, deload: Boolean = false) = Was(true, kg, reps, true, deload)
    private fun bare(kg: Double, reps: Int, deload: Boolean = false) = Was(true, kg, reps, false, deload)

    private val inGym = Setup(TrainPlace.GYM)
    private val withBells = Setup(TrainPlace.HOME, setOf(HomeGear.DUMBBELLS))
    private val without = Setup(TrainPlace.HOME, setOf(HomeGear.BAR))

    private fun past(vararg s: Was, now: Setup, id: String = "bulgarian_split_squat"): Past {
        val list = s.mapIndexed { i, w ->
            ExerciseSession(i.toLong(), 1_000L + i, sets(w.reps, w.reps, kg = w.kg).map { it.copy(deload = w.deload) }, fasting = false, home = w.home, dumbbells = w.bells)
        }
        return Past.of(byId.getValue(id), list, now)
    }

    private fun Past.last() = sessions.lastOrNull { !it.deload }?.sets?.first()?.let { it.weight to it.reps }

    @Test
    fun `each place goes on from its own weights`() {
        // Зал, две недели дома без гантелей, снова зал.
        assertEquals(16.0 to 10, past(gym(16.0, 10), bare(0.0, 15), bare(6.0, 16), now = inGym).last())
        // В зале этого ещё не делали: дома было без веса — ориентир по анкете, с гантелями — от них.
        assertNull(past(bare(0.0, 16), now = inGym).last())
        assertNull(past(bare(6.0, 16), now = inGym).last())
        assertEquals(10.0 to 12, past(bells(10.0, 12), now = inGym, id = "dumbbell_row").last())
        // Лёгкие домашние гантели зал не сбивают.
        assertEquals(30.0 to 8, past(gym(30.0, 8), bells(10.0, 20), bells(10.0, 20), now = inGym, id = "dumbbell_row").last())
        // Впервые дома: последний вес из зала.
        assertEquals(30.0 to 8, past(gym(24.0, 10), gym(30.0, 8), now = withBells, id = "dumbbell_row").last())
        // Дома без гантелей: сначала вес из зала снимаем, потом рюкзак — уже свой, даже надетый сразу.
        assertTrue(past(gym(16.0, 10), now = without).carried)
        listOf(past(gym(16.0, 10), bare(0.0, 20), bare(6.0, 12), now = without), past(gym(16.0, 10), bare(6.0, 12), now = without)).forEach {
            assertFalse(it.carried)
            assertEquals(6.0 to 12, it.last())
        }
        // Только зал: ничего не меняется, даже если вес не записывали или была разгрузка.
        assertEquals(3, past(gym(60.0, 8), gym(62.5, 8), gym(65.0, 6), now = inGym, id = "barbell_bench_press").sessions.size)
        assertEquals(0.0 to 12, past(gym(16.0, 10), gym(0.0, 12), now = inGym).last())
        assertEquals(1, past(gym(14.0, 10, deload = true), now = inGym).sessions.size)
    }

    @Test
    fun `gear changed while the home program stayed`() {
        // Гантелей не стало: их вес снимаем, и лёгкая неделя с ними этому не мешает.
        assertTrue(past(bells(16.0, 20), now = without, id = "goblet_squat").carried)
        assertTrue(past(bells(16.0, 20), bells(14.0, 10, deload = true), now = without).carried)
        assertFalse(past(bells(16.0, 20), bare(0.0, 20), now = without, id = "goblet_squat").carried)
        // Первый раз без них попал на лёгкую неделю: вес всё равно не возвращаем.
        assertTrue(past(bells(16.0, 10), bare(0.0, 8, deload = true), now = without).carried)
        // Гантели купили или вернулись к ним: последний вес с ними или ориентир, а не «вес не был записан».
        assertEquals(16.0 to 10, past(gym(16.0, 10), bare(0.0, 15), now = withBells).last())
        assertEquals(16.0 to 10, past(bells(16.0, 10), bare(0.0, 12), bare(6.0, 9), now = withBells).last())
        assertNull(past(bare(0.0, 15), now = withBells).last())
        assertEquals(12.0 to 9, past(gym(16.0, 10), bare(0.0, 15), bells(12.0, 9), now = withBells).last())
        // Застой с рюкзаком судим без прежних гантелей.
        assertEquals(3, past(bells(16.0, 12), bare(0.0, 20), bare(6.0, 8), bare(6.0, 9), now = without).sessions.size)
    }

    @Test
    fun `belt for pull ups stays in the gym`() {
        // Без отягощения подтягивания везде одни и те же.
        assertEquals(2, past(gym(0.0, 8), bare(0.0, 9), now = inGym, id = "pull_up").sessions.size)
        assertEquals(10.0 to 8, past(gym(10.0, 8), bare(0.0, 12), now = inGym, id = "pull_up").last())
        assertEquals(0.0 to 12, past(gym(10.0, 8), bare(0.0, 12), now = without, id = "pull_up").last())
        // Первый раз дома вес из зала тоже не предлагаем.
        val first = past(gym(10.0, 8), now = without, id = "pull_up")
        assertTrue(first.carried)
        val s = Progression.suggest(
            byId.getValue("pull_up"), 3, 5, 10, first.sessions.last().sets, false,
            ctx = ProgressionContext(home = true, carried = first.carried),
        )
        assertEquals(0.0, s.weight!!, 0.0)
        assertTrue(s.message, "Сегодня без веса" in s.message)
        // Дома с рюкзаком — а в зале ещё не подтягивались: от него и продолжаем.
        assertEquals(6.0 to 8, past(bare(6.0, 8), now = inGym, id = "pull_up").last())
        assertFalse(past(bare(6.0, 8), now = inGym, id = "pull_up").carried)
    }

    @Test
    fun `strength at home without dumbbells means more reps`() {
        val none = Setup(TrainPlace.HOME); val bells = Setup(TrainPlace.HOME, setOf(HomeGear.DUMBBELLS))
        fun range(id: String, s: Setup, first: Boolean = false) = ProgramGenerator.plan(byId.getValue(id), Goal.STRENGTH, Experience.INTERMEDIATE, first, s).let { it.repsMin to it.repsMax }
        assertEquals(8 to 20, range("bulgarian_split_squat", none, first = true))
        assertEquals(8 to 20, range("backpack_row", none, first = true))
        assertEquals(5 to 8, range("dumbbell_row", bells, first = true))
        val c = build(Goal.STRENGTH, Experience.INTERMEDIATE, 4, none)
        assertTrue(c.p.description, "8–25" in c.p.description && "Без гантелей руки" in c.p.description)
        val r = build(Goal.RECOMP, Experience.INTERMEDIATE, 4, bells)
        assertTrue(r.p.description, "Кардио дважды" in r.p.description && "Без гантелей" !in r.p.description)
    }

    private fun program(place: String = "", gear: String = "", accent: String = "") = ProgramEntity(
        id = 7, ruName = "П", ruDescription = "", goal = Goal.FITNESS.name, level = Experience.BEGINNER.name, daysPerWeek = 3,
        reentryWeeks = 0, createdAt = 1, startedAt = 1, place = place, gear = gear, accent = accent,
    )

    @Test
    fun `the program notices a new place, gear and accent`() {
        val p = UserProfile(goal = Goal.FITNESS, experience = Experience.BEGINNER, daysPerWeek = 3)
        // Собрана до 1.7.0: место не записано, это зал.
        assertEquals(emptyList<String>(), ProgramFit.changes(program(), p, listOf("leg_press")))
        assertEquals("7:FITNESS:BEGINNER:3:NONE", ProgramFit.fingerprint(program(), p))
        val atHome = p.copy(place = TrainPlace.HOME, gear = setOf(HomeGear.BAND))
        assertEquals(listOf("место: зал → дом"), ProgramFit.changes(program(), atHome, listOf("leg_press", "push_up")))
        // Место стёр телефон со старой версией: домашнюю программу узнаём по упражнениям.
        assertEquals(emptyList<String>(), ProgramFit.changes(program(), atHome, listOf("push_up", "glute_bridge")))
        assertEquals(emptyList<String>(), ProgramFit.changes(program("HOME", "BAND", "EVEN"), atHome))
        // Программу для зала из одних гантелей за домашнюю не принимаем, если гантелей дома нет.
        assertEquals(listOf("место: зал → дом"), ProgramFit.changes(program(), atHome, listOf("goblet_squat", "push_up")))
        // Место в профиле сменили, а программу оставили: веса в ней прежние.
        assertEquals(Setup(), ProgramFit.setupOf(program("GYM", "", "EVEN"), atHome, listOf("leg_press")))
        assertEquals(Setup.of(atHome), ProgramFit.setupOf(program(), atHome, listOf("push_up")))
        assertEquals(Setup.of(atHome), ProgramFit.setupOf(program("HOME", "DUMBBELLS", "EVEN"), atHome, listOf("push_up")))
        assertEquals(setOf(HomeGear.DUMBBELLS), ProgramFit.setupOf(program("HOME", "DUMBBELLS", "EVEN"), p, listOf("push_up")).gear)
        assertEquals(
            listOf("снаряжение: гантели → без снаряжения", "акцент: без акцента → ноги и ягодицы"),
            ProgramFit.changes(program("HOME", "DUMBBELLS", "EVEN"), atHome.copy(gear = emptySet(), accent = Accent.LOWER)),
        )
        // В зале домашнее снаряжение ни при чём.
        assertEquals(emptyList<String>(), ProgramFit.changes(program("GYM", "", "EVEN"), p.copy(gear = setOf(HomeGear.BAR))))
        assertEquals(Setup(), Setup.of(p.copy(gear = setOf(HomeGear.BAR))))
        assertTrue(ProgramFit.fingerprint(program(), atHome) != ProgramFit.fingerprint(program(), p))
    }

    @Test
    fun `home warm-up and cool-down need no machines`() {
        val text = (Warmup.steps(true) + Cooldown.steps(Muscle.entries.associateWith { 3.0 }, home = true)).joinToString(" ").lowercase()
        listOf("дорожк", "велотренаж", "эллипс", "гриф", "стойк", "скакалк").forEach { assertFalse(it, it in text) }
        assertEquals(Warmup.general, Warmup.steps(false))
    }

    @Test
    fun `one-sided sets count twice and the walk has its own fields`() {
        val set = sets(10).first()
        val one = WorkoutEstimate.setMs(TrackType.BODYWEIGHT_REPS, set, 8)
        assertEquals(one * 2, WorkoutEstimate.setMs(TrackType.BODYWEIGHT_REPS, set, 8, sided = true))
        assertEquals(listOf(CardioField.SPEED, CardioField.DISTANCE), CardioFields.of("brisk_walk"))
    }

    @Test
    fun `the top of the range without weight is not a plateau`() {
        val e = byId.getValue("incline_push_up")
        val week = 7 * 86_400_000L
        val now = 100 * week
        val s = (0 until 8).map { i -> ExerciseSession(i.toLong(), now - (8 - i) * week / 2, sets(20, 20, 20), fasting = false) }
        val full = Plateau.status(e.trackType, s, 0, Plateau.threshold(Goal.FITNESS), now, ceiling = 20)
        assertEquals(Trend.HOLDING, full.trend)
        val stuck = Plateau.status(e.trackType, s, 0, Plateau.threshold(Goal.FITNESS), now, ceiling = 30)
        assertEquals(Trend.STALLED, stuck.trend)
        // Тяжелее гантелей дома нет: верх диапазона с ними — тоже не застой, а прежний вес из зала — не упрёк.
        val row = byId.getValue("dumbbell_row")
        fun trend(home: Boolean, list: List<List<WorkoutSetEntity>>) = Plateau.status(
            row.trackType, list.mapIndexed { i, l -> ExerciseSession(i.toLong(), now - (list.size - i) * week / 2, l, fasting = false) }, 0, 3, now, ceiling = 20, home = home,
        ).trend
        val same = List(4) { sets(20, 20, 20, kg = 10.0) }
        assertEquals(Trend.HOLDING, trend(true, same))
        assertEquals(Trend.STALLED, trend(false, same))
        val after = listOf(sets(8, 8, 8, kg = 30.0)) + List(4) { sets(15, 15, 15, kg = 10.0) }
        assertEquals(Trend.STALLED, trend(true, after))
        assertEquals(Trend.DECLINING, trend(false, after))
    }

    @Test
    fun `advice for home and women appears only where it belongs`() {
        fun titles(p: UserProfile) = ProfileAdvice.forProfile(p, NutritionCalculator.targets(p)).map { it.title }
        val man = UserProfile(sex = Sex.MALE)
        assertFalse(titles(man).any { "Женск" in it || "Беремен" in it || "Дома" in it })
        val woman = man.copy(sex = Sex.FEMALE, place = TrainPlace.HOME)
        assertTrue(titles(woman).containsAll(listOf("Женские тренировки", "Беременность и после родов", "Дома вместо веса растёт трудность")))
        assertFalse("Беременность и после родов" in titles(woman.copy(birthYear = 1960)))
        assertNotNull(byId["negative_pull_up"])
    }
}

package com.trenapp.data.backup

import android.app.Application
import com.trenapp.data.db.AppDatabase
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.repo.toModel
import com.trenapp.domain.BodyMeasure
import com.trenapp.domain.BodySite
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.db.WorkoutSessionEntity
import com.trenapp.data.db.WorkoutSetEntity
import com.trenapp.data.model.MealType
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrackType
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.data.prefs.UserProfile
import com.trenapp.data.repo.eatenAt
import com.trenapp.domain.DayRange
import com.trenapp.domain.IntakeLink
import com.trenapp.domain.IntakeTiming
import com.trenapp.domain.MealPlan
import com.trenapp.domain.NutritionCalculator
import com.trenapp.domain.PeriodStats
import com.trenapp.domain.ProgramAdvisor
import com.trenapp.domain.ProgramFit
import com.trenapp.domain.SessionSpan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Выгрузка всех данных одним текстом для анализа в чате с ИИ (ChatGPT, Claude, Gemini):
 * профиль и норма, программа, тренировки по подходам, вес и замеры, питание по дням
 * со временем приёмов, вода и спортпит. Формат — Markdown: его хорошо читают и люди,
 * и модели. В начале — готовый запрос, чтобы ИИ сразу понял, что делать.
 */
class AiExport(private val app: Application, private val db: AppDatabase, private val store: ProfileStore) {
    // Каждый раз заново: приложение могло пережить перелёт в другой часовой пояс.
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val date = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val time = DateTimeFormatter.ofPattern("HH:mm")
    private val weekday = DateTimeFormatter.ofPattern("EE", Locale.forLanguageTag("ru"))

    /** @param days за сколько последних дней; null — за всё время */
    suspend fun build(days: Int?): String = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        val fromDay = days?.let { today.minusDays(it.toLong() - 1) } ?: LocalDate.ofEpochDay(0)
        val fromMs = fromDay.atStartOfDay(zone).toInstant().toEpochMilli()
        val profile = store.profile.first()
        val fast = store.fastSettings.first()
        val workouts = db.workoutDao()
        val sessions = workouts.finishedSince(fromMs)
        val firstDay = (if (days == null) sessions else workouts.finishedSince(0)).minOfOrNull { it.startedAt }?.let(::day)
        val sets = workouts.doneSetsSince(fromMs).groupBy { it.sessionId }
        val exerciseIds = (sets.values.flatten().map { it.exerciseId } + programExerciseIds()).distinct()
        val exercises = if (exerciseIds.isEmpty()) emptyMap() else db.exerciseDao().getByIds(exerciseIds).associateBy { it.id }
        val body = db.bodyMetricDao().since(fromDay.toEpochDay())
        val tape = db.bodyMeasureDao().since(fromDay.toEpochDay()).map { it.toModel() }
        val diary = db.diaryDao()
        val meals = diary.mealsBetween(fromDay.toEpochDay(), today.toEpochDay())
        val water = diary.waterBetween(fromDay.toEpochDay(), today.toEpochDay())
        // Для спортпита нужно знать тренировки чуть раньше периода: приём «после» вчерашней.
        val spans = workouts.finishedSince(fromMs - 24 * 3600_000L).map { SessionSpan(it.startedAt, it.finishedAt) } +
            listOfNotNull(workouts.getUnfinished()?.let { SessionSpan(it.startedAt, null) })

        buildString {
            header(this, today, fromDay, days)
            profile(this, profile, body)
            summary(this, sessions, meals, body, profile, days, firstDay, fromDay, today)
            val tracked = exercises.mapValues { (_, e) -> e.name to (TrackType.entries.firstOrNull { it.name == e.trackType } ?: TrackType.WEIGHT_REPS) }
            program(this, tracked)
            body(this, body, tape)
            workouts(this, sessions, sets, tracked)
            nutrition(this, meals, water, profile, fast, fromDay, today)
            supplements(this, meals, spans)
        }
    }

    /** Пишет текст в файл в кэше приложения: его отдаём другим приложениям через «Поделиться». */
    suspend fun writeShareFile(text: String): File = withContext(Dispatchers.IO) {
        val dir = File(app.cacheDir, "export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        File(dir, fileName()).apply { writeText(text) }
    }

    fun fileName(): String = "KuwatUp-data-${LocalDate.now()}.txt"

    private suspend fun programExerciseIds(): List<String> {
        val program = db.programDao().getActive() ?: return emptyList()
        return db.programDao().getDays(program.id).flatMap { db.programDao().getDayExercises(it.id) }.map { it.exerciseId }
    }

    private fun header(out: StringBuilder, today: LocalDate, from: LocalDate, days: Int?) {
        out.appendLine("# KuwatUp: мои данные о тренировках, питании и весе")
        out.appendLine()
        out.appendLine(
            "Выгружено ${today.format(date)} в ${java.time.LocalTime.now().format(time)}. " +
                (if (days != null) "Период: последние $days дней, с ${from.format(date)}." else "Период: всё время.") +
                " Часовой пояс телефона: $zone.",
        )
        out.appendLine()
        out.appendLine("## Запрос")
        out.appendLine()
        out.appendLine(
            "Это выгрузка из моего приложения для тренировок. Проанализируй её и ответь по-русски: " +
                "1) растут ли рабочие веса и повторы в базовых упражнениях, где застой; " +
                "2) хватает ли объёма, частоты и отдыха для моей цели; " +
                "3) как я соблюдаю норму калорий и белка, в какие дни и приёмы пищи срываюсь; " +
                "4) как меняется вес тела и замеры и соответствует ли это цели; " +
                "5) три-пять конкретных изменений в тренировках и питании на ближайшие две недели. " +
                "Если для вывода не хватает данных, так и скажи.",
        )
        out.appendLine()
        out.appendLine("## Как читать")
        out.appendLine()
        out.appendLine("- Вес снаряда и тела в кг, энергия в ккал, белки (Б), жиры (Ж) и углеводы (У) в граммах, вода в мл.")
        out.appendLine("- Подход записан как «вес × повторы». «Отдых» — сколько секунд реально отдыхал после подхода.")
        out.appendLine("- Длительность тренировки — без пауз. Разминочные подходы не записываются.")
        out.appendLine("- «Пульс 128/151» у кардио — средний и максимальный пульс за подход, уд/мин (с часов или нагрудного датчика).")
        out.appendLine("- «Легко», «нормально», «тяжело» после упражнения — как оно прошло по моим ощущениям.")
        out.appendLine("- «Разгрузка» — упражнение специально сделано легче (минус 10 % веса); «лёгкая неделя» — так всю неделю.")
        out.appendLine("- «Дома» — тренировка дома со своим снаряжением: веса и повторы с тренировками в зале напрямую не сравнивай.")
        out.appendLine("- «В пост» — тренировка между рассветом и закатом в день поста, без еды и воды. В дни поста еда — сухур до рассвета и ифтар после заката.")
        out.appendLine("- Время приёма пищи — когда запись внесли или когда я его указал. «Время не указано» — запись задним числом.")
        out.appendLine("- Норма калорий и БЖУ рассчитана приложением по формуле Миффлина — Сан Жеора с поправкой на цель.")
        out.appendLine()
    }

    private fun profile(out: StringBuilder, p: UserProfile, body: List<BodyMetricEntity>) {
        val t = NutritionCalculator.targets(p)
        out.appendLine("## Профиль")
        out.appendLine()
        out.appendLine("- Пол: ${if (p.sex == Sex.MALE) "мужской" else "женский"}, возраст ${p.age}, рост ${p.heightCm} см, вес ${num(p.weightKg)} кг")
        out.appendLine("- Цель: ${p.goal.title}. Опыт: ${p.experience.title}. Перерыв в тренировках перед началом: ${p.trainingBreak.title}")
        out.appendLine(
            "- Тренируюсь: " + (if (p.place == TrainPlace.HOME) "дома, ${ProgramFit.gearText(p.gear)}" else "в зале") + ProgramAdvisor.accentText(p.accent),
        )
        out.appendLine("- Тренировок в неделю по плану: ${p.daysPerWeek}. Бытовая активность: ${p.activity.title}")
        out.appendLine(
            "- Норма в день: ${t.kcal} ккал (поддержание ${t.maintenance}, базовый обмен ${t.bmr}), " +
                "Б ${t.protein}, Ж ${t.fat}, У ${t.carbs}, клетчатка ${t.fiber} г, вода ${t.waterMl} мл",
        )
        out.appendLine("- Отдых между подходами по умолчанию: ${p.restTimerSec} с")
        if (body.none { it.weight != null }) out.appendLine("- Взвешиваний за период нет, вес взят из профиля")
        out.appendLine()
    }

    private fun summary(
        out: StringBuilder,
        sessions: List<WorkoutSessionEntity>,
        meals: List<MealEntryEntity>,
        body: List<BodyMetricEntity>,
        p: UserProfile,
        days: Int?,
        /** День самой первой тренировки в приложении; null — их ещё не было. */
        firstDay: LocalDate?,
        from: LocalDate,
        today: LocalDate,
    ) {
        out.appendLine("## Коротко за период")
        out.appendLine()
        // Как в «Средних показателях»: считаем с первой тренировки, а не с начала периода, когда приложения ещё не было.
        val perWeek = firstDay?.let { PeriodStats.perWeek(sessions.size, DayRange(from.toEpochDay(), today.toEpochDay()), it.toEpochDay()) } ?: 0.0
        out.appendLine("- Тренировок: ${sessions.size}, в среднем ${num(perWeek)} в неделю")
        val byDay = meals.groupBy { it.epochDay }
        // Дни, когда еду записывали полностью: от 800 ккал. Остальные — вероятно, недозаписанные.
        val full = byDay.filterValues { it.sumOf { m -> m.kcal } >= 800 }
        if (full.isNotEmpty()) {
            val t = NutritionCalculator.targets(p)
            val kcal = full.values.map { it.sumOf { m -> m.kcal } }.average()
            val protein = full.values.map { it.sumOf { m -> m.protein } }.average()
            out.appendLine(
                "- Питание записано полностью в ${full.size} из ${byDay.size} дней с записями. В эти дни в среднем " +
                    "${kcal.roundToInt()} ккал при норме ${t.kcal}, белок ${protein.roundToInt()} г при норме ${t.protein}",
            )
        } else {
            out.appendLine("- Дней с полностью записанным питанием (от 800 ккал) нет")
        }
        val weights = body.filter { it.weight != null }
        if (weights.size >= 2) {
            val a = weights.first()
            val b = weights.last()
            out.appendLine(
                "- Вес: ${num(a.weight!!)} кг (${LocalDate.ofEpochDay(a.epochDay).format(date)}) → ${num(b.weight!!)} кг " +
                    "(${LocalDate.ofEpochDay(b.epochDay).format(date)}), взвешиваний ${weights.size}",
            )
        }
        if (days == null && sessions.isNotEmpty()) out.appendLine("- Первая тренировка в приложении: ${day(sessions.first().startedAt).format(date)}")
        if (days != null) out.appendLine("- Начало периода: ${from.format(date)}")
        out.appendLine()
    }

    private suspend fun program(out: StringBuilder, names: Map<String, Pair<String, TrackType>>) {
        val dao = db.programDao()
        val program = dao.getActive() ?: return
        out.appendLine("## Текущая программа: ${program.name}")
        out.appendLine()
        if (program.description.isNotBlank()) {
            out.appendLine(program.description)
            out.appendLine()
        }
        dao.getDays(program.id).forEach { d ->
            out.appendLine("- День ${d.dayIndex + 1}, ${d.name}" + (if (d.focus.isNotBlank()) " (${d.focus})" else "") + ":")
            dao.getDayExercises(d.id).forEach { e ->
                val (name, track) = names[e.exerciseId] ?: (e.exerciseId to TrackType.WEIGHT_REPS)
                val range = com.trenapp.domain.rangeText(e.repsMin, e.repsMax)
                val rest = if (e.restSec > 0) ", отдых ${e.restSec} с" else ""
                val plan = when (track) {
                    TrackType.CARDIO -> "$range мин"
                    TrackType.TIME -> "${e.sets} × $range с$rest"
                    else -> "${e.sets} × $range повт.$rest"
                }
                out.appendLine("  - $name: $plan")
            }
        }
        out.appendLine()
    }

    private fun body(out: StringBuilder, body: List<BodyMetricEntity>, tape: List<BodyMeasure>) {
        if (body.isEmpty() && tape.isEmpty()) return
        out.appendLine("## Вес тела и замеры")
        out.appendLine()
        val weights = body.associate { it.epochDay to it.weight }
        val measures = tape.associate { it.day to it.cm }
        val days = (weights.keys + measures.keys).sorted()
        val cols = (
            listOf<Pair<String, (Long) -> Double?>>("Вес, кг" to { weights[it] }) +
                BodySite.entries.map { s -> "${s.title}, см" to { day: Long -> measures[day]?.get(s) } }
            ).filter { (_, get) -> days.any { get(it) != null } }
        out.appendLine("| Дата | " + cols.joinToString(" | ") { it.first } + " |")
        out.appendLine("|---|" + cols.joinToString("") { "---|" })
        days.forEach { d ->
            out.appendLine("| ${LocalDate.ofEpochDay(d).format(date)} | " + cols.joinToString(" | ") { (_, get) -> get(d)?.let(::num).orEmpty() } + " |")
        }
        out.appendLine()
    }

    private fun workouts(
        out: StringBuilder,
        sessions: List<WorkoutSessionEntity>,
        sets: Map<Long, List<WorkoutSetEntity>>,
        exercises: Map<String, Pair<String, TrackType>>,
    ) {
        out.appendLine("## Тренировки")
        out.appendLine()
        if (sessions.isEmpty()) {
            out.appendLine("За период завершённых тренировок нет.")
            out.appendLine()
            return
        }
        sessions.forEach { s ->
            val start = Instant.ofEpochMilli(s.startedAt).atZone(zone)
            val minutes = ((s.finishedAt ?: s.startedAt) - s.startedAt - s.pausedMs).coerceAtLeast(0) / 60_000
            out.appendLine("### ${start.format(date)} (${start.format(weekday)}), ${start.format(time)}, «${s.title}»")
            out.appendLine()
            val extra = buildList {
                add("длительность $minutes мин")
                if (s.pausedMs >= 60_000) add("пауза ${s.pausedMs / 60_000} мин")
                add("разминка ${if (s.warmupDone) "да" else "нет"}")
                add("заминка ${if (s.cooldownDone) "да" else "нет"}")
                if (s.home) add("дома")
                if (s.fasting) add("в пост")
            }
            out.appendLine(extra.joinToString(", ").replaceFirstChar { it.uppercase() } + ".")
            if (s.note.isNotBlank()) out.appendLine("Заметка: ${s.note}")
            var volume = 0.0
            sets[s.id].orEmpty().groupBy { it.exerciseOrder }.toSortedMap().values.forEach { list ->
                val (name, track) = exercises[list.first().exerciseId] ?: (list.first().exerciseId to TrackType.WEIGHT_REPS)
                val done = list.sortedBy { it.setIndex }
                volume += done.sumOf { it.weight * it.reps }
                val line = when (track) {
                    TrackType.WEIGHT_REPS -> done.joinToString(", ") { "${num(it.weight)} × ${it.reps}" }
                    TrackType.BODYWEIGHT_REPS -> done.joinToString(", ") {
                        if (it.weight > 0) "+${num(it.weight)} кг × ${it.reps}" else "${it.reps} повт."
                    }
                    TrackType.TIME -> done.joinToString(", ") { "${it.durationSec} с" }
                    TrackType.CARDIO -> done.joinToString(", ") { cardio(it) }
                }
                val rests = done.map { it.restSec }.filter { it > 0 }
                val notes = listOfNotNull(
                    "разгрузка".takeIf { done.any { it.deload } },
                    com.trenapp.domain.Effort.of(done.mapNotNull { it.rpe }.maxOrNull())?.title?.lowercase(),
                )
                out.appendLine(
                    "- $name: $line" + (if (rests.isNotEmpty()) ". Отдых: ${rests.joinToString(", ")} с" else "") +
                        (if (notes.isNotEmpty()) ". " + notes.joinToString(", ").replaceFirstChar { it.uppercase() } else ""),
                )
            }
            if (volume > 0) out.appendLine("Тоннаж: ${volume.roundToInt()} кг.")
            out.appendLine()
        }
    }

    private fun cardio(s: WorkoutSetEntity): String = buildList {
        if (s.durationSec > 0) add("${(s.durationSec + 30) / 60} мин")
        if (s.distanceM > 0) add("${num(s.distanceM / 1000)} км")
        if (s.speedKmh > 0) add("${num(s.speedKmh)} км/ч")
        if (s.incline > 0) add("наклон ${num(s.incline)} %")
        if (s.level > 0) add("уровень ${num(s.level)}")
        if (s.hrAvg != null && s.hrMax != null) add("пульс ${s.hrAvg}/${s.hrMax}")
    }.joinToString(" ").ifBlank { "без данных" }

    private fun nutrition(
        out: StringBuilder,
        meals: List<MealEntryEntity>,
        water: List<com.trenapp.data.db.WaterEntryEntity>,
        p: UserProfile,
        fast: com.trenapp.domain.FastSettings,
        from: LocalDate,
        to: LocalDate,
    ) {
        out.appendLine("## Питание по дням")
        out.appendLine()
        val firstDay = maxOf(from.toEpochDay(), (meals.minOfOrNull { it.epochDay } ?: to.toEpochDay()))
        val fastDays = (firstDay..to.toEpochDay()).filter { fast.isFastDay(it) }
        if (fastDays.isNotEmpty()) {
            out.appendLine(
                "Дни поста (без еды и воды от рассвета до заката): " +
                    fastDays.joinToString(", ") { LocalDate.ofEpochDay(it).format(date) } +
                    (fast.city?.let { c ->
                        // Свою точку не называем: файл уходит в чужой сервис, а она может стоять у дома.
                        if (com.trenapp.domain.Cities.all.any { it.name == c.name }) " Время считается для города ${c.name}." else " Время считается по своим координатам."
                    } ?: ""),
            )
            out.appendLine()
        }
        val byDay = meals.groupBy { it.epochDay }
        val waterByDay = water.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.ml } }
        val days = (byDay.keys + waterByDay.keys).sorted()
        if (days.isEmpty()) {
            out.appendLine("За период записей питания нет.")
            out.appendLine()
            return
        }
        val t = NutritionCalculator.targets(p)
        out.appendLine(
            "Норма: ${t.kcal} ккал, Б ${t.protein}, Ж ${t.fat}, У ${t.carbs}, клетчатка ${t.fiber} г, вода ${t.waterMl} мл. " +
                "Вода в таблице — чистая вода плюс жидкость из напитков. Клетчатка — по средним значениям базы продуктов.",
        )
        out.appendLine()
        out.appendLine("| Дата | Ккал | Б | Ж | У | Клетч. | Вода, мл | Записей |")
        out.appendLine("|---|---|---|---|---|---|---|---|")
        days.forEach { d ->
            val list = byDay[d].orEmpty()
            val ml = (waterByDay[d] ?: 0) + list.sumOf { it.waterMl }.roundToInt()
            val dt = LocalDate.ofEpochDay(d)
            out.appendLine(
                "| ${dt.format(date)} ${dt.format(weekday)} | ${list.sumOf { it.kcal }.roundToInt()} | ${list.sumOf { it.protein }.roundToInt()} | " +
                    "${list.sumOf { it.fat }.roundToInt()} | ${list.sumOf { it.carbs }.roundToInt()} | ${list.sumOf { it.fiber }.roundToInt()} | " +
                    "$ml | ${list.size} |",
            )
        }
        out.appendLine()
        out.appendLine("### Что ел по дням")
        out.appendLine()
        days.filter { byDay[it].orEmpty().isNotEmpty() }.forEach { d ->
            val dt = LocalDate.ofEpochDay(d)
            // В пост приёмы называются так же, как в дневнике: сухур, ифтар, перекус, поздний ужин.
            val plan = if (fast.isFastDay(d)) MealPlan.fasting(null) else MealPlan.NORMAL
            out.appendLine("**${dt.format(date)} (${dt.format(weekday)})**")
            byDay.getValue(d).sortedWith(compareBy({ it.eatenAt(zone) == null }, { it.createdAt })).forEach { e ->
                val at = e.eatenAt(zone)?.format(time) ?: "время не указано"
                val meal = plan.title(plan.slot(e.mealType))
                val amount = if (e.portion.isNotBlank()) "${e.portion}, ${num(e.grams)} г" else "${num(e.grams)} г"
                out.appendLine(
                    "- $at, $meal: ${e.name}, $amount — ${e.kcal.roundToInt()} ккал, Б ${num(e.protein)}, Ж ${num(e.fat)}, У ${num(e.carbs)}" +
                        (if (e.fiber > 0) ", клетч. ${num(e.fiber)}" else ""),
                )
            }
            waterByDay[d]?.let { out.appendLine("- Вода: $it мл") }
            out.appendLine()
        }
    }

    private fun supplements(out: StringBuilder, meals: List<MealEntryEntity>, spans: List<SessionSpan>) {
        val list = meals.filter { it.mealType == MealType.SUPPLEMENTS.name }
        if (list.isEmpty()) return
        out.appendLine("## Спортпит и добавки")
        out.appendLine()
        out.appendLine("Время относительно тренировки: указано мной или определено по времени записи (за 3 часа до начала, во время, 3 часа после конца).")
        out.appendLine()
        list.sortedBy { it.createdAt }.forEach { e ->
            val dt = LocalDate.ofEpochDay(e.epochDay)
            val at = e.eatenAt(zone)?.format(time)
            val timing = IntakeLink.resolve(e.timing, e.createdAt, e.epochDay, spans, zone)
            out.appendLine(
                "- ${dt.format(date)}" + (at?.let { " $it" } ?: "") + ": ${e.name}" +
                    if (timing != IntakeTiming.NONE) ", ${timing.title}" else "",
            )
        }
        out.appendLine()
    }

    private fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun num(v: Double): String {
        val r = Math.round(v * 10) / 10.0
        return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString().replace('.', ',')
    }
}

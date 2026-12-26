package com.trenapp.domain

import com.trenapp.data.model.Accent
import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.Sex
import com.trenapp.data.model.TrainPlace
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.UserProfile

enum class AdviceKind { TRAINING, NUTRITION, RECOVERY }

/** Тема совета: по ней экран выбирает значок. */
enum class AdviceTopic { PROTEIN, CALORIES, SCALE, STRENGTH, ROUTINE, TECHNIQUE, SLEEP, EASY }

data class Advice(val kind: AdviceKind, val title: String, val text: String, val topic: AdviceTopic)

/** Какую схему тренировок предложит генератор программы. */
object ProgramAdvisor {
    fun splitName(days: Int, setup: Setup): String = when {
        days <= 3 -> "Всё тело"
        // Дома тяги мало, на отдельные дни «тяни» и «толкай» её не хватит.
        setup.home -> "Верх / низ"
        days == 4 -> "Верх / низ"
        days == 5 -> "Верх / низ + Тяни / толкай / ноги"
        else -> "Тяни / толкай / ноги ×2"
    }

    fun accentText(accent: Accent): String = if (accent == Accent.EVEN) "" else ". Акцент: ${accent.title}"

    /** Упражнений только на руки без гантелей нет, и лучше сказать об этом сразу. */
    fun armsText(setup: Setup): String = if (setup.noDumbbells) ". Без гантелей руки работают вместе с грудью и спиной" else ""

    fun repScheme(goal: Goal, setup: Setup): String = if (setup.home) homeScheme(goal, setup) else when (goal) {
        Goal.STRENGTH -> "Первое базовое 4–6 повторений, остальные базовые 6–8, изоляция 8–12"
        Goal.MUSCLE_GAIN -> "Базовые 6–10 повторений, изоляция 10–15"
        Goal.RECOMP -> "Базовые 6–10 повторений, изоляция 10–15, кардио дважды в неделю"
        Goal.FAT_LOSS -> "Базовые 8–12 повторений, изоляция 12–15, кардио после силовой"
        Goal.FITNESS -> "Базовые 10–12 повторений, изоляция 12–15"
    }

    /** Без веса у каждого упражнения свои повторы: их даёт каталог, от цели они не зависят. */
    private fun homeScheme(goal: Goal, setup: Setup): String = when (goal) {
        Goal.STRENGTH -> "С весом ${if (setup.noDumbbells) "8–25" else "5–15"} повторений. Без тяжёлых весов сила растёт медленнее, чем со штангой"
        Goal.MUSCLE_GAIN -> "С весом 8–25 повторений. Дома мышцы растут и с небольшим весом, если последние повторы даются тяжело"
        Goal.RECOMP -> "С весом 8–25 повторений, последние даются тяжело. Кардио дважды в неделю"
        Goal.FAT_LOSS -> "С весом 10–25 повторений, последние даются тяжело. Быстрая ходьба после силовой или в другое время дня"
        Goal.FITNESS -> "С весом 10–20 повторений, с запасом в 2–3 повтора"
    }
}

/** Рекомендации, которые зависят только от профиля (без истории тренировок). */
object ProfileAdvice {
    /**
     * @param reentryDaysLeft сколько дней осталось облегчённого режима у активной программы;
     * null — программы ещё нет, тогда совет о возвращении показывается по анкете.
     */
    fun forProfile(p: UserProfile, targets: NutritionTargets, reentryDaysLeft: Int? = null): List<Advice> = buildList {
        val reentryActive = if (reentryDaysLeft == null) p.trainingBreak != TrainingBreak.NONE else reentryDaysLeft > 0
        if (reentryActive) {
            add(
                Advice(
                    AdviceKind.TRAINING,
                    if (reentryDaysLeft != null) {
                        // Число стоит в конце: ключ скрытого совета — заголовок без цифр, и от числа он меняться не должен.
                        "Облегчённый режим, осталось дней: $reentryDaysLeft"
                    } else {
                        "Первые ${p.trainingBreak.reentryWeeks} недели — облегчённый режим"
                    },
                    "После перерыва делайте 2 рабочих подхода вместо 3–4 и оставляйте 3–4 повтора в запасе. " +
                        "Связки восстанавливаются медленнее мышц, поэтому веса возвращайте постепенно.",
                    AdviceTopic.EASY,
                ),
            )
        }
        when (NutritionCalculator.safeGoal(p)) {
            Goal.RECOMP -> {
                add(
                    Advice(
                        AdviceKind.NUTRITION,
                        "Белок ${targets.protein} г в день",
                        "Чтобы жир уходил, а мышцы росли, нужны три вещи: небольшой дефицит (${targets.kcal} ккал), " +
                            "много белка и прибавка весов на тренировках. Белок распределите на 3–5 приёмов пищи.",
                        AdviceTopic.PROTEIN,
                    ),
                )
                add(
                    Advice(
                        AdviceKind.TRAINING,
                        "Смотрите не только на весы",
                        "При рельефе вес меняется мало: жир уходит, мышцы прибавляются. Прогресс видно по талии, " +
                            "фото и рабочим весам. Если за месяц не растут веса и не уменьшается талия, " +
                            "уберите 100–150 ккал.",
                        AdviceTopic.SCALE,
                    ),
                )
            }
            Goal.FAT_LOSS -> add(
                Advice(
                    AdviceKind.NUTRITION,
                    "Дефицит ${targets.maintenance - targets.kcal} ккал",
                    "Безопасный темп — 0,5–1% веса тела в неделю. Если две-три недели стоят и вес, и талия, " +
                        "уберите ещё 100–150 ккал или добавьте 2–3 тысячи шагов.",
                    AdviceTopic.CALORIES,
                ),
            )
            Goal.MUSCLE_GAIN -> add(
                Advice(
                    AdviceKind.NUTRITION,
                    "Профицит без лишнего жира",
                    "Цель — плюс 0,25–0,5% веса в неделю. Быстрее растёт в основном жир.",
                    AdviceTopic.CALORIES,
                ),
            )
            Goal.STRENGTH -> add(
                Advice(
                    AdviceKind.TRAINING,
                    "База в начале тренировки",
                    "Приседания, жимы и тяги делайте первыми, пока нервная система свежая. Отдых 2–4 минуты.",
                    AdviceTopic.STRENGTH,
                ),
            )
            Goal.FITNESS -> add(
                Advice(
                    AdviceKind.TRAINING,
                    "Регулярность важнее веса",
                    "Лучший результат даёт стабильный график. Пропустили тренировку — просто продолжайте со следующей.",
                    AdviceTopic.ROUTINE,
                ),
            )
        }
        if (p.experience == Experience.BEGINNER) {
            add(
                Advice(
                    AdviceKind.TRAINING,
                    "Сначала техника",
                    "Первые недели берите вес, с которым все повторы выглядят одинаково. Открывайте карточку упражнения перед подходом.",
                    AdviceTopic.TECHNIQUE,
                ),
            )
        }
        if (p.place == TrainPlace.HOME) {
            add(
                Advice(
                    AdviceKind.TRAINING,
                    "Дома вместо веса растёт трудность",
                    "Сначала прибавляйте повторы. Дошли до верха диапазона во всех подходах — опускайтесь медленнее, 3 секунды, " +
                        "и держите паузу внизу. Потом берите упражнение сложнее или рюкзак: литр воды — это килограмм.",
                    AdviceTopic.STRENGTH,
                ),
            )
        }
        if (p.sex == Sex.FEMALE) {
            add(
                Advice(
                    AdviceKind.TRAINING,
                    "Женские тренировки",
                    "Число подходов и повторов от пола не зависит: мышцы у женщин растут в той же доле, что у мужчин. " +
                        "Отличается начало: ${if (p.place == TrainPlace.HOME) "" else "пока пустой гриф тяжёл, программа берёт гантели и тренажёры, а "}" +
                        "вместо подтягиваний ставит упражнения, которые к ним готовят. Акцент на ноги и ягодицы выбирают там же, где собирают программу.",
                    AdviceTopic.STRENGTH,
                ),
            )
            if (p.age in 16..50) {
                add(
                    Advice(
                        AdviceKind.RECOVERY,
                        "Беременность и после родов",
                        "Согласуйте нагрузку с врачом. Оставляйте запас 3–4 повтора и не задерживайте дыхание. Если лёжа на спине " +
                            "кружится голова или подташнивает, смените положение. Кровотечение, подтекание вод, болезненные " +
                            "схватки, боль в груди или животе, головокружение, головная боль, одышка ещё до нагрузки, слабость, " +
                            "из-за которой трудно держать равновесие, отёк или боль в икре — остановитесь и обратитесь к врачу. После родов сначала без прыжков, планок и скручиваний. Норма калорий здесь " +
                            "беременность и кормление не учитывает, худеть в это время не нужно.",
                        AdviceTopic.EASY,
                    ),
                )
            }
        }
        add(
            Advice(
                AdviceKind.RECOVERY,
                "Сон 7–9 часов",
                "Мышцы растут во время отдыха. Недосып снижает силу и мешает сжигать жир.",
                AdviceTopic.SLEEP,
            ),
        )
    }
}


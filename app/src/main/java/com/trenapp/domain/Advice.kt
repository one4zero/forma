package com.trenapp.domain

import com.trenapp.data.model.Experience
import com.trenapp.data.model.Goal
import com.trenapp.data.model.TrainingBreak
import com.trenapp.data.prefs.UserProfile

enum class AdviceKind { TRAINING, NUTRITION, RECOVERY }

/** Тема совета: по ней экран выбирает значок. */
enum class AdviceTopic { PROTEIN, CALORIES, SCALE, STRENGTH, ROUTINE, TECHNIQUE, SLEEP, EASY }

data class Advice(val kind: AdviceKind, val title: String, val text: String, val topic: AdviceTopic)

/** Какую схему тренировок предложит генератор программы. */
object ProgramAdvisor {
    fun splitName(days: Int): String = when {
        days <= 3 -> "Всё тело"
        days == 4 -> "Верх / низ"
        days == 5 -> "Верх / низ + Тяни / толкай / ноги"
        else -> "Тяни / толкай / ноги ×2"
    }

    fun repScheme(goal: Goal): String = when (goal) {
        Goal.STRENGTH -> "Первое базовое 4–6 повторений, остальные базовые 6–8, изоляция 8–12"
        Goal.MUSCLE_GAIN -> "Базовые 6–10 повторений, изоляция 10–15"
        Goal.RECOMP -> "Базовые 6–10 повторений, изоляция 10–15, кардио дважды в неделю"
        Goal.FAT_LOSS -> "Базовые 8–12 повторений, изоляция 12–15, кардио после силовой"
        Goal.FITNESS -> "Базовые 10–12 повторений, изоляция 12–15"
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
                        "Облегчённый режим ещё ${reentryDaysLeft} ${daysWord(reentryDaysLeft)}"
                    } else {
                        "Первые ${p.trainingBreak.reentryWeeks} недели — облегчённый режим"
                    },
                    "После перерыва делайте 2 рабочих подхода вместо 3–4 и оставляйте 3–4 повтора в запасе. " +
                        "Связки восстанавливаются медленнее мышц, поэтому веса возвращайте постепенно.",
                    AdviceTopic.EASY,
                ),
            )
        }
        when (p.goal) {
            Goal.RECOMP -> {
                add(
                    Advice(
                        AdviceKind.NUTRITION,
                        "Белок ${targets.protein} г в день",
                        "Чтобы жир уходил, а мышцы росли, нужны три вещи: небольшой дефицит (${targets.kcal} ккал), " +
                            "много белка и прибавка весов в зале. Белок распределите на 3–5 приёмов пищи.",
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
                    "Безопасный темп — 0,5–1% веса тела в неделю. Если вес стоит 2 недели, " +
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

private fun daysWord(n: Int) = when {
    n % 10 == 1 && n % 100 != 11 -> "день"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "дня"
    else -> "дней"
}

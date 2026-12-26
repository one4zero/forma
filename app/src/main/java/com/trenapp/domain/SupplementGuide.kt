package com.trenapp.domain

import com.trenapp.i18n.t
import com.trenapp.i18n.uncap
import com.trenapp.data.prefs.UserProfile
import kotlin.math.roundToInt

/** Короткая рекомендация к одной добавке: сколько и когда. Показываем там, где приём записывают. */
data class IntakeGuide(val dose: String, val text: String)

object SupplementGuide {
    /** Работают, только если принимать каждый день: о пропуске таких напоминаем. */
    val DAILY = listOf(Supplement.CREATINE, Supplement.OMEGA3, Supplement.VITAMIN_D) + Supplement.VITAMINS

    /** Больше этого креатина в день смысла нет, г. */
    const val CREATINE_ENOUGH = 5

    private const val WINDOW_DAYS = 7
    private const val HABIT_DAYS = 3

    /**
     * Что сегодня ещё не приняли. Настроек нет: добавка считается вашей, если за прошлые 7 дней
     * её отмечали хотя бы 3 дня. Бросили принимать — подсказка через несколько дней уйдёт сама.
     *
     * @param taken дни приёма по каждой добавке
     * @param adult до 18 лет про креатин не напоминаем: он только с врачом. Витамины мог назначить врач, они остаются
     */
    fun due(taken: Map<Supplement, Set<Long>>, today: Long, adult: Boolean = true): List<Supplement> = DAILY.filter { s ->
        val days = taken[s].orEmpty()
        (adult || s != Supplement.CREATINE) && today !in days && days.count { it in today - WINDOW_DAYS until today } >= HABIT_DAYS
    }

    /** «Сегодня ещё не приняли: креатин, омега-3». null — напоминать не о чем. */
    fun dueText(due: List<Supplement>): String? =
        if (due.isEmpty()) null else t("Сегодня ещё не приняли: ") + due.joinToString(", ") { it.inText }

    private val Supplement.inText: String
        get() = title.uncap()

    /**
     * @param proteinLeft сколько белка осталось до нормы в этот день, г
     * @param creatineToday сколько креатина уже записано в этот день, г
     * @param fastDay пост: есть и пить можно только после заката
     */
    fun of(s: Supplement, profile: UserProfile, proteinLeft: Int, creatineToday: Int, fastDay: Boolean): IntakeGuide {
        if (profile.age < 18) {
            return IntakeGuide(t("До 18 лет только с врачом"), t("Основа в этом возрасте — обычная еда и сон. Добавки обсудите с врачом."))
        }
        val guide = when (s) {
            Supplement.PROTEIN -> IntakeGuide(
                if (proteinLeft > 0) t("До нормы не хватает {0} г белка", proteinLeft) else t("Белка сегодня уже хватает"),
                if (proteinLeft > 0) t("Порция 30 г порошка даёт около 22 г. Время не важно, важен белок за весь день.") else t("Протеин сегодня не обязателен."),
            )
            Supplement.GAINER -> if (Plateau.inDeficit(NutritionCalculator.safeGoal(profile))) {
                IntakeGuide(t("Для вашей цели не нужен"), t("Это в основном сахар и крахмал: калории быстро уйдут за норму. Белок лучше добрать едой или протеином."))
            } else {
                IntakeGuide(t("Если едой не добираете калории"), t("Порция заменяет перекус. Удобно после тренировки."))
            }
            Supplement.CREATINE -> if (creatineToday >= CREATINE_ENOUGH) {
                IntakeGuide(t("На сегодня хватит: уже {0} г", creatineToday), t("Больше 5 г в день пользы не прибавит."))
            } else {
                IntakeGuide(
                    t("3–5 г каждый день"),
                    t("В любое время, в дни без тренировки тоже. Загрузка не нужна. При болезнях почек только после врача."),
                )
            }
            Supplement.BCAA -> IntakeGuide(t("Не нужны, если белка хватает"), t("Они уже есть в мясе, яйцах, твороге и протеине."))
            Supplement.PREWORKOUT -> IntakeGuide(
                t("За 30–60 минут до тренировки"),
                t("Для вашего веса до {0} мг кофеина за раз, сверьтесь с этикеткой. Не позже чем за 8 часов до сна. " +
                    "Не подходит при высоком давлении, аритмии и беременности.", SupplementAdvice.caffeineMg(profile.weightKg)),
            )
            Supplement.ISOTONIC -> IntakeGuide(t("Для кардио дольше часа"), t("На обычной силовой хватает воды."))
            Supplement.OMEGA3 -> IntakeGuide(
                t("250–500 мг EPA и DHA в день"),
                t("Вместе с едой. Смотрите сумму EPA и DHA на этикетке, а не вес капсулы. Если едите жирную рыбу дважды в неделю, не нужна. " +
                    "При болезнях сердца сначала спросите врача."),
            )
            Supplement.VITAMIN_D -> IntakeGuide(
                t("{0}–2000 МЕ в день", vitaminD(profile)),
                t("С едой, где есть жир. {0} МЕ — норма на день. Больше — после анализа на 25(OH)D или по совету врача.", vitaminD(profile)),
            )
            Supplement.MULTIVITAMIN -> IntakeGuide(
                t("Одна таблетка в день"), t("Полезны, когда еда однообразная или калорий мало. Обычную еду не заменяют."),
            )
            Supplement.MAGNESIUM -> IntakeGuide(
                t("100–250 мг в день"), t("Если редко едите крупы, орехи и зелень. Больше 250 мг в добавках может слабить. При болезнях почек только после врача."),
            )
            Supplement.ZINC -> IntakeGuide(t("До 15 мг в день"), t("Вместе с едой. Долго принимать больше 25 мг не стоит: мешает усваивать медь."))
            Supplement.IRON -> IntakeGuide(t("Только по анализу"), t("Лишнее железо вредно. Сначала сдайте ферритин, дозу подберёт врач."))
            Supplement.CALCIUM -> IntakeGuide(t("До 500 мг за раз"), t("Если мало сыра, творога и молока. Не вместе с железом: мешает ему усвоиться."))
            Supplement.VITAMIN_C -> IntakeGuide(t("100–200 мг в день"), t("Обычно хватает овощей и фруктов. Большие дозы от простуды не защищают."))
        }
        return if (fastDay && s in DAILY) guide.copy(text = guide.text + t(" В пост — после заката, вместе с едой.")) else guide
    }

    /** Норма витамина D в МЕ: после 65 лет она больше. */
    fun vitaminD(profile: UserProfile): Int = Micro.D.shown(Micro.D.norm(profile)).roundToInt()

    /** Граммы креатина в записи дневника; порцию из базы продуктов по весу не разобрать, считаем её обычной. */
    fun creatineGrams(name: String, grams: Double): Int =
        SupplementCalc.parts(Supplement.CREATINE, name, grams)?.powder ?: if (grams <= 20) grams.roundToInt() else CREATINE_ENOUGH
}

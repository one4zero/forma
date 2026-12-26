package com.trenapp.domain

import com.trenapp.data.model.Goal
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
     */
    fun due(taken: Map<Supplement, Set<Long>>, today: Long): List<Supplement> = DAILY.filter { s ->
        val days = taken[s].orEmpty()
        today !in days && days.count { it in today - WINDOW_DAYS until today } >= HABIT_DAYS
    }

    /** «Сегодня ещё не приняли: креатин, омега-3». null — напоминать не о чем. */
    fun dueText(due: List<Supplement>): String? =
        if (due.isEmpty()) null else "Сегодня ещё не приняли: " + due.joinToString(", ") { it.inText }

    private val Supplement.inText: String
        get() = title.replaceFirstChar { it.lowercase() }

    /**
     * @param proteinLeft сколько белка осталось до нормы в этот день, г
     * @param creatineToday сколько креатина уже записано в этот день, г
     * @param fastDay пост: есть и пить можно только после заката
     */
    fun of(s: Supplement, profile: UserProfile, proteinLeft: Int, creatineToday: Int, fastDay: Boolean): IntakeGuide {
        if (profile.age < 18) {
            return IntakeGuide("До 18 лет только с врачом", "Основа в этом возрасте — обычная еда и сон. Добавки обсудите с врачом.")
        }
        val guide = when (s) {
            Supplement.PROTEIN -> IntakeGuide(
                if (proteinLeft > 0) "До нормы не хватает $proteinLeft г белка" else "Белка сегодня уже хватает",
                if (proteinLeft > 0) "Порция 30 г порошка даёт около 22 г. Время не важно, важен белок за весь день." else "Протеин сегодня не обязателен.",
            )
            Supplement.GAINER -> if (profile.goal == Goal.FAT_LOSS || profile.goal == Goal.RECOMP) {
                IntakeGuide("Для вашей цели не нужен", "Это в основном сахар и крахмал: калории быстро уйдут за норму. Белок лучше добрать едой или протеином.")
            } else {
                IntakeGuide("Если едой не добираете калории", "Порция заменяет перекус. Удобно после тренировки.")
            }
            Supplement.CREATINE -> if (creatineToday >= CREATINE_ENOUGH) {
                IntakeGuide("На сегодня хватит: уже $creatineToday г", "Больше 5 г в день пользы не прибавит.")
            } else {
                IntakeGuide(
                    "3–5 г каждый день",
                    "В любое время, в дни без тренировки тоже. Загрузка не нужна. При болезнях почек только после врача.",
                )
            }
            Supplement.BCAA -> IntakeGuide("Не нужны, если белка хватает", "Они уже есть в мясе, яйцах, твороге и протеине.")
            Supplement.PREWORKOUT -> IntakeGuide(
                "За 30–60 минут до тренировки",
                "Для вашего веса до ${SupplementAdvice.caffeineMg(profile.weightKg)} мг кофеина за раз, сверьтесь с этикеткой. Не позже чем за 8 часов до сна. " +
                    "Не подходит при высоком давлении, аритмии и беременности.",
            )
            Supplement.ISOTONIC -> IntakeGuide("Для кардио дольше часа", "На обычной силовой хватает воды.")
            Supplement.OMEGA3 -> IntakeGuide(
                "250–500 мг EPA и DHA в день",
                "Вместе с едой. Смотрите сумму EPA и DHA на этикетке, а не вес капсулы. Если едите жирную рыбу дважды в неделю, не нужна. " +
                    "При болезнях сердца сначала спросите врача.",
            )
            Supplement.VITAMIN_D -> IntakeGuide(
                "${vitaminD(profile)}–2000 МЕ в день",
                "С едой, где есть жир. ${vitaminD(profile)} МЕ — норма на день. Больше — после анализа на 25(OH)D или по совету врача.",
            )
            Supplement.MULTIVITAMIN -> IntakeGuide(
                "Одна таблетка в день", "Полезны, когда еда однообразная или калорий мало. Обычную еду не заменяют.",
            )
            Supplement.MAGNESIUM -> IntakeGuide(
                "100–250 мг в день", "Если редко едите крупы, орехи и зелень. Больше 250 мг в добавках может слабить. При болезнях почек только после врача.",
            )
            Supplement.ZINC -> IntakeGuide("До 15 мг в день", "Вместе с едой. Долго принимать больше 25 мг не стоит: мешает усваивать медь.")
            Supplement.IRON -> IntakeGuide("Только по анализу", "Лишнее железо вредно. Сначала сдайте ферритин, дозу подберёт врач.")
            Supplement.CALCIUM -> IntakeGuide("До 500 мг за раз", "Если мало сыра, творога и молока. Не вместе с железом: мешает ему усвоиться.")
            Supplement.VITAMIN_C -> IntakeGuide("100–200 мг в день", "Обычно хватает овощей и фруктов. Большие дозы от простуды не защищают.")
        }
        return if (fastDay && s in DAILY) guide.copy(text = guide.text + " В пост — после заката, вместе с едой.") else guide
    }

    /** Норма витамина D в МЕ: после 65 лет она больше. */
    fun vitaminD(profile: UserProfile): Int = Micro.D.shown(Micro.D.norm(profile)).roundToInt()

    /** Граммы креатина в записи дневника; порцию из базы продуктов по весу не разобрать, считаем её обычной. */
    fun creatineGrams(name: String, grams: Double): Int =
        SupplementCalc.parts(Supplement.CREATINE, name, grams)?.powder ?: if (grams <= 20) grams.roundToInt() else CREATINE_ENOUGH
}

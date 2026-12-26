package com.trenapp.domain

import com.trenapp.data.model.Goal
import com.trenapp.data.prefs.UserProfile
import java.time.LocalDate
import java.time.Month
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class SupplementKind { PROTEIN, CREATINE, CAFFEINE, VITAMIN_D, OMEGA3, ELECTROLYTES, SKIP, DOCTOR }

data class SupplementTip(val kind: SupplementKind, val title: String, val text: String)

/**
 * Добавки с доказанной пользой для тренировок, с дозой под человека.
 * Только то, что подтверждено исследованиями. Остальное собрано в «можно не покупать».
 */
object SupplementAdvice {

    /** [avgProtein] — средний белок за последние дни с записями в дневнике, null — записей мало. */
    fun tips(profile: UserProfile, proteinTarget: Int, avgProtein: Double?, today: LocalDate = LocalDate.now()): List<SupplementTip> {
        if (profile.age < 18) {
            return listOf(
                SupplementTip(
                    SupplementKind.DOCTOR,
                    "До 18 лет — только с врачом",
                    "В вашем возрасте основа — обычная еда, сон и белок из продуктов. " +
                        "Креатин, кофеин и спортивные добавки обсудите с врачом.",
                ),
            )
        }
        return buildList {
            add(proteinTip(proteinTarget, avgProtein, NutritionCalculator.safeGoal(profile)))
            add(
                SupplementTip(
                    SupplementKind.CREATINE,
                    "Креатин моногидрат: 3–5 г в день",
                    "Самая изученная добавка для силы и мышц. Каждый день, в любое время, можно с едой. " +
                        "Загрузка не нужна: через 3–4 недели эффект тот же. Вес может прибавить 1–2 кг за счёт воды " +
                        "в мышцах, это не жир. При болезнях почек — только после врача.",
                ),
            )
            val caffeine = caffeineMg(profile.weightKg)
            add(
                SupplementTip(
                    SupplementKind.CAFFEINE,
                    "Кофеин перед тренировкой: около $caffeine мг",
                    "3 мг на кг веса, но не больше 300 мг, за 30–60 минут до тренировки, это ${cups(caffeine)}. Не позже чем за 8 часов " +
                        "до сна и не больше 400 мг за день вместе с чаем и колой. Не подходит при высоком давлении, " +
                        "аритмии и беременности.",
                ),
            )
            val winter = today.month in setOf(Month.OCTOBER, Month.NOVEMBER, Month.DECEMBER, Month.JANUARY, Month.FEBRUARY, Month.MARCH, Month.APRIL)
            add(
                SupplementTip(
                    SupplementKind.VITAMIN_D,
                    "Витамин D: ${SupplementGuide.vitaminD(profile)}–2000 МЕ в день",
                    (if (winter) "Сейчас солнца мало, и его часто не хватает. " else "Нужен, если мало бываете на солнце. ") +
                        "Принимайте с едой, где есть жир. Точнее подобрать дозу поможет анализ на 25(OH)D.",
                ),
            )
            add(
                SupplementTip(
                    SupplementKind.OMEGA3,
                    "Омега-3, если мало рыбы",
                    "Если жирная рыба бывает реже двух раз в неделю: 250–500 мг EPA и DHA в день. " +
                        "Смотрите сумму EPA и DHA на этикетке, а не вес капсулы. При болезнях сердца сначала спросите врача.",
                ),
            )
            add(
                SupplementTip(
                    SupplementKind.ELECTROLYTES,
                    "Изотоник — только для долгого кардио",
                    "Нужен, если кардио дольше часа или вы сильно потеете. На обычной силовой хватает воды.",
                ),
            )
            add(
                SupplementTip(
                    SupplementKind.SKIP,
                    "Можно не покупать",
                    "BCAA, если белка хватает: они ничего не добавляют. Жиросжигатели и бустеры тестостерона " +
                        "не работают или небезопасны. Глютамин для роста мышц бесполезен.",
                ),
            )
        }
    }

    private fun proteinTip(target: Int, avg: Double?, goal: Goal): SupplementTip {
        val per = 22 // белка в порции 30 г порошка
        if (avg == null) {
            return SupplementTip(
                SupplementKind.PROTEIN,
                "Протеин — если не добираете белок",
                "Ваша норма — $target г белка в день. Нужен, только если едой её добрать не получается. " +
                    "Порция 30 г порошка даёт около $per г белка. Записывайте еду несколько дней, и здесь появится расчёт.",
            )
        }
        val gap = target - avg
        return if (gap > 15) {
            val portions = ceil(gap / per).toInt().coerceIn(1, 3)
            SupplementTip(
                SupplementKind.PROTEIN,
                "Протеин: $portions ${ruPlural(portions, "порция", "порции", "порций")} в день",
                "За последние дни в среднем ${avg.roundToInt()} г белка при норме $target г, не хватает около " +
                    "${gap.roundToInt()} г. Порция 30 г порошка даёт около $per г белка: удобно после тренировки или как перекус." +
                    if (goal == Goal.FAT_LOSS || goal == Goal.RECOMP) " При дефиците калорий белок особенно важен: он сохраняет мышцы." else "",
            )
        } else {
            SupplementTip(
                SupplementKind.PROTEIN,
                "Протеин не обязателен",
                "Белка хватает из еды: в среднем ${avg.roundToInt()} г при норме $target г. Протеин — просто удобная еда, не необходимость.",
            )
        }
    }

    /** Кофеин перед тренировкой: 3 мг на кг, не больше 300 мг. */
    fun caffeineMg(weightKg: Double): Int = ((weightKg * 3 / 10).roundToInt() * 10).coerceAtMost(300)

    private fun cups(mg: Int): String {
        val cups = (mg / 90.0 * 2).roundToInt() / 2.0
        val text = if (cups % 1.0 == 0.0) cups.toInt().toString() else cups.toString().replace('.', ',')
        return "примерно $text ${if (cups <= 1.0) "чашка" else if (cups < 5) "чашки" else "чашек"} кофе"
    }
}

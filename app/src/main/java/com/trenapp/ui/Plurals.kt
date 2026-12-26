package com.trenapp.ui

/** Русское склонение после числа: 1 подход, 2 подхода, 5 подходов. */
fun plural(n: Int, one: String, few: String, many: String): String {
    val n100 = n % 100
    val n10 = n % 10
    return when {
        n100 in 11..14 -> many
        n10 == 1 -> one
        n10 in 2..4 -> few
        else -> many
    }
}

fun exercisesCount(n: Int) = "$n ${plural(n, "упражнение", "упражнения", "упражнений")}"
fun setsCount(n: Int) = "$n ${plural(n, "подход", "подхода", "подходов")}"
fun minutesCount(n: Int) = "$n ${plural(n, "минута", "минуты", "минут")}"
fun aboutMinutes(n: Int) = "около $n ${plural(n, "минуты", "минут", "минут")}"
/** «2 ч 51 мин», «51 мин», «2 ч». */
fun hoursMinutes(n: Int) = listOfNotNull("${n / 60} ч".takeIf { n >= 60 }, "${n % 60} мин".takeIf { n % 60 > 0 || n < 60 }).joinToString(" ")
fun workoutsCount(n: Int) = "$n ${plural(n, "тренировка", "тренировки", "тренировок")}"

package com.trenapp.ui

import com.trenapp.i18n.plural
import com.trenapp.i18n.t

fun exercisesCount(n: Int) = "$n ${plural(n, "упражнение", "упражнения", "упражнений")}"
fun setsCount(n: Int) = "$n ${plural(n, "подход", "подхода", "подходов")}"
fun minutesCount(n: Int) = "$n ${plural(n, "минута", "минуты", "минут")}"
fun aboutMinutes(n: Int) = t("около {0} {1}", n, plural(n, "минуты", "минут", "минут"))
/** «2 ч 51 мин», «51 мин», «2 ч». */
fun hoursMinutes(n: Int) = listOfNotNull(t("{0} ч", n / 60).takeIf { n >= 60 }, t("{0} мин", n % 60).takeIf { n % 60 > 0 || n < 60 }).joinToString(" ")
fun workoutsCount(n: Int) = "$n ${plural(n, "тренировка", "тренировки", "тренировок")}"

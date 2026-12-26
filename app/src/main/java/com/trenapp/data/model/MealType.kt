package com.trenapp.data.model

import com.trenapp.i18n.k
import com.trenapp.i18n.tr


enum class MealType(private val ruTitle: String) {
    BREAKFAST(k("Завтрак")),
    LUNCH(k("Обед")),
    DINNER(k("Ужин")),
    /** Перекус в день поста, между ифтаром и поздним ужином ([SNACK]). В обычный день это просто перекус. */
    FAST_SNACK(k("Перекус")),
    SNACK(k("Перекус")),
    SUPPLEMENTS(k("Спортпит и добавки")),
    ;

    val title: String get() = tr(ruTitle)
}

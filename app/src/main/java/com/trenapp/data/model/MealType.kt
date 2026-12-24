package com.trenapp.data.model

enum class MealType(val title: String) {
    BREAKFAST("Завтрак"),
    LUNCH("Обед"),
    DINNER("Ужин"),
    /** Перекус в день поста, между ифтаром и поздним ужином ([SNACK]). В обычный день это просто перекус. */
    FAST_SNACK("Перекус"),
    SNACK("Перекус"),
    SUPPLEMENTS("Спортпит и добавки"),
}

package com.trenapp.domain

import kotlin.math.abs

/** Встроенный продукт и то, во что его мог превратить человек. */
object SeedFood {
    /** Названия, которые сменила сама база: прежнее и нынешнее. */
    private val renamed = mapOf("Пицца, в среднем" to "Пицца с сыром", "Пельмени, варёные" to "Пельмени с говядиной, варёные")

    private fun now(name: String): String = renamed[name] ?: name

    /** Поправили цифры по этикетке, а не сделали из продукта базы другой: витамины базы ему подходят. */
    fun same(name: String, kcal: Double, otherName: String, otherKcal: Double): Boolean =
        now(name) == now(otherName) && abs(kcal - otherKcal) <= maxOf(kcal, otherKcal) * 0.2
}

package com.trenapp.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Где стоит слой значка. Поворот в градусах, сдвиг и подъём — в половинах ширины карты, y вверх.
 * @param fill докуда налита эмаль; 2 — вся
 * @param glow свет изнутри; null — как в покое
 */
data class BadgeLayerPose(
    val rot: Float = 0f,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val lift: Float = 0f,
    val fill: Float = 2f,
    val wave: Float = 0f,
    val glow: Float? = null,
)

/**
 * Кадр значка, углы в градусах.
 * @param yaw поворот вокруг вертикали: 180 — оборотом к зрителю
 * @param tiltX наклон света: им отвечает на наклон телефона металл
 * @param glint откуда светит бегущий блик и насколько он силён
 */
data class BadgePose(
    val yaw: Float = 0f,
    val pitch: Float = 0f,
    val tiltX: Float = -3f,
    val tiltY: Float = -3f,
    val zoom: Float = 1f,
    val alpha: Float = 1f,
    val glint: Float = 138f,
    val glintPower: Float = 0f,
    val layers: Map<String, BadgeLayerPose> = emptyMap(),
) {
    /** Виден оборот: порядок слоёв меняется на обратный. */
    val back: Boolean get() = cos(yaw * PI / 180) * cos(pitch * PI / 180) < 0
}

/**
 * Движение эмалевых значков. Формулы один в один те же, что в tools/badges/src: там их подбирали глазами,
 * а BadgeMotionTest сверяет перенос по числам.
 */
object BadgeMotion {
    /** Сколько длится получение, с: оборот, мягкая остановка, своё движение, блик по кромке. */
    const val REVEAL = 1.55f

    private class Own(val at: Double, val pose: (Double) -> Map<String, BadgeLayerPose>)

    private val own: Map<String, Own> = mapOf(
        // гиря качнулась на хвате
        "w1" to Own(.78) { u -> base(rot = swing(u, 8.5, 3.0, 9.2)) },
        // гантель качнулась на гранях и встала
        "w10" to Own(.70) { u -> base(rot = -swing(u, 10.0, 3.6, 9.6) * calm(u, .5)) },
        // бирка и ключ качнулись навстречу
        "w50" to Own(.62) { u -> mapOf("tag" to layer(rot = swing(u, 10.0, 3.0, 8.2) * calm(u, .5)), "key" to layer(rot = -swing(u, 16.0, 3.0, 9.4) * calm(u, .5))) },
        // блин докрутился до цифры
        "w100" to Own(.42) { u -> base(rot = 108 * spring(u, .74, 8.2)) },
        // трос потянул, плиты поднялись и мягко легли
        "w250" to Own(.70) { u -> mapOf("stack" to layer(dy = .074 * (ease(span(u, 0.0, .32)) - ease(span(u, .40, .92))))) },
        // муфта закрыла разрыв последнего звена
        "s4" to Own(.74) { u ->
            val k = calm(u, .50, .80) * spring(u, .62, 12.0)
            mapOf("link" to layer(dx = -.32 * k, lift = .03 * maxOf(k, 0.0)))
        },
        // последнее звено защёлкнулось
        "s12" to Own(.74) { u ->
            val k = spring(u, .62, 13.0)
            mapOf("link" to layer(rot = -78 * k, dx = .030 * k, dy = .075 * k, lift = .05 * maxOf(k, 0.0)))
        },
        // четыре зуба и стоп, число на месте
        "s26" to Own(.45) { u ->
            val turn = layer(rot = 4 * 360.0 / 26 * calm(u, .70) * spring(u, .74, 8.2))
            mapOf("base" to turn, "bolts" to turn)
        },
        // одно повторение
        "bench" to Own(.72) { u -> mapOf("bar" to layer(dy = -.150 * (ease(span(u, 0.0, .30)) - ease(span(u, .36, .72))))) },
        // рамка легла вокруг дальней перекладины
        "squat" to Own(.74) { u ->
            val k = calm(u, .50, .80) * spring(u, .55, 13.0)
            mapOf("buckle" to layer(rot = -13 * k, lift = .07 * maxOf(k, 0.0)))
        },
        // одно повторение
        "dead" to Own(.72) { u ->
            val k = ease(span(u, 0.0, .30)) - ease(span(u, .38, .72))
            mapOf("bar" to layer(dy = .13 * k, lift = .05 * k))
        },
        // кольца качнулись вразнобой
        "pull10" to Own(.74) { u ->
            mapOf(
                "left" to layer(rot = swing(u, 8.4, 2.6, 8.6) * calm(u, .62)),
                "right" to layer(rot = swing(maxOf(0.0, u - .07), 7.0, 2.6, 8.6) * calm(u, .62)),
            )
        },
        // шайба взлетела чуть выше метки и села, колокол дрогнул
        "adv" to Own(.62) { u ->
            mapOf(
                "puck" to layer(dy = -.62 * spring(u, .62, 9.5, -8.0) * calm(u, .7)),
                "bell" to layer(rot = swing(maxOf(0.0, u - .26), 4.5, 4.5, 30.0) * calm(u, .7)),
            )
        },
        // кит махнул хвостом
        "t100" to Own(.62) { u ->
            mapOf("tail" to layer(rot = 24 * exp(-2.9 * u) * sin(u * 9.6 + .15)), "base" to layer(rot = 1.6 * exp(-3 * u) * sin(u * 9.6 - .9)))
        },
        // самосвал докатился и встал: колёса повернулись ровно на пройденный путь
        "t500" to Own(.62) { u ->
            val x = -.075 * spring(u, .58, 8.5) * calm(u, .5)
            val wheel = layer(dx = x, rot = -x * 200)
            mapOf("base" to layer(dx = x, rot = -swing(u, 3.4, 4.6, 9.0) * calm(u, .5)), "rear" to wheel, "front" to wheel)
        },
        // эмаль поднялась снизу вверх
        "body" to Own(.46) { u ->
            mapOf("base" to layer(fill = if (u >= 1) 2.0 else -.82 + 1.8 * out3(u), wave = .05 * (1 - span(u, .1, .9)).pow(1.2) * sin(u * 11)))
        },
        // кнопка нажата, стрелка прошла круг
        "cardio" to Own(.58) { u ->
            mapOf("hand" to layer(rot = 360 * (1 - ease(span(u, .06, .92)))), "crown" to layer(dy = -.030 * sin(PI * span(u, 0.0, .18))))
        },
        // встали на весы: стрелка перелетела и успокоилась
        "weigh" to Own(.70) { u -> mapOf("hand" to layer(rot = 135 * spring(u, .5, 11.0) * calm(u, .7))) },
        // сковороду дёрнули, яичница скользнула и вернулась
        "p7" to Own(.60) { u ->
            val k = swing(u, 1.0, 3.4, 9.5) * (1 - span(u, .66, .92))
            mapOf("egg" to layer(dx = -.102 * k, dy = -.102 * k, rot = 11 * k), "base" to layer(dx = .016 * k, dy = .016 * k))
        },
        // вода поднялась и качнулась
        "wt7" to Own(.30) { u ->
            val p = out3(span(u, 0.0, 1.0))
            mapOf("base" to layer(fill = if (u >= 1.12) 2.0 else -1.02 + 2.25 * p, wave = .075 * (1 - span(u, .1, 1.1)).pow(1.2) * sin(u * 11)))
        },
        // морковь дописала строку: кончик идёт по последней волне
        "d30" to Own(.62) { u ->
            val x = 88 * (ease(span(u, 0.0, .62)) - 1)
            val y = 12 * (sin((x + 52) / 14) - sin(52.0 / 14))
            val k = .001948
            mapOf("carrot" to layer(dx = k * (.990 * x + .139 * y), dy = k * (.139 * x - .990 * y), rot = -.34 * y))
        },
        // вилка-закладка опустилась в книгу
        "d100" to Own(.66) { u ->
            val a = .115 * (1 - span(u, 0.0, .30).pow(2)) + .018 * sin(PI * span(u, .30, .50))
            val page = layer(dy = -.008 * sin(PI * span(u, .30, .46)))
            mapOf("fork" to layer(dx = -.1045 * a, dy = .9945 * a + page.dy), "front" to page, "base" to page)
        },
        // часы перевернулись и встали. Начало — миг, когда значок стоит ребром: там он незаметно встаёт вверх дном
        "f1" to Own(.32) { u ->
            val turn = layer(rot = if (u > 0) 180 * (1 - ease(span(u, .24, .80))) - swing(maxOf(0.0, u - .80), 4.0, 7.0, 21.0) * (1 - span(u, 1.02, 1.20)) else 0.0)
            mapOf("base" to turn, "posts" to turn)
        },
        // фонарь качнулся и затеплился
        "ram" to Own(.72) { u ->
            mapOf("lamp" to layer(rot = swing(u, 9.0, 2.9, 8.4), glow = .42 * ease(span(u, .10, .72)) + .10 * sin(PI * span(u, .5, .84))))
        },
    )

    /** Получение: [t] — секунды от начала, дальше [REVEAL] значок стоит. */
    fun reveal(id: String, t: Float): BadgePose {
        val s = t.toDouble()
        val g = span(s, .98, REVEAL.toDouble())
        val own = own[id.removeSuffix("_f")]
        return BadgePose(
            yaw = (-450 * spring(s, .74, 6.6, -1.2)).toFloat(),
            pitch = (-10 * spring(s, .9, 5.0)).toFloat(),
            zoom = (1 - .42 * spring(s, .8, 11.0)).toFloat(),
            alpha = span(s, 0.0, .10).toFloat(),
            glint = (138 - 372.4 * ease(g)).toFloat(),
            glintPower = if (g > 0 && g < 1) (11 * sin(PI * g).pow(.55)).toFloat() else 0f,
            layers = own?.let { it.pose((s - it.at).coerceAtLeast(0.0)) }.orEmpty(),
        )
    }

    private fun layer(rot: Double = 0.0, dx: Double = 0.0, dy: Double = 0.0, lift: Double = 0.0, fill: Double = 2.0, wave: Double = 0.0, glow: Double? = null) =
        BadgeLayerPose(rot.toFloat(), dx.toFloat(), dy.toFloat(), lift.toFloat(), fill.toFloat(), wave.toFloat(), glow?.toFloat())

    private fun base(rot: Double) = mapOf("base" to layer(rot = rot))

    private fun span(t: Double, a: Double, b: Double) = ((t - a) / (b - a)).coerceIn(0.0, 1.0)
    private fun ease(x: Double) = if (x < .5) 4 * x * x * x else 1 - (-2 * x + 2).pow(3) / 2
    private fun out3(x: Double) = 1 - (1 - x).pow(3)

    /** К концу отрезка движение гаснет точно до нуля. */
    private fun calm(u: Double, a: Double, b: Double = 1.0) = 1 - ease(span(u, a, b))

    /** Качнулось и успокоилось. */
    private fun swing(u: Double, a: Double, k: Double, w: Double) = a * exp(-k * u) * sin(u * w)

    /** Пружина из 1 в 0: [z] — затухание, [w] — частота, [v] — начальная скорость. */
    private fun spring(t: Double, z: Double, w: Double, v: Double = 0.0): Double {
        if (t <= 0) return 1.0
        val d = w * sqrt(1 - z * z)
        return exp(-z * w * t) * (cos(d * t) + (z * w + v) / d * sin(d * t))
    }
}

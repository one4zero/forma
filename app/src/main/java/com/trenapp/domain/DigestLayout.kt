package com.trenapp.domain

import com.trenapp.data.model.Muscle
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Где на фигуре лежат мышцы и докуда достаёт тело. По этим данным проводятся выноски.
 * Половина 0 — левая, 1 — правая. x считается от оси наружу, y — сверху, в точках карты.
 *
 * @param rows строки, между которыми стоит фигура; null — от первой до последней непустой
 */
class BodyGuide(private val side: BodySide, rows: IntRange? = null) {
    val axis = side.width / 2
    val height = side.height

    /** Мышца на своей половине. Точки — места в глубине, куда можно вести линию; [quality] ближе к 1 у середины. */
    class Place(val area: Int, val xs: IntArray, val ys: IntArray, val quality: FloatArray)

    private val edge = Array(2) { half ->
        IntArray(height) { y -> (axis - 1 downTo 0).firstOrNull { side.skin[index(half, it, y)] ushr 24 > 100 } ?: -1 }
    }
    val top: Int = rows?.first ?: (0 until height).first { edge[0][it] >= 0 || edge[1][it] >= 0 }
    val bottom: Int = rows?.last ?: (height - 1 downTo 0).first { edge[0][it] >= 0 || edge[1][it] >= 0 }
    /** Меньше — мышцу на этой половине почти не видно, вести линию некуда. */
    private val small = SMALL * (bottom - top + 1) * (bottom - top + 1)
    private val step = maxOf(1, (bottom - top + 1) / 510)
    private val places = Array(2, ::find)

    private fun index(half: Int, x: Int, y: Int) = y * side.width + if (half == 0) axis - 1 - x else axis + x

    /** Мышца в точке; у сухожилия, где краски почти нет, — уже никакая. */
    fun muscleAt(half: Int, x: Int, y: Int): Muscle? {
        if (x !in 0 until axis || y !in 0 until height) return null
        val i = index(half, x, y)
        val id = side.idAt(i)
        return if (id == 0 || (side.ids[i].toInt() shr 5 and 7) < 5) null else BodyModel.ORDER[id - 1]
    }

    fun place(half: Int, m: Muscle): Place? = places[half][m]

    /** Насколько тело отходит от оси на строках [from]..[to]. */
    fun reach(half: Int, from: Int, to: Int): Int {
        var r = -1
        for (y in maxOf(0, from)..minOf(height - 1, to)) r = maxOf(r, edge[half][y])
        return r + 1
    }

    private fun find(half: Int): Map<Muscle, Place> {
        val n = BodyModel.ORDER.size + 1
        val id = ByteArray(axis * height) { i -> (muscleAt(half, i % axis, i / axis)?.let { BodyModel.ORDER.indexOf(it) + 1 } ?: 0).toByte() }
        // Глубина точки внутри мышцы: два прохода с весами 3 и 4, ошибка против настоящего расстояния до 8 %.
        val depth = IntArray(id.size)
        fun near(i: Int, x: Int, y: Int, dx: Int, dy: Int, cost: Int): Int {
            val xx = x + dx
            val yy = y + dy
            // За осью та же мышца другой половины: край там ненастоящий.
            if (xx < 0) return Int.MAX_VALUE
            if (xx >= axis || yy !in 0 until height) return cost
            val j = yy * axis + xx
            return (if (id[j] == id[i]) depth[j] else 0) + cost
        }
        for (i in id.indices) if (id[i] > 0) {
            val x = i % axis
            val y = i / axis
            depth[i] = minOf(minOf(near(i, x, y, -1, 0, 3), near(i, x, y, 0, -1, 3)), minOf(near(i, x, y, -1, -1, 4), near(i, x, y, 1, -1, 4))).coerceAtMost(FAR)
        }
        val area = IntArray(n)
        val deepest = IntArray(n)
        val sumX = LongArray(n)
        val sumY = LongArray(n)
        for (i in id.indices.reversed()) if (id[i] > 0) {
            val x = i % axis
            val y = i / axis
            depth[i] = minOf(depth[i], minOf(near(i, x, y, 1, 0, 3), near(i, x, y, 0, 1, 3)), minOf(near(i, x, y, 1, 1, 4), near(i, x, y, -1, 1, 4)))
            val k = id[i].toInt()
            area[k]++
            sumX[k] += x.toLong()
            sumY[k] += y.toLong()
            deepest[k] = maxOf(deepest[k], depth[i])
        }
        return (1 until n).filter { area[it] >= small }.associate { k ->
            val cx = sumX[k].toFloat() / area[k]
            val cy = sumY[k].toFloat() / area[k]
            val pts = ArrayList<Int>()
            for (y in 0 until height step step) for (x in 0 until axis step step) {
                val i = y * axis + x
                if (id[i].toInt() == k && depth[i] * 10 >= deepest[k] * 7) pts += i
            }
            if (pts.isEmpty()) pts += id.indices.filter { id[it].toInt() == k }.maxBy { depth[it] }
            val far = pts.maxOf { hypot(it % axis - cx, it / axis - cy) }.coerceAtLeast(1f)
            BodyModel.ORDER[k - 1] to Place(
                area[k],
                IntArray(pts.size) { pts[it] % axis },
                IntArray(pts.size) { pts[it] / axis },
                FloatArray(pts.size) { 0.6f * depth[pts[it]] / deepest[k] + 0.4f * (1 - hypot(pts[it] % axis - cx, pts[it] / axis - cy) / far) },
            )
        }
    }

    private companion object {
        const val FAR = 1 shl 20
        /** В долях квадрата роста фигуры. */
        const val SMALL = 4.1e-4f
    }
}

/** Точка в dp от левого верхнего угла поля с фигурой. */
data class DigestPoint(val x: Float, val y: Float)

/**
 * Подпись мышцы. Число стоит на высоте [y], под ним название в одну или две строки.
 * @param line от числа к мышце: прямая или с одним изломом под 45°; последняя точка лежит на мышце
 */
class DigestLabel(
    val muscle: Muscle,
    val percent: Int,
    val left: Boolean,
    val name: List<String>,
    val y: Float,
    val top: Float,
    val bottom: Float,
    val width: Float,
    val line: List<DigestPoint>,
)

/** @param rest мышцы, которым подписи не досталось: они одной строкой внизу слева */
class DigestPlan(val labels: List<DigestLabel>, val rest: List<Pair<Muscle, Int>>, val restTop: Float) {
    val restPercent: Int get() = rest.sumOf { it.second }
}

/** Размеры подписи в dp. Ширину строк меряет тот, кто рисует: у него шрифт. */
class DigestText(
    val number: Float,
    val name: Float,
    val numberWidth: (Int) -> Float,
    val nameWidth: (String) -> Float,
) {
    val lineHeight: Float get() = name * 1.2f
    fun height(lines: Int) = number + 2 + lineHeight * lines
}

/**
 * Раскладывает подписи вокруг фигуры: главные мышцы, не больше трёх с каждой стороны.
 * Линии не пересекаются, не идут по чужим подписям, а текст не касается тела.
 */
object DigestLayout {
    const val MAX_SIDE = 3
    /** Подписываем мышцы, получившие хотя бы половину нагрузки самой загруженной. */
    const val SHARE = 0.5f
    private const val STEP = 3f
    private const val NONE = Float.MAX_VALUE

    /** Лучшая линия для подписи на этой высоте; x считается от края поля к оси. */
    private class Option(val cost: Float, val y: Float, val endX: Float, val endY: Float, val bendX: Float, val name: List<String>, val number: Float, val width: Float, val top: Float, val bottom: Float) {
        val points: List<DigestPoint>
            get() = buildList {
                add(DigestPoint(number + 6, y))
                if (abs(bendX - endX) > 0.5f) add(DigestPoint(bendX, y))
                add(DigestPoint(endX, if (abs(bendX - endX) > 0.5f) endY else y))
            }
    }

    /**
     * @param width ширина поля, фигура стоит посередине; @param height высота фигуры от макушки до стоп
     */
    fun plan(digest: WorkoutDigest, guide: BodyGuide, width: Float, height: Float, text: DigestText): DigestPlan {
        val percent = digest.percents.toMap()
        var chosen = choose(digest, guide)
        while (true) {
            val rest = digest.percents.filter { (m, _) -> chosen.none { m in it } }
            val restTop = height - text.height(1)
            val halves = solve(chosen, percent, guide, width, height, text, if (rest.isEmpty()) height else restTop - 14)
            if (halves != null) {
                val labels = halves.flatMapIndexed { half, list ->
                    list.map { (m, o) ->
                        DigestLabel(m, percent.getValue(m), half == 0, o.name, o.y, o.top, o.bottom, o.width, o.points.map { if (half == 0) it else DigestPoint(width - it.x, it.y) })
                    }
                }
                return DigestPlan(labels, rest, restTop)
            }
            // Тесно (узкий экран, крупный шрифт): самая слабая из подписанных уходит в общую строку.
            val last = digest.percents.last { (m, _) -> chosen.any { m in it } }.first
            chosen = chosen.map { it - last }
        }
    }

    private fun choose(digest: WorkoutDigest, guide: BodyGuide): List<List<Muscle>> {
        val sides = listOf(ArrayList<Muscle>(), ArrayList())
        fun area(half: Int, m: Muscle) = guide.place(half, m)?.area ?: 0
        digest.percents
            .sortedWith(compareByDescending<Pair<Muscle, Int>> { it.second }.thenByDescending { maxOf(area(0, it.first), area(1, it.first)) })
            .filter { (m, _) -> (digest.strength[m] ?: 0f) >= SHARE - 1e-4f }
            .forEach { (m, _) ->
                val big = maxOf(area(0, m), area(1, m))
                // Дельту и предплечье видно с обеих сторон: берём ту, где свободнее.
                listOf(0, 1).filter { area(it, m) > 0 && area(it, m) >= big * 0.45f && sides[it].size < MAX_SIDE }
                    .minByOrNull { sides[it].size }
                    ?.let { sides[it] += m }
            }
        return sides
    }

    private fun solve(chosen: List<List<Muscle>>, percent: Map<Muscle, Int>, guide: BodyGuide, width: Float, height: Float, text: DigestText, leftMax: Float): List<List<Pair<Muscle, Option>>>? {
        val levels = generateSequence(text.number * 0.5f) { it + STEP }.takeWhile { it < height - 6 }.toList()
        val hot = percent.keys
        val options = chosen.mapIndexed { half, list ->
            list.associateWith { m -> levels.map { y -> option(m, percent.getValue(m), half, y, hot, guide, width, height, text, if (half == 0) leftMax else height) } }
        }
        // Подписи слева и справа на одной высоте смотрятся спокойнее: вторая сторона подстраивается под первую.
        fun both(first: Int): Pair<Float, List<List<Pair<Muscle, Option>>>>? {
            val a = side(chosen[first], options[first], emptySet()) ?: return null
            val b = side(chosen[1 - first], options[1 - first], a.second.map { it.second.y }.toSet()) ?: return null
            return a.first + b.first to if (first == 0) listOf(a.second, b.second) else listOf(b.second, a.second)
        }
        return listOfNotNull(both(0), both(1)).minByOrNull { it.first }?.second
    }

    private fun option(m: Muscle, percent: Int, half: Int, y: Float, hot: Set<Muscle>, guide: BodyGuide, width: Float, height: Float, text: DigestText, bottomMax: Float): Option? {
        val place = guide.place(half, m) ?: return null
        val scale = height / (guide.bottom - guide.top + 1)
        val axis = width / 2
        val number = text.numberWidth(percent)
        var best: Option? = null
        val whole = listOf(m.title)
        for (name in if (' ' in m.title) listOf(whole, m.title.split(' ')) else listOf(whole)) {
            val nameWidth = name.maxOf(text.nameWidth)
            val w = maxOf(nameWidth, number)
            val top = y - text.number * 0.5f
            val bottom = top + text.height(name.size)
            if (top < 0 || bottom > bottomMax) continue
            val reach = guide.reach(half, ((top - 4) / scale).toInt() + guide.top, ((bottom + 4) / scale).toInt() + guide.top)
            if (axis - reach * scale - 7 < w) continue
            for (i in place.xs.indices) {
                val endX = axis - place.xs[i] * scale
                val endY = (place.ys[i] - guide.top) * scale
                var dx = abs(endY - y)
                // Излом либо явный, либо никакого: чуть кривая линия выглядит ошибкой.
                if (dx < 1.2f) dx = 0f else if (dx < 13) continue
                val bend = endX - dx
                // Линия вниз идёт мимо названия, прямая и вверх — только мимо числа.
                val clear = if (dx > 0 && endY > y) nameWidth else number
                if (bend < clear + 7) continue
                var cost = dx * 0.7f + (if (dx > 0) 8 else 0) + 30 * (1 - place.quality[i]) + 0.03f * (bend - number) + if (name.size > 1) 12 else 0
                if (best != null && cost >= best.cost) continue
                // Линия поверх чужих мышц читается хуже.
                val row = (y / scale).toInt() + guide.top
                var over = 0
                var x = place.xs[i] + (dx / scale).toInt()
                while (x < guide.axis) {
                    val other = guide.muscleAt(half, x, row)
                    if (other != null && other != m && other in hot) over += 4
                    x += 4
                }
                cost += 0.1f * over * scale
                if (best == null || cost < best.cost) best = Option(cost, y, endX, endY, bend, name, number, w, top, bottom)
            }
        }
        return best
    }

    /** Порядок и высота подписей одной стороны. Высоты ищем перебором сверху вниз, порядок — всеми перестановками. */
    private fun side(muscles: List<Muscle>, options: Map<Muscle, List<Option?>>, shared: Set<Float>): Pair<Float, List<Pair<Muscle, Option>>>? {
        if (muscles.isEmpty()) return 0f to emptyList()
        var best: Pair<Float, List<Pair<Muscle, Option>>>? = null
        for (order in permutations(muscles)) {
            val lists = order.map(options::getValue)
            val n = lists[0].size
            var cost = FloatArray(n) { lists[0][it]?.let { o -> o.cost + level(o, shared) } ?: NONE }
            val from = ArrayList<IntArray>()
            for (k in 1 until lists.size) {
                val next = FloatArray(n) { NONE }
                val back = IntArray(n) { -1 }
                for (j in 0 until n) {
                    val b = lists[k][j] ?: continue
                    for (i in 0 until j) {
                        val a = lists[k - 1][i] ?: continue
                        if (cost[i] == NONE || cost[i] >= next[j] || !apart(a, b)) continue
                        next[j] = cost[i]
                        back[j] = i
                    }
                    if (next[j] != NONE) next[j] += b.cost + level(b, shared)
                }
                cost = next
                from += back
            }
            // Соседние подписи уже проверены, первая с третьей — ещё нет: берём лучший исход, где и они не мешают друг другу.
            for (end in (0 until n).filter { cost[it] != NONE }.sortedBy { cost[it] }) {
                if (best != null && cost[end] >= best.first) break
                var j = end
                val picked = ArrayList<Option>()
                for (k in lists.indices.reversed()) {
                    picked.add(0, lists[k][j]!!)
                    if (k > 0) j = from[k - 1][j]
                }
                if (picked.size < 3 || apart(picked[0], picked[2])) {
                    best = cost[end] to order.zip(picked)
                    break
                }
            }
        }
        return best
    }

    private fun level(o: Option, shared: Set<Float>) = if (o.y in shared) 0f else 4f

    /** Подпись [a] выше [b]: между ними есть воздух, линии не пересекаются и не идут по чужому тексту. */
    private fun apart(a: Option, b: Option): Boolean {
        if (b.top < a.bottom + 9) return false
        val p = a.points
        val q = b.points
        for (i in 1 until p.size) for (j in 1 until q.size) if (cross(p[i - 1], p[i], q[j - 1], q[j])) return false
        // Концы двух линий слишком близко друг к другу сливаются в одну точку.
        if (hypot(a.endX - b.endX, p.last().y - q.last().y) < 8) return false
        return !hits(q, a) && !hits(p, b)
    }

    private fun hits(line: List<DigestPoint>, o: Option): Boolean = line.zipWithNext().any { (a, b) ->
        val lo = minOf(a.x, b.x)
        if (lo >= o.width + 3) false
        else {
            // Часть отрезка над текстом: по высоте она не должна попадать в подпись.
            val t = if (a.x == b.x) 1f else ((o.width + 3 - a.x) / (b.x - a.x)).coerceIn(0f, 1f)
            val y0 = a.y
            val y1 = a.y + (b.y - a.y) * t
            maxOf(y0, y1) > o.top - 2 && minOf(y0, y1) < o.bottom + 2
        }
    }

    internal fun cross(a: DigestPoint, b: DigestPoint, c: DigestPoint, d: DigestPoint): Boolean {
        fun o(p: DigestPoint, q: DigestPoint, r: DigestPoint) = (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)
        return o(a, b, c) * o(a, b, d) < 0 && o(c, d, a) * o(c, d, b) < 0
    }

    private fun <T> permutations(list: List<T>): List<List<T>> =
        if (list.size <= 1) listOf(list) else list.flatMap { x -> permutations(list - x).map { listOf(x) + it } }
}

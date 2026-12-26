package com.trenapp.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class City(val name: String, val lat: Double, val lon: Double)

/**
 * Угол солнца под горизонтом для рассвета (фаджр). Разные духовные управления считают по-разному,
 * поэтому выбор за человеком; время можно подвинуть поправкой под расписание своей мечети.
 */
enum class FajrMethod(val title: String, val angle: Double) {
    DUM_RF("Духовное управление мусульман России", 16.0),
    MWL("Всемирная исламская лига", 18.0),
    UMM_AL_QURA("Умм аль-Кура, Мекка", 18.5),
    DIYANET("Diyanet, Турция", 18.0),
    EGYPT("Египет", 19.5),
    ISNA("Северная Америка", 15.0),
}

/** Время дня поста: до скольких можно есть (сухур) и с какого времени (ифтар). */
data class FastTimes(val suhoorEnd: LocalTime, val sunrise: LocalTime, val iftar: LocalTime) {
    /** Часы поста: от конца сухура до ифтара. */
    fun isFastingHours(t: LocalTime): Boolean = t >= suhoorEnd && t < iftar
}

/** Период поста, например Рамадан: дни с [start] по [end] включительно. */
data class FastPeriod(val start: Long, val end: Long, val name: String = "") {
    operator fun contains(day: Long) = day in start..end
    fun encode() = "$start:$end:$name"

    companion object {
        fun decode(s: String): FastPeriod? {
            val parts = s.split(":", limit = 3)
            val a = parts.getOrNull(0)?.toLongOrNull() ?: return null
            val b = parts.getOrNull(1)?.toLongOrNull() ?: return null
            return FastPeriod(minOf(a, b), maxOf(a, b), parts.getOrNull(2).orEmpty())
        }
    }
}

/** Пост по дням недели с дня [from] и до следующей такой записи: новое расписание не меняет прошлые дни. */
data class FastWeekPlan(val from: Long, val days: Set<DayOfWeek>) {
    fun encode() = "$from:" + days.map { it.value }.sorted().joinToString(",")

    companion object {
        fun decode(s: String): FastWeekPlan? {
            val from = s.substringBefore(':').toLongOrNull() ?: return null
            val days = s.substringAfter(':', "").split(",").mapNotNull { it.toIntOrNull()?.takeIf { d -> d in 1..7 }?.let(DayOfWeek::of) }
            return FastWeekPlan(from, days.toSet())
        }

        /** Расписание поменяли в день [today]: прошлое остаётся прежним, несколько нажатий за день — одна запись. */
        fun change(plans: List<FastWeekPlan>, days: Set<DayOfWeek>, today: Long): List<FastWeekPlan> {
            val before = plans.filter { it.from < today }.sortedBy { it.from }
            return if (before.lastOrNull()?.days.orEmpty() == days) before else before + FastWeekPlan(today, days)
        }
    }
}

/** Настройки поста: дни (отмеченные, по дням недели, периоды) и как считать время. */
data class FastSettings(
    val city: City? = null,
    val method: FajrMethod = FajrMethod.DUM_RF,
    /** На сколько минут раньше рассвета заканчивать сухур. */
    val suhoorOffsetMin: Int = 0,
    /** На сколько минут позже заката начинать ифтар. */
    val iftarOffsetMin: Int = 0,
    /** По каким дням недели пост сейчас. */
    val weekdays: Set<DayOfWeek> = emptySet(),
    /** С какого дня какое расписание действовало, по порядку. Пусто — [weekdays] действовали всегда. */
    val weekPlans: List<FastWeekPlan> = emptyList(),
    val periods: List<FastPeriod> = emptyList(),
    /** Дни, отмеченные вручную. */
    val daysOn: Set<Long> = emptySet(),
    /** Дни из расписания, которые вручную сняли. */
    val daysOff: Set<Long> = emptySet(),
) {
    fun isFastDay(epochDay: Long): Boolean {
        if (epochDay in daysOff) return false
        if (epochDay in daysOn) return true
        if (periods.any { epochDay in it }) return true
        val days = if (weekPlans.isEmpty()) weekdays else weekPlans.lastOrNull { it.from <= epochDay }?.days.orEmpty()
        return LocalDate.ofEpochDay(epochDay).dayOfWeek in days
    }

    /** Пост где-то задан: иначе экран поста не показываем. */
    val anyFasting: Boolean get() = daysOn.isNotEmpty() || weekdays.isNotEmpty() || periods.isNotEmpty()

    /** null — город не выбран или солнце там сейчас не заходит либо не восходит. */
    fun times(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): FastTimes? {
        val c = city ?: return null
        val sun = SolarTimes.compute(date, c.lat, c.lon, method.angle, zone) ?: return null
        return FastTimes(
            suhoorEnd = sun.fajr.minusMinutes(suhoorOffsetMin.toLong()),
            sunrise = sun.sunrise,
            iftar = sun.sunset.plusMinutes(iftarOffsetMin.toLong()),
        ).takeIf { it.suhoorEnd < it.iftar } // За полярным кругом закат бывает и после полуночи.
    }

    /** Сейчас часы поста: день поста и время между сухуром и ифтаром. */
    fun fastingAt(at: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val day = at.toLocalDate()
        if (!isFastDay(day.toEpochDay())) return false
        // Город не выбран: времени заката не знаем, постом считаем день до 18:00.
        val t = times(day, zone) ?: return at.toLocalTime() < LocalTime.of(18, 0)
        return t.isFastingHours(at.toLocalTime())
    }
}

/** Рассвет (фаджр), восход и закат по координатам. */
data class SunTimes(val fajr: LocalTime, val sunrise: LocalTime, val sunset: LocalTime)

/**
 * Положение солнца по упрощённому алгоритму астрономического альманаха (как в PrayTimes):
 * точность около минуты, без сети и геолокации.
 */
object SolarTimes {

    private const val RISE_SET_ANGLE = 0.833

    fun compute(date: LocalDate, lat: Double, lon: Double, fajrAngle: Double, zone: ZoneId): SunTimes? {
        val jd = julian(date) - lon / (15.0 * 24.0)
        fun noon(t: Double) = fixHour(12 - sun(jd + t).second)
        fun angleTime(angle: Double, t: Double, before: Boolean): Double {
            val decl = sun(jd + t).first
            val n = noon(t)
            val x = (-sinD(angle) - sinD(decl) * sinD(lat)) / (cosD(decl) * cosD(lat))
            if (x < -1 || x > 1) return Double.NaN
            val h = acosD(x) / 15.0
            return n + if (before) -h else h
        }
        // Первое приближение — обычное время событий, затем уточнение по положению солнца в этот момент.
        var fajr = angleTime(fajrAngle, 5 / 24.0, true)
        var sunrise = angleTime(RISE_SET_ANGLE, 6 / 24.0, true)
        var sunset = angleTime(RISE_SET_ANGLE, 18 / 24.0, false)
        fajr = angleTime(fajrAngle, (if (fajr.isNaN()) 5.0 else fajr) / 24, true)
        sunrise = angleTime(RISE_SET_ANGLE, sunrise / 24, true)
        sunset = angleTime(RISE_SET_ANGLE, sunset / 24, false)
        if (sunrise.isNaN() || sunset.isNaN()) return null

        // Летом на севере солнце не опускается на нужный угол: рассвет — за долю ночи до восхода,
        // пропорциональную углу (правило «по углу»).
        val night = 24 - (sunset - sunrise)
        val portion = fajrAngle / 60.0 * night
        if (fajr.isNaN() || sunrise - fajr > portion) fajr = sunrise - portion

        fun toLocal(hours: Double): LocalTime {
            val utcHours = hours - lon / 15.0
            val millis = (utcHours * 3_600_000).roundToLong()
            val instant = date.atStartOfDay().toInstant(ZoneOffset.UTC).plusMillis(millis)
            // Округляем до минуты, как в расписаниях.
            return LocalDateTime.ofInstant(instant.plusSeconds(30), zone).toLocalTime().withSecond(0).withNano(0)
        }
        return SunTimes(toLocal(fajr), toLocal(sunrise), toLocal(sunset))
    }

    /** Склонение солнца и уравнение времени (часы). */
    private fun sun(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinD(g) + 0.020 * sinD(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = atan2D(cosD(e) * sinD(l), cosD(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = asinD(sinD(e) * sinD(l))
        return decl to eqt
    }

    private fun julian(date: LocalDate): Double {
        var y = date.year
        var m = date.monthValue
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + date.dayOfMonth + b - 1524.5
    }

    private fun sinD(d: Double) = sin(Math.toRadians(d))
    private fun cosD(d: Double) = cos(Math.toRadians(d))
    private fun asinD(x: Double) = Math.toDegrees(asin(x))
    private fun acosD(x: Double) = Math.toDegrees(acos(x))
    private fun atan2D(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun fixAngle(a: Double) = a - 360.0 * floor(a / 360.0)
    private fun fixHour(a: Double) = a - 24.0 * floor(a / 24.0)
}

/** Ближайший Рамадан по календарю Умм аль-Кура. Начало по наблюдению луны может сдвинуться на день. */
object Ramadan {
    fun next(today: LocalDate): FastPeriod {
        val hijriYear = HijrahDate.from(today).get(ChronoField.YEAR)
        for (y in hijriYear..hijriYear + 1) {
            val start = HijrahDate.of(y, 9, 1)
            val first = LocalDate.from(start)
            val last = first.plusDays(start.lengthOfMonth() - 1L)
            if (!last.isBefore(today)) return FastPeriod(first.toEpochDay(), last.toEpochDay(), "Рамадан $y")
        }
        val start = HijrahDate.of(hijriYear + 2, 9, 1)
        val first = LocalDate.from(start)
        return FastPeriod(first.toEpochDay(), first.plusDays(start.lengthOfMonth() - 1L).toEpochDay(), "Рамадан ${hijriYear + 2}")
    }
}

/** Советы для дней поста: когда тренироваться и как распределить воду. */
object FastingAdvice {

    /** Когда лучше тренироваться в день поста. */
    fun workoutTiming(t: FastTimes): String {
        val before = t.iftar.minusMinutes(60)
        val afterFrom = t.iftar.plusMinutes(90)
        val afterTo = t.iftar.plusMinutes(120)
        return "Лёгкая тренировка — около ${hm(before)}, за час до ифтара. Обычная — через 1,5–2 часа после него, " +
            "${hm(afterFrom)}–${hm(afterTo)}: будут силы и вода"
    }

    /**
     * Сколько воды осталось выпить до сухура и как: по стакану в час, пока не спите, и стакан на сухур.
     * @param now сейчас (после ифтара или ночью перед сухуром)
     */
    fun waterPlan(leftMl: Int, now: LocalTime, suhoorEnd: LocalTime): String? {
        if (leftMl <= 0) return null
        val minutes = if (now <= suhoorEnd) {
            java.time.Duration.between(now, suhoorEnd).toMinutes()
        } else {
            java.time.Duration.between(now, LocalTime.MAX).toMinutes() + 1 + suhoorEnd.toSecondOfDay() / 60
        }
        // Около 7 часов сна: в это время не пьём.
        val awake = (minutes - 7 * 60).coerceAtLeast(60)
        val glasses = (leftMl + 249) / 250
        val every = (awake / glasses).coerceIn(30, 120)
        return "Осталось $leftMl мл до сухура (${hm(suhoorEnd)}): по стакану примерно раз в ${every} мин, пока не спите, и стакан на сухур"
    }

    fun hm(t: LocalTime): String = "%d:%02d".format(t.hour, t.minute)

    /** «2 ч 15 мин» до [to]. */
    fun left(from: LocalTime, to: LocalTime): String {
        val m = java.time.Duration.between(from, to).toMinutes().let { if (it < 0) it + 24 * 60 else it }
        val h = m / 60
        val mm = m % 60
        return when {
            h == 0L -> "$mm мин"
            mm == 0L -> "$h ч"
            else -> "$h ч $mm мин"
        }
    }
}

/** Города для расчёта времени поста. Координаты центра, точности до 0,05° хватает для минутной точности. */
object Cities {
    val all: List<City> = listOf(
        City("Москва", 55.7558, 37.6173), City("Санкт-Петербург", 59.9343, 30.3351), City("Казань", 55.7961, 49.1064),
        City("Уфа", 54.7388, 55.9721), City("Махачкала", 42.9849, 47.5047), City("Грозный", 43.3178, 45.6949),
        City("Нальчик", 43.4853, 43.6071), City("Владикавказ", 43.0241, 44.6814), City("Черкесск", 44.2269, 42.0578),
        City("Магас", 43.1667, 44.8000), City("Назрань", 43.2257, 44.7646), City("Дербент", 42.0577, 48.2889),
        City("Хасавюрт", 43.2509, 46.5876), City("Буйнакск", 42.8186, 47.1166), City("Каспийск", 42.8816, 47.6389),
        City("Кизляр", 43.8467, 46.7134), City("Избербаш", 42.5652, 47.8710), City("Майкоп", 44.6098, 40.1006),
        City("Элиста", 46.3078, 44.2558), City("Астрахань", 46.3497, 48.0408), City("Волгоград", 48.7080, 44.5133),
        City("Ростов-на-Дону", 47.2357, 39.7015), City("Краснодар", 45.0355, 38.9753), City("Ставрополь", 45.0428, 41.9734),
        City("Пятигорск", 44.0486, 43.0594), City("Сочи", 43.5855, 39.7231), City("Самара", 53.1959, 50.1002),
        City("Тольятти", 53.5303, 49.3461), City("Саратов", 51.5336, 46.0343), City("Нижний Новгород", 56.2965, 43.9361),
        City("Екатеринбург", 56.8389, 60.6057), City("Челябинск", 55.1644, 61.4368), City("Тюмень", 57.1530, 65.5343),
        City("Курган", 55.4410, 65.3411), City("Новосибирск", 55.0084, 82.9357), City("Омск", 54.9885, 73.3242),
        City("Томск", 56.4846, 84.9476), City("Барнаул", 53.3481, 83.7798), City("Кемерово", 55.3547, 86.0873),
        City("Новокузнецк", 53.7557, 87.1099), City("Красноярск", 56.0153, 92.8932), City("Иркутск", 52.2870, 104.3050),
        City("Якутск", 62.0355, 129.6755), City("Хабаровск", 48.4802, 135.0719), City("Владивосток", 43.1198, 131.8869),
        City("Пермь", 58.0105, 56.2502), City("Оренбург", 51.7682, 55.0970), City("Набережные Челны", 55.7436, 52.3958),
        City("Альметьевск", 54.9014, 52.2973), City("Нижнекамск", 55.6366, 51.8245), City("Стерлитамак", 53.6305, 55.9306),
        City("Ижевск", 56.8526, 53.2045), City("Чебоксары", 56.1439, 47.2489), City("Йошкар-Ола", 56.6344, 47.8999),
        City("Саранск", 54.1838, 45.1749), City("Пенза", 53.1959, 45.0183), City("Ульяновск", 54.3142, 48.4031),
        City("Воронеж", 51.6720, 39.1843), City("Тула", 54.1931, 37.6177), City("Ярославль", 57.6261, 39.8845),
        City("Калининград", 54.7104, 20.4522), City("Мурманск", 68.9585, 33.0827), City("Архангельск", 64.5401, 40.5433),
        City("Сургут", 61.2540, 73.3962), City("Нижневартовск", 60.9344, 76.5531), City("Ханты-Мансийск", 61.0042, 69.0019),
        City("Новый Уренгой", 66.0833, 76.6333), City("Симферополь", 44.9521, 34.1024),
        City("Алматы", 43.2389, 76.8897), City("Астана", 51.1694, 71.4491), City("Шымкент", 42.3417, 69.5901),
        City("Актобе", 50.2839, 57.1670), City("Атырау", 47.0945, 51.9238), City("Караганда", 49.8028, 73.0877),
        City("Актау", 43.6481, 51.1722), City("Уральск", 51.2333, 51.3667), City("Тараз", 42.9000, 71.3667),
        City("Кызылорда", 44.8488, 65.4823), City("Павлодар", 52.2873, 76.9674), City("Костанай", 53.2198, 63.6354),
        City("Семей", 50.4111, 80.2275), City("Туркестан", 43.2973, 68.2518),
        City("Ташкент", 41.2995, 69.2401), City("Самарканд", 39.6542, 66.9597), City("Бухара", 39.7747, 64.4286),
        City("Наманган", 40.9983, 71.6726), City("Андижан", 40.7821, 72.3442), City("Фергана", 40.3864, 71.7864),
        City("Нукус", 42.4531, 59.6103), City("Карши", 38.8606, 65.7891), City("Ургенч", 41.5500, 60.6333),
        City("Бишкек", 42.8746, 74.5698), City("Ош", 40.5283, 72.7985), City("Джалал-Абад", 40.9333, 73.0000),
        City("Душанбе", 38.5598, 68.7870), City("Худжанд", 40.2826, 69.6222),
        City("Баку", 40.4093, 49.8671), City("Гянджа", 40.6828, 46.3606), City("Ашхабад", 37.9601, 58.3261),
        City("Тбилиси", 41.7151, 44.8271), City("Батуми", 41.6168, 41.6367), City("Ереван", 40.1792, 44.4991),
        City("Минск", 53.9006, 27.5590), City("Киев", 50.4501, 30.5234), City("Харьков", 49.9935, 36.2304),
        City("Одесса", 46.4825, 30.7233), City("Кишинёв", 47.0105, 28.8638),
        City("Стамбул", 41.0082, 28.9784), City("Анкара", 39.9334, 32.8597), City("Измир", 38.4237, 27.1428),
        City("Анталья", 36.8969, 30.7133), City("Бурса", 40.1885, 29.0610),
        City("Мекка", 21.3891, 39.8579), City("Медина", 24.5247, 39.5692), City("Эр-Рияд", 24.7136, 46.6753),
        City("Джидда", 21.4858, 39.1925), City("Дубай", 25.2048, 55.2708), City("Абу-Даби", 24.4539, 54.3773),
        City("Доха", 25.2854, 51.5310), City("Эль-Кувейт", 29.3759, 47.9774), City("Манама", 26.2285, 50.5860),
        City("Маскат", 23.5880, 58.3829), City("Амман", 31.9454, 35.9284), City("Каир", 30.0444, 31.2357),
        City("Бейрут", 33.8938, 35.5018), City("Дамаск", 33.5138, 36.2765), City("Багдад", 33.3152, 44.3661),
        City("Тегеран", 35.6892, 51.3890), City("Карачи", 24.8607, 67.0011), City("Исламабад", 33.6844, 73.0479),
        City("Дели", 28.6139, 77.2090), City("Куала-Лумпур", 3.1390, 101.6869), City("Джакарта", -6.2088, 106.8456),
        City("Берлин", 52.5200, 13.4050), City("Лондон", 51.5074, -0.1278), City("Париж", 48.8566, 2.3522),
        City("Вена", 48.2082, 16.3738), City("Прага", 50.0755, 14.4378), City("Варшава", 52.2297, 21.0122),
        City("Рига", 56.9496, 24.1052), City("Вильнюс", 54.6872, 25.2797), City("Таллин", 59.4370, 24.7536),
        City("Хельсинки", 60.1699, 24.9384), City("Стокгольм", 59.3293, 18.0686), City("Брюссель", 50.8503, 4.3517),
        City("Амстердам", 52.3676, 4.9041), City("Мадрид", 40.4168, -3.7038), City("Рим", 41.9028, 12.4964),
        City("Нью-Йорк", 40.7128, -74.0060), City("Торонто", 43.6532, -79.3832),
    )

    fun search(query: String): List<City> {
        val q = query.trim().lowercase().replace('ё', 'е')
        if (q.isEmpty()) return all
        return all.filter { it.name.lowercase().replace('ё', 'е').contains(q) }
            .sortedBy { if (it.name.lowercase().replace('ё', 'е').startsWith(q)) 0 else 1 }
    }

    /** Точка вне списка: «Свои координаты». */
    fun custom(lat: Double, lon: Double): City {
        val (a, b) = coarse(lat) to coarse(lon)
        return City("%.2f, %.2f".format(java.util.Locale.ROOT, a, b), a, b)
    }

    /** До 0,05°, это около 5 км: на время рассвета влияет секундами, а дом по такой точке не найти. */
    private fun coarse(v: Double) = Math.round(v * 20) / 20.0

    fun isNear(a: City, b: City) = abs(a.lat - b.lat) < 0.01 && abs(a.lon - b.lon) < 0.01

    /** Расстояние по поверхности Земли, км. */
    fun km(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).let { it * it }
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    /**
     * Город по координатам телефона: название ближайшего из списка, если он не дальше [maxKm],
     * а координаты ваши, округлённые: время сухура и ифтара считается для того места, где вы есть.
     */
    fun locate(lat: Double, lon: Double, maxKm: Double = 60.0): City {
        val best = all.minByOrNull { km(lat, lon, it.lat, it.lon) }
        val name = if (best != null && km(lat, lon, best.lat, best.lon) <= maxKm) best.name else "Ваше местоположение"
        return City(name, coarse(lat), coarse(lon))
    }
}

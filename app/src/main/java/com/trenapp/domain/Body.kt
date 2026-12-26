package com.trenapp.domain

import com.trenapp.i18n.k
import com.trenapp.i18n.low
import com.trenapp.i18n.plural
import com.trenapp.i18n.t
import com.trenapp.i18n.tr
import com.trenapp.data.model.Sex
import com.trenapp.data.prefs.UserProfile
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Место, которое меряют лентой.
 * @param real с какой разницы в сантиметрах это уже перемена, а не ошибка ленты. Люди меряют себя сами и промахиваются
 *   сильнее лаборантов: у талии разброс около 2 см, поэтому порог взят с запасом
 */
enum class BodySite(private val ruTitle: String, val min: Double, val max: Double, val real: Double) {
    WAIST(k("Талия"), 40.0, 200.0, 3.0),
    HIPS(k("Таз"), 45.0, 250.0, 3.0),
    CHEST(k("Грудь"), 50.0, 200.0, 3.0),
    ARM(k("Рука"), 15.0, 70.0, 0.7),
    THIGH(k("Бедро"), 25.0, 110.0, 1.5),
    CALF(k("Голень"), 15.0, 70.0, 0.9),
    NECK(k("Шея"), 20.0, 70.0, 1.0),
    ;

    val title: String get() = tr(ruTitle)


    /** Где держать ленту. От этого числа зависят больше, чем от формул. */
    fun how(sex: Sex): String = when (this) {
        WAIST -> t("Лента на уровне пупка, ровно по кругу. Спокойно выдохните, живот не втягивайте.")
        HIPS -> t("Ноги вместе. Лента по самому широкому месту ягодиц, ровно по кругу.")
        CHEST -> if (sex == Sex.MALE) {
            t("Лента под мышками, через соски. Руки опущены, спокойный выдох.")
        } else {
            t("Лента под мышками, над грудью, на спокойном выдохе: так число не зависит от белья.")
        }
        ARM -> t("Согните руку под прямым углом и напрягите бицепс. Самое толстое место, всегда одна и та же рука.")
        THIGH -> t("Вес на обеих ногах. Посередине между пахом и коленом, всегда одна и та же нога.")
        CALF -> t("Вес на обеих ногах. Самое широкое место, всегда одна и та же нога.")
        NECK -> if (sex == Sex.MALE) t("Лента сразу под кадыком. Плечи опущены, взгляд прямо.") else t("Лента посередине шеи. Плечи опущены, взгляд прямо.")
    }
}

/** Замеры одного дня, см. Мест, которые не мерили, в [cm] нет. */
data class BodyMeasure(val day: Long, val cm: Map<BodySite, Double>)

/** Последнее значение каждого места: мерят их не всегда вместе. Список идёт по дням. */
fun List<BodyMeasure>.latest(): Map<BodySite, Double> = BodySite.entries.mapNotNull { s -> lastOrNull { s in it.cm }?.let { s to it.cm.getValue(s) } }.toMap()

object MeasureInput {
    /** Число из поля: запятая или точка, до десятых. null — не число или так не бывает. */
    fun parse(site: BodySite, text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
        ?.let { (it * 10).roundToInt() / 10.0 }?.takeIf { it in site.min..site.max }

    /** Больше чем на десятую часть не как в прошлый раз: скорее всего, опечатка, и лучше переспросить. */
    fun odd(value: Double, before: Double?): Boolean = before != null && abs(value - before) > before * 0.1
}

/** Индекс массы тела. */
object Bmi {
    fun of(kg: Double, cm: Int): Double = if (cm > 0) kg * 10_000 / (cm * cm) else 0.0

    /** Каким его показывают: до десятых. По нему же и судим, иначе рядом с «25,0» стояло бы «меньше 25». */
    fun shown(kg: Double, cm: Int): Double = floor(of(kg, cm) * 10 + 0.5 + 1e-9) / 10

    const val LOW = 18.5
    const val HIGH = 25.0

    /** Целые килограммы, при которых показанный ИМТ от 18,5 до 24,9. */
    fun weights(cm: Int): IntRange {
        val fits = (20..200).filter { shown(it.toDouble(), cm).let { b -> b >= LOW && b < HIGH } }
        return fits.first()..fits.last()
    }
}

/** Почему человеку сейчас худеть не на пользу: растёт, слишком лёгкий или старше 65 и без запаса веса. */
enum class NoDeficit { TEEN, LIGHT, OLDER }

val NoDeficit.text: String
    get() = when (this) {
        NoDeficit.TEEN -> t("Без дефицита: до 18 лет есть меньше ради веса не стоит")
        NoDeficit.LIGHT -> t("Без дефицита: вес и так ниже обычного для вашего роста")
        NoDeficit.OLDER -> t("Без дефицита: после 65 лет худеть при таком весе не стоит")
    }

/** Оценка тела: словами и числами. Чего посчитать нельзя, того нет. */
data class BodyAssessment(
    val title: String,
    val text: String,
    val bmi: Double? = null,
    val bmiTone: Tone = Tone.FINE,
    /** Вес при обычном ИМТ для этого роста, кг. */
    val weights: IntRange? = null,
    /** Талия к росту в сотых. */
    val ratio100: Int? = null,
    val ratioTone: Tone = Tone.FINE,
    /** Доля жира, промежуток в процентах. */
    val fat: IntRange? = null,
    /** Всё, кроме жира, кг. */
    val lean: IntRange? = null,
) {
    /** Меньше обычного, обычно, больше. */
    enum class Tone { LESS, FINE, MORE }
}

/**
 * Оценка тела по росту, весу, возрасту и талии. Главное число — талия к росту: границы 0,5 и 0,6 одни для мужчин и женщин
 * и подходят людям с мышцами (NICE NG246). ИМТ без талии мышцы от жира не отличает, поэтому процент жира по нему не считаем.
 */
object BodyAssessor {
    const val ADULT = 18
    /** Младше приложение не заводим: с 16 лет человек почти везде сам решает, что делать со своими данными. До [ADULT] нет дефицита и оценки тела. */
    const val YOUNGEST = 16
    const val OLDER = 65
    /** После 65 лет худеть с таким ИМТ и ниже уже вредно. */
    const val OLDER_LEAN = 23.0
    /** Выше этого ИМТ формулы не проверены. */
    private const val HEAVY = 35.0
    /** Промежуток вокруг расчётного жира: в него попадают примерно двое из трёх. */
    private const val FAT_BAND = 5

    /** Не округляем: 0,497 — ещё не половина. Считаем в целых миллиметрах, иначе 62,4 / 156 даёт 0,39. */
    fun ratio100(waistCm: Double, heightCm: Int): Int = (waistCm * 10).roundToInt() * 10 / heightCm

    /**
     * Доля жира по талии на уровне пупка и весу: формула армии США (Taylor, 2024; военные 17–40 лет, сверка с DXA).
     * null — человек вне пределов, где она проверена.
     */
    fun fat(sex: Sex, kg: Double, waistCm: Double): Double? {
        val v = if (sex == Sex.MALE) -26.97 - 0.2645547 * kg + 0.7834646 * waistCm else -9.15 - 0.0330693 * kg + 0.5 * waistCm
        return v.takeIf { it in leastFat(sex)..60.0 }
    }

    /** Меньше у живого человека почти не бывает. */
    private fun leastFat(sex: Sex) = if (sex == Sex.MALE) 5.0 else 12.0

    fun assess(p: UserProfile, waistCm: Double?): BodyAssessment {
        if (p.age < ADULT) {
            return BodyAssessment(
                t("До 18 лет оценку не показываем"),
                t("Тело ещё растёт, и взрослые мерки ему не подходят. Записывать замеры можно: будет видно, как меняются ваши числа."),
            )
        }
        val bmi = Bmi.shown(p.weightKg, p.heightCm)
        val ratio = waistCm?.let { ratio100(it, p.heightCm) }
        val older = p.age >= OLDER
        val (title, text) = words(bmi, ratio, older, p.heightCm)
        val fat = if (waistCm == null || bmi >= HEAVY) null else fat(p.sex, p.weightKg, waistCm)?.let {
            (it - FAT_BAND).coerceAtLeast(leastFat(p.sex)).roundToInt()..(it + FAT_BAND).roundToInt()
        }
        return BodyAssessment(
            title = title,
            text = text,
            bmi = bmi,
            // Вес выше обычного сам по себе ничего не значит: это могут быть и мышцы.
            bmiTone = when {
                bmi < Bmi.LOW -> BodyAssessment.Tone.LESS
                bmi >= HEAVY || bmi >= Bmi.HIGH && ratio != null && ratio > NEAR.last -> BodyAssessment.Tone.MORE
                else -> BodyAssessment.Tone.FINE
            },
            weights = if (older) null else Bmi.weights(p.heightCm),
            ratio100 = ratio,
            ratioTone = if (ratio != null && ratio > NEAR.last) BodyAssessment.Tone.MORE else BodyAssessment.Tone.FINE,
            fat = fat,
            lean = fat?.let { (p.weightKg * (100 - it.last) / 100).roundToInt()..(p.weightKg * (100 - it.first) / 100).roundToInt() },
        )
    }

    /** Около половины роста: сантиметр туда или сюда — ошибка ленты. */
    private val NEAR = 49..50

    private fun words(bmi: Double, ratio: Int?, older: Boolean, heightCm: Int): Pair<String, String> {
        val half = t("{0}\u00A0см", formatKg(heightCm / 2.0))
        return when {
            bmi < Bmi.LOW -> t("Вес ниже обычного для вашего роста") to
                t("Сейчас лучше набирать, а не худеть. Если вес уходит сам, без диеты, покажитесь врачу.")
            bmi >= HEAVY -> t("Вес заметно выше обычного для вашего роста") to
                t("Формулы здесь неточны, поэтому долю жира не показываем. Следите за талией и весом, а план питания лучше обсудить с врачом.")
            ratio != null && ratio >= 60 -> t("Талия заметно больше половины роста") to
                t("С такой талией чаще встречаются высокое давление и сахар: если давно не проверяли, проверьте. ") +
                (if (older) t("Уменьшать её лучше ходьбой и силовыми, без строгой диеты.") else t("Начать можно с ходьбы, силовых и небольшого дефицита."))
            ratio != null && ratio > NEAR.last && older -> t("Талия больше половины роста") to
                t("Уменьшать её лучше ходьбой и силовыми, без строгой диеты: при быстром похудении уходят и мышцы.")
            ratio != null && ratio > NEAR.last && bmi < Bmi.HIGH -> t("Вес обычный, талия больше половины роста") to
                t("Жир собирается на животе, так бывает и при обычном весе. Помогают силовые и ходьба, строгая диета не нужна.")
            ratio != null && ratio > NEAR.last -> t("Талия больше половины роста") to
                t("Для здоровья полезнее, когда она меньше: для вас это до {0}. Даже несколько сантиметров за полгода уже много значат.", half)
            ratio != null && ratio in NEAR -> t("Талия около половины роста") to
                t("Половина вашего роста — {0}. Сантиметр туда или сюда здесь ошибка ленты, важнее, куда талия движется за два-три месяца.", half)
            older && bmi < OLDER_LEAN -> t("Худеть не стоит") to
                t("После 65 лет небольшой запас веса полезен. Важнее сила, белок и чтобы вес не уходил сам.")
            ratio != null && older -> t("Талия меньше половины роста") to
                t("После 65 лет границы веса мягче. Главное — сохранить мышцы: силовые и белок в каждой еде.")
            ratio != null && bmi >= Bmi.HIGH -> t("Талия меньше половины роста") to
                t("Вес выше среднего для вашего роста, но жира на животе, судя по талии, немного. Так часто бывает у тех, кто давно тренируется.")
            ratio != null -> t("Талия меньше половины роста") to
                t("Это хороший ориентир для здоровья. Худеть ради него не нужно, цель выбирайте по желанию.")
            older -> t("После 65 лет границы веса мягче") to t("Главное — сохранить мышцы: силовые и белок в каждой еде. Измерьте талию, она скажет больше веса.")
            bmi >= Bmi.HIGH -> t("Вес выше среднего для вашего роста") to
                t("Весы не отличают мышцы от жира. Измерьте талию: она покажет, есть ли что менять.")
            else -> t("Вес обычный для вашего роста") to
                t("Сколько в нём жира и где он, по весу не видно. Измерьте талию, и оценка станет точнее.")
        }
    }
}

/** Как изменилось одно место: последний замер против того, что был не меньше месяца назад, а если такого нет — первого. */
data class SiteChange(val site: BodySite, val now: Double, val day: Long, val was: Double, val from: Long) {
    val diff: Double get() = ((now - was) * 10).roundToInt() / 10.0
    /** Больше ошибки ленты. */
    val real: Boolean get() = abs(diff) >= site.real - 1e-6
    val days: Long get() = day - from
}

/** Что говорят замеры вместе с весом. Одна мысль, в прошедшем времени и с числом; если сказать нечего, то ничего. */
object BodyChange {
    /** За меньший срок лента видит в основном воду и еду. */
    const val MIN_DAYS = 28
    /** Замер старше этого о сегодняшнем дне уже не говорит. */
    private const val FRESH_DAYS = 45
    /** С весом за последний месяц сравниваем только свежую талию: мерить её просим раз в две недели. */
    private const val PACE_DAYS = 21
    private const val PACE_SPAN = 90
    private val LIMBS = listOf(BodySite.ARM, BodySite.THIGH, BodySite.CHEST, BodySite.CALF)

    fun of(list: List<BodyMeasure>, site: BodySite): SiteChange? {
        val own = list.filter { site in it.cm }
        val last = own.lastOrNull() ?: return null
        val from = own.lastOrNull { it.day <= last.day - MIN_DAYS } ?: own.first()
        if (from.day == last.day) return null
        return SiteChange(site, last.cm.getValue(site), last.day, from.cm.getValue(site), from.day)
    }

    private fun steady(list: List<BodyMeasure>, site: BodySite, today: Long): SiteChange? =
        of(list, site)?.takeIf { it.days >= MIN_DAYS && today - it.day <= FRESH_DAYS }

    /** На сколько сантиметров уменьшилась талия, если это не ошибка ленты: тогда совет «ешьте меньше» по весу не нужен. */
    fun waistDown(list: List<BodyMeasure>, today: Long): Double? =
        steady(list, BodySite.WAIST, today)?.takeIf { it.real && it.diff < 0 && it.days <= PACE_SPAN && today - it.day <= PACE_DAYS }?.let { -it.diff }

    /** Средний вес около этого дня: одно взвешивание скачет на килограмм. */
    private fun weightNear(points: List<WeighIn>, day: Long): Double? =
        points.filter { abs(it.epochDay - day) <= 7 }.takeIf { it.size >= 2 }?.map { it.kg }?.average()

    private fun span(c: SiteChange): String = (c.days / 7).toInt().let { t("за\u00A0{0}\u00A0{1}", it, plural(it, "неделю", "недели", "недель")) }

    /** @param keepWeight худеть этому человеку не на пользу ([NutritionCalculator.fragile]): похудение не хвалим */
    fun conclusion(list: List<BodyMeasure>, weighIns: List<WeighIn>, today: Long, keepWeight: Boolean = false): String? {
        val all = BodySite.entries.mapNotNull { steady(list, it, today) }
        val waist = all.firstOrNull { it.site == BodySite.WAIST }
        val limbs = LIMBS.mapNotNull { s -> all.firstOrNull { it.site == s && it.real } }
        val base = waist ?: limbs.firstOrNull() ?: return null
        val before = weightNear(weighIns, base.from)
        val after = weightNear(weighIns, base.day)
        // Доля, на которую изменился вес; null — взвешиваний рядом с замерами мало.
        val weight = if (before != null && after != null) (after - before) / before else null
        val flat = weight != null && abs(weight) < 0.01

        if (waist != null && waist.real) {
            val cm = t("{0}\u00A0см", formatKg(abs(waist.diff)))
            val span = span(waist)
            return if (waist.diff < 0) {
                val thinner = limbs.firstOrNull { it.diff < 0 && it.site != BodySite.CHEST }
                val fast = weight != null && weight / (waist.days / 7.0) < -0.01
                when {
                    weight == null -> t("Талия меньше на {0} {1}.", cm, span)
                    flat -> t("Вес прежний, а талия меньше на {0} {1}. Похоже, жира стало меньше, а мышцы на месте.", cm, span)
                    weight > 0 -> t("Вес прибавился, а талия меньше на {0} {1}. Похоже, мышц стало больше, а жира меньше.", cm, span)
                    thinner != null && fast ->
                        t("Талия меньше на {0}, но и {1} меньше на {2}\u00A0см. " +
                            "Возможно, вес уходит слишком быстро: держите силовые и белок.", cm, thinner.site.title.low(), formatKg(abs(thinner.diff)))
                    keepWeight -> t("Уходят и вес, и талия: минус {0} {1}. Сейчас это не на пользу.", cm, span)
                    fast -> t("Уходят и вес, и талия: минус {0} {1}. Это быстро: держите силовые и белок.", cm, span)
                    else -> t("Уходят и вес, и талия: минус {0} {1}. Похоже, в основном это жир.", cm, span)
                }
            } else {
                val bigger = limbs.firstOrNull { it.diff > 0 }
                when {
                    weight == null -> t("Талия больше на {0} {1}.", cm, span)
                    flat -> t("Талия больше на {0} при том же весе. Измерьте ещё раз через неделю: живот меняется и от еды.", cm)
                    weight < 0 -> t("Вес ушёл, а талия больше на {0}. Повторите замер через неделю в тех же условиях.", cm)
                    bigger != null -> t("Больше стали и {0}, и талия. Вместе с мышцами прибавляется жир, при наборе это обычно.", bigger.site.title.low())
                    else -> t("Прибавились и вес, и талия: плюс {0} {1}. Похоже, в основном это жир.", cm, span)
                }
            }
        }
        limbs.maxByOrNull { abs(it.diff) / it.site.real }?.let { l ->
            val cm = t("{0}\u00A0см", formatKg(abs(l.diff)))
            val span = span(l)
            return when {
                l.diff > 0 && waist != null -> t("{0} больше на {1} {2}, талия прежняя. Похоже, растут мышцы.", l.site.title, cm, span)
                l.diff > 0 -> t("{0} больше на {1} {2}.", l.site.title, cm, span)
                else -> t("{0} меньше на {1} {2}.", l.site.title, cm, span)
            }
        }
        if (all.any { it.real }) return null
        if (weight != null && weight <= -0.02) return t("Вес снизился. Талия меняется медленнее: один-два сантиметра лента не покажет, посмотрите через месяц.")
        return t("Заметных изменений {0} нет: разница в пределах ошибки ленты.", span(base))
    }
}

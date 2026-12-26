package com.trenapp.data.model

import com.trenapp.i18n.k
import com.trenapp.i18n.tr


/** Крупная часть тела: используется для фильтра в библиотеке упражнений. */
enum class BodyPart(private val ruTitle: String) {
    CHEST(k("Грудь")),
    BACK(k("Спина")),
    LEGS(k("Ноги")),
    GLUTES(k("Ягодицы")),
    SHOULDERS(k("Плечи")),
    ARMS(k("Руки")),
    CORE(k("Пресс")),
    CARDIO(k("Кардио")),
    ;

    val title: String get() = tr(ruTitle)
}

/** Мышца: используется для подсчёта недельного объёма. */
enum class Muscle(private val ruTitle: String) {
    CHEST(k("Грудные")),
    LATS(k("Широчайшие")),
    UPPER_BACK(k("Верх спины")),
    TRAPS(k("Трапеции")),
    LOWER_BACK(k("Поясница")),
    FRONT_DELTS(k("Передняя дельта")),
    SIDE_DELTS(k("Средняя дельта")),
    REAR_DELTS(k("Задняя дельта")),
    BICEPS(k("Бицепс")),
    TRICEPS(k("Трицепс")),
    FOREARMS(k("Предплечья")),
    QUADS(k("Квадрицепс")),
    HAMSTRINGS(k("Бицепс бедра")),
    GLUTES(k("Ягодичные")),
    ADDUCTORS(k("Приводящие")),
    ABDUCTORS(k("Отводящие")),
    CALVES(k("Икры")),
    ABS(k("Пресс")),
    OBLIQUES(k("Косые мышцы")),
    CARDIO(k("Сердце и выносливость")),
    ;

    val title: String get() = tr(ruTitle)
}

enum class Equipment(private val ruTitle: String) {
    BARBELL(k("Штанга")),
    EZ_BAR(k("EZ-гриф")),
    DUMBBELL(k("Гантели")),
    MACHINE(k("Тренажёр")),
    CABLE(k("Блок")),
    SMITH(k("Смит")),
    BODYWEIGHT(k("Свой вес")),
    KETTLEBELL(k("Гиря")),
    CARDIO_MACHINE(k("Кардиотренажёр")),
    JUMP_ROPE(k("Скакалка")),
    BATTLE_ROPE(k("Канаты")),
    BAND(k("Резинка")),
    HOUSEHOLD(k("Подручный вес")),
    ;

    val title: String get() = tr(ruTitle)
}

/** Где занимаются. */
enum class TrainPlace(private val ruTitle: String, private val ruSubtitle: String) {
    GYM(k("Зал"), k("Штанга, гантели, тренажёры")),
    HOME(k("Дом"), k("Со своим весом и тем, что есть")),
    ;

    val title: String get() = tr(ruTitle)
    val subtitle: String get() = tr(ruSubtitle)
}

/** Чем занимаются дома. Стул или диван, стена и рюкзак есть у каждого, о них не спрашиваем. */
enum class HomeGear(private val ruTitle: String) {
    DUMBBELLS(k("Гантели")),
    BAND(k("Резинка")),
    BAR(k("Турник")),
    ;

    val title: String get() = tr(ruTitle)
}

/** Чему в программе достаётся больше подходов. [title] — внутри фраз, [short] — на переключателе. */
enum class Accent(internal val ruTitle: String, private val ruShort: String) {
    EVEN(k("без акцента"), k("Ровно")),
    LOWER(k("ноги и ягодицы"), k("Ноги и ягодицы")),
    UPPER(k("верх тела"), k("Верх")),
    ;

    val title: String get() = tr(ruTitle)
    val short: String get() = tr(ruShort)
}

enum class Mechanic(private val ruTitle: String) {
    COMPOUND(k("Базовое")),
    ISOLATION(k("Изолирующее")),
    ;

    val title: String get() = tr(ruTitle)
}

enum class Level(private val ruTitle: String) {
    BEGINNER(k("Новичок")),
    INTERMEDIATE(k("Средний")),
    ADVANCED(k("Опытный")),
    ;

    val title: String get() = tr(ruTitle)
}

/** Что записывается в подходе. */
enum class TrackType {
    WEIGHT_REPS,
    BODYWEIGHT_REPS,
    TIME,
    CARDIO,
}

enum class Sex(private val ruTitle: String) {
    MALE(k("Мужской")),
    FEMALE(k("Женский")),
    ;

    val title: String get() = tr(ruTitle)
}

/**
 * Цель. [title] показывается в списке выбора, [short] — внутри фраз («для цели «рельеф»»).
 * Порядок — от снижения веса к набору: так он и показывается в анкете.
 */
enum class Goal(private val ruTitle: String, private val ruSubtitle: String, private val ruShort: String) {
    FAT_LOSS(
        k("Похудеть"),
        k("Умеренный дефицит калорий и силовые, чтобы сберечь мышцы"),
        k("похудение"),
    ),
    RECOMP(
        k("Меньше жира, больше мышц"),
        k("Вес меняется мало, упор на силовые и белок. Лучше всего выходит у новичков и после перерыва"),
        k("рельеф"),
    ),
    MUSCLE_GAIN(
        k("Набрать мышечную массу"),
        k("Больше объёма и силы. Небольшой профицит калорий, немного жира тоже прибавится"),
        k("набор массы"),
    ),
    STRENGTH(
        k("Стать сильнее"),
        k("Рост рабочих весов в базовых упражнениях"),
        k("сила"),
    ),
    FITNESS(
        k("Поддерживать форму"),
        k("Здоровье и регулярность без строгих цифр"),
        k("поддержание формы"),
    ),
    ;

    val title: String get() = tr(ruTitle)
    val subtitle: String get() = tr(ruSubtitle)
    val short: String get() = tr(ruShort)
}

enum class Experience(private val ruTitle: String, private val ruSubtitle: String) {
    BEGINNER(k("Новичок"), k("Меньше 6 месяцев регулярных тренировок")),
    INTERMEDIATE(k("Средний"), k("От 6 месяцев до 3 лет")),
    ADVANCED(k("Опытный"), k("Больше 3 лет")),
    ;

    val title: String get() = tr(ruTitle)
    val subtitle: String get() = tr(ruSubtitle)
}

enum class TrainingBreak(private val ruTitle: String, val reentryWeeks: Int) {
    NONE(k("Тренируюсь сейчас"), 0),
    SHORT(k("Перерыв до 6 месяцев"), 2),
    LONG(k("Перерыв больше 6 месяцев"), 3),
    ;

    val title: String get() = tr(ruTitle)
}

enum class ActivityLevel(private val ruTitle: String, private val ruSubtitle: String, val factor: Double) {
    SEDENTARY(k("Сидячая"), k("Офис, мало ходьбы"), 1.2),
    MODERATE(k("Умеренная"), k("Много хожу, иногда на ногах"), 1.3),
    ACTIVE(k("Высокая"), k("Физическая работа"), 1.45),
    ;

    val title: String get() = tr(ruTitle)
    val subtitle: String get() = tr(ruSubtitle)
}

package com.trenapp.data.model

/** Крупная часть тела: используется для фильтра в библиотеке упражнений. */
enum class BodyPart(val title: String) {
    CHEST("Грудь"),
    BACK("Спина"),
    LEGS("Ноги"),
    GLUTES("Ягодицы"),
    SHOULDERS("Плечи"),
    ARMS("Руки"),
    CORE("Пресс"),
    CARDIO("Кардио"),
}

/** Мышца: используется для подсчёта недельного объёма. */
enum class Muscle(val title: String) {
    CHEST("Грудные"),
    LATS("Широчайшие"),
    UPPER_BACK("Верх спины"),
    TRAPS("Трапеции"),
    LOWER_BACK("Поясница"),
    FRONT_DELTS("Передняя дельта"),
    SIDE_DELTS("Средняя дельта"),
    REAR_DELTS("Задняя дельта"),
    BICEPS("Бицепс"),
    TRICEPS("Трицепс"),
    FOREARMS("Предплечья"),
    QUADS("Квадрицепс"),
    HAMSTRINGS("Бицепс бедра"),
    GLUTES("Ягодичные"),
    ADDUCTORS("Приводящие"),
    ABDUCTORS("Отводящие"),
    CALVES("Икры"),
    ABS("Пресс"),
    OBLIQUES("Косые мышцы"),
    CARDIO("Сердце и выносливость"),
}

enum class Equipment(val title: String) {
    BARBELL("Штанга"),
    EZ_BAR("EZ-гриф"),
    DUMBBELL("Гантели"),
    MACHINE("Тренажёр"),
    CABLE("Блок"),
    SMITH("Смит"),
    BODYWEIGHT("Свой вес"),
    KETTLEBELL("Гиря"),
    CARDIO_MACHINE("Кардиотренажёр"),
    JUMP_ROPE("Скакалка"),
    BATTLE_ROPE("Канаты"),
    BAND("Резинка"),
    HOUSEHOLD("Подручный вес"),
}

/** Где занимаются. */
enum class TrainPlace(val title: String, val subtitle: String) {
    GYM("Зал", "Штанга, гантели, тренажёры"),
    HOME("Дом", "Со своим весом и тем, что есть"),
}

/** Чем занимаются дома. Стул или диван, стена и рюкзак есть у каждого, о них не спрашиваем. */
enum class HomeGear(val title: String) {
    DUMBBELLS("Гантели"),
    BAND("Резинка"),
    BAR("Турник"),
}

/** Чему в программе достаётся больше подходов. [title] — внутри фраз, [short] — на переключателе. */
enum class Accent(val title: String, val short: String) {
    EVEN("без акцента", "Ровно"),
    LOWER("ноги и ягодицы", "Ноги и ягодицы"),
    UPPER("верх тела", "Верх"),
}

enum class Mechanic(val title: String) {
    COMPOUND("Базовое"),
    ISOLATION("Изолирующее"),
}

enum class Level(val title: String) {
    BEGINNER("Новичок"),
    INTERMEDIATE("Средний"),
    ADVANCED("Опытный"),
}

/** Что записывается в подходе. */
enum class TrackType {
    WEIGHT_REPS,
    BODYWEIGHT_REPS,
    TIME,
    CARDIO,
}

enum class Sex(val title: String) {
    MALE("Мужской"),
    FEMALE("Женский"),
}

/**
 * Цель. [title] показывается в списке выбора, [short] — внутри фраз («для цели «рельеф»»).
 * Порядок — от снижения веса к набору: так он и показывается в анкете.
 */
enum class Goal(val title: String, val subtitle: String, val short: String) {
    FAT_LOSS(
        "Похудеть",
        "Главное — убрать лишний вес. Заметный дефицит калорий, мышцы сохраняются",
        "похудение",
    ),
    RECOMP(
        "Сжечь жир и набрать мышцы",
        "Рельеф: жир уходит, мышцы растут, вес меняется мало. Лучше всего работает после перерыва",
        "рельеф",
    ),
    MUSCLE_GAIN(
        "Набрать мышечную массу",
        "Больше объёма и силы. Небольшой профицит калорий, немного жира тоже прибавится",
        "набор массы",
    ),
    STRENGTH(
        "Стать сильнее",
        "Рост рабочих весов в базовых упражнениях",
        "сила",
    ),
    FITNESS(
        "Поддерживать форму",
        "Здоровье и регулярность без строгих цифр",
        "поддержание формы",
    ),
}

enum class Experience(val title: String, val subtitle: String) {
    BEGINNER("Новичок", "Меньше 6 месяцев регулярных тренировок"),
    INTERMEDIATE("Средний", "От 6 месяцев до 3 лет"),
    ADVANCED("Опытный", "Больше 3 лет"),
}

enum class TrainingBreak(val title: String, val reentryWeeks: Int) {
    NONE("Тренируюсь сейчас", 0),
    SHORT("Перерыв до 6 месяцев", 2),
    LONG("Перерыв больше 6 месяцев", 3),
}

enum class ActivityLevel(val title: String, val subtitle: String, val factor: Double) {
    SEDENTARY("Сидячая", "Офис, мало ходьбы", 1.2),
    MODERATE("Умеренная", "Много хожу, иногда на ногах", 1.3),
    ACTIVE("Высокая", "Физическая работа", 1.45),
}

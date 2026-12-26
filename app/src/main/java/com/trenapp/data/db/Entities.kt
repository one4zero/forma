package com.trenapp.data.db

import com.trenapp.i18n.tr
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Упражнение. Встроенные упражнения загружаются из assets/data/exercises.json,
 * свои упражнения пользователя помечены isCustom.
 * Списки (мышцы, шаги техники) хранятся строками через разделитель.
 */
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bodyPart: String,
    val primaryMuscles: String,
    val secondaryMuscles: String,
    val equipment: String,
    val mechanic: String,
    val level: String,
    val trackType: String,
    val repsMin: Int,
    val repsMax: Int,
    val weightStep: Double,
    val steps: String,
    val tips: String,
    val mistakes: String,
    val isCustom: Boolean = false,
    val isArchived: Boolean = false,
    /** Предупреждения: кому упражнение не подходит и чем заменить. Строки через перевод строки. */
    @ColumnInfo(defaultValue = "") val cautions: String = "",
    /** Прыжки и удары о пол: нагрузка на колени и стопы. */
    @ColumnInfo(defaultValue = "0") val highImpact: Boolean = false,
)

@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Тексты приложения лежат в базе по-русски, переводятся при показе: [name] вместо [ruName]. */
    @ColumnInfo(name = "name") val ruName: String,
    @ColumnInfo(name = "description") val ruDescription: String,
    val goal: String,
    val level: String,
    val daysPerWeek: Int,
    val isActive: Boolean = false,
    val reentryWeeks: Int = 0,
    val createdAt: Long,
    val startedAt: Long? = null,
    /** Индекс следующего дня программы, который нужно выполнить. */
    val nextDayIndex: Int = 0,
    /** Под что собрана: место, снаряжение через запятую, акцент. Пусто — не записано (собрана до 1.7.0). */
    @ColumnInfo(defaultValue = "") val place: String = "",
    @ColumnInfo(defaultValue = "") val gear: String = "",
    @ColumnInfo(defaultValue = "") val accent: String = "",
) {
    val name: String get() = tr(ruName)
    val description: String get() = tr(ruDescription)
}

@Entity(
    tableName = "program_days",
    foreignKeys = [ForeignKey(
        entity = ProgramEntity::class,
        parentColumns = ["id"],
        childColumns = ["programId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("programId")],
)
data class ProgramDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long,
    val dayIndex: Int,
    @ColumnInfo(name = "name") val ruName: String,
    @ColumnInfo(name = "focus") val ruFocus: String,
) {
    val name: String get() = tr(ruName)
    val focus: String get() = tr(ruFocus)
}

@Entity(
    tableName = "program_exercises",
    foreignKeys = [ForeignKey(
        entity = ProgramDayEntity::class,
        parentColumns = ["id"],
        childColumns = ["dayId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("dayId"), Index("exerciseId")],
)
data class ProgramExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayId: Long,
    val exerciseId: String,
    val orderIndex: Int,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int,
    val note: String = "",
)

@Entity(tableName = "workout_sessions", indices = [Index("startedAt")])
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val programId: Long? = null,
    val programDayId: Long? = null,
    @ColumnInfo(name = "title") val ruTitle: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val note: String = "",
    /** Сколько миллисекунд тренировка стояла на паузе: в длительность не входит. */
    @ColumnInfo(defaultValue = "0") val pausedMs: Long = 0,
    /** Когда включили паузу; null — тренировка идёт. */
    val pausedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val warmupDone: Boolean = false,
    @ColumnInfo(defaultValue = "0") val cooldownDone: Boolean = false,
    /** Тренировка началась в часы поста (между рассветом и закатом в день поста). */
    @ColumnInfo(defaultValue = "0") val fasting: Boolean = false,
    /** Номера упражнений через запятую, которые человек сам завершил кнопкой. */
    @ColumnInfo(defaultValue = "") val closedExercises: String = "",
    /** Занимались дома: снаряды там другие, и веса из зала по ним не считают. */
    @ColumnInfo(defaultValue = "0") val home: Boolean = false,
    /** Дома под рукой были гантели. Снаряжение меняют и посреди программы, поэтому записано у каждой тренировки. */
    @ColumnInfo(defaultValue = "0") val dumbbells: Boolean = false,
) {
    val title: String get() = tr(ruTitle)
    val closedOrders: Set<Int> get() = closedExercises.split(',').mapNotNull { it.toIntOrNull() }.toSet()
}

@Entity(
    tableName = "workout_sets",
    foreignKeys = [ForeignKey(
        entity = WorkoutSessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val exerciseOrder: Int,
    val setIndex: Int,
    val weight: Double = 0.0,
    val reps: Int = 0,
    val durationSec: Int = 0,
    val distanceM: Double = 0.0,
    val rpe: Double? = null,
    val isWarmup: Boolean = false,
    val isDone: Boolean = false,
    val completedAt: Long? = null,
    /** Сколько секунд на самом деле отдыхали после этого подхода. 0 — не записано. */
    @ColumnInfo(defaultValue = "0") val restSec: Int = 0,
    /** Кардио: скорость, км/ч. */
    @ColumnInfo(defaultValue = "0") val speedKmh: Double = 0.0,
    /** Кардио: наклон дорожки, %. */
    @ColumnInfo(defaultValue = "0") val incline: Double = 0.0,
    /** Кардио: уровень нагрузки (сопротивление) на тренажёре. */
    @ColumnInfo(defaultValue = "0") val level: Double = 0.0,
    /** Кардио: средний пульс за подход, уд/мин. null — данных нет. */
    val hrAvg: Int? = null,
    /** Кардио: максимальный пульс за подход. */
    val hrMax: Int? = null,
    /** Подход облегчён специально (разгрузка): в прогрессию и поиск застоя не идёт. */
    @ColumnInfo(defaultValue = "0") val deload: Boolean = false,
)

/**
 * Шаг при застое в упражнении или лёгкая неделя для всей программы.
 * [kind] — [com.trenapp.domain.StepKind]. Для лёгкой недели [exerciseId] пустой.
 */
@Entity(tableName = "plateau_steps", indices = [Index("exerciseId")])
data class PlateauStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String? = null,
    val kind: String,
    val appliedAt: Long,
    /** До какого времени действует (лёгкая неделя, блок в другом диапазоне, замена). */
    val untilAt: Long? = null,
    /** Шаг закрыт: разгрузка сделана, неделя закончена, диапазон или упражнение вернули. */
    val closedAt: Long? = null,
    /** Тренировка, в которой сделана разгрузка упражнения. */
    val sessionId: Long? = null,
    /** Упражнение программы, в котором меняли диапазон или упражнение. */
    val programExerciseId: Long? = null,
    /** Что было: диапазон «8-12» или id упражнения до замены. */
    val fromValue: String = "",
    /** Что стало: диапазон «5-8» или id нового упражнения. */
    val toValue: String = "",
    /** Стартовый вес в новом диапазоне, кг. */
    val weight: Double? = null,
)

/** Вес тела, одна запись на день. Столбцы обхватов остались пустыми: замеры лежат в [BodyMeasureEntity]. */
@Entity(tableName = "body_metrics", indices = [Index(value = ["epochDay"], unique = true)])
data class BodyMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val weight: Double? = null,
    val bodyFat: Double? = null,
    val waist: Double? = null,
    val chest: Double? = null,
    val hips: Double? = null,
    val arm: Double? = null,
    val thigh: Double? = null,
    val note: String = "",
)

/**
 * Обхваты тела в сантиметрах, одна запись на день. Не в [BodyMetricEntity]: при синхронизации побеждает более поздняя запись
 * целиком, и вес с одного телефона стёр бы замеры, которые в тот же день сделали на другом.
 */
@Entity(tableName = "body_measures", indices = [Index(value = ["epochDay"], unique = true)])
data class BodyMeasureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    /** На уровне пупка. */
    val waist: Double? = null,
    val hips: Double? = null,
    val chest: Double? = null,
    /** Напряжённая, локоть под прямым углом. */
    val arm: Double? = null,
    val thigh: Double? = null,
    val calf: Double? = null,
    val neck: Double? = null,
)

/** Продукт или рецепт. Пищевая ценность указана на 100 г. */
@Entity(tableName = "foods", indices = [Index(value = ["seedKey"], unique = true), Index("barcode")])
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seedKey: String? = null,
    @ColumnInfo(name = "name") val ruName: String,
    @ColumnInfo(name = "category") val ruCategory: String = "",
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val fiber: Double = 0.0,
    @ColumnInfo(name = "servingName") val ruServingName: String = "",
    val servingGrams: Double = 0.0,
    val barcode: String? = null,
    val isCustom: Boolean = false,
    val isRecipe: Boolean = false,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    /** Сколько миллилитров воды в 100 г: у напитков засчитывается в воду за день. 0 — не напиток. */
    @ColumnInfo(defaultValue = "0") val waterPer100: Double = 0.0,
    /** КБЖУ поправлены вручную: обновление встроенной базы их не трогает. */
    @ColumnInfo(defaultValue = "0") val isEdited: Boolean = false,
    /** Витамины, минералы и омега-3 на 100 г строкой [com.trenapp.domain.MicroText]; пусто — состав неизвестен. */
    @ColumnInfo(defaultValue = "") val micros: String = "",
) {
    val name: String get() = tr(ruName)
    val category: String get() = tr(ruCategory)
    val servingName: String get() = tr(ruServingName)
}

/** Состав продукта без остального: читается сразу для всех, и убранных из списка тоже — записи с ними остались в дневнике. */
data class FoodMicros(
    val id: Long,
    val seedKey: String?,
    @ColumnInfo(name = "name") val ruName: String,
    @ColumnInfo(name = "category") val ruCategory: String,
    val micros: String,
) {
    val name: String get() = tr(ruName)
}

@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(entity = FoodEntity::class, parentColumns = ["id"], childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FoodEntity::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("recipeId"), Index("foodId")],
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val foodId: Long,
    val grams: Double,
)

/**
 * Запись в дневнике питания. Калории и БЖУ сохраняются копией, чтобы история
 * не менялась, если потом отредактировать продукт.
 */
@Entity(tableName = "meal_entries", indices = [Index("epochDay")])
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val mealType: String,
    val foodId: Long? = null,
    @ColumnInfo(name = "name") val ruName: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
    val createdAt: Long,
    /** Клетчатка, г. Записи до версии 0.5 получают её из продукта при обновлении базы. */
    @ColumnInfo(defaultValue = "0") val fiber: Double = 0.0,
    /** Вода из этой записи (чай, молоко, протеин на воде): входит в воду за день. */
    @ColumnInfo(defaultValue = "0") val waterMl: Double = 0.0,
    /** Сколько штук или порций, если записывали штуками: «3 шт». Пусто — только граммы. */
    @ColumnInfo(name = "portion", defaultValue = "") val ruPortion: String = "",
    /** Спортпит: какая это добавка (имя [com.trenapp.domain.Supplement]), для календаря приёмов. Пусто — своя или не добавка. */
    @ColumnInfo(defaultValue = "") val supplement: String = "",
    /**
     * Спортпит: когда приняли относительно тренировки (имя [com.trenapp.domain.IntakeTiming]).
     * Пусто — не выбирали, определяется по времени записи.
     */
    @ColumnInfo(defaultValue = "") val timing: String = "",
) {
    val name: String get() = com.trenapp.domain.SupplementCalc.shown(supplement, ruName, grams)
    val portion: String get() = tr(ruPortion)
}

@Entity(tableName = "water_entries", indices = [Index("epochDay")])
data class WaterEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val ml: Int,
    val createdAt: Long,
)

package com.trenapp.data.repo

import com.trenapp.i18n.k
import android.content.Context
import com.trenapp.data.db.AppDatabase
import com.trenapp.data.db.DayTotals
import com.trenapp.data.db.DiaryDao
import com.trenapp.data.db.FoodDao
import com.trenapp.data.db.FoodEntity
import com.trenapp.data.db.MealEntryEntity
import com.trenapp.data.db.WaterEntryEntity
import com.trenapp.data.db.quietly
import com.trenapp.data.model.MealType
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.domain.FoodDraft
import com.trenapp.domain.IntakeTiming
import com.trenapp.domain.Micro
import com.trenapp.domain.MicroBook
import com.trenapp.domain.MicroText
import com.trenapp.domain.SeedFood
import com.trenapp.domain.Supplement
import com.trenapp.domain.SupplementDose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

/** Пищевая ценность порции заданного веса. */
data class Portion(val kcal: Double, val protein: Double, val fat: Double, val carbs: Double, val fiber: Double = 0.0)

fun FoodEntity.portion(grams: Double): Portion = per100.portion(grams)

/** Калории, БЖУ и клетчатка на 100 г: как на этикетке. */
data class Per100(val kcal: Double, val protein: Double, val fat: Double, val carbs: Double, val fiber: Double = 0.0) {
    fun portion(grams: Double): Portion {
        val k = grams / 100.0
        return Portion(kcal * k, protein * k, fat * k, carbs * k, fiber * k)
    }
}

val FoodEntity.per100: Per100 get() = Per100(kcal, protein, fat, carbs, fiber)

/** КБЖУ записи в пересчёте на 100 г. */
val MealEntryEntity.per100: Per100?
    get() = if (grams > 0) {
        Per100(kcal * 100 / grams, protein * 100 / grams, fat * 100 / grams, carbs * 100 / grams, fiber * 100 / grams)
    } else {
        null
    }

/**
 * Во сколько съели: время записи, если оно относится к дню записи. Запись, сделанная задним
 * числом в другой день, времени не знает, пока его не укажут.
 */
fun MealEntryEntity.eatenAt(zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): java.time.LocalTime? {
    val at = java.time.Instant.ofEpochMilli(createdAt).atZone(zone)
    return if (at.toLocalDate().toEpochDay() == epochDay) at.toLocalTime().withSecond(0).withNano(0) else null
}

/** Момент «день [epochDay], время [time]» в миллисекундах. */
fun atTime(epochDay: Long, time: java.time.LocalTime, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Long =
    java.time.LocalDate.ofEpochDay(epochDay).atTime(time).atZone(zone).toInstant().toEpochMilli()

/** Регистр не важен, «ё» и «е» — одна буква, турецкие буквы равны похожим латинским. */
fun searchKey(s: String): String = buildString(s.length) {
    // В турецком пишут и «sut», и «süt», и заглавные İ и I там разные буквы: для поиска всё это одно и то же.
    for (c in s.lowercase(java.util.Locale.ROOT)) {
        if (c == '\u0307') continue
        val at = ACCENTED.indexOf(c)
        append(if (at < 0) c else PLAIN[at])
    }
}

private const val ACCENTED = "ёıçğöşüâîû"
private const val PLAIN = "еicgosuaiu"

class NutritionRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val foods: FoodDao,
    private val diary: DiaryDao,
    private val store: ProfileStore,
) {
    val allFoods: Flow<List<FoodEntity>> = foods.observeAll()
    val recentFoods: Flow<List<FoodEntity>> = foods.observeRecent()

    /** Витамины всех продуктов, и убранных из списка тоже. */
    val micros: Flow<List<com.trenapp.data.db.FoodMicros>> = foods.observeMicros()

    fun meals(day: Long): Flow<List<MealEntryEntity>> = diary.observeMeals(day)
    fun mealsBetween(from: Long, to: Long): Flow<List<MealEntryEntity>> = diary.observeMealsBetween(from, to)
    fun totals(day: Long): Flow<DayTotals> = diary.observeTotals(day)
    fun water(day: Long): Flow<Int> = diary.observeWater(day)
    fun drinkWater(day: Long): Flow<Int> = diary.observeDrinkWater(day)
    fun supplementsBetween(fromDay: Long, toDay: Long): Flow<List<MealEntryEntity>> = diary.observeSupplementsBetween(fromDay, toDay)
    fun supplementsAround(fromMs: Long, toMs: Long, day: Long): Flow<List<MealEntryEntity>> =
        diary.observeSupplementsAround(fromMs, toMs, day)
    fun kcalByDay(from: Long, to: Long): Flow<List<com.trenapp.data.db.DayKcal>> = diary.observeKcalByDay(from, to)
    fun waterByDay(from: Long, to: Long): Flow<List<com.trenapp.data.db.DayWater>> = diary.observeWaterByDay(from, to)

    /** Загружает базу продуктов из assets/data/foods.json. Свои продукты пользователя не трогает. */
    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        val root = JSONObject(context.assets.open(SEED_PATH).bufferedReader().use { it.readText() })
        val version = root.getInt("version")
        val seeded = store.foodSeedVersion()
        if (seeded >= version && foods.seededCount() > 0) return@withContext
        // Клетчатка появилась в версии 0.5. Дописываем её один раз: позже ноль — это то, что человек указал сам.
        val addFiber = seeded < FIBER_SEED_VERSION
        val items = root.getJSONArray("foods")
        db.quietly {
            for (i in 0 until items.length()) {
                val o = items.getJSONObject(i)
                val key = o.getString("key")
                val entity = FoodEntity(
                    seedKey = key,
                    ruName = o.getString("name"),
                    ruCategory = o.optString("cat"),
                    kcal = o.getDouble("kcal"),
                    protein = o.getDouble("p"),
                    fat = o.getDouble("f"),
                    carbs = o.getDouble("c"),
                    fiber = o.optDouble("fi", 0.0),
                    ruServingName = o.optString("sn"),
                    servingGrams = o.optDouble("sg", 0.0),
                    waterPer100 = o.optDouble("w", 0.0),
                    micros = seedMicros(o.optJSONObject("n")),
                )
                val existing = foods.bySeedKey(key)
                if (existing == null) {
                    foods.insert(entity)
                } else if (existing.isEdited) {
                    // КБЖУ поправлены вручную по этикетке: оставляем как есть, только дописываем то, чего не было.
                    foods.update(
                        existing.copy(
                            fiber = if (addFiber && existing.fiber == 0.0) entity.fiber else existing.fiber,
                            micros = existing.micros.ifEmpty { if (sameFood(existing, entity)) entity.micros else "" },
                        ),
                    )
                } else {
                    foods.update(
                        entity.copy(
                            id = existing.id, isFavorite = existing.isFavorite, isArchived = existing.isArchived,
                            // Состав, который зависит от марки, человек мог внести сам.
                            micros = entity.micros.ifEmpty { existing.micros },
                        ),
                    )
                }
            }
            // Записи, сделанные до клетчатки, получают её из продукта.
            if (addFiber) diary.backfillFiber()
        }
        store.setFoodSeedVersion(version)
    }

    /** Витамины продукта, какими их даёт база. */
    private suspend fun seedMicrosOf(key: String): String = withContext(Dispatchers.IO) {
        val items = JSONObject(context.assets.open(SEED_PATH).bufferedReader().use { it.readText() }).getJSONArray("foods")
        seedMicros((0 until items.length()).map(items::getJSONObject).firstOrNull { it.getString("key") == key }?.optJSONObject("n"))
    }

    private fun seedMicros(o: JSONObject?): String {
        if (o == null) return ""
        return MicroText.write(Micro.entries.filter { o.has(it.code) }.associateWith { o.getDouble(it.code) })
    }

    /**
     * Дописывает витамины продуктам с теми же названиями, КБЖУ не трогает.
     * @return сколько продуктов получили витамины
     */
    suspend fun addMicros(drafts: List<FoodDraft>): Int {
        val found = drafts.filter { it.micros.isNotEmpty() }.associateBy { searchKey(it.name.trim()) }
        if (found.isEmpty()) return 0
        // Только тем, у кого витаминов нет: у продукта базы с таким же названием цифры из таблиц, они точнее ответа ИИ.
        val match = foods.all().filter { it.micros.isBlank() }.mapNotNull { f ->
            found[searchKey(f.name.trim())]?.let { f.copy(micros = MicroText.write(it.micros)) }
        }
        match.forEach { foods.update(it) }
        return match.distinctBy { searchKey(it.name.trim()) }.size
    }

    /**
     * Продукты без витаминов: сначала съеденные [eaten], за ними остальные свои. Больше тридцати ИИ за раз считает небрежно.
     * Капсул в списке нет: сколько в них чего, написано на банке, а ИИ это только придумает.
     */
    suspend fun withoutMicros(eaten: List<Long>): List<FoodEntity> = foods.all()
        .filter { it.micros.isBlank() && it.ruCategory != MicroBook.SPORT && (it.id in eaten || (it.isCustom && !it.isArchived)) }
        .filter { Supplement.detect(it.ruName)?.isCapsule != true }
        .distinctBy { searchKey(it.name.trim()) }
        .sortedWith(compareBy({ it.id !in eaten }, { it.name }))
        .take(30)

    suspend fun food(id: Long): FoodEntity? = foods.get(id)
    suspend fun foodByKey(key: String): FoodEntity? = foods.bySeedKey(key)
    suspend fun totalsOf(day: Long): DayTotals = diary.totals(day)

    suspend fun createFood(
        name: String,
        kcal: Double,
        protein: Double,
        fat: Double,
        carbs: Double,
        servingName: String,
        servingGrams: Double,
        isDrink: Boolean = false,
        fiber: Double = 0.0,
        micros: Map<Micro, Double> = emptyMap(),
    ): Long = foods.insert(
        FoodEntity(
            ruName = name.trim(),
            ruCategory = CUSTOM_CATEGORY,
            kcal = kcal,
            protein = protein,
            fat = fat,
            carbs = carbs,
            fiber = fiber,
            ruServingName = servingName.trim(),
            servingGrams = servingGrams,
            isCustom = true,
            // У напитка вода — всё, что не белки, жиры и углеводы.
            waterPer100 = if (isDrink) (100.0 - protein - fat - carbs).coerceIn(0.0, 100.0) else 0.0,
            micros = MicroText.write(micros),
        ),
    )

    /**
     * Правка продукта целиком: название, КБЖУ, вес штуки, напиток. Встроенный продукт помечается
     * изменённым, чтобы обновление базы его не перезаписало. Записи в дневнике не меняются.
     */
    suspend fun updateFood(
        id: Long,
        name: String,
        kcal: Double,
        protein: Double,
        fat: Double,
        carbs: Double,
        fiber: Double,
        pieceGrams: Double?,
        isDrink: Boolean,
        /** Новые витамины заменяют прежние; те, о которых здесь ни слова, остаются. */
        micros: Map<Micro, Double> = emptyMap(),
    ) {
        val f = foods.get(id) ?: return
        val water = when {
            !isDrink -> 0.0
            f.waterPer100 > 0 -> f.waterPer100
            else -> (100.0 - protein - fat - carbs).coerceIn(0.0, 100.0)
        }
        // Из продукта базы сделали другой: витамины прежнего ему не подходят. Внесённые человеком остаются.
        val other = f.seedKey != null && f.name != name.trim() && f.ruName != name.trim() && f.micros.isNotEmpty() && f.micros == seedMicrosOf(f.seedKey)
        val known = if (other) emptyMap() else MicroText.read(f.micros)
        foods.update(
            f.copy(
                // Форму открыли на другом языке и название не тронули: в базе остаётся русское, иначе перевод потеряется.
                ruName = if (name.trim() == f.name) f.ruName else name.trim(),
                kcal = kcal.round1(),
                protein = protein.round1(),
                fat = fat.round1(),
                carbs = carbs.round1(),
                fiber = fiber.round1(),
                ruServingName = if (pieceGrams == null) "" else f.ruServingName.ifBlank { k("1 шт") },
                servingGrams = pieceGrams ?: 0.0,
                waterPer100 = water,
                micros = MicroText.write(known + micros),
                isEdited = f.isEdited || f.seedKey != null,
            ),
        )
    }

    /** Убирает продукт из списка. Записи в дневнике с ним остаются. */
    suspend fun archiveFood(id: Long) {
        val f = foods.get(id) ?: return
        foods.update(f.copy(isArchived = true))
    }

    /**
     * @param values КБЖУ на 100 г, если их поправили при добавлении; null — как у продукта
     * @param at когда съели; null — сейчас
     */
    suspend fun addEntry(
        day: Long,
        meal: MealType,
        food: FoodEntity,
        grams: Double,
        note: String? = null,
        portion: String = "",
        values: Per100? = null,
        at: Long? = null,
    ): Long = diary.insertMeal(entry(day, meal, food, grams, note, portion, values, at))

    /** Тарелка целиком: или все продукты, или ни одного. */
    suspend fun addPlate(day: Long, idea: com.trenapp.domain.MealIdea) =
        diary.insertMeals(idea.items.map { entry(day, idea.meal, it.food, it.grams, null, it.pieces, null, null) })

    private fun entry(
        day: Long,
        meal: MealType,
        food: FoodEntity,
        grams: Double,
        note: String?,
        portion: String,
        values: Per100?,
        at: Long?,
    ): MealEntryEntity {
        val p = (values ?: food.per100).portion(grams)
        return MealEntryEntity(
            epochDay = day,
            mealType = meal.name,
            foodId = food.id,
            ruName = if (note != null) "${food.ruName}, $note" else food.ruName,
            grams = grams,
            kcal = p.kcal.round1(),
            protein = p.protein.round1(),
            fat = p.fat.round1(),
            carbs = p.carbs.round1(),
            fiber = p.fiber.round1(),
            createdAt = at ?: System.currentTimeMillis(),
            waterMl = (food.waterPer100 * grams / 100.0).round1(),
            ruPortion = portion,
            supplement = if (meal == MealType.SUPPLEMENTS) supplementOf(food)?.name.orEmpty() else "",
        )
    }

    /** Какая это добавка: готовая позиция из базы или свой продукт с понятным названием. */
    private fun supplementOf(food: FoodEntity): Supplement? =
        if (food.seedKey != null) Supplement.forSeedKey(food.seedKey) else Supplement.detect(food.ruName)

    /**
     * Записывает порцию добавки, собранную вручную (порошок и жидкость, капсулы), без ссылки на продукт.
     * @param timing когда приняли; null — определить по времени записи
     */
    suspend fun addDose(day: Long, s: Supplement, d: SupplementDose, timing: IntakeTiming?, at: Long? = null): Long = diary.insertMeal(
        MealEntryEntity(
            epochDay = day,
            mealType = MealType.SUPPLEMENTS.name,
            foodId = null,
            ruName = d.name,
            supplement = s.name,
            timing = timing?.name.orEmpty(),
            grams = d.grams,
            kcal = d.kcal.round1(),
            protein = d.protein.round1(),
            fat = d.fat.round1(),
            carbs = d.carbs.round1(),
            createdAt = at ?: System.currentTimeMillis(),
            waterMl = d.waterMl.round1(),
        ),
    )

    /** Меняет порцию добавки: название, вес, КБЖУ и вода берутся из новой порции, время остаётся. */
    suspend fun updateDose(entryId: Long, d: SupplementDose) {
        val e = diary.getMeal(entryId) ?: return
        diary.updateMeal(
            e.copy(
                ruName = d.name,
                grams = d.grams,
                kcal = d.kcal.round1(),
                protein = d.protein.round1(),
                fat = d.fat.round1(),
                carbs = d.carbs.round1(),
                waterMl = d.waterMl.round1(),
                ruPortion = "",
            ),
        )
    }

    /** Меняет вес записи; калории пересчитываются пропорционально сохранённой копии. */
    suspend fun updateGrams(entryId: Long, grams: Double, portion: String = "") {
        val e = diary.getMeal(entryId) ?: return
        if (e.grams <= 0) return
        val k = grams / e.grams
        diary.updateMeal(
            e.copy(
                grams = grams,
                kcal = (e.kcal * k).round1(),
                protein = (e.protein * k).round1(),
                fat = (e.fat * k).round1(),
                carbs = (e.carbs * k).round1(),
                fiber = (e.fiber * k).round1(),
                waterMl = (e.waterMl * k).round1(),
                ruPortion = portion,
            ),
        )
    }

    /**
     * Сохраняет правку записи: вес, КБЖУ на 100 г, время и приём пищи. Без новых КБЖУ калории
     * пересчитываются пропорционально весу; [meal] null — запись остаётся в своём приёме.
     */
    suspend fun updateEntry(
        entryId: Long,
        grams: Double,
        portion: String,
        values: Per100?,
        at: Long?,
        meal: com.trenapp.data.model.MealType? = null,
    ) {
        val e = diary.getMeal(entryId) ?: return
        if (grams <= 0) return
        val base = values ?: e.per100 ?: return
        val p = base.portion(grams)
        val water = if (e.grams > 0) e.waterMl * grams / e.grams else e.waterMl
        diary.updateMeal(
            e.copy(
                grams = grams,
                kcal = p.kcal.round1(),
                protein = p.protein.round1(),
                fat = p.fat.round1(),
                carbs = p.carbs.round1(),
                fiber = p.fiber.round1(),
                waterMl = water.round1(),
                ruPortion = portion,
                createdAt = at ?: e.createdAt,
                mealType = meal?.name ?: e.mealType,
            ),
        )
    }

    suspend fun setEntryTime(entryId: Long, at: Long) = diary.setCreatedAt(entryId, at)

    /**
     * Запоминает КБЖУ продукта, поправленные по этикетке. Встроенный продукт помечается
     * изменённым, чтобы обновление базы не вернуло старые значения.
     */
    suspend fun saveFoodValues(foodId: Long, values: Per100) {
        val f = foods.get(foodId) ?: return
        foods.update(
            f.copy(
                kcal = values.kcal.round1(),
                protein = values.protein.round1(),
                fat = values.fat.round1(),
                carbs = values.carbs.round1(),
                fiber = values.fiber.round1(),
                isEdited = true,
            ),
        )
    }

    /** Сколько раз записывали каждый продукт за последние [days] дней. */
    fun foodUse(today: Long, days: Int = 45): Flow<List<com.trenapp.data.db.FoodUse>> = diary.observeFoodUse(today - days)

    suspend fun deleteEntry(entryId: Long) = diary.deleteMeal(entryId)

    /** Меняет время приёма добавки; null — снова определять по времени записи. */
    suspend fun setTiming(entryId: Long, timing: IntakeTiming?) = diary.setTiming(entryId, timing?.name.orEmpty())

    suspend fun addWater(day: Long, ml: Int) {
        diary.insertWater(WaterEntryEntity(epochDay = day, ml = ml, createdAt = System.currentTimeMillis()))
    }

    /** Последняя вода, записанная кнопкой. Вода из напитков убирается вместе с самим напитком в дневнике. */
    fun lastWater(day: Long): Flow<WaterEntryEntity?> = diary.observeLastWater(day)

    suspend fun removeWater(id: Long) = diary.deleteWater(id)

    companion object {
        const val SEED_PATH = "data/foods.json"

        /** Версия foods.json, в которой у продуктов появилась клетчатка. */
        private const val FIBER_SEED_VERSION = 3
        val CUSTOM_CATEGORY = k("Мои продукты")

        /** Человек поправил цифры по этикетке, а не сделал из продукта базы другой: витамины базы ему подходят. */
        internal fun sameFood(edited: FoodEntity, seed: FoodEntity): Boolean = SeedFood.same(edited.ruName, edited.kcal, seed.ruName, seed.kcal)
        val CATEGORY_ORDER = listOf(
            CUSTOM_CATEGORY, k("Мясо и птица"), k("Рыба и морепродукты"), k("Яйца и молочное"), k("Крупы и гарниры"), k("Хлеб"),
            k("Овощи"), k("Фрукты и ягоды"), k("Орехи и семена"), k("Спортивное питание"), k("Готовые блюда"),
            k("Масла, соусы, сладкое"), k("Сладости и снеки"), k("Напитки"),
        )
        private fun Double.round1(): Double = (this * 10).roundToInt() / 10.0
    }
}

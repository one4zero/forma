package com.trenapp.data.repo

import com.trenapp.data.db.BodyMeasureDao
import com.trenapp.data.db.BodyMeasureEntity
import com.trenapp.data.db.BodyMetricDao
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.prefs.ProfileStore
import com.trenapp.domain.BodyMeasure
import com.trenapp.domain.BodySite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class BodyRepository(
    private val dao: BodyMetricDao,
    private val tape: BodyMeasureDao,
    private val profileStore: ProfileStore,
) {
    val weights: Flow<List<BodyMetricEntity>> = dao.observeWeights()

    /** Замеры лентой по дням. */
    val measures: Flow<List<BodyMeasure>> = tape.observeAll().map { rows -> rows.map(BodyMeasureEntity::toModel) }

    /** Записывает замеры за день. Мест, которых в [values] нет, не трогает; null — убрать это место. */
    suspend fun logMeasures(day: LocalDate, values: Map<BodySite, Double?>) =
        tape.edit(day.toEpochDay()) { old -> values.entries.fold(old) { m, (site, cm) -> m.with(site, cm) } }

    suspend fun deleteMeasures(epochDay: Long) = tape.delete(epochDay)

    /**
     * Записывает вес за день. Профиль (и норма калорий) обновляется, только если это
     * самое свежее взвешивание: запись задним числом не должна менять текущую норму.
     */
    suspend fun logWeight(kg: Double, day: LocalDate = LocalDate.now()) {
        val epochDay = day.toEpochDay()
        val first = dao.latestWeight() == null
        val existing = dao.get(epochDay)
        if (existing == null) {
            dao.insert(BodyMetricEntity(epochDay = epochDay, weight = kg))
        } else {
            dao.update(existing.copy(weight = kg))
        }
        // Первая запись, да ещё старая: в анкете вес свежее, норму по ней не меняем.
        if (first && LocalDate.now().toEpochDay() - epochDay > FRESH_DAYS) return
        syncProfileWeight()
    }

    /**
     * Анкету сохранили. Вес из неё — тоже взвешивание сегодняшнего дня, иначе старая запись или удаление
     * ошибочной подставили бы в норму не тот вес.
     */
    suspend fun onProfileSaved(before: com.trenapp.data.prefs.UserProfile, after: com.trenapp.data.prefs.UserProfile) {
        if (before.weightKg != after.weightKg || dao.latestWeight() == null) logWeight(after.weightKg)
    }

    /** Удаляет вес за день. Замеры этого дня лежат отдельно и остаются. */
    suspend fun deleteWeight(epochDay: Long) {
        dao.delete(epochDay)
        syncProfileWeight()
    }

    /** Взвешивания пришли с другого телефона. Единственное и старое профиль не трогает, как и в [logWeight]. */
    suspend fun onSynced() {
        val latest = dao.latestWeight() ?: return
        if (dao.weighIns() == 1 && LocalDate.now().toEpochDay() - latest.epochDay > FRESH_DAYS) return
        syncProfileWeight()
    }

    private suspend fun syncProfileWeight() {
        val latest = dao.latestWeight()?.weight ?: return
        profileStore.setWeight(latest)
    }

    private companion object {
        const val FRESH_DAYS = 7
    }
}

fun BodyMeasureEntity.toModel() = BodyMeasure(
    epochDay,
    buildMap {
        BodySite.entries.forEach { site ->
            when (site) {
                BodySite.WAIST -> waist
                BodySite.HIPS -> hips
                BodySite.CHEST -> chest
                BodySite.ARM -> arm
                BodySite.THIGH -> thigh
                BodySite.CALF -> calf
                BodySite.NECK -> neck
            }?.let { put(site, it) }
        }
    },
)

internal fun BodyMeasureEntity.with(site: BodySite, cm: Double?) = when (site) {
    BodySite.WAIST -> copy(waist = cm)
    BodySite.HIPS -> copy(hips = cm)
    BodySite.CHEST -> copy(chest = cm)
    BodySite.ARM -> copy(arm = cm)
    BodySite.THIGH -> copy(thigh = cm)
    BodySite.CALF -> copy(calf = cm)
    BodySite.NECK -> copy(neck = cm)
}

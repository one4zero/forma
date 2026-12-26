package com.trenapp.data.repo

import com.trenapp.data.db.BodyMetricDao
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.prefs.ProfileStore
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class WeightPoint(val epochDay: Long, val kg: Double)

class BodyRepository(
    private val dao: BodyMetricDao,
    private val profileStore: ProfileStore,
) {
    val weights: Flow<List<BodyMetricEntity>> = dao.observeWeights()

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

    /** Удаляет вес за день. Если в этот день записаны и обхваты, они остаются. */
    suspend fun deleteWeight(epochDay: Long) {
        val existing = dao.get(epochDay) ?: return
        val hasOther = listOf(existing.bodyFat, existing.waist, existing.chest, existing.hips, existing.arm, existing.thigh).any { it != null }
        if (hasOther) dao.update(existing.copy(weight = null)) else dao.delete(epochDay)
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

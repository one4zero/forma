package com.trenapp.data.repo

import com.trenapp.data.db.BodyMetricDao
import com.trenapp.data.db.BodyMetricEntity
import com.trenapp.data.prefs.ProfileStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
        val existing = dao.get(epochDay)
        if (existing == null) {
            dao.insert(BodyMetricEntity(epochDay = epochDay, weight = kg))
        } else {
            dao.update(existing.copy(weight = kg))
        }
        syncProfileWeight()
    }

    /** Удаляет вес за день. Если в этот день записаны и обхваты, они остаются. */
    suspend fun deleteWeight(epochDay: Long) {
        val existing = dao.get(epochDay) ?: return
        val hasOther = listOf(existing.bodyFat, existing.waist, existing.chest, existing.hips, existing.arm, existing.thigh).any { it != null }
        if (hasOther) dao.update(existing.copy(weight = null)) else dao.delete(epochDay)
        syncProfileWeight()
    }

    private suspend fun syncProfileWeight() {
        val latest = dao.latestWeight()?.weight ?: return
        val profile = profileStore.profile.first()
        if (profile.weightKg != latest) profileStore.save(profile.copy(weightKg = latest))
    }
}

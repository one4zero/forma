package com.trenapp.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Примерное местоположение телефона, один раз по просьбе пользователя. Без сервисов Google:
 * системный LocationManager, сначала последнее известное место, потом свежее за 20 секунд.
 */
object DeviceLocation {

    sealed interface Result {
        data class Found(val lat: Double, val lon: Double) : Result
        /** Местоположение выключено в настройках телефона. */
        data object Off : Result
        /** Не удалось за отведённое время. */
        data object NotFound : Result
    }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun find(context: Context): Result {
        if (!hasPermission(context)) return Result.NotFound
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return Result.NotFound
        val enabled = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        if (enabled.none { it != LocationManager.PASSIVE_PROVIDER }) return Result.Off
        val last = enabled.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        val age = last?.let { System.currentTimeMillis() - it.time } ?: Long.MAX_VALUE
        // Точка последних минут — сразу. Иначе просим свежую: человек мог переехать в другой город.
        if (last != null && age < 10 * 60_000L) return Result.Found(last.latitude, last.longitude)
        val provider = listOfNotNull(
            if (Build.VERSION.SDK_INT >= 31) LocationManager.FUSED_PROVIDER else null,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
        ).firstOrNull { it in enabled }
        val fresh = provider?.let { p -> withTimeoutOrNull(15_000) { current(lm, p, context) } }
        if (fresh != null) return Result.Found(fresh.latitude, fresh.longitude)
        // Свежей нет: годится вчерашняя, город за день обычно не меняется.
        if (last != null && age < 24 * 3600_000L) return Result.Found(last.latitude, last.longitude)
        return if (provider == null) Result.Off else Result.NotFound
    }

    @SuppressLint("MissingPermission")
    private suspend fun current(lm: LocationManager, provider: String, context: Context): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= 30) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(context)) { loc ->
                    if (cont.isActive) cont.resume(loc)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }
                }
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }
}

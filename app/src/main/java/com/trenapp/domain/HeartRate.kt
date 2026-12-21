package com.trenapp.domain

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.trenapp.data.db.WorkoutDao
import com.trenapp.data.db.WorkoutSetEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

/** Пульс за отрезок: средний и максимальный, уд/мин. */
data class HrSummary(val avg: Int, val max: Int)

/** Расчёты пульса без Android: разбор пакета датчика и итог за отрезок. */
object HrMath {
    /**
     * Пакет характеристики Heart Rate Measurement (0x2A37): первый байт — флаги,
     * бит 0 говорит, одним или двумя байтами записан пульс.
     */
    fun parse(bytes: ByteArray): Int? {
        if (bytes.size < 2) return null
        val flags = bytes[0].toInt()
        val bpm = if (flags and 0x01 == 0) {
            bytes[1].toInt() and 0xFF
        } else {
            if (bytes.size < 3) return null
            (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        }
        return bpm.takeIf { it in 25..250 }
    }

    /**
     * Итог по замерам (время в мс, пульс) внутри [from]..[to]. Меньше трёх замеров — данных
     * мало, итога нет. Средний считается по времени: редкие замеры часов весят столько же,
     * сколько частые замеры датчика за тот же отрезок.
     */
    fun summarize(samples: List<Pair<Long, Int>>, from: Long, to: Long): HrSummary? {
        val inside = samples.filter { it.first in from..to && it.second in 25..250 }.sortedBy { it.first }
        if (inside.size < 3) return null
        var weighted = 0.0
        var total = 0L
        inside.zipWithNext().forEach { (a, b) ->
            val dt = (b.first - a.first).coerceIn(0L, 60_000L)
            weighted += a.second * dt.toDouble()
            total += dt
        }
        val avg = if (total > 0) (weighted / total).roundToInt() else inside.map { it.second }.average().roundToInt()
        return HrSummary(avg, inside.maxOf { it.second })
    }
}

sealed interface HrStatus {
    data object Off : HrStatus
    data object NoPermission : HrStatus
    data object BluetoothOff : HrStatus
    data object Connecting : HrStatus
    data class Connected(val name: String) : HrStatus
}

/** Датчик, найденный поиском. */
data class FoundSensor(val address: String, val name: String)

/**
 * Нагрудный датчик или часы, которые передают пульс по Bluetooth по стандартному протоколу
 * (Polar, Garmin HRM, Coros, многие часы в режиме «трансляция пульса»). Подключается, пока
 * идёт тренировка; замеры копятся в памяти, из них считается пульс каждого кардио.
 */
@SuppressLint("MissingPermission")
class HeartRateMonitor(private val context: Context, private val scope: CoroutineScope) {
    private val manager = context.getSystemService(BluetoothManager::class.java)
    private val _bpm = MutableStateFlow<Int?>(null)
    val bpm: StateFlow<Int?> = _bpm
    private val _status = MutableStateFlow<HrStatus>(HrStatus.Off)
    val status: StateFlow<HrStatus> = _status

    /** Открыта проверка датчика в профиле: держать подключение и без тренировки. */
    val testing = MutableStateFlow(false)

    private val samples = ArrayDeque<Pair<Long, Int>>()
    private var gatt: BluetoothGatt? = null
    private var target: String? = null
    private var name: String = ""
    private var staleJob: Job? = null

    val supported: Boolean get() = manager?.adapter != null &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    fun permissions(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasPermission(): Boolean = permissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    val bluetoothOn: Boolean get() = manager?.adapter?.isEnabled == true

    /** Подключиться к датчику; повторный вызов с тем же адресом ничего не делает. */
    fun connect(address: String, deviceName: String) {
        if (target == address && gatt != null) return
        disconnect()
        target = address
        name = deviceName
        if (!hasPermission()) {
            _status.value = HrStatus.NoPermission
            return
        }
        val adapter = manager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _status.value = HrStatus.BluetoothOff
            return
        }
        val device = try {
            adapter.getRemoteDevice(address)
        } catch (_: IllegalArgumentException) {
            return
        }
        _status.value = HrStatus.Connecting
        // autoConnect: система сама подключит датчик, когда он появится рядом, и после обрыва.
        gatt = try {
            device.connectGatt(context, true, callback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            _status.value = HrStatus.NoPermission
            null
        }
    }

    /** Bluetooth или разрешение включили уже после начала тренировки: пробуем подключиться снова. */
    fun retry() {
        val address = target ?: return
        if (gatt == null) connect(address, name)
    }

    fun disconnect() {
        target = null
        staleJob?.cancel()
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: SecurityException) {
        }
        gatt = null
        _bpm.value = null
        _status.value = HrStatus.Off
    }

    /** Пульс по замерам датчика за отрезок времени (по часам телефона). */
    fun summary(from: Long, to: Long): HrSummary? = synchronized(samples) { HrMath.summarize(samples.toList(), from, to) }

    /** Поиск датчиков пульса рядом; поток закрывается, когда подписка отменена. */
    fun scan(): Flow<List<FoundSensor>> = callbackFlow {
        val scanner = manager?.adapter?.bluetoothLeScanner
        if (scanner == null || !hasPermission()) {
            close()
            return@callbackFlow
        }
        val found = LinkedHashMap<String, FoundSensor>()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val d = result.device
                val n = try {
                    result.scanRecord?.deviceName ?: d.name
                } catch (_: SecurityException) {
                    null
                }
                found[d.address] = FoundSensor(d.address, n?.takeIf { it.isNotBlank() } ?: "Датчик пульса")
                trySend(found.values.toList())
            }
        }
        val filters = listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(HR_SERVICE)).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(filters, settings, cb)
        } catch (_: SecurityException) {
            close()
        }
        trySend(emptyList())
        awaitClose {
            try {
                scanner.stopScan(cb)
            } catch (_: Exception) {
            }
        }
    }

    private fun onValue(bytes: ByteArray) {
        val v = HrMath.parse(bytes) ?: return
        _bpm.value = v
        val now = System.currentTimeMillis()
        synchronized(samples) {
            samples.addLast(now to v)
            // Храним последние 4 часа: этого хватит на любую тренировку.
            while (samples.isNotEmpty() && now - samples.first().first > 4 * 3_600_000L) samples.removeFirst()
        }
        staleJob?.cancel()
        staleJob = scope.launch {
            delay(6_000)
            _bpm.value = null
        }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _status.value = HrStatus.Connected(name)
                try {
                    g.discoverServices()
                } catch (_: SecurityException) {
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _bpm.value = null
                if (target != null) {
                    _status.value = HrStatus.Connecting
                    // Датчик пропал (сняли, ушёл из зоны): ждём, система переподключит сама.
                    try {
                        g.connect()
                    } catch (_: SecurityException) {
                    }
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val ch = g.getService(HR_SERVICE)?.getCharacteristic(HR_MEASUREMENT) ?: return
            try {
                g.setCharacteristicNotification(ch, true)
                val desc = ch.getDescriptor(CCC_DESCRIPTOR) ?: return
                if (Build.VERSION.SDK_INT >= 33) {
                    g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(desc)
                }
            } catch (_: SecurityException) {
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            if (ch.uuid == HR_MEASUREMENT) onValue(value)
        }

        @Deprecated("До Android 13")
        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 33 && ch.uuid == HR_MEASUREMENT) ch.value?.let { onValue(it) }
        }
    }

    companion object {
        val HR_SERVICE: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HR_MEASUREMENT: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val CCC_DESCRIPTOR: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}

/**
 * Пульс из Health Connect: туда его пишут приложения часов и браслетов (Samsung Health,
 * Mi Fitness, Zepp, Google Fit и другие). Часы синхронизируются не сразу, поэтому пульс
 * для кардио подтягивается и позже, при следующем открытии приложения.
 */
class HealthPulse(private val context: Context) {
    val permission: String = HealthPermission.getReadPermission(HeartRateRecord::class)

    /** [HealthConnectClient.SDK_AVAILABLE], [HealthConnectClient.SDK_UNAVAILABLE] или нужно обновить. */
    fun sdkStatus(): Int = try {
        HealthConnectClient.getSdkStatus(context)
    } catch (_: Exception) {
        HealthConnectClient.SDK_UNAVAILABLE
    }

    private val client: HealthConnectClient? by lazy {
        if (sdkStatus() == HealthConnectClient.SDK_AVAILABLE) HealthConnectClient.getOrCreate(context) else null
    }

    suspend fun granted(): Boolean = try {
        client?.permissionController?.getGrantedPermissions()?.contains(permission) == true
    } catch (_: Exception) {
        false
    }

    suspend fun summary(from: Long, to: Long): HrSummary? {
        val c = client ?: return null
        if (!granted()) return null
        return try {
            val records = c.readRecords(
                ReadRecordsRequest(
                    HeartRateRecord::class,
                    TimeRangeFilter.between(Instant.ofEpochMilli(from), Instant.ofEpochMilli(to)),
                ),
            ).records
            val samples = records.flatMap { r -> r.samples.map { it.time.toEpochMilli() to it.beatsPerMinute.toInt() } }
            HrMath.summarize(samples, from, to)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val PACKAGE = "com.google.android.apps.healthdata"
        fun permissionContract() = PermissionController.createRequestPermissionResultContract()
    }
}

/** Записывает пульс кардио: сначала по датчику, иначе из Health Connect. */
class PulseRecorder(
    private val monitor: HeartRateMonitor,
    private val health: HealthPulse,
    private val dao: WorkoutDao,
) {
    /** Отрезок подхода: от конца назад на его длительность. */
    private fun span(set: WorkoutSetEntity): Pair<Long, Long>? {
        val end = set.completedAt ?: return null
        val sec = set.durationSec.takeIf { it > 0 } ?: return null
        return end - sec * 1000L to end
    }

    suspend fun record(set: WorkoutSetEntity) {
        val (from, to) = span(set) ?: return
        val s = monitor.summary(from, to) ?: health.summary(from, to) ?: return
        dao.setHeartRate(set.id, s.avg, s.max)
    }

    /** Кардио последних дней без пульса: вдруг часы уже выгрузили данные в Health Connect. */
    suspend fun fillMissing(days: Int = 3): Int {
        if (!health.granted()) return 0
        val since = System.currentTimeMillis() - days * 86_400_000L
        var filled = 0
        dao.cardioWithoutPulse(since).forEach { set ->
            val (from, to) = span(set) ?: return@forEach
            health.summary(from, to)?.let {
                dao.setHeartRate(set.id, it.avg, it.max)
                filled++
            }
        }
        return filled
    }
}

package com.trenapp.domain

import com.trenapp.BuildConfig
import com.trenapp.i18n.t
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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

    /**
     * Замеры покрывают отрезок целиком. Часы выгружают пульс частями, а датчик мог поймать сигнал
     * только под конец: по куску средний и максимальный были бы неверны.
     */
    fun covers(samples: List<Pair<Long, Int>>, from: Long, to: Long): Boolean {
        val inside = samples.filter { it.first in from..to && it.second in 25..250 }
        if (inside.size < 3) return false
        val slack = ((to - from) / 5).coerceAtMost(3 * 60_000L)
        return inside.minOf { it.first } <= from + slack && inside.maxOf { it.first } >= to - slack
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
    private var seekJob: Job? = null
    private var listening = false

    /** Bluetooth выключили и включили посреди тренировки: старая связь мертва, подключаемся заново. */
    private val radio = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val address = target ?: return
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_OFF -> {
                    drop()
                    _status.value = HrStatus.BluetoothOff
                }
                BluetoothAdapter.STATE_ON -> connect(address, name)
            }
        }
    }

    /** Раньше Android 12 поиск по Bluetooth требовал точного местоположения, а просить его ради датчика незачем. */
    val oldAndroid: Boolean get() = Build.VERSION.SDK_INT < 31

    val supported: Boolean get() = !oldAndroid && manager?.adapter != null &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    fun permissions(): Array<String> =
        if (oldAndroid) emptyArray() else arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)

    fun hasPermission(): Boolean = !oldAndroid && permissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    val bluetoothOn: Boolean get() = manager?.adapter?.isEnabled == true

    /** Подключиться к датчику; повторный вызов с тем же адресом ничего не делает. */
    fun connect(address: String, deviceName: String) {
        if (target == address && gatt != null) return
        drop()
        target = address
        name = deviceName
        if (!listening) {
            listening = true
            ContextCompat.registerReceiver(context, radio, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_EXPORTED)
        }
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
        open(device)
        seek(address)
    }

    private fun open(device: BluetoothDevice) {
        // autoConnect: система сама подключит датчик, когда он появится рядом, и после обрыва.
        gatt = try {
            device.connectGatt(context, true, callback, BluetoothDevice.TRANSPORT_LE)
        } catch (_: SecurityException) {
            _status.value = HrStatus.NoPermission
            null
        }
    }

    /**
     * После перезагрузки телефон забывает вид адреса несопряжённого датчика, и ожидание само не сработает.
     * Короткий поиск напоминает его: увидели датчик в эфире — подключаемся к нему заново.
     */
    private fun seek(address: String) {
        seekJob?.cancel()
        seekJob = scope.launch {
            repeat(8) { round ->
                delay(if (round == 0) 8_000L else 120_000L)
                if (target != address || _status.value is HrStatus.Connected) return@launch
                val seen = withTimeoutOrNull(20_000L) { scan().firstOrNull { list -> list.any { it.address == address } } } ?: return@repeat
                if (seen.isEmpty() || target != address || _status.value is HrStatus.Connected) return@launch
                val device = try {
                    manager?.adapter?.getRemoteDevice(address)
                } catch (_: IllegalArgumentException) {
                    null
                } ?: return@launch
                closeGatt()
                open(device)
            }
        }
    }

    /** Bluetooth или разрешение включили уже после начала тренировки: пробуем подключиться снова. */
    fun retry() {
        val address = target ?: return
        if (gatt == null) connect(address, name)
    }

    fun disconnect() {
        target = null
        if (listening) {
            listening = false
            try {
                context.unregisterReceiver(radio)
            } catch (_: IllegalArgumentException) {
            }
        }
        drop()
        _status.value = HrStatus.Off
    }

    private fun drop() {
        staleJob?.cancel()
        seekJob?.cancel()
        closeGatt()
        _bpm.value = null
    }

    private fun closeGatt() {
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: SecurityException) {
        }
        gatt = null
    }

    /** Пульс по замерам датчика за отрезок времени (по часам телефона). */
    fun samples(from: Long, to: Long): List<Pair<Long, Int>> = synchronized(samples) { samples.filter { it.first in from..to } }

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
                found[d.address] = FoundSensor(d.address, n?.takeIf { it.isNotBlank() } ?: t("Датчик пульса"))
                trySend(found.values.toList())
            }
        }
        val filters = listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(HR_SERVICE)).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        try {
            scanner.startScan(filters, settings, cb)
        } catch (_: SecurityException) {
            close()
        } catch (_: IllegalStateException) {
            // Bluetooth выключили в этот же миг.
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
            // Ответ от связи, которую уже закрыли.
            if (gatt != null && g !== gatt) return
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
    /** В сборке для Google Play доступа к Health Connect нет, и предлагать его незачем. */
    val offered: Boolean get() = !BuildConfig.STORE

    // Не сразу: это имя тянет за собой десятки классов Health Connect, а нужно оно не при каждом запуске.
    val permission: String by lazy { HealthPermission.getReadPermission(HeartRateRecord::class) }

    /** [HealthConnectClient.SDK_AVAILABLE], [HealthConnectClient.SDK_UNAVAILABLE] или нужно обновить. */
    fun sdkStatus(): Int = try {
        HealthConnectClient.getSdkStatus(context)
    } catch (_: Exception) {
        HealthConnectClient.SDK_UNAVAILABLE
    }

    // «Нет» не запоминаем: Health Connect могут установить, пока приложение открыто.
    private var cached: HealthConnectClient? = null
    private val client: HealthConnectClient?
        get() = cached ?: if (offered && sdkStatus() == HealthConnectClient.SDK_AVAILABLE) {
            HealthConnectClient.getOrCreate(context).also { cached = it }
        } else {
            null
        }

    suspend fun granted(): Boolean = try {
        client?.permissionController?.getGrantedPermissions()?.contains(permission) == true
    } catch (_: Exception) {
        false
    }

    /** Замеры за отрезок. Запись часов может начаться задолго до кардио, поэтому ищем с запасом назад. */
    suspend fun samples(from: Long, to: Long): List<Pair<Long, Int>> {
        val c = client ?: return emptyList()
        if (!granted()) return emptyList()
        return try {
            val out = ArrayList<Pair<Long, Int>>()
            var page: String? = null
            var pages = 0
            do {
                val r = c.readRecords(
                    ReadRecordsRequest(
                        HeartRateRecord::class,
                        TimeRangeFilter.between(Instant.ofEpochMilli(from - LOOK_BACK_MS), Instant.ofEpochMilli(to)),
                        pageToken = page,
                    ),
                )
                r.records.forEach { rec ->
                    rec.samples.forEach { s ->
                        val at = s.time.toEpochMilli()
                        if (at in from..to) out.add(at to s.beatsPerMinute.toInt())
                    }
                }
                page = r.pageToken
            } while (!page.isNullOrEmpty() && ++pages < MAX_PAGES)
            out
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val LOOK_BACK_MS = 4 * 3_600_000L
        private const val MAX_PAGES = 40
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
        val s = whole(monitor.samples(from, to), from, to) ?: whole(health.samples(from, to), from, to) ?: return
        dao.setHeartRate(set.id, s.avg, s.max)
    }

    private fun whole(samples: List<Pair<Long, Int>>, from: Long, to: Long): HrSummary? =
        if (HrMath.covers(samples, from, to)) HrMath.summarize(samples, from, to) else null

    /** Кардио последних дней без пульса: вдруг часы уже выгрузили данные в Health Connect. */
    suspend fun fillMissing(days: Int = 3): Int {
        val since = System.currentTimeMillis() - days * 86_400_000L
        var filled = 0
        dao.cardioWithoutPulse(since).forEach { set ->
            val (from, to) = span(set) ?: return@forEach
            val samples = health.samples(from, to).ifEmpty { monitor.samples(from, to) }
            // Прошли сутки, а отрезок так и не заполнился: больше данных не будет, берём что есть.
            val late = System.currentTimeMillis() - to > 86_400_000L
            (if (late) HrMath.summarize(samples, from, to) else whole(samples, from, to))?.let {
                dao.setHeartRate(set.id, it.avg, it.max)
                filled++
            }
        }
        return filled
    }
}

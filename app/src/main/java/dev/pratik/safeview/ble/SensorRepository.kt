package dev.pratik.safeview.ble

import android.util.Log
import dev.pratik.safeview.di.ApplicationScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

/**
 * ONE sensor connection for the whole app. Single source of truth for connection state + readings.
 * Survives navigation; reconnects automatically; owns the buzzer alarm heartbeat.
 */
@Singleton
class SensorRepository @Inject constructor(
    private val connectionFactory: BleConnectionFactory,
    @ApplicationScope private val scope: CoroutineScope
) {
    private val _connection = MutableStateFlow<SensorConnection>(SensorConnection.Idle)
    val connection: StateFlow<SensorConnection> = _connection.asStateFlow()

    private val _readings = MutableStateFlow(SensorReadings())
    val readings: StateFlow<SensorReadings> = _readings.asStateFlow()

    private var connectJob: Job? = null
    private var alarmJob: Job? = null
    @Volatile private var active: BleConnection? = null

    // ---------- connect + auto-reconnect ----------

    fun connect(device: ScannedDevice) {
        connectJob?.cancel()
        connectJob = scope.launch {
            var attempt = 0
            while (isActive) {
                _connection.value = SensorConnection.Connecting(device.name, attempt)
                val conn = connectionFactory.create(device.address)   // NEW object every attempt
                try {
                    if (conn.connect()) {
                        active = conn
                        attempt = 0                                    // success → reset back-off
                        _connection.value = SensorConnection.Connected(
                            device.name, conn.characteristicUuids().map(SafeViewGatt::nameOf)
                        )
                        runSession(conn)                               // suspends until the link drops
                    }
                } finally {
                    active = null
                    conn.close()                                       // always — also on cancel
                    clearSafetyData()
                }
                // Link dropped or connect failed → wait, then retry
                attempt++
                val wait = backoffMs(attempt)
                Log.d(TAG, "retry #$attempt in $wait ms")
                _connection.value = SensorConnection.Connecting(device.name, attempt, retryInMs = wait)
                delay(wait)
            }
        }
    }

    /** User pressed DISCONNECT: stop everything, no reconnect. */
    fun disconnect() {
        alarmJob?.cancel()
        alarmJob = null
        connectJob?.cancel()                 // → finally → close()
        connectJob = null
        _connection.value = SensorConnection.Idle
        clearSafetyData()
    }

    /** One connected session: subscribe, read firmware, collect until the link drops. */
    private suspend fun runSession(conn: BleConnection) = coroutineScope {
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            conn.notifications.collect { (uuid, bytes) -> onNotification(uuid, bytes) }
        }
        SafeViewGatt.NOTIFY.forEach { conn.enableNotifications(it) }
        conn.read(SafeViewGatt.FIRMWARE)?.let { bytes ->
            _readings.update { it.copy(firmware = SafeViewGatt.firmware(bytes)) }
        }

        val rssiPoller = launch {                               // NEW
            while (isActive) {
                conn.readRssi()?.let { r -> _readings.update { it.copy(rssi = r) } }
                delay(2_000.milliseconds)
            }
        }

        val status = conn.awaitDisconnect()
        Log.d(TAG, "link lost, status=$status")
        rssiPoller.cancel()
        collector.cancel()
    }

    // ---------- buzzer ----------

    suspend fun beep(): Boolean =
        active?.write(SafeViewGatt.BUZZER, BuzzerCommand.BEEP.toBytes(), withResponse = true) ?: false

    /**
     * Alarm heartbeat: while ON, re-send ALARM every second.
     * The firmware stops by itself 2 s after the last ALARM → if the app dies, the buzzer stops.
     */

    @Volatile private var alarmOn = false
    fun setAlarm(on: Boolean) {
        alarmOn = on
        if (on) {
            if (alarmJob?.isActive == true) return                 // already running
            alarmJob = scope.launch {
                while (isActive) {
                    active?.write(SafeViewGatt.BUZZER, BuzzerCommand.ALARM.toBytes(), withResponse = false)
                    delay(1_000)
                }
            }
        } else {
            alarmJob?.cancel()
            alarmJob = null
            scope.launch { active?.write(SafeViewGatt.BUZZER, BuzzerCommand.OFF.toBytes()) }   // stop now, don't wait 2 s
        }
    }

    // ---------- readings ----------

    private fun onNotification(uuid: UUID, bytes: ByteArray) {
        try {
            _readings.update {
                when (uuid) {
                    SafeViewGatt.TEMPERATURE -> it.copy(temperatureC = SafeViewGatt.temperatureC(bytes))
                    SafeViewGatt.HUMIDITY -> it.copy(humidityPct = SafeViewGatt.humidityPct(bytes))
                    SafeViewGatt.DISTANCE -> it.copy(distanceMm = SafeViewGatt.distanceMm(bytes))
                    SafeViewGatt.MOTION -> it.copy(moving = SafeViewGatt.moving(bytes))
                    else -> it
                }
            }
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Bad packet from $uuid (${bytes.size} bytes)")
        }
    }

    /** Safety: never show OLD distance/motion while disconnected. Temperature can stay (slow-changing). */
    private fun clearSafetyData() {
        _readings.update { it.copy(distanceMm = null, moving = false, rssi = null) }
    }

    suspend fun chirp() {
        if (alarmOn) return
         active?.write(SafeViewGatt.BUZZER, BuzzerCommand.CHIRP.toBytes(), withResponse = false) ?: false
    }

    private companion object { const val TAG = "SensorRepository" }
}

/** 2, 4, 8, 16, 30, 30 … seconds. Pure function → unit-testable. */
internal fun backoffMs(attempt: Int): Long =
    minOf(30_000L, 1_000L shl attempt.coerceIn(1, 5))
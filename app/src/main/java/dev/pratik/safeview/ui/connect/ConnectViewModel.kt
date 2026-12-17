package dev.pratik.safeview.ui.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pratik.safeview.ble.BleConnection
import dev.pratik.safeview.ble.BleConnectionFactory
import dev.pratik.safeview.ble.BleScanner
import dev.pratik.safeview.ble.BuzzerCommand
import dev.pratik.safeview.ble.SafeViewGatt
import dev.pratik.safeview.ble.ScannedDevice
import dev.pratik.safeview.ble.SensorReadings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds


/** What the Connect screen shows about the connection. */
sealed interface ConnectState {
    data object Idle : ConnectState
    data class Connecting(val name: String) : ConnectState
    data class Connected(val name: String, val characteristics: List<String>) : ConnectState
    data class Failed(val message: String) : ConnectState
}
@HiltViewModel
class ConnectViewModel @Inject constructor(
    private val scanner: BleScanner,
    private val connectionFactory: BleConnectionFactory
) : ViewModel() {

    private val _devices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val devices: StateFlow<List<ScannedDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // ---------- live readings (6e) ----------
    private val _readings = MutableStateFlow(SensorReadings())
    val readings: StateFlow<SensorReadings> = _readings.asStateFlow()

    private var activeConnection: BleConnection? = null

    private var scanJob: Job? = null
    fun startScan() {
        scanJob?.cancel()
        _devices.value = emptyList()
        _error.value = null
        scanJob = viewModelScope.launch {
            _scanning.value = true

            try {

                // Collect for max 10 s → timeout cancels the collector → awaitClose → stopScan
                withTimeoutOrNull(10_000.milliseconds) {
                    scanner.scan().collect {
                        _devices.value = it
                    }
                }
            }
            catch (e: CancellationException){
                throw e
            }
            catch (e: Exception) {
                _error.value = e.message
            } finally {
                _scanning.value = false
            }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
    }

    private val _state = MutableStateFlow<ConnectState>(ConnectState.Idle)
    val state: StateFlow<ConnectState> = _state.asStateFlow()

    private var connectJob: Job? = null

    fun connect(device: ScannedDevice) {
        stopScan()
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            _state.value = ConnectState.Connecting(device.name)
            _readings.value = SensorReadings()
            val connection = connectionFactory.create(device.address)
            activeConnection = connection
            try {
                if (!connection.connect()) {
                    _state.value = ConnectState.Failed("Could not connect. Is the sensor on, nearby and free?")
                    return@launch
                }
                _state.value = ConnectState.Connected(
                    name = device.name,
                    characteristics = connection.characteristicUuids().map(SafeViewGatt::nameOf)
                )

                coroutineScope {
                    // 1. Start listening BEFORE subscribing, so the first values aren't missed.
                    //    UNDISPATCHED = subscribe to the SharedFlow immediately, not "a bit later".
                    val collector = launch(start = CoroutineStart.UNDISPATCHED) {
                        connection.notifications.collect { (uuid, bytes) -> onNotification(uuid, bytes) }
                    }

                    // 2. Subscribe one by one — the queue makes each wait for the previous.
                    SafeViewGatt.NOTIFY.forEach { uuid ->
                        val ok = connection.enableNotifications(uuid)
                        android.util.Log.d("ConnectVM", "notify ${SafeViewGatt.nameOf(uuid)} → $ok")
                    }

                    // 3. One-time read.
                    connection.read(SafeViewGatt.FIRMWARE)?.let { bytes ->
                        _readings.update { it.copy(firmware = SafeViewGatt.firmware(bytes)) }
                    }

                    // 4. Stay here while connected.
                    val status = connection.awaitDisconnect()
                    collector.cancel()
                    _state.value = ConnectState.Failed("Connection lost (status $status)")
                }
            } finally {
                activeConnection = null
                connection.close()
            }
        }
    }

    fun disconnect() {
        connectJob?.cancel()                                 // → finally → close()
        _state.value = ConnectState.Idle
    }


    fun beep() {
        viewModelScope.launch {
            activeConnection?.write(SafeViewGatt.BUZZER, BuzzerCommand.BEEP.toBytes(), withResponse = true)
        }
    }

    /** bytes → values. A malformed packet is ignored, never crashes the app. */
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
            android.util.Log.w("ConnectVM", "Bad packet from $uuid: ${bytes.size} bytes")
        }
    }

}
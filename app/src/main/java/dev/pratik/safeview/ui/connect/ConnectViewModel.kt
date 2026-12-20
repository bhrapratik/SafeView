package dev.pratik.safeview.ui.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pratik.safeview.ble.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@HiltViewModel
class ConnectViewModel @Inject constructor(
    private val scanner: BleScanner,
    private val sensors: SensorRepository          // the shared singleton
) : ViewModel() {

    // ---------- scanning (screen-only → stays here) ----------
    private val _devices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val devices: StateFlow<List<ScannedDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var scanJob: Job? = null

    fun startScan() {
        scanJob?.cancel()
        _devices.value = emptyList()
        _error.value = null
        scanJob = viewModelScope.launch {
            _scanning.value = true
            try {
                withTimeoutOrNull(10_000.milliseconds) { scanner.scan().collect { _devices.value = it } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _scanning.value = false
            }
        }
    }

    fun stopScan() { scanJob?.cancel() }

    // ---------- connection (app-wide → repository) ----------
    val connection: StateFlow<SensorConnection> = sensors.connection
    val readings: StateFlow<SensorReadings> = sensors.readings

    fun connect(device: ScannedDevice) {
        stopScan()
        sensors.connect(device)
    }

    fun disconnect() = sensors.disconnect()

    fun beep() { viewModelScope.launch { sensors.beep() } }

    /** Test: 5 s of alarm (longer than the firmware's 2 s) → proves the heartbeat works. */
    fun testAlarm() {
        viewModelScope.launch {
            try {
                sensors.setAlarm(true)
                delay(5_000)
            } finally {
                sensors.setAlarm(false)      // also if you leave the screen mid-test (cancel)
            }
        }
    }
}
package dev.pratik.safeview.ui.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pratik.safeview.ble.BleConnectionFactory
import dev.pratik.safeview.ble.BleScanner
import dev.pratik.safeview.ble.SafeViewGatt
import dev.pratik.safeview.ble.ScannedDevice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
        stopScan()                                   // scanning while connecting is unreliable
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            _state.value = ConnectState.Connecting(device.name)
                val connection = connectionFactory.create(device.address)
            try {
                if (!connection.connect()) {
                    _state.value = ConnectState.Failed("Could not connect. Is the sensor on, nearby and free?")
                    return@launch
                }
                _state.value = ConnectState.Connected(
                    name = device.name,
                    characteristics = connection.characteristicUuids().map(SafeViewGatt::nameOf)
                )
                val status = connection.awaitDisconnect()      // suspends while connected
                _state.value = ConnectState.Failed("Connection lost (status $status)")
            } finally {
                connection.close()                           // runs on success, failure AND cancel
            }
        }
    }

    fun disconnect() {
        connectJob?.cancel()                                 // → finally → close()
        _state.value = ConnectState.Idle
    }

}
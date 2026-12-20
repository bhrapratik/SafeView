package dev.pratik.safeview.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.room.Comfort
import dev.pratik.safeview.room.assessComfort
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class RoomUiState(
    val connection: SensorConnection = SensorConnection.Idle,
    val temperatureC: Float? = null,
    val humidityPct: Float? = null,
    val comfort: Comfort = assessComfort(null, null)
)

@HiltViewModel
class RoomViewModel @Inject constructor(
    sensors: SensorRepository                                 // same @Singleton as Machine mode
) : ViewModel() {

    val state: StateFlow<RoomUiState> =
        combine(sensors.connection, sensors.readings) { connection, r ->
            RoomUiState(
                connection = connection,
                temperatureC = r.temperatureC,
                humidityPct = r.humidityPct,
                comfort = assessComfort(r.temperatureC, r.humidityPct)
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoomUiState())
}
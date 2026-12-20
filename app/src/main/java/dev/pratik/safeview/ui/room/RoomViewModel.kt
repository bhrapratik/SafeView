package dev.pratik.safeview.ui.room

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.room.ClimateAlerts
import dev.pratik.safeview.room.ClimateHistory
import dev.pratik.safeview.room.ClimateLimits
import dev.pratik.safeview.room.ClimateLimitsStore
import dev.pratik.safeview.room.ClimatePoint
import dev.pratik.safeview.room.Comfort
import dev.pratik.safeview.room.LimitBreach
import dev.pratik.safeview.room.assessComfort
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class RoomUiState(
    val connection: SensorConnection = SensorConnection.Idle,
    val temperatureC: Float? = null,
    val humidityPct: Float? = null,
    val comfort: Comfort = assessComfort(null, null),
    val history: List<ClimatePoint> = emptyList(),
    val limits: ClimateLimits = ClimateLimits(),              // NEW
    val breaches: Set<LimitBreach> = emptySet()               // NEW
)

@HiltViewModel
class RoomViewModel @Inject constructor(
    private val sensors: SensorRepository,
    history: ClimateHistory,
    alerts: ClimateAlerts,
    private val limitsStore: ClimateLimitsStore
) : ViewModel() {

    val state: StateFlow<RoomUiState> =
        combine(sensors.connection, sensors.readings, history.points, limitsStore.limits, alerts.active) {
                connection, r, points, limits, breaches ->
            RoomUiState(
                connection = connection,
                temperatureC = r.temperatureC,
                humidityPct = r.humidityPct,
                comfort = assessComfort(r.temperatureC, r.humidityPct),
                history = points,
                limits = limits,
                breaches = breaches
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RoomUiState())

    fun setEnabled(on: Boolean) = edit { it.copy(enabled = on) }
    fun changeMaxTemp(delta: Float) = edit { it.withMaxTemp(it.maxTempC + delta) }
    fun changeMaxHumidity(delta: Float) = edit { it.withMaxHumidity(it.maxHumidityPct + delta) }

    fun testChirp() {
        viewModelScope.launch {
            try { sensors.chirp() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("RoomViewModel", "Test chirp failed", e) }
        }
    }

    private fun edit(t: (ClimateLimits) -> ClimateLimits) {
        viewModelScope.launch { limitsStore.update(t) }
    }
}
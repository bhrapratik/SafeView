package dev.pratik.safeview.ui.home

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorReadings
import dev.pratik.safeview.ble.SensorRepository
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(sensors: SensorRepository) : ViewModel() {
    val connection: StateFlow<SensorConnection> = sensors.connection   // same instance as Connect screen
    val readings: StateFlow<SensorReadings> = sensors.readings
}
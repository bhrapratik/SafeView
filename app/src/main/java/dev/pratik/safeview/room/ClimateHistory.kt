package dev.pratik.safeview.room

import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClimateHistory @Inject constructor(
    private val sensors: SensorRepository,
    @ApplicationScope private val scope: CoroutineScope
) {
    private val buckets = ClimateBuckets()                    // only touched by the ticker coroutine
    private val _points = MutableStateFlow<List<ClimatePoint>>(emptyList())
    val points: StateFlow<List<ClimatePoint>> = _points.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job != null) return                               // idempotent
        job = scope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val changed = if (sensors.connection.value is SensorConnection.Connected) {
                    val r = sensors.readings.value
                    buckets.add(now, r.temperatureC, r.humidityPct)
                } else {
                    buckets.trim(now)                         // offline: record nothing (gap), just trim
                }
                if (changed) _points.value = buckets.points()
                delay(SAMPLE_MS)
            }
        }
    }

    companion object { const val SAMPLE_MS = 30_000L }
}
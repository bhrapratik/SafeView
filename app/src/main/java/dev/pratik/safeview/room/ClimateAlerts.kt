package dev.pratik.safeview.room

import android.util.Log
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.di.ApplicationScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClimateAlerts @Inject constructor(
    private val sensors: SensorRepository,
    private val store: ClimateLimitsStore,
    @ApplicationScope private val scope: CoroutineScope
) {
    private val watcher = LimitWatcher()                      // only touched by the collector below
    private val _active = MutableStateFlow<Set<LimitBreach>>(emptySet())
    val active: StateFlow<Set<LimitBreach>> = _active.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job != null) return
        job = scope.launch {
            combine(sensors.connection, sensors.readings, store.limits) { c, r, l -> Triple(c, r, l) }
                .collect { (connection, r, limits) ->
                    if (connection !is SensorConnection.Connected) {
                        watcher.reset()                        // offline = unknown, not "still too warm"
                        _active.value = emptySet()
                        return@collect
                    }
                    val started = watcher.update(r.temperatureC, r.humidityPct, limits)
                    _active.value = watcher.active
                    if (started.isNotEmpty()) chirp(started)
                }
        }
    }

    private suspend fun chirp(started: Set<LimitBreach>) {
        try {
            Log.i(TAG, "Limit crossed: $started → CHIRP")
            sensors.chirp()
        } catch (e: CancellationException) {
            throw e                                           // remember this one 😉
        } catch (e: Exception) {
            Log.w(TAG, "Chirp failed", e)                     // a failed chirp must not kill the watcher
        }
    }

    private companion object { const val TAG = "ClimateAlerts" }
}
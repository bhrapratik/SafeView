package dev.pratik.safeview.ui.camera

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.SurfaceRequest
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pratik.safeview.alerts.AlertController
import dev.pratik.safeview.alerts.AlertLevel
import dev.pratik.safeview.alerts.alertLevel
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.camera.CameraController
import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.detection.TfLiteObjectAnalyzer
import dev.pratik.safeview.fusion.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CameraViewModel @Inject constructor(
    @ApplicationContext context: Context,
    sensors: SensorRepository,
    private val alerts: AlertController
) : ViewModel() {

    // ---------- camera + TFLite ----------
    private val _detections = MutableStateFlow(DetectionFrame.Empty)
    private val detector = TfLiteObjectAnalyzer(context) { _detections.value = it }
    private val camera = CameraController(detector)

    val surfaceRequest: StateFlow<SurfaceRequest?> = camera.surfaceRequest

    suspend fun bindCamera(appContext: Context, owner: LifecycleOwner, rotation: Int) =
        camera.bind(appContext, owner, rotation)

    // ---------- fusion (Step 7) ----------
    private val classifier = ZoneClassifier()
    private val fusion = SafetyFusion()
    private val stabilizer = ZoneStabilizer()

    val safety: StateFlow<SafetyState> =
        combine(_detections, sensors.connection, sensors.readings) { frame, connection, readings ->
            val cameraResult = classifier.classify(frame)
            val sensor = SensorSnapshot(
                online = connection is SensorConnection.Connected,
                distanceMm = readings.distanceMm,
                moving = readings.moving
            )
            val fused = fusion.fuse(cameraResult, sensor)
            SafetyState(
                zone = stabilizer.update(fused.zone, SystemClock.uptimeMillis()),
                objects = cameraResult.objects,
                frame = frame,
                triggers = fused.triggers,
                sensorOnline = sensor.online,
                distanceMm = readings.distanceMm,
                machineMoving = fused.machineMoving
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SafetyState.Idle)
    //                         ^ Eagerly: alerts must run even if the UI isn't collecting

    // ---------- mute (Step 8) ----------
    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()
    private var muteJob: Job? = null

    /** Silence tone + buzzer for 30 s. Ends BY ITSELF — a permanent mute is a safety bug. */
    fun mute30s() {
        muteJob?.cancel()
        muteJob = viewModelScope.launch {
            _muted.value = true
            try {
                delay(30_000)
            } finally {
                _muted.value = false
            }
        }
    }

    // ---------- alerts (Step 8) ----------
    init {
        viewModelScope.launch {
            try {
                combine(safety.map(::alertLevel), _muted) { level, muted -> level to muted }
                    .distinctUntilChanged()                       // act only on CHANGES, not every frame
                    .collect { (level, muted) -> alerts.apply(level, muted) }
            } finally {
                alerts.stopAll()                                  // leaving the screen = silence
            }
        }
    }

    override fun onCleared() {
        alerts.release()
        camera.close { detector.close() }
    }
}
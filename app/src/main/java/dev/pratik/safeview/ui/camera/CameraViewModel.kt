package dev.pratik.safeview.ui.camera

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.SurfaceRequest
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mediapipe.tasks.core.Delegate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pratik.safeview.alerts.AlertController
import dev.pratik.safeview.alerts.alertLevel
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.camera.CameraController
import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.detection.FrameStats
import dev.pratik.safeview.detection.PerfSnapshot
import dev.pratik.safeview.detection.TfLiteObjectAnalyzer
import dev.pratik.safeview.fusion.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Everything the HUD shows. */
data class HudState(
    val perf: PerfSnapshot = PerfSnapshot(),
    val delegate: Delegate = Delegate.CPU,
    val switching: Boolean = false,
    val objects: Int = 0,
    val rssi: Int? = null
)

@HiltViewModel
class CameraViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    sensors: SensorRepository,
    private val alerts: AlertController
) : ViewModel() {

    // ---------- camera + TFLite ----------
    private val _detections = MutableStateFlow(DetectionFrame.Empty)
    private val frameStats = FrameStats()
    private val _perf = MutableStateFlow(PerfSnapshot())

    private fun onFrame(frame: DetectionFrame) {
        _detections.value = frame
        _perf.value = frameStats.onFrame(SystemClock.uptimeMillis(), frame.latencyMs)
    }

    private var detector = TfLiteObjectAnalyzer(context, Delegate.CPU, ::onFrame)
    private val camera = CameraController(detector)

    val surfaceRequest: StateFlow<SurfaceRequest?> = camera.surfaceRequest

    suspend fun bindCamera(appContext: Context, owner: LifecycleOwner, rotation: Int) =
        camera.bind(appContext, owner, rotation)

    // ---------- CPU / GPU switching (Step 9) ----------
    private val _delegate = MutableStateFlow(Delegate.CPU)
    private val _switching = MutableStateFlow(false)

    fun toggleDelegate() {
        if (_switching.value) return
        val wanted = if (_delegate.value == Delegate.CPU) Delegate.GPU else Delegate.CPU
        viewModelScope.launch {
            _switching.value = true
            try {
                // GPU init compiles shaders (slow) → never on the main thread
                val newDetector = withContext(Dispatchers.Default) {
                    TfLiteObjectAnalyzer(context, wanted, ::onFrame)
                }
                val old = detector
                detector = newDetector
                camera.setAnalyzer(newDetector)              // new frames → new detector
                camera.runOnAnalysisThread { old.close() }   // old one closed after its last frame
                frameStats.reset()                           // fair comparison: fresh numbers
                _delegate.value = newDetector.activeDelegate // may be CPU if GPU fell back
            } finally {
                _switching.value = false
            }
        }
    }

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
                machineMoving = fused.machineMoving,
                temperatureC = readings.temperatureC.takeIf { sensor.online }   // use your sensorOnline value
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, SafetyState.Idle)

    // ---------- HUD (Step 9) ----------
    val hud: StateFlow<HudState> =
        combine(_perf, _delegate, _switching, _detections, sensors.readings) { perf, delegate, switching, frame, readings ->
            HudState(perf, delegate, switching, frame.objects.size, readings.rssi)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HudState())

    // ---------- mute (Step 8) ----------
    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()
    private var muteJob: Job? = null

    fun mute30s() {
        muteJob?.cancel()
        muteJob = viewModelScope.launch {
            _muted.value = true
            try { delay(30_000) } finally { _muted.value = false }
        }
    }

    // ---------- alerts (Step 8) ----------
    init {
        viewModelScope.launch {
            try {
                combine(safety.map(::alertLevel), _muted) { level, muted -> level to muted }
                    .distinctUntilChanged()
                    .collect { (level, muted) -> alerts.apply(level, muted) }
            } finally {
                alerts.stopAll()
            }
        }
    }

    override fun onCleared() {
        alerts.release()
        camera.close { detector.close() }
    }
}
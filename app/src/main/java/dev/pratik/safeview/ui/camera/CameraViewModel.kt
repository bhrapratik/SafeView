package dev.pratik.safeview.ui.camera

import android.content.Context
import android.os.SystemClock
import androidx.camera.core.SurfaceRequest
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorRepository
import dev.pratik.safeview.camera.CameraController
import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.detection.TfLiteObjectAnalyzer
import dev.pratik.safeview.fusion.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@HiltViewModel
class CameraViewModel @Inject constructor(
    @ApplicationContext context: Context,          // leak-safe: app context, never an Activity
    sensors: SensorRepository                      // the shared BLE sensor (singleton)
) : ViewModel() {

    // ---------- camera + TFLite (as before) ----------
    private val _detections = MutableStateFlow(DetectionFrame.Empty)
    private val detector = TfLiteObjectAnalyzer(context) { _detections.value = it }
    private val camera = CameraController(detector)

    val surfaceRequest: StateFlow<SurfaceRequest?> = camera.surfaceRequest

    suspend fun bindCamera(appContext: Context, owner: LifecycleOwner, rotation: Int) =
        camera.bind(appContext, owner, rotation)

    // ---------- fusion ----------
    private val classifier = ZoneClassifier()
    private val fusion = SafetyFusion()
    private val stabilizer = ZoneStabilizer()

    /** Camera + distance + motion → one stabilized safety decision. */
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
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SafetyState.Idle)

    override fun onCleared() {
        camera.close { detector.close() }
    }
}
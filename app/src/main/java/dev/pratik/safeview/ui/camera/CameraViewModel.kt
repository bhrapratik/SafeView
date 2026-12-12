package dev.pratik.safeview.ui.camera

import android.app.Application
import android.content.Context
import androidx.camera.core.SurfaceRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import dev.pratik.safeview.camera.CameraController
import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.detection.TfLiteObjectAnalyzer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CameraViewModel(app: Application) : AndroidViewModel(app) {

    private val _detections = MutableStateFlow(DetectionFrame.Empty)
    val detections: StateFlow<DetectionFrame> = _detections.asStateFlow()

    private val detector = TfLiteObjectAnalyzer(app) { _detections.value = it }
    private val camera = CameraController(detector)

    val surfaceRequest: StateFlow<SurfaceRequest?> = camera.surfaceRequest

    suspend fun bindCamera(appContext: Context, owner: LifecycleOwner, rotation: Int) =
        camera.bind(appContext, owner, rotation)

    override fun onCleared() {
        // Close the detector on the analysis thread, after the last analyze() — never detectAsync on a closed detector.
        camera.close { detector.close() }
    }
}
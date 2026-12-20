package dev.pratik.safeview.camera

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

class CameraController(analyzer: ImageAnalysis.Analyzer) {

    private val _surfaceRequest = MutableStateFlow<SurfaceRequest?>(null)
    val surfaceRequest: StateFlow<SurfaceRequest?> = _surfaceRequest.asStateFlow()

    // Same 4:3 ratio for Preview and Analysis → boxes map cleanly onto the preview (Step 3).
    private val resolutionSelector = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .build()

    /** Swap the analyzer while the camera keeps running. */
    fun setAnalyzer(analyzer: ImageAnalysis.Analyzer) {
        imageAnalysis.setAnalyzer(analysisExecutor, analyzer)
    }

    /** Run [block] on the analysis thread, after any frame currently being analyzed. */
    fun runOnAnalysisThread(block: () -> Unit) {
        analysisExecutor.execute(block)
    }

    private val preview = Preview.Builder()
        .setResolutionSelector(resolutionSelector)
        .build()
        .apply { setSurfaceProvider { _surfaceRequest.value = it } }

    private val analysisExecutor = Executors.newSingleThreadExecutor()

    private val imageAnalysis = ImageAnalysis.Builder()
        .setResolutionSelector(resolutionSelector)
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST) // stale frames are useless for safety
        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888) // cheap toBitmap()
        .build()
        .apply { setAnalyzer(analysisExecutor, analyzer) }

    suspend fun bind(appContext: Context, lifecycleOwner: LifecycleOwner, displayRotation: Int) {
        preview.targetRotation = displayRotation
        imageAnalysis.targetRotation = displayRotation

        val provider = ProcessCameraProvider.awaitInstance(appContext)
        provider.unbindAll()
        provider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageAnalysis
        )
        try {
            awaitCancellation()
        } finally {
            provider.unbindAll()
        }
    }

    /** Stops analysis. [onDrained] runs on the analysis thread *after* any in-flight analyze() finishes. */
    fun close(onDrained: () -> Unit = {}) {
        imageAnalysis.clearAnalyzer()
        analysisExecutor.execute(onDrained)
        analysisExecutor.shutdown()
    }
}
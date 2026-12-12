package dev.pratik.safeview.camera

import android.content.Context
import androidx.camera.core.CameraSelector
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

/**
 * Owns the CameraX use cases. Plain class, no Android UI types, no DI.
 * Step 2 adds an ImageAnalysis use case here for TensorFlow Lite.
 */
class CameraController {

    private val _surfaceRequest = MutableStateFlow<SurfaceRequest?>(null)
    val surfaceRequest: StateFlow<SurfaceRequest?> = _surfaceRequest.asStateFlow()

    // 4:3 for both Preview and (later) Analysis, so detection boxes map 1:1 onto the preview.
    private val resolutionSelector = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .build()

    private val preview = Preview.Builder()
        .setResolutionSelector(resolutionSelector)
        .build()
        .apply { setSurfaceProvider { _surfaceRequest.value = it } }

    /**
     * Binds the camera and suspends until cancelled. Leaving composition cancels it → camera unbinds.
     * Takes the *application* Context, and never stores the LifecycleOwner → no leaks.
     */
    suspend fun bind(appContext: Context, lifecycleOwner: LifecycleOwner, displayRotation: Int) {
        preview.targetRotation = displayRotation

        val provider = ProcessCameraProvider.awaitInstance(appContext)
        provider.unbindAll()
        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
        try {
            awaitCancellation()
        } finally {
            provider.unbindAll()
        }
    }
}
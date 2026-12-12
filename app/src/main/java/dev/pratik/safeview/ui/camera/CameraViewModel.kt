package dev.pratik.safeview.ui.camera

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner

import androidx.lifecycle.ViewModel
import dev.pratik.safeview.camera.CameraController
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class CameraViewModel : ViewModel() {

    private val camera = CameraController()

    val surfaceRequest: StateFlow<SurfaceRequest?> = camera.surfaceRequest

    suspend fun bindCamera(appContext: Context, owner: LifecycleOwner, rotation: Int) =
        camera.bind(appContext, owner, rotation)

}
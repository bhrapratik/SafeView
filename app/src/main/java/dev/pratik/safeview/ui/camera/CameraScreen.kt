package dev.pratik.safeview.ui.camera

import android.view.Surface
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun CameraScreen(viewModel: CameraViewModel = viewModel()) {
    val surfaceRequest by viewModel.surfaceRequest.collectAsStateWithLifecycle()

    val frame by viewModel.detections.collectAsStateWithLifecycle()

    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val rotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0

    LaunchedEffect(lifecycleOwner, rotation) {
        viewModel.bindCamera(appContext, lifecycleOwner, rotation)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        surfaceRequest?.let { request ->
            CameraXViewfinder(surfaceRequest = request, modifier = Modifier.fillMaxSize())
        }
        DebugInfo(frame, Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(16.dp))
    }
}
package dev.pratik.safeview.ui.camera

import android.view.Surface
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pratik.safeview.ui.overlay.DetectionOverlay
import dev.pratik.safeview.ui.theme.SafeViewColors

/**
 * Machine mode: live camera + TFLite boxes + fused safety zone (camera + ToF + motion).
 * hiltViewModel() is REQUIRED here — CameraViewModel is a @HiltViewModel.
 */
@Composable
fun CameraScreen(viewModel: CameraViewModel = hiltViewModel()) {
    val surfaceRequest by viewModel.surfaceRequest.collectAsStateWithLifecycle()
    val safety by viewModel.safety.collectAsStateWithLifecycle()

    val muted by viewModel.muted.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()


    // Application context + lifecycle owner are only USED here, never stored → no leaks
    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val rotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0

    // Bind the camera while this screen is shown; leaving the screen cancels → camera unbinds
    LaunchedEffect(lifecycleOwner, rotation) {
        viewModel.bindCamera(appContext, lifecycleOwner, rotation)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Live camera, centre-cropped (must match FillCenterMapper)
        surfaceRequest?.let { request ->
            CameraXViewfinder(
                surfaceRequest = request,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center
            )
        }

        // 2. Detection boxes + zone-coloured border
        DetectionOverlay(safety, Modifier.fillMaxSize())

        // 3. Top-left: objects, latency, image size
        Hud(
            state = hud,
            onToggleDelegate = viewModel::toggleDelegate,
            modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(16.dp)
        )

        // 4. Top-right: sensor status, ToF distance, MOVING/PARKED, what triggered the zone
        SensorStrip(
            state = safety,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(16.dp)
        )

        // 5. Bottom-right: glove-sized MUTE
        Button(
            onClick = viewModel::mute30s,
            enabled = !muted,
            colors = ButtonDefaults.buttonColors(
                containerColor = SafeViewColors.PanelRaised,
                contentColor = SafeViewColors.Text,
                disabledContainerColor = SafeViewColors.Panel,
                disabledContentColor = SafeViewColors.TextMuted
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(16.dp)
                .height(64.dp)
        ) {
            Text(if (muted) "MUTED 30 s" else "MUTE 30 s", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}
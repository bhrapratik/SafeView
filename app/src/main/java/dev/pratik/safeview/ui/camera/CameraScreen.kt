package dev.pratik.safeview.ui.camera

import android.view.Surface
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pratik.safeview.ui.overlay.DetectionOverlay
import dev.pratik.safeview.ui.theme.SafeViewColors

/** Camera area sits on the left: only Start + top/bottom insets apply to it. */
private val CameraInsets = WindowInsetsSides.Start + WindowInsetsSides.Vertical

@Composable
fun CameraScreen(onBack: () -> Unit, viewModel: CameraViewModel = hiltViewModel()) {
    val surfaceRequest by viewModel.surfaceRequest.collectAsStateWithLifecycle()
    val safety by viewModel.safety.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val muted by viewModel.muted.collectAsStateWithLifecycle()

    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val rotation = LocalView.current.display?.rotation ?: Surface.ROTATION_0

    LaunchedEffect(lifecycleOwner, rotation) {
        viewModel.bindCamera(appContext, lifecycleOwner, rotation)
    }

    // Alarm → rail grows into the big STOP panel
    val railWidth by animateDpAsState(
        targetValue = if (safety.alarm) 340.dp else 240.dp,
        label = "railWidth"
    )

    Row(Modifier.fillMaxSize().background(SafeViewColors.Background)) {

        // ----- camera area (full-bleed; only its overlays respect insets) -----
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.Black)
        ) {
            surfaceRequest?.let {
                CameraXViewfinder(
                    surfaceRequest = it,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center
                )
            }

            // Same size as the viewfinder → FillCenterMapper maps to the right area
            DetectionOverlay(safety, Modifier.fillMaxSize())

            ZoneStatusPill(
                state = safety,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(CameraInsets))
                    .padding(start = 20.dp, top = 20.dp)
            )

            Hud(
                state = hud,
                onToggleDelegate = viewModel::toggleDelegate,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(CameraInsets))
                    .padding(20.dp)
            )
        }

        // ----- rail / STOP panel (handles its own End + Vertical insets) -----
        Box(
            Modifier
                .width(railWidth)
                .fillMaxHeight()
        ) {
            if (safety.alarm) {
                StopPanel(
                    state = safety,
                    muted = muted,
                    onAcknowledge = viewModel::mute30s
                )
            } else {
                MachineRail(
                    state = safety,
                    muted = muted,
                    onBack = onBack,
                    onMute = viewModel::mute30s
                )
            }
        }
    }
}
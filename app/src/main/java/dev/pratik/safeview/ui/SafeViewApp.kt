package dev.pratik.safeview.ui

import androidx.compose.runtime.Composable
import dev.pratik.safeview.ui.camera.CameraScreen
import dev.pratik.safeview.ui.permission.CameraPermissionGate

@Composable
fun SafeViewApp() {
    CameraPermissionGate {
        CameraScreen()
    }
}
package dev.pratik.safeview.ui.common

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/** Forces landscape while this composable is on screen, and restores the previous setting when it leaves. */
@Composable
fun LockLandscape() {

    val activity = LocalActivity.current ?: return

    DisposableEffect(Unit) {
        val previous = activity.requestedOrientation
        activity.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE  // either landscape side
        onDispose {
            activity.requestedOrientation = previous
        }
    }
}
package dev.pratik.safeview.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mediapipe.tasks.core.Delegate
import dev.pratik.safeview.ui.theme.SafeViewColors

@Composable
fun Hud(state: HudState, onToggleDelegate: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Metric("FPS", "${state.perf.fps}", fpsColor(state.perf.fps))
        Metric("LATENCY", "${state.perf.avgLatencyMs} ms", latencyColor(state.perf.avgLatencyMs))
        Metric("OBJECTS", "${state.objects}", SafeViewColors.Text)
        Metric("BLE", state.rssi?.let { "$it dBm" } ?: "—", SafeViewColors.Text)

        // Tap to switch CPU ↔ GPU (glove-sized target)
        Surface(
            onClick = onToggleDelegate,
            enabled = !state.switching,
            shape = RoundedCornerShape(10.dp),
            color = if (state.delegate == Delegate.GPU) SafeViewColors.Blue else SafeViewColors.PanelRaised,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (state.switching) "…" else state.delegate.name,     // "CPU" / "GPU"
                    color = if (state.delegate == Delegate.GPU) SafeViewColors.OnAccent else SafeViewColors.Text,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, color: Color) {
    Column {
        Text(label, color = SafeViewColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
    }
}

// Green = good, yellow = OK, red = too slow for a safety view
private fun fpsColor(fps: Int) = when {
    fps >= 15 -> SafeViewColors.Green
    fps >= 8 -> SafeViewColors.Yellow
    else -> SafeViewColors.Red
}

private fun latencyColor(ms: Int) = when {
    ms <= 60 -> SafeViewColors.Green
    ms <= 120 -> SafeViewColors.Yellow
    else -> SafeViewColors.Red
}
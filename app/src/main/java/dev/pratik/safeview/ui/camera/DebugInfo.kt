package dev.pratik.safeview.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.detection.DetectionFrame

@Composable
fun DebugInfo(frame: DetectionFrame, modifier: Modifier = Modifier) {
    val labels = frame.objects.joinToString { d ->
        val conf = d.confidence?.let { " ${(it * 100).toInt()}%" } ?: ""
        "${d.label ?: "?"}$conf"
    }
    Column(
        modifier
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            "Objects: ${frame.objects.size}   ${frame.latencyMs} ms   ${frame.imageWidth}×${frame.imageHeight}",
            color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold
        )
        if (labels.isNotEmpty()) Text(labels, color = Color.Yellow, fontSize = 18.sp)
    }
}
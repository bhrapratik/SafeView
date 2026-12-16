package dev.pratik.safeview.ui.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.fusion.SafetyState
import dev.pratik.safeview.fusion.Zone

fun Zone.color(): Color = when (this) {
    Zone.GREEN -> Color(0xFF00E676)
    Zone.YELLOW -> Color(0xFFFFD600)
    Zone.RED -> Color(0xFFFF1744)
}

@Composable
fun DetectionOverlay(state: SafetyState, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = remember { TextStyle(color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    val frame = state.frame

    // Thick screen border = overall zone, readable from the corner of the operator's eye.
    Box(modifier.border(16.dp, state.zone.color())) {
        Canvas(Modifier.fillMaxSize()) {
            if (frame.imageWidth == 0 || frame.imageHeight == 0) return@Canvas

            val mapper = FillCenterMapper(frame.imageWidth, frame.imageHeight, size)
            val screen = Rect(Offset.Zero, size)
            val pad = 8.dp.toPx()

            state.objects.forEach { obj ->
                val rect = mapper.map(obj.detection.box).intersect(screen)
                if (rect.isEmpty) return@forEach
                val color = obj.zone.color()

                drawRect(color, rect.topLeft, rect.size, style = Stroke(width = 6.dp.toPx()))

                val d = obj.detection
                val layout = textMeasurer.measure("${d.label} ${((d.confidence ?: 0f) * 100).toInt()}%", labelStyle)
                val labelTop = (rect.top - layout.size.height).coerceAtLeast(0f)
                drawRect(color, Offset(rect.left, labelTop), Size(layout.size.width + pad * 2, layout.size.height.toFloat()))
                drawText(layout, topLeft = Offset(rect.left + pad, labelTop))
            }
        }
    }
}
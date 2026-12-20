package dev.pratik.safeview.ui.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.room.ClimateMetric
import dev.pratik.safeview.room.ClimatePoint
import dev.pratik.safeview.room.HistoryRange
import dev.pratik.safeview.ui.theme.SafeViewColors
import java.util.Locale

private const val GAP_MS = 3 * 60_000L                          // > 3 min between buckets = sensor was offline

@Composable
fun HistoryCard(points: List<ClimatePoint>, modifier: Modifier = Modifier) {
    var metric by rememberSaveable { mutableStateOf(ClimateMetric.TEMPERATURE) }   // UI-only state
    var range by rememberSaveable { mutableStateOf(HistoryRange.HOUR) }

    val now = remember(points) { System.currentTimeMillis() }
    val visible = remember(points, range, now) { points.filter { it.startMs >= now - range.ms } }
    val values = visible.mapNotNull { metric.of(it) }

    Column(
        modifier.fillMaxWidth().background(SafeViewColors.Panel, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Temp", metric == ClimateMetric.TEMPERATURE) { metric = ClimateMetric.TEMPERATURE }
            Chip("Humidity", metric == ClimateMetric.HUMIDITY) { metric = ClimateMetric.HUMIDITY }
            Spacer(Modifier.weight(1f))
            HistoryRange.entries.forEach { r -> Chip(r.label, range == r) { range = r } }
        }

        if (values.isEmpty()) {
            Text(
                "Collecting… first point within ${30} s while the sensor is connected.",
                color = SafeViewColors.TextMuted, fontSize = 14.sp,
                modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 8.dp)
            )
        } else {
            val (lo, hi) = paddedRange(values, metric)
            Text(
                "max ${fmt(values.max())} ${metric.unit} · min ${fmt(values.min())} ${metric.unit}",
                color = SafeViewColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
            LineChart(
                points = visible, metric = metric,
                startMs = now - range.ms, endMs = now, lo = lo, hi = hi,
                modifier = Modifier.fillMaxWidth().height(160.dp)
            )
            Row {
                Text("${range.label} ago", color = SafeViewColors.TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("now", color = SafeViewColors.TextMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LineChart(
    points: List<ClimatePoint>, metric: ClimateMetric,
    startMs: Long, endMs: Long, lo: Float, hi: Float,
    modifier: Modifier
) {
    val lineColor = if (metric == ClimateMetric.TEMPERATURE) SafeViewColors.Yellow else SafeViewColors.Blue
    Canvas(modifier) {
        fun x(t: Long) = (t - startMs).toFloat() / (endMs - startMs) * size.width
        fun y(v: Float) = size.height - (v - lo) / (hi - lo) * size.height

        // grid: 3 horizontal lines
        for (i in 1..3) {
            val gy = size.height * i / 4f
            drawLine(SafeViewColors.Border, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
        }

        val path = Path()
        var prevT: Long? = null
        var last: Offset? = null
        for (p in points) {
            val v = metric.of(p)
            if (v == null) { prevT = null; continue }
            val o = Offset(x(p.startMs), y(v))
            if (prevT == null || p.startMs - prevT > GAP_MS) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            prevT = p.startMs
            last = o
        }
        drawPath(path, lineColor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        last?.let { drawCircle(lineColor, radius = 5.dp.toPx(), center = it) }      // "current" dot
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) SafeViewColors.OnAccent else SafeViewColors.Text,
        fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(if (selected) SafeViewColors.Text else SafeViewColors.PanelRaised, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** Min/max with padding and a minimum span, so a flat line isn't drawn as wild noise. */
internal fun paddedRange(values: List<Float>, metric: ClimateMetric): Pair<Float, Float> {
    val minSpan = if (metric == ClimateMetric.TEMPERATURE) 1f else 5f
    val lo = values.min(); val hi = values.max()
    val mid = (lo + hi) / 2
    val half = maxOf(hi - lo, minSpan) / 2 * 1.2f
    return (mid - half) to (mid + half)
}

private fun fmt(v: Float) = String.format(Locale.getDefault(), "%.1f", v)
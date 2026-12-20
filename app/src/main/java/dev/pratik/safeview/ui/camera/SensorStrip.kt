package dev.pratik.safeview.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.fusion.SafetyState
import dev.pratik.safeview.fusion.Trigger
import dev.pratik.safeview.fusion.Zone
import dev.pratik.safeview.ui.theme.SafeViewColors

@Composable
fun SensorStrip(state: SafetyState, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill(
                if (state.sensorOnline) "Sensor ✓" else "Sensor offline",
                if (state.sensorOnline) SafeViewColors.Green else SafeViewColors.Yellow
            )
            Pill(
                "ToF " + (state.distanceMm?.let { "$it mm" } ?: "—"),
                SafeViewColors.Panel, textColor = SafeViewColors.Text
            )
            Pill(
                if (state.machineMoving) "MOVING" else "PARKED",
                if (state.machineMoving) SafeViewColors.Yellow else SafeViewColors.Panel,
                textColor = if (state.machineMoving) SafeViewColors.OnAccent else SafeViewColors.Text
            )
        }
        if (state.triggers.isNotEmpty()) {
            Pill("by " + state.triggers.joinToString(" + ") { it.label() }, SafeViewColors.Panel, SafeViewColors.Text)
        }
        if (state.zone == Zone.RED && !state.machineMoving) {
            Pill("Parked — alarm muted", SafeViewColors.Panel, SafeViewColors.Text)
        }
    }
}

private fun Trigger.label() = when (this) {
    Trigger.CAMERA -> "CAMERA"
    Trigger.DISTANCE -> "DISTANCE"
}

@Composable
private fun Pill(text: String, background: Color, textColor: Color = SafeViewColors.OnAccent) {
    Text(
        text, color = textColor, fontSize = 15.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
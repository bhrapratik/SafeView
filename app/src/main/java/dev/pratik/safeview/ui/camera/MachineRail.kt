package dev.pratik.safeview.ui.camera

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.fusion.SafetyState
import dev.pratik.safeview.fusion.Trigger
import dev.pratik.safeview.fusion.Zone
import dev.pratik.safeview.ui.theme.SafeViewColors
import java.util.Locale

/** The rail sits on the right: only End + top/bottom insets apply to it. */
private val RailInsets = WindowInsetsSides.End + WindowInsetsSides.Vertical

// ---------- normal rail ----------

@Composable
fun MachineRail(
    state: SafetyState,
    muted: Boolean,
    onBack: () -> Unit,
    onMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .background(SafeViewColors.Panel)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(RailInsets))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Back + sensor status
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .background(SafeViewColors.PanelRaised, RoundedCornerShape(12.dp))
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to home",
                    tint = SafeViewColors.Text
                )
            }
            Box(
                Modifier
                    .size(10.dp)
                    .background(
                        if (state.sensorOnline) SafeViewColors.Green else SafeViewColors.Yellow,
                        CircleShape
                    )
            )
            Text(
                if (state.sensorOnline) "Sensor" else "Offline",
                color = SafeViewColors.Text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Distance + cab temperature
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(
                label = "DIST",
                value = state.distanceMm?.let { String.format(Locale.getDefault(), "%.2f", it / 1000f) } ?: "—",
                unit = "m",
                modifier = Modifier.weight(1f)
            )
            Tile(
                label = "CAB",
                value = state.temperatureC?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "—",
                unit = "°C",
                modifier = Modifier.weight(1f)
            )
        }

        // Machine state: label above chip (no overlap)
        Column(
            Modifier
                .fillMaxWidth()
                .background(SafeViewColors.PanelRaised, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("MACHINE", color = SafeViewColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
                if (state.machineMoving) "MOVING" else "PARKED",
                color = if (state.machineMoving) SafeViewColors.OnAccent else SafeViewColors.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier
                    .background(
                        if (state.machineMoving) SafeViewColors.Yellow else SafeViewColors.Border,
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        if (state.triggers.isNotEmpty()) {
            Text(
                "by " + state.triggers.joinToString(" + ") { if (it == Trigger.CAMERA) "camera" else "ToF" },
                color = SafeViewColors.TextMuted,
                fontSize = 13.sp,
                maxLines = 1
            )
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = onMute,
            enabled = !muted,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SafeViewColors.PanelRaised,
                contentColor = SafeViewColors.Text,
                disabledContainerColor = SafeViewColors.Background,
                disabledContentColor = SafeViewColors.TextMuted
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)                                     // glove-sized
        ) {
            Text(if (muted) "MUTED" else "MUTE 30 s", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun Tile(label: String, value: String, unit: String, modifier: Modifier) {
    Column(
        modifier
            .background(SafeViewColors.PanelRaised, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(
            label,
            color = SafeViewColors.TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = SafeViewColors.Text,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                " $unit",
                color = SafeViewColors.TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

// ---------- STOP panel (alarm) ----------

@Composable
fun StopPanel(
    state: SafetyState,
    muted: Boolean,
    onAcknowledge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = SafeViewColors.OnAccent                              // dark text on red: high contrast
    Column(
        modifier
            .fillMaxSize()
            .background(SafeViewColors.Red)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(RailInsets))
            .padding(20.dp)
    ) {
        Text("SAFETY ZONE", color = ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
        Text(
            zoneHeadline(state),
            color = ink,
            fontSize = 84.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 84.sp,
            maxLines = 1,
            softWrap = false
        )
        zoneDetail(state)?.let {
            Text(
                it,
                color = ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.weight(1f))
        if (muted) {
            Text("Sound muted — vibration on", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = onAcknowledge,
            enabled = !muted,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(3.dp, ink),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = ink,
                disabledContentColor = ink.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            Text("ACKNOWLEDGE", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

// ---------- status pill over the camera ----------

@Composable
fun ZoneStatusPill(state: SafetyState, modifier: Modifier = Modifier) {
    Text(
        zoneStatus(state),
        color = SafeViewColors.OnAccent,
        fontSize = 22.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(zoneColor(state), RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    )
}

private fun zoneColor(s: SafetyState): Color = when (s.zone) {
    Zone.GREEN -> SafeViewColors.Green
    Zone.YELLOW -> SafeViewColors.Yellow
    Zone.RED -> SafeViewColors.Red
}
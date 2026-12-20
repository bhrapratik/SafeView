package dev.pratik.safeview.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.R
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorReadings
import dev.pratik.safeview.ui.theme.SafeViewColors
import dev.pratik.safeview.ui.theme.SafeViewTheme

@Composable
fun HomeScreen(
    connection: SensorConnection,
    readings: SensorReadings,
    onStartMachine: () -> Unit,
    onOpenRoom: () -> Unit,
    onOpenSensor: () -> Unit
) {
    // BoxWithConstraints tells us how much space we actually have → choose the layout
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(SafeViewColors.Background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        val portrait = maxWidth < maxHeight

        if (portrait) {
            // Tall screen: header on two rows, cards stacked, scroll if needed
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TitleRow()
                SensorPill(connection, readings, onOpenSensor, Modifier.fillMaxWidth())
                MachineCard(onStartMachine, fillHeight = false, modifier = Modifier.fillMaxWidth(),connection)
                RoomCard(onOpenRoom, fillHeight = false, modifier = Modifier.fillMaxWidth(),readings)
            }
        } else {
            // Wide screen: header on one row, cards side by side filling the height
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.weight(1f)) { Title() }
                    SensorPill(connection,readings,onOpenSensor)
                    SettingsButton()
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    MachineCard(onStartMachine, fillHeight = true, modifier = Modifier.weight(1f),connection)
                    RoomCard(onOpenRoom, fillHeight = true, modifier = Modifier.weight(1f),readings)
                }
            }
        }
    }
}

// ---------- header pieces ----------

@Composable
private fun Title() {
    Text("SafeView", color = SafeViewColors.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun TitleRow() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { Title() }
        SettingsButton()
    }
}

@Composable
private fun SensorPill(
    connection: SensorConnection,
    readings: SensorReadings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (dot, text) = when (connection) {
        SensorConnection.Idle -> SafeViewColors.TextMuted to "Sensor not connected"
        is SensorConnection.Connecting ->
            if (connection.attempt == 0) SafeViewColors.Blue to "Connecting…"
            else SafeViewColors.Yellow to "Sensor lost — reconnecting…"

        is SensorConnection.Connected ->
            SafeViewColors.Green to ("Sensor connected" + (readings.temperatureC?.let {
                " · %.1f °C".format(
                    it
                )
            } ?: ""))
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = SafeViewColors.Panel,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier
                .size(10.dp)
                .background(dot, CircleShape))
            Text(text, color = SafeViewColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsButton() {
    IconButton(
        onClick = { /* Settings — later */ },
        modifier = Modifier
            .size(48.dp)
            .background(SafeViewColors.Panel, RoundedCornerShape(12.dp))
    ) {
        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = SafeViewColors.Text)
    }
}

// ---------- the two mode cards ----------

@Composable
private fun MachineCard(
    onStart: () -> Unit,
    fillHeight: Boolean,
    modifier: Modifier,
    connection: SensorConnection,
) {
    ModeCard(
        modifier = modifier,
        fillHeight = fillHeight,
        icon = R.drawable.ic_camera,
        accent = SafeViewColors.Green,
        title = "Machine safety",
        description = "Camera AI spots people and vehicles. The sensor confirms distance and movement and sounds the buzzer.",
        actionLabel = "START",
        filledAction = true,
        highlighted = true,
        onAction = onStart,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("✓ Camera")
            Chip("✓ AI model")
            Chip(if (connection is SensorConnection.Connected) "✓ Sensor" else "Sensor: —")
        }
    }
}

@Composable
private fun RoomCard(onOpen: () -> Unit, fillHeight: Boolean, modifier: Modifier,readings: SensorReadings) {
    ModeCard(
        modifier = modifier,
        fillHeight = fillHeight,
        icon = R.drawable.ic_thermostat,
        accent = SafeViewColors.Blue,
        title = "Room climate",
        description = "Sensor only, camera off. Temperature and humidity with alerts.",
        actionLabel = "OPEN",
        filledAction = false,
        highlighted = false,
        onAction = onOpen
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BigValue(readings.temperatureC?.let { "%.1f".format(it) } ?: "—", "°C")
            BigValue(readings.humidityPct?.let { "%.0f".format(it) } ?: "—", "%")
        }
    }
}

@Composable
private fun ModeCard(
    modifier: Modifier,
    fillHeight: Boolean,
    @DrawableRes icon: Int,
    accent: Color,
    title: String,
    description: String,
    actionLabel: String,
    filledAction: Boolean,
    highlighted: Boolean,
    onAction: () -> Unit,
    extra: @Composable () -> Unit
) {
    val cardShape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .background(SafeViewColors.Panel, cardShape)
            .then(if (highlighted) Modifier.border(2.dp, accent, cardShape) else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(32.dp)
            )
            Text(title, color = SafeViewColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Text(description, color = SafeViewColors.TextMuted, fontSize = 15.sp, lineHeight = 21.sp)
        extra()

        // Landscape: push the button to the bottom. Portrait: just a small gap (no fixed height to fill).
        if (fillHeight) Spacer(Modifier.weight(1f)) else Spacer(Modifier.height(4.dp))

        val buttonShape = RoundedCornerShape(16.dp)
        if (filledAction) {
            Button(
                onClick = onAction, shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = SafeViewColors.OnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) { Text(actionLabel, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        } else {
            OutlinedButton(
                onClick = onAction, shape = buttonShape,
                border = BorderStroke(2.dp, accent),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SafeViewColors.Text),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) { Text(actionLabel, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Text(
        text,
        color = SafeViewColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(SafeViewColors.PanelRaised, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun BigValue(value: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            value,
            color = SafeViewColors.Text,
            fontSize = 40.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            " $unit",
            color = SafeViewColors.TextMuted,
            fontSize = 18.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }
}

// ---------- previews: check both orientations without running the app ----------

@Preview(name = "Landscape", widthDp = 915, heightDp = 412)
@Composable
private fun HomeLandscapePreview() {
    SafeViewTheme {   HomeScreen(SensorConnection.Idle, SensorReadings(), {}, {}, {}) }
}

@Preview(name = "Portrait", widthDp = 412, heightDp = 915)
@Composable
private fun HomePortraitPreview() {
    SafeViewTheme {   HomeScreen(SensorConnection.Idle, SensorReadings(), {}, {}, {}) }
}
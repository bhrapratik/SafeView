package dev.pratik.safeview.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.room.*
import dev.pratik.safeview.ui.theme.SafeViewColors
import java.util.Locale

// ---------- route: collects ----------

@Composable
fun RoomScreen(onBack: () -> Unit, onConnect: () -> Unit, viewModel: RoomViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RoomContent(
        state, onBack, onConnect,
        onEnabled = viewModel::setEnabled,
        onTemp = viewModel::changeMaxTemp,
        onHumidity = viewModel::changeMaxHumidity,
        onTestChirp = viewModel::testChirp
    )
}

@Composable
fun RoomContent(
    state: RoomUiState,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onEnabled: (Boolean) -> Unit = {},
    onTemp: (Float) -> Unit = {},
    onHumidity: (Float) -> Unit = {},
    onTestChirp: () -> Unit = {}
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(SafeViewColors.Background)
            .safeDrawingPadding()                 // full-screen single pane: all sides apply here
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        RoomTopBar(state.connection, onBack)

        val noData = state.connection is SensorConnection.Idle && state.temperatureC == null
        if (noData) {
            NoSensor(onConnect)
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wide = maxWidth > 600.dp
                val temp = @Composable { m: Modifier ->
                    BigValue("TEMPERATURE", state.temperatureC, 1, "°C", state.comfort.temp?.label(), m)
                }
                val hum = @Composable { m: Modifier ->
                    BigValue("HUMIDITY", state.humidityPct, 0, "%", state.comfort.humidity?.label(), m)
                }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        temp(Modifier.weight(1f)); hum(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        temp(Modifier.fillMaxWidth()); hum(Modifier.fillMaxWidth())
                    }
                }
            }
            BreachBanner(state.breaches, state.temperatureC, state.humidityPct, state.limits)   // NEW, top priority
            ComfortBanner(state.comfort)
            HistoryCard(state.history)
            LimitsCard(state.limits, onEnabled, onTemp, onHumidity, onTestChirp)
            ComfortBanner(state.comfort)
            HistoryCard(state.history)
        }
    }
}

@Composable
private fun RoomTopBar(connection: SensorConnection, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).background(SafeViewColors.PanelRaised, RoundedCornerShape(12.dp))
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to home", tint = SafeViewColors.Text) }
        Text("Room climate", color = SafeViewColors.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f), maxLines = 1)
        val (dot, text) = when (connection) {
            is SensorConnection.Connected -> SafeViewColors.Green to "Live"
            is SensorConnection.Connecting -> SafeViewColors.Yellow to "Reconnecting…"
            SensorConnection.Idle -> SafeViewColors.TextMuted to "Offline"
        }
        Box(Modifier.size(10.dp).background(dot, CircleShape))
        Text(text, color = SafeViewColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun BigValue(label: String, value: Float?, decimals: Int, unit: String, band: String?, modifier: Modifier) {
    Column(modifier.background(SafeViewColors.Panel, RoundedCornerShape(20.dp)).padding(20.dp)) {
        Text(label, color = SafeViewColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value?.let { String.format(Locale.getDefault(), "%.${decimals}f", it) } ?: "—",
                color = SafeViewColors.Text, fontSize = 72.sp, fontWeight = FontWeight.Black,
                maxLines = 1, softWrap = false
            )
            Text(" $unit", color = SafeViewColors.TextMuted, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 14.dp))
        }
        band?.let { Text(it, color = SafeViewColors.TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun ComfortBanner(c: Comfort) {
    val (bg, headline) = when (c.level) {
        ComfortLevel.GOOD -> SafeViewColors.Green to "Comfortable"
        ComfortLevel.FAIR -> SafeViewColors.Yellow to "Could be better"
        ComfortLevel.POOR -> SafeViewColors.Red to "Uncomfortable"
        ComfortLevel.UNKNOWN -> SafeViewColors.PanelRaised to "Waiting for data…"
    }
    val ink = if (c.level == ComfortLevel.UNKNOWN) SafeViewColors.Text else SafeViewColors.OnAccent
    val detail = listOfNotNull(
        c.temp?.takeIf { it != TempBand.COMFORT }?.label(),
        c.humidity?.takeIf { it != HumidityBand.COMFORT }?.label()
    ).joinToString(" · ")
    Column(Modifier.fillMaxWidth().background(bg, RoundedCornerShape(16.dp)).padding(20.dp)) {
        Text(headline, color = ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        if (detail.isNotEmpty()) Text(detail, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun NoSensor(onConnect: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(SafeViewColors.Panel, RoundedCornerShape(20.dp)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("No sensor connected", color = SafeViewColors.Text, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Text("Connect the SafeView sensor to see temperature and humidity.", color = SafeViewColors.TextMuted, fontSize = 16.sp)
        Button(
            onClick = onConnect,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SafeViewColors.Blue, contentColor = SafeViewColors.OnAccent),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text("CONNECT SENSOR", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

private fun TempBand.label() = when (this) {
    TempBand.COLD -> "Cold"; TempBand.COOL -> "Cool"; TempBand.COMFORT -> "Comfortable"
    TempBand.WARM -> "Warm"; TempBand.HOT -> "Hot"
}

private fun HumidityBand.label() = when (this) {
    HumidityBand.DRY -> "Dry air"; HumidityBand.COMFORT -> "Normal humidity"; HumidityBand.HUMID -> "Humid"
}

// ---------- previews ----------

@Preview(widthDp = 400, heightDp = 860)
@Composable
private fun RoomPreviewPortrait() = RoomContent(
    RoomUiState(SensorConnection.Connected("SafeView-Sensor", emptyList()), 25.2f, 28f, assessComfort(25.2f, 28f)), {}, {}
)

@Preview(widthDp = 900, heightDp = 420)
@Composable
private fun RoomPreviewOffline() = RoomContent(RoomUiState(), {}, {})
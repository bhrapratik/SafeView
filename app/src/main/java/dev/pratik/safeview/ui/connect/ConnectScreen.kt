package dev.pratik.safeview.ui.connect

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pratik.safeview.ble.ScannedDevice
import dev.pratik.safeview.ble.SensorConnection
import dev.pratik.safeview.ble.SensorReadings
import dev.pratik.safeview.ui.theme.SafeViewColors

@SuppressLint("MissingPermission")
@Composable
fun ConnectScreen(onBack: () -> Unit, vm: ConnectViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val adapter = remember { context.getSystemService(BluetoothManager::class.java)?.adapter }
    var bluetoothOn by remember { mutableStateOf(adapter?.isEnabled == true) }

    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        bluetoothOn = adapter?.isEnabled == true
    }
    LifecycleResumeEffect(Unit) {
        bluetoothOn = adapter?.isEnabled == true
        onPauseOrDispose { }
    }

    val devices by vm.devices.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val state by vm.connection.collectAsStateWithLifecycle()
    val readings by vm.readings.collectAsStateWithLifecycle()

    LaunchedEffect(bluetoothOn) {
        if (bluetoothOn && vm.connection.value !is SensorConnection.Connected) vm.startScan()
    }

    Column(
        Modifier.fillMaxSize().background(SafeViewColors.Background).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Connect sensor", color = SafeViewColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)

        when {
            !bluetoothOn -> {
                Text("Bluetooth is off", color = SafeViewColors.Yellow, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                    modifier = Modifier.fillMaxWidth().height(64.dp)
                ) { Text("TURN ON BLUETOOTH", fontSize = 20.sp) }
                Spacer(Modifier.weight(1f))
            }

            // Connected → show what we found
            state is SensorConnection.Connected -> {
                ConnectedPanel(
                    state = state as SensorConnection.Connected,
                    readings = readings,
                    onBeep = vm::beep,
                    onTestAlarm = vm::testAlarm,
                    onDisconnect = vm::disconnect,
                    modifier = Modifier.weight(1f)
                )
            }

            // Not connected → scan list
            else -> {
                StatusLine(state, scanning, devices.size, onCancel = vm::disconnect)
                error?.let { Text(it, color = SafeViewColors.Red, fontSize = 15.sp) }

                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(devices, key = { it.address }) { device ->
                        DeviceRow(
                            device = device,
                            connecting = state is SensorConnection.Connecting,
                            onConnect = { vm.connect(device) }
                        )
                    }
                }

                Button(
                    onClick = vm::startScan,
                    enabled = !scanning && state !is SensorConnection.Connecting,
                    modifier = Modifier.fillMaxWidth().height(64.dp)
                ) { Text(if (scanning) "SCANNING…" else "SCAN AGAIN", fontSize = 20.sp) }
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("BACK") }
    }
}

@Composable
private fun StatusLine(state: SensorConnection, scanning: Boolean, found: Int, onCancel: () -> Unit) {
    when (state) {
        is SensorConnection.Connecting -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.attempt == 0) "Connecting to ${state.name}…"
                else "Connection lost — retrying (try ${state.attempt}, next in ${state.retryInMs / 1000} s)…",
                color = if (state.attempt == 0) SafeViewColors.Blue else SafeViewColors.Yellow,
                fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = onCancel, modifier = Modifier.height(48.dp)) { Text("CANCEL") }
        }
        else -> Text(
            when {
                scanning -> "Scanning… $found found"
                found == 0 -> "No sensor found. Is it powered on and not connected to another phone?"
                else -> "$found found — tap CONNECT"
            },
            color = SafeViewColors.TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DeviceRow(device: ScannedDevice, connecting: Boolean, onConnect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(SafeViewColors.Panel, RoundedCornerShape(14.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(device.name, color = SafeViewColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("${device.address} · ${device.rssi} dBm", color = SafeViewColors.TextMuted, fontSize = 14.sp)
        }
        SignalBars(device.rssi)
        Button(onClick = onConnect, enabled = !connecting, modifier = Modifier.height(56.dp)) {
            Text(if (connecting) "…" else "CONNECT", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ConnectedPanel(
    state: SensorConnection.Connected,
    readings: SensorReadings,
    onBeep: () -> Unit,
    onDisconnect: () -> Unit,
    onTestAlarm : ()-> Unit,
    modifier: Modifier
) {
    Column(
        modifier.fillMaxWidth().background(SafeViewColors.Panel, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).background(SafeViewColors.Green, RoundedCornerShape(50)))
            Text(
                "Connected to ${state.name}",
                color = SafeViewColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)                 // title takes the remaining space, not more
            )
            Text("fw ${readings.firmware ?: "…"}", color = SafeViewColors.TextMuted, fontSize = 14.sp, softWrap = false)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Reading("TEMPERATURE", readings.temperatureC?.let { "%.2f °C".format(it) }, Modifier.weight(1f))
            Reading("HUMIDITY", readings.humidityPct?.let { "%.1f %%".format(it) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Reading("DISTANCE", readings.distanceMm?.let { "$it mm" } ?: "nothing", Modifier.weight(1f))
            Reading("MOTION", if (readings.moving) "MOVING" else "still", Modifier.weight(1f))
        }

        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onBeep, modifier = Modifier.weight(1f).height(56.dp)) { Text("BEEP", fontWeight = FontWeight.Bold) }
            OutlinedButton(onClick = onDisconnect, modifier = Modifier.weight(1f).height(56.dp)) { Text("DISCONNECT") }
        }
    }
}

@Composable
private fun Reading(label: String, value: String?, modifier: Modifier) {
    Column(modifier.background(SafeViewColors.PanelRaised, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(label, color = SafeViewColors.TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(value ?: "—", color = SafeViewColors.Text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun SignalBars(rssi: Int) {
    val bars = when {
        rssi >= -55 -> 4
        rssi >= -65 -> 3
        rssi >= -75 -> 2
        else -> 1
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        (1..4).forEach { i ->
            Box(
                Modifier.width(6.dp).height((6 * i + 2).dp).background(
                    if (i <= bars) SafeViewColors.Text else SafeViewColors.Border,
                    RoundedCornerShape(2.dp)
                )
            )
        }
    }
}
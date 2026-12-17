package dev.pratik.safeview.ui.connect

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.pratik.safeview.ui.theme.SafeViewColors

@SuppressLint("MissingPermission")   // BlePermissionGate has already checked
@Composable
fun ConnectScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val adapter = remember { context.getSystemService(BluetoothManager::class.java)?.adapter }
    var bluetoothOn by remember { mutableStateOf(adapter?.isEnabled == true) }

    // System dialog: "Allow SafeView to turn on Bluetooth?"
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        bluetoothOn = adapter?.isEnabled == true
    }

    // The user can switch Bluetooth off in Quick Settings at any time → check again on resume
    LifecycleResumeEffect(Unit) {
        bluetoothOn = adapter?.isEnabled == true
        onPauseOrDispose { }
    }

    Column(
        Modifier.fillMaxSize().background(SafeViewColors.Background).safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            adapter == null ->
                Text("This phone has no Bluetooth", color = SafeViewColors.Text, fontSize = 24.sp)

            bluetoothOn ->
                Text("Bluetooth ready ✓", color = SafeViewColors.Green, fontSize = 32.sp, fontWeight = FontWeight.Bold)

            else -> {
                Text("Bluetooth is off", color = SafeViewColors.Yellow, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                    modifier = Modifier.height(64.dp)
                ) { Text("TURN ON BLUETOOTH", fontSize = 20.sp) }
            }
        }
        Spacer(Modifier.height(32.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.height(56.dp)) { Text("BACK") }
    }
}
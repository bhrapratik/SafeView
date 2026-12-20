package dev.pratik.safeview.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.room.ClimateLimits
import dev.pratik.safeview.room.LimitBreach
import dev.pratik.safeview.ui.theme.SafeViewColors
import java.util.Locale

@Composable
fun BreachBanner(breaches: Set<LimitBreach>, tempC: Float?, humidityPct: Float?, limits: ClimateLimits) {
    if (breaches.isEmpty()) return
    val lines = breaches.map {
        when (it) {
            LimitBreach.TEMP_HIGH -> "Too warm · ${f1(tempC)} °C > ${f1(limits.maxTempC)} °C"
            LimitBreach.HUMIDITY_HIGH -> "Too humid · ${f0(humidityPct)} % > ${f0(limits.maxHumidityPct)} %"
        }
    }
    Column(Modifier.fillMaxWidth().background(SafeViewColors.Red, RoundedCornerShape(16.dp)).padding(20.dp)) {
        Text("LIMIT EXCEEDED", color = SafeViewColors.OnAccent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        lines.forEach { Text(it, color = SafeViewColors.OnAccent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
fun LimitsCard(
    limits: ClimateLimits,
    onEnabled: (Boolean) -> Unit,
    onTemp: (Float) -> Unit,
    onHumidity: (Float) -> Unit,
    onTestChirp: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(SafeViewColors.Panel, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Buzzer alerts", color = SafeViewColors.Text, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Chirp once when a limit is crossed", color = SafeViewColors.TextMuted, fontSize = 13.sp)
            }
            Switch(
                checked = limits.enabled,
                onCheckedChange = onEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = SafeViewColors.OnAccent, checkedTrackColor = SafeViewColors.Green
                )
            )
        }
        Stepper("Max temp", "${f1(limits.maxTempC)} °C", limits.enabled, { onTemp(-0.5f) }, { onTemp(+0.5f) })
        Stepper("Max humidity", "${f0(limits.maxHumidityPct)} %", limits.enabled, { onHumidity(-5f) }, { onHumidity(+5f) })
        OutlinedButton(
            onClick = onTestChirp,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = SafeViewColors.Text),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("TEST CHIRP", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun Stepper(label: String, value: String, enabled: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = SafeViewColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        StepButton("−", enabled, onMinus)
        Text(
            value, color = if (enabled) SafeViewColors.Text else SafeViewColors.TextMuted,
            fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
            maxLines = 1, modifier = Modifier.width(110.dp)
        )
        StepButton("+", enabled, onPlus)
    }
}

@Composable
private fun StepButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SafeViewColors.PanelRaised, contentColor = SafeViewColors.Text),
        modifier = Modifier.size(52.dp)                       // glove-sized
    ) { Text(text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
}

private fun f1(v: Float?) = v?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "—"
private fun f0(v: Float?) = v?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "—"
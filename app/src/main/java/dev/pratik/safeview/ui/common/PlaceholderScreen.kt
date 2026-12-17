package dev.pratik.safeview.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pratik.safeview.ui.theme.SafeViewColors

@Composable
fun PlaceholderScreen(title: String, note: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(SafeViewColors.Background).safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = SafeViewColors.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(note, color = SafeViewColors.TextMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.height(56.dp)) { Text("BACK") }
    }
}
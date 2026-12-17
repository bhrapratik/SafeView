package dev.pratik.safeview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.pratik.safeview.ui.SafeViewApp
import dev.pratik.safeview.ui.theme.SafeViewTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SafeViewTheme{
                SafeViewApp()
            }
        }
    }
}
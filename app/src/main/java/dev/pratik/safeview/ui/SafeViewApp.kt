package dev.pratik.safeview.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.pratik.safeview.ui.camera.CameraScreen
import dev.pratik.safeview.ui.common.LockLandscape
import dev.pratik.safeview.ui.common.PlaceholderScreen
import dev.pratik.safeview.ui.connect.ConnectScreen
import dev.pratik.safeview.ui.home.HomeScreen
import dev.pratik.safeview.ui.home.HomeViewModel
import dev.pratik.safeview.ui.navigation.*
import dev.pratik.safeview.ui.permission.BlePermissionGate
import dev.pratik.safeview.ui.permission.CameraPermissionGate

@Composable
fun SafeViewApp() {
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = HomeRoute) {

        composable<HomeRoute> {
            val vm: HomeViewModel = hiltViewModel()
            val connection by vm.connection.collectAsStateWithLifecycle()
            val readings by vm.readings.collectAsStateWithLifecycle()
            HomeScreen(
                connection = connection,
                readings = readings,
                onStartMachine = { nav.navigate(MachineRoute) },
                onOpenRoom = { nav.navigate(RoomRoute) },
                onOpenSensor = { nav.navigate(ConnectRoute) }
            )
        }

        composable<MachineRoute> {
            LockLandscape()
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (isLandscape) {
                CameraPermissionGate { CameraScreen() }
            } else {
                Box(Modifier.fillMaxSize().background(Color.Black))   // brief black screen while rotating
            }
        }

        composable<RoomRoute> {
            PlaceholderScreen(
                "Room climate",
                "Built after the BLE steps",
                onBack = { nav.popBackStack() })
        }

        composable<ConnectRoute> {
            BlePermissionGate(onBack = { nav.popBackStack() }) {
                ConnectScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
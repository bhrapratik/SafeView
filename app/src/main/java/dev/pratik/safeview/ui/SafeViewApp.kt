package dev.pratik.safeview.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.pratik.safeview.ui.camera.CameraScreen
import dev.pratik.safeview.ui.common.LockLandscape
import dev.pratik.safeview.ui.common.PlaceholderScreen
import dev.pratik.safeview.ui.connect.ConnectScreen
import dev.pratik.safeview.ui.home.HomeScreen
import dev.pratik.safeview.ui.navigation.*
import dev.pratik.safeview.ui.permission.BlePermissionGate
import dev.pratik.safeview.ui.permission.CameraPermissionGate

@Composable
fun SafeViewApp() {
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = HomeRoute) {

        composable<HomeRoute> {
            HomeScreen(
                onStartMachine = { nav.navigate(MachineRoute) },
                onOpenRoom = { nav.navigate(RoomRoute) },
                onOpenSensor = { nav.navigate(ConnectRoute) }
            )
        }

        composable<MachineRoute> {
            LockLandscape()
            CameraPermissionGate { CameraScreen() }
        }

        composable<RoomRoute> {
            PlaceholderScreen("Room climate", "Built after the BLE steps", onBack = { nav.popBackStack() })
        }

        composable<ConnectRoute> {
            BlePermissionGate(onBack = {nav.popBackStack()}) {
                ConnectScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
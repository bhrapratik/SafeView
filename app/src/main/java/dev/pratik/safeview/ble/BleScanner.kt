package dev.pratik.safeview.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Finds SafeView sensors. Permissions are checked by BlePermissionGate before this runs. */
@SuppressLint("MissingPermission")
@Singleton                                            // one scanner for the whole app
class BleScanner @Inject constructor(                 // Hilt knows how to build it
    bluetoothManager: BluetoothManager                // ← provided by BleModule
) {
    private val adapter = bluetoothManager.adapter
    /**
     * Emits the list of sensors found so far, strongest signal first.
     * Scanning runs while the Flow is collected and stops when the collector cancels.
     */

    fun scan(): Flow<List<ScannedDevice>> = callbackFlow {

        val scanner = adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner == null) {
            close(IllegalStateException("Bluetooth is off"))
            return@callbackFlow
        }
        val found = linkedMapOf<String, ScannedDevice>()   // address → device (no duplicates)

        val callback = object : ScanCallback() {

            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.scanRecord?.deviceName ?: "Unknown"
                found[result.device.address] =
                    ScannedDevice(result.device.address, name, result.rssi)
                trySend(found.values.sortedByDescending { it.rssi })
            }

            override fun onScanFailed(errorCode: Int) {
                super.onScanFailed(errorCode)
            }

        }

        // Only devices that advertise OUR service
        val filters = listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid(SafeViewGatt.SERVICE)).build()
        )
        // LOW_LATENCY = find it fast (fine for a short, user-started scan)
        val settings =
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        scanner.startScan(filters, settings, callback)

        awaitClose { scanner.stopScan(callback) }   // ALWAYS stops, however the Flow ends


    }


}
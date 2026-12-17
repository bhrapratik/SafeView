package dev.pratik.safeview.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Hilt can't inject a MAC address we only know after scanning → inject this factory instead. */
@Singleton
class BleConnectionFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bluetoothManager: BluetoothManager
) {
    @SuppressLint("MissingPermission")
    fun create(address: String): BleConnection =
        BleConnection(context, bluetoothManager.adapter.getRemoteDevice(address))
}
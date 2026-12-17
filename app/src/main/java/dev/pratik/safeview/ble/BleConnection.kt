package dev.pratik.safeview.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/**
 * One GATT connection to one sensor. Create a NEW instance for every connect attempt.
 * 6d: connect + discover services. 6e adds reads, writes and notifications.
 */
@SuppressLint("MissingPermission")
class BleConnection(
    private val context: Context,
    private val device: BluetoothDevice
) {
    private var gatt: BluetoothGatt? = null

    /** Completed once: true = connected AND our service found. */
    private val ready = CompletableDeferred<Boolean>()

    /** Completed when the link drops, with the GATT status code. */
    private val disconnected = CompletableDeferred<Int>()

    private val callback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            Log.d(TAG, "connection state=$newState status=$status")
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                g.discoverServices()                       // step 2: ask what the device offers
            } else {
                ready.complete(false)                      // no-op if already completed
                disconnected.complete(status)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val ourService = g.getService(SafeViewGatt.SERVICE)
            Log.d(TAG, "services discovered status=$status, SafeView service found=${ourService != null}")
            ready.complete(status == BluetoothGatt.GATT_SUCCESS && ourService != null)
        }
    }

    /** Connects and discovers services. Returns true when ready to use. */
    suspend fun connect(timeoutMs: Long = 15_000): Boolean {
        // autoConnect = false → connect now (fast). TRANSPORT_LE → force Bluetooth Low Energy.
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        return withTimeoutOrNull(timeoutMs.milliseconds) { ready.await() } ?: false
    }

    /** UUIDs of all characteristics in our service (for display/debug). */
    fun characteristicUuids(): List<UUID> =
        gatt?.getService(SafeViewGatt.SERVICE)?.characteristics?.map { it.uuid }.orEmpty()

    /** Suspends until the link drops. Returns the status code (8 = timeout, 19 = device closed, …). */
    suspend fun awaitDisconnect(): Int = disconnected.await()

    /** ALWAYS call when done — an unclosed GATT leaks a client slot (→ status 133 later). */
    fun close() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        ready.complete(false)
        disconnected.complete(-1)
    }

    private companion object { const val TAG = "BleConnection" }
}
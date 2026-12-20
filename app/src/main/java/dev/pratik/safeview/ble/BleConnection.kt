package dev.pratik.safeview.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * One GATT connection to one sensor. Create a NEW instance for every connect attempt.
 * Android allows only ONE GATT operation in flight → every read/write goes through [runOp].
 */
@SuppressLint("MissingPermission")
class BleConnection(
    private val context: Context,
    private val device: BluetoothDevice
) {
    private var gatt: BluetoothGatt? = null
    private val ready = CompletableDeferred<Boolean>()
    private val disconnected = CompletableDeferred<Int>()

    // ---------- the operation queue ----------
    private val opLock = Mutex()                                   // one operation at a time
    @Volatile private var pending: CompletableDeferred<ByteArray?>? = null   // the op waiting for its callback

    // ---------- notifications ----------
    private val _notifications = MutableSharedFlow<Pair<UUID, ByteArray>>(extraBufferCapacity = 64)
    val notifications: SharedFlow<Pair<UUID, ByteArray>> = _notifications.asSharedFlow()

    private val callback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            Log.d(TAG, "connection state=$newState status=$status")
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                g.discoverServices()
            } else {
                ready.complete(false)
                pending?.complete(null)            // unblock any op that was waiting
                disconnected.complete(status)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            ready.complete(status == BluetoothGatt.GATT_SUCCESS && g.getService(SafeViewGatt.SERVICE) != null)
        }

        // --- notifications: Android 13+ (value is passed in) ---
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            _notifications.tryEmit(c.uuid to value)
        }

        // --- notifications: Android 12 and lower (value read from the characteristic) ---
        @Deprecated("Deprecated in API 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) c.value?.let { _notifications.tryEmit(c.uuid to it.copyOf()) }
        }

        // --- read finished: Android 13+ ---
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            pending?.complete(if (status == BluetoothGatt.GATT_SUCCESS) value else null)
        }

        // --- read finished: Android 12 and lower ---
        @Deprecated("Deprecated in API 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < 33) pending?.complete(if (status == BluetoothGatt.GATT_SUCCESS) c.value else null)
        }

        // --- write finished ---
        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            pending?.complete(if (status == BluetoothGatt.GATT_SUCCESS) ByteArray(0) else null)
        }

        // --- descriptor (CCCD) write finished = subscribe done ---
        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            pending?.complete(if (status == BluetoothGatt.GATT_SUCCESS) ByteArray(0) else null)
        }

        override fun onReadRemoteRssi(g: BluetoothGatt, rssi: Int, status: Int) {
            // rssi fits in a signed byte (-127..20) → reuse the ByteArray queue
            pending?.complete(if (status == BluetoothGatt.GATT_SUCCESS) byteArrayOf(rssi.toByte()) else null)
        }
    }

    // ---------- public API ----------

    suspend fun connect(timeoutMs: Long = 15_000): Boolean {
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        return withTimeoutOrNull(timeoutMs) { ready.await() } ?: false
    }

    /** Signal strength in dBm. Goes through the queue like any other GATT operation. */
    suspend fun readRssi(): Int? = runOp { g -> g.readRemoteRssi() }?.firstOrNull()?.toInt()

    fun characteristicUuids(): List<UUID> =
        gatt?.getService(SafeViewGatt.SERVICE)?.characteristics?.map { it.uuid }.orEmpty()

    suspend fun awaitDisconnect(): Int = disconnected.await()

    /** Subscribe: local flag + write 01 00 to the CCCD (0x2902) so the device starts sending. */
    suspend fun enableNotifications(uuid: UUID): Boolean = runOp { g ->
        val c = g.characteristic(uuid) ?: return@runOp false
        val cccd = c.getDescriptor(SafeViewGatt.CCCD) ?: return@runOp false
        g.setCharacteristicNotification(c, true) &&                                // 1. phone side
                g.writeDescriptorCompat(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)  // 2. device side
    } != null

    /** Read a characteristic once. null = failed. */
    suspend fun read(uuid: UUID): ByteArray? = runOp { g ->
        g.characteristic(uuid)?.let { g.readCharacteristic(it) } ?: false
    }

    /** Write a characteristic. withResponse = wait for the device to confirm. */
    suspend fun write(uuid: UUID, value: ByteArray, withResponse: Boolean = true): Boolean =
        runOp(timeoutMs = 2_000) { g ->
            val type = if (withResponse) BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            g.characteristic(uuid)?.let { g.writeCharacteristicCompat(it, value, type) } ?: false
        } != null

    fun close() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        ready.complete(false)
        pending?.complete(null)
        disconnected.complete(-1)
    }

    // ---------- the queue ----------

    /**
     * Runs ONE GATT operation and waits for its callback.
     * [start] begins the operation and returns false if Android refused to start it.
     * Returns the callback's result, or null on refusal / failure / timeout.
     */
    private suspend fun runOp(timeoutMs: Long = 5_000, start: (BluetoothGatt) -> Boolean): ByteArray? =
        opLock.withLock {                                  // ← the queue: others wait here
            val g = gatt ?: return null
            val result = CompletableDeferred<ByteArray?>()
            pending = result
            if (!start(g)) {                               // Android said "busy" / invalid
                pending = null
                return null
            }
            withTimeoutOrNull(timeoutMs) { result.await() }   // wait for the matching callback
                .also { pending = null }
        }

    // ---------- helpers ----------

    private fun BluetoothGatt.characteristic(uuid: UUID): BluetoothGattCharacteristic? =
        getService(SafeViewGatt.SERVICE)?.getCharacteristic(uuid)

    @Suppress("DEPRECATION")
    private fun BluetoothGatt.writeDescriptorCompat(d: BluetoothGattDescriptor, value: ByteArray): Boolean =
        if (Build.VERSION.SDK_INT >= 33) writeDescriptor(d, value) == BluetoothStatusCodes.SUCCESS
        else { d.value = value; writeDescriptor(d) }

    @Suppress("DEPRECATION")
    private fun BluetoothGatt.writeCharacteristicCompat(c: BluetoothGattCharacteristic, value: ByteArray, type: Int): Boolean =
        if (Build.VERSION.SDK_INT >= 33) writeCharacteristic(c, value, type) == BluetoothStatusCodes.SUCCESS
        else { c.writeType = type; c.value = value; writeCharacteristic(c) }

    private companion object { const val TAG = "BleConnection" }
}
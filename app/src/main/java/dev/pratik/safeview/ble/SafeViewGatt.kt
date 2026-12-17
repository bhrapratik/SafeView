package dev.pratik.safeview.ble

import java.util.UUID

/**
 * The BLE contract in Kotlin. Mirrors docs/ble-contract.md — change both together.
 * Pure Kotlin (no Android classes) → fully unit-testable on the JVM.
 */
object SafeViewGatt {

    // All our UUIDs share one base; only the first block changes (5afe0001, 5afe0002, ...)
    private fun uuid(n: Int): UUID =
        UUID.fromString("5afe%04x-8f2a-4c3e-9b1d-6a2e0c7d1f10".format(n))

    val SERVICE: UUID = uuid(1)
    val TEMPERATURE: UUID = uuid(2)
    val HUMIDITY: UUID = uuid(3)
    val DISTANCE: UUID = uuid(4)
    val MOTION: UUID = uuid(5)
    val BUZZER: UUID = uuid(6)
    val FIRMWARE: UUID = uuid(7)

    /** Standard Bluetooth descriptor that turns notifications on/off (used in 6e). */
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    /** The four characteristics the app subscribes to. */
    val NOTIFY: List<UUID> = listOf(TEMPERATURE, HUMIDITY, DISTANCE, MOTION)

    const val NO_TARGET = 0xFFFF

    /** Two bytes, little-endian, unsigned: [0x5D, 0x09] → 0x095D = 2397 */
    internal fun u16(bytes: ByteArray): Int {
        require(bytes.size >= 2) { "Expected 2 bytes, got ${bytes.size}" }
        return (bytes[0].toInt() and 0xFF) or ((bytes[1].toInt() and 0xFF) shl 8)
    }

    /** int16, 0.01 °C. Signed, so sub-zero temperatures work. */
    fun temperatureC(bytes: ByteArray): Float = u16(bytes).toShort() / 100f

    /** uint16, 0.01 %RH. */
    fun humidityPct(bytes: ByteArray): Float = u16(bytes) / 100f

    /** uint16, mm. null = nothing in range (0xFFFF). */
    fun distanceMm(bytes: ByteArray): Int? = u16(bytes).takeIf { it != NO_TARGET }

    /** uint8: 0 = still, 1 = moving. */
    fun moving(bytes: ByteArray): Boolean = bytes.isNotEmpty() && bytes[0].toInt() != 0

    /** UTF-8 text, e.g. "1.0.1". */
    fun firmware(bytes: ByteArray): String = bytes.decodeToString().trim()

    /** Human-readable name for a UUID (debug/UI). */
    fun nameOf(uuid: UUID): String = when (uuid) {
        TEMPERATURE -> "Temperature"
        HUMIDITY -> "Humidity"
        DISTANCE -> "Distance"
        MOTION -> "Motion"
        BUZZER -> "Buzzer"
        FIRMWARE -> "Firmware"
        else -> uuid.toString()
    }
}

/** Commands for the Buzzer characteristic (one byte each). */
enum class BuzzerCommand(val code: Byte) {
    OFF(0), BEEP(1), ALARM(2), CHIRP(3);

    fun toBytes(): ByteArray = byteArrayOf(code)
}
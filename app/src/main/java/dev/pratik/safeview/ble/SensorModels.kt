package dev.pratik.safeview.ble

/** One sensor found while scanning. */
data class ScannedDevice(
    val address: String,   // MAC, used to connect
    val name: String,
    val rssi: Int          // Signal strength in dBm: −40 = very close, −70 = OK, −90 = far/weak
)

/** Latest values from the sensor. null = not received yet (or nothing in range for distance). */
data class SensorReadings(
    val temperatureC: Float? = null,
    val humidityPct: Float? = null,
    val distanceMm: Int? = null,
    val moving: Boolean = false,
    val firmware: String? = null
)
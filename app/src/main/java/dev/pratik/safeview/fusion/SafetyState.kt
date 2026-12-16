package dev.pratik.safeview.fusion

import dev.pratik.safeview.detection.DetectionFrame

/** Single source of truth for the UI. Step 7 adds BLE sensor data (distance, moving, temperature). */
data class SafetyState(
    val zone: Zone,
    val objects: List<ClassifiedObject>,
    val frame: DetectionFrame
) {
    companion object {
        val Idle = SafetyState(Zone.GREEN, emptyList(), DetectionFrame.Empty)
    }
}
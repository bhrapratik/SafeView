package dev.pratik.safeview.fusion

import dev.pratik.safeview.detection.DetectionFrame

data class SafetyState(
    val zone: Zone,                                // final, stabilized
    val objects: List<ClassifiedObject>,           // camera boxes
    val frame: DetectionFrame,
    val triggers: Set<Trigger> = emptySet(),
    val sensorOnline: Boolean = false,
    val distanceMm: Int? = null,
    val machineMoving: Boolean = true
) {
    /** Alarm only when it matters: RED while the machine moves. */
    val alarm: Boolean get() = zone == Zone.RED && machineMoving

    companion object {
        val Idle = SafetyState(Zone.GREEN, emptyList(), DetectionFrame.Empty)
    }
}
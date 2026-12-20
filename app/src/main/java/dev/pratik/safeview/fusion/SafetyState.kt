package dev.pratik.safeview.fusion

import dev.pratik.safeview.detection.DetectionFrame

data class SafetyState(
    val zone: Zone,
    val objects: List<ClassifiedObject>,
    val frame: DetectionFrame,
    val triggers: Set<Trigger> = emptySet(),
    val sensorOnline: Boolean = false,
    val distanceMm: Int? = null,
    val machineMoving: Boolean = true,
    val temperatureC: Float? = null          // NEW: for the rail's CAB tile
) {
    val alarm: Boolean get() = zone == Zone.RED && machineMoving
    companion object { val Idle = SafetyState(Zone.GREEN, emptyList(), DetectionFrame.Empty) }
}
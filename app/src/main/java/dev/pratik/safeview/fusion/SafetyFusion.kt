package dev.pratik.safeview.fusion

/** Which source raised the zone. */
enum class Trigger { CAMERA, DISTANCE }

/** What the BLE sensor tells us right now. */
data class SensorSnapshot(
    val online: Boolean,
    val distanceMm: Int?,      // null = nothing in range
    val moving: Boolean
)

data class FusionConfig(
    val distanceRedMm: Int = 500,
    val distanceYellowMm: Int = 1_200
)

data class FusedResult(
    val zone: Zone,                 // before stabilizing
    val triggers: Set<Trigger>,
    val machineMoving: Boolean
)

class SafetyFusion(private val config: FusionConfig = FusionConfig()) {

    fun distanceZone(mm: Int?): Zone = when {
        mm == null -> Zone.GREEN
        mm < config.distanceRedMm -> Zone.RED
        mm < config.distanceYellowMm -> Zone.YELLOW
        else -> Zone.GREEN
    }

    fun fuse(camera: ZoneResult, sensor: SensorSnapshot): FusedResult {
        // Offline sensor adds nothing to the zone…
        val distance = if (sensor.online) distanceZone(sensor.distanceMm) else Zone.GREEN

        // …worst source wins
        val zone = maxOf(camera.zone, distance)

        val triggers = buildSet {
            if (zone != Zone.GREEN && camera.zone == zone) add(Trigger.CAMERA)
            if (zone != Zone.GREEN && distance == zone) add(Trigger.DISTANCE)
        }

        // Fail-safe: unknown motion (sensor offline) = assume moving
        val moving = if (sensor.online) sensor.moving else true

        return FusedResult(zone, triggers, moving)
    }
}
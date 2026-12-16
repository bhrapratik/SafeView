package dev.pratik.safeview.fusion

import dev.pratik.safeview.detection.BoundingBox
import dev.pratik.safeview.detection.Detection
import dev.pratik.safeview.detection.DetectionFrame

enum class Zone { GREEN, YELLOW, RED }   // declaration order = severity (enums are Comparable)

data class ZoneConfig(
    val yellowHeightRatio: Float = 0.25f,
    val redHeightRatio: Float = 0.45f,
    val corridorWidthRatio: Float = 0.5f,          // centre band = machine's path
    val minConfidence: Float = 0.5f,
    val relevantLabels: Set<String> = setOf("person", "car", "truck", "bus", "motorcycle", "bicycle")
)

data class ClassifiedObject(val detection: Detection, val zone: Zone)
data class ZoneResult(val zone: Zone, val objects: List<ClassifiedObject>)

class ZoneClassifier(private val config: ZoneConfig = ZoneConfig()) {

    fun classify(frame: DetectionFrame): ZoneResult {
        if (frame.imageWidth == 0 || frame.imageHeight == 0) return ZoneResult(Zone.GREEN, emptyList())
        val objects = frame.objects
            .filter { it.label in config.relevantLabels && (it.confidence ?: 0f) >= config.minConfidence }
            .map { ClassifiedObject(it, zoneFor(it.box, frame.imageWidth, frame.imageHeight)) }
        return ZoneResult(objects.maxOfOrNull { it.zone } ?: Zone.GREEN, objects)
    }

    internal fun zoneFor(box: BoundingBox, imageWidth: Int, imageHeight: Int): Zone {
        val heightRatio = box.height.toFloat() / imageHeight
        val byProximity = when {
            heightRatio >= config.redHeightRatio -> Zone.RED
            heightRatio >= config.yellowHeightRatio -> Zone.YELLOW
            else -> Zone.GREEN
        }
        val centreX = (box.left + box.right) / 2f / imageWidth
        val half = config.corridorWidthRatio / 2f
        val inCorridor = centreX in (0.5f - half)..(0.5f + half)

        return if (inCorridor || byProximity == Zone.GREEN) byProximity
        else Zone.entries[byProximity.ordinal - 1]      // outside the path → one level lower
    }
}

/**
 * Escalates instantly; de-escalates only after [holdMs] of continuously lower readings.
 * Safety-first: never late to warn, and no flicker when a box jitters at a threshold.
 */
class ZoneStabilizer(private val holdMs: Long = 1_000) {
    private var current = Zone.GREEN
    private var lowerSinceMs: Long? = null

    fun update(raw: Zone, nowMs: Long): Zone {
        if (raw >= current) {
            current = raw
            lowerSinceMs = null
        } else {
            val since = lowerSinceMs ?: nowMs.also { lowerSinceMs = it }
            if (nowMs - since >= holdMs) {
                current = raw
                lowerSinceMs = null
            }
        }
        return current
    }
}
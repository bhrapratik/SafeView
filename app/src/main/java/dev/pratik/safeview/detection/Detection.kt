package dev.pratik.safeview.detection

/** Pure Kotlin (no android.graphics), so fusion/zone logic is JVM-unit-testable. Upright image pixels. */
data class BoundingBox(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

data class Detection(
    val box: BoundingBox,
    val label: String?,      // COCO class: "person", "truck", ...
    val confidence: Float?
)

data class DetectionFrame(
    val objects: List<Detection>,
    val imageWidth: Int,     // upright
    val imageHeight: Int,
    val latencyMs: Long,      // frame captured → result ready
    val timestampMs: Long        // NEW: frame capture time (uptimeMillis)
) {
    companion object {
        val Empty = DetectionFrame(emptyList(), 0, 0, 0,0)
    }
}
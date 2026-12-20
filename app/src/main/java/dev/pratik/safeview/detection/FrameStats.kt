package dev.pratik.safeview.detection

import kotlin.math.roundToInt

data class PerfSnapshot(val fps: Int = 0, val avgLatencyMs: Int = 0)

/** Rolling FPS over [windowMs] + smoothed latency (EMA). Thread-safe (results can arrive on 2 threads while swapping). */
class FrameStats(private val windowMs: Long = 1_000, private val alpha: Float = 0.1f) {

    private val times = ArrayDeque<Long>()
    private var avgLatency = -1f

    @Synchronized
    fun onFrame(nowMs: Long, latencyMs: Long): PerfSnapshot {
        times.addLast(nowMs)
        while (times.isNotEmpty() && nowMs - times.first() >= windowMs) times.removeFirst()

        avgLatency = if (avgLatency < 0) latencyMs.toFloat()
        else avgLatency + alpha * (latencyMs - avgLatency)

        return PerfSnapshot(fps = times.size, avgLatencyMs = avgLatency.roundToInt())
    }

    @Synchronized
    fun reset() {
        times.clear()
        avgLatency = -1f
    }
}
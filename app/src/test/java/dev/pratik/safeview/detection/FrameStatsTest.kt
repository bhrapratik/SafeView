package dev.pratik.safeview.detection

import org.junit.Assert.assertEquals
import org.junit.Test

class FrameStatsTest {

    @Test fun `10 frames 100 ms apart is 10 fps`() {
        val stats = FrameStats()
        var last = PerfSnapshot()
        repeat(10) { i -> last = stats.onFrame(nowMs = i * 100L, latencyMs = 40) }
        assertEquals(10, last.fps)
    }

    @Test fun `old frames drop out of the 1 s window`() {
        val stats = FrameStats()
        repeat(10) { i -> stats.onFrame(i * 100L, 40) }
        val later = stats.onFrame(nowMs = 2_000, latencyMs = 40)    // all earlier frames > 1 s old
        assertEquals(1, later.fps)
    }

    @Test fun `constant latency averages to itself`() {
        val stats = FrameStats()
        var last = PerfSnapshot()
        repeat(20) { i -> last = stats.onFrame(i * 50L, 35) }
        assertEquals(35, last.avgLatencyMs)
    }

    @Test fun `one slow frame only nudges the average`() {
        val stats = FrameStats()
        repeat(20) { i -> stats.onFrame(i * 50L, 30) }
        val spike = stats.onFrame(1_000, 300)                       // EMA: 30 + 0.1 × 270 = 57
        assertEquals(57, spike.avgLatencyMs)
    }
}
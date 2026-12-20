package dev.pratik.safeview.room

import dev.pratik.safeview.ui.room.paddedRange
import org.junit.Assert.*
import org.junit.Test

class ClimateBucketsTest {
    private val min = 60_000L

    @Test fun `samples in the same minute are averaged`() {
        val b = ClimateBuckets()
        b.add(10 * min + 1_000, 24f, 40f)
        b.add(10 * min + 31_000, 26f, 50f)
        val p = b.points().single()
        assertEquals(25f, p.tempC!!, 0.001f)
        assertEquals(45f, p.humidityPct!!, 0.001f)
        assertEquals(10 * min, p.startMs)
    }

    @Test fun `next minute starts a new bucket`() {
        val b = ClimateBuckets()
        b.add(10 * min, 24f, 40f)
        b.add(11 * min, 25f, 41f)
        assertEquals(2, b.points().size)
    }

    @Test fun `old buckets are trimmed`() {
        val b = ClimateBuckets(windowMs = 5 * min)
        b.add(0, 20f, 40f)
        b.add(10 * min, 21f, 41f)
        assertEquals(listOf(10 * min), b.points().map { it.startMs })
    }

    @Test fun `all-null sample is ignored`() {
        val b = ClimateBuckets()
        assertFalse(b.add(min, null, null))
        assertTrue(b.points().isEmpty())
    }

    @Test fun `temperature only keeps humidity null`() {
        val b = ClimateBuckets()
        b.add(min, 22f, null)
        assertNull(b.points().single().humidityPct)
    }

    @Test fun `flat values get a minimum span`() {
        val (lo, hi) = paddedRange(listOf(22f, 22f), ClimateMetric.TEMPERATURE)
        assertTrue(hi - lo >= 1f)
    }
}
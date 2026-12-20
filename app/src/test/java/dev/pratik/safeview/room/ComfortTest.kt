package dev.pratik.safeview.room

import org.junit.Assert.assertEquals
import org.junit.Test

class ComfortTest {
    @Test fun `22 C and 45 percent is good`() =
        assertEquals(ComfortLevel.GOOD, assessComfort(22f, 45f).level)

    @Test fun `warm is fair`() {
        val c = assessComfort(25f, 45f)
        assertEquals(TempBand.WARM, c.temp); assertEquals(ComfortLevel.FAIR, c.level)
    }

    @Test fun `hot beats good humidity - poor`() =
        assertEquals(ComfortLevel.POOR, assessComfort(27f, 45f).level)

    @Test fun `dry air alone is fair`() {
        val c = assessComfort(22f, 25f)
        assertEquals(HumidityBand.DRY, c.humidity); assertEquals(ComfortLevel.FAIR, c.level)
    }

    @Test fun `no data is unknown`() =
        assertEquals(ComfortLevel.UNKNOWN, assessComfort(null, null).level)

    @Test fun `boundaries - 24 is still comfort, 24_1 is warm`() {
        assertEquals(TempBand.COMFORT, assessComfort(24f, null).temp)
        assertEquals(TempBand.WARM, assessComfort(24.1f, null).temp)
    }
}
package dev.pratik.safeview.alerts

import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.fusion.SafetyState
import dev.pratik.safeview.fusion.Zone
import org.junit.Assert.assertEquals
import org.junit.Test

class AlertLevelTest {
    private fun state(zone: Zone, moving: Boolean) =
        SafetyState(zone, emptyList(), DetectionFrame.Empty, machineMoving = moving)

    @Test fun `red while moving is ALARM`() = assertEquals(AlertLevel.ALARM, alertLevel(state(Zone.RED, true)))
    @Test fun `yellow while moving is WARNING`() = assertEquals(AlertLevel.WARNING, alertLevel(state(Zone.YELLOW, true)))
    @Test fun `green is NONE`() = assertEquals(AlertLevel.NONE, alertLevel(state(Zone.GREEN, true)))
    @Test fun `parked is never loud`() = assertEquals(AlertLevel.NONE, alertLevel(state(Zone.RED, false)))
}
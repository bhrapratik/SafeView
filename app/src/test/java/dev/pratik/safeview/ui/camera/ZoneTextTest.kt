package dev.pratik.safeview.ui.camera

import dev.pratik.safeview.detection.BoundingBox
import dev.pratik.safeview.detection.Detection
import dev.pratik.safeview.detection.DetectionFrame
import dev.pratik.safeview.fusion.*
import org.junit.Assert.*
import org.junit.Test

class ZoneTextTest {
    private fun state(zone: Zone, moving: Boolean = true, objects: List<ClassifiedObject> = emptyList(),
                      triggers: Set<Trigger> = emptySet(), distanceMm: Int? = null) =
        SafetyState(zone, objects, DetectionFrame.Empty, triggers, true, distanceMm, moving)

    private val person = ClassifiedObject(Detection(BoundingBox(0, 0, 100, 300), "person", 0.9f), Zone.RED)

    @Test fun `green is CLEAR with no detail`() {
        assertEquals("CLEAR", zoneStatus(state(Zone.GREEN)))
    }

    @Test fun `red moving with camera person`() =
        assertEquals("STOP · Person", zoneStatus(state(Zone.RED, objects = listOf(person), triggers = setOf(Trigger.CAMERA))))

    @Test fun `red parked says DANGER not STOP`() =
        assertEquals("DANGER", zoneHeadline(state(Zone.RED, moving = false)))

    @Test fun `ToF only shows Object and distance`() {
        val text = zoneStatus(state(Zone.RED, triggers = setOf(Trigger.DISTANCE), distanceMm = 400))
        assertTrue(text.startsWith("STOP · Object · 0"))          // "0.4 m" or "0,4 m" by locale
    }
}
package dev.pratik.safeview.fusion

import dev.pratik.safeview.detection.DetectionFrame
import org.junit.Assert.*
import org.junit.Test

class SafetyFusionTest {

    private val fusion = SafetyFusion()
    private fun camera(zone: Zone) = ZoneResult(zone, emptyList())
    private fun sensor(mm: Int?, moving: Boolean = true, online: Boolean = true) = SensorSnapshot(online, mm, moving)

    @Test fun `close object on ToF makes RED even if camera sees nothing`() {
        val r = fusion.fuse(camera(Zone.GREEN), sensor(300))
        assertEquals(Zone.RED, r.zone)
        assertEquals(setOf(Trigger.DISTANCE), r.triggers)
    }

    @Test fun `camera RED with nothing on ToF stays RED`() {
        val r = fusion.fuse(camera(Zone.RED), sensor(null))
        assertEquals(Zone.RED, r.zone)
        assertEquals(setOf(Trigger.CAMERA), r.triggers)
    }

    @Test fun `both agree - both triggers`() =
        assertEquals(setOf(Trigger.CAMERA, Trigger.DISTANCE), fusion.fuse(camera(Zone.RED), sensor(200)).triggers)

    @Test fun `medium distance is YELLOW`() =
        assertEquals(Zone.YELLOW, fusion.fuse(camera(Zone.GREEN), sensor(800)).zone)

    @Test fun `far or nothing in range adds nothing`() {
        assertEquals(Zone.GREEN, fusion.fuse(camera(Zone.GREEN), sensor(1_250)).zone)
        assertTrue(fusion.fuse(camera(Zone.GREEN), sensor(null)).triggers.isEmpty())
    }

    @Test fun `offline sensor - distance ignored and motion assumed`() {
        val r = fusion.fuse(camera(Zone.GREEN), sensor(100, moving = false, online = false))
        assertEquals(Zone.GREEN, r.zone)          // stale 100 mm must not count
        assertTrue(r.machineMoving)               // fail-safe
    }

    @Test fun `alarm only when RED and moving`() {
        val base = SafetyState(Zone.RED, emptyList(), DetectionFrame.Empty)
        assertTrue(base.copy(machineMoving = true).alarm)
        assertFalse(base.copy(machineMoving = false).alarm)
        assertFalse(base.copy(zone = Zone.YELLOW).alarm)
    }
}
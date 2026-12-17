package dev.pratik.safeview.ble

import org.junit.Assert.*
import org.junit.Test

class SafeViewGattTest {

    /** Helper: write bytes as ints, e.g. bytes(0x5D, 0x09) */
    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    // --- UUIDs match the contract ---
    @Test fun `service uuid matches the firmware`() =
        assertEquals("5afe0001-8f2a-4c3e-9b1d-6a2e0c7d1f10", SafeViewGatt.SERVICE.toString())

    @Test fun `buzzer uuid matches the firmware`() =
        assertEquals("5afe0006-8f2a-4c3e-9b1d-6a2e0c7d1f10", SafeViewGatt.BUZZER.toString())

    // --- little-endian ---
    @Test fun `little endian - low byte first`() =
        assertEquals(0x095D, SafeViewGatt.u16(bytes(0x5D, 0x09)))

    @Test fun `bytes above 0x7F are not negative`() =
        assertEquals(0xFFFF, SafeViewGatt.u16(bytes(0xFF, 0xFF)))

    // --- temperature ---
    @Test fun `temperature from your nRF Connect screenshot`() =
        assertEquals(23.97f, SafeViewGatt.temperatureC(bytes(0x5D, 0x09)), 0.001f)

    @Test fun `negative temperature works`() =
        assertEquals(-5.00f, SafeViewGatt.temperatureC(bytes(0x0C, 0xFE)), 0.001f)   // -500 = 0xFE0C

    // --- humidity ---
    @Test fun `humidity is unsigned`() =
        assertEquals(31.64f, SafeViewGatt.humidityPct(bytes(0x5C, 0x0C)), 0.001f)

    // --- distance ---
    @Test fun `distance in mm`() =
        assertEquals(1200, SafeViewGatt.distanceMm(bytes(0xB0, 0x04)))

    @Test fun `distance FFFF means nothing in range`() =
        assertNull(SafeViewGatt.distanceMm(bytes(0xFF, 0xFF)))

    // --- motion, firmware, buzzer ---
    @Test fun `motion flag`() {
        assertTrue(SafeViewGatt.moving(bytes(1)))
        assertFalse(SafeViewGatt.moving(bytes(0)))
        assertFalse(SafeViewGatt.moving(ByteArray(0)))
    }

    @Test fun `firmware text`() =
        assertEquals("1.0.1", SafeViewGatt.firmware("1.0.1".toByteArray()))

    @Test fun `buzzer alarm is one byte 0x02`() =
        assertArrayEquals(bytes(0x02), BuzzerCommand.ALARM.toBytes())

    // --- bad data ---
    @Test(expected = IllegalArgumentException::class)
    fun `short packet is rejected`() { SafeViewGatt.temperatureC(bytes(0x5D)) }
}
package dev.pratik.safeview.ui.overlay

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.pratik.safeview.detection.BoundingBox
import org.junit.Assert.assertEquals
import org.junit.Test

class FillCenterMapperTest {

    @Test
    fun `same aspect ratio scales without offset`() {
        val mapper = FillCenterMapper(640, 480, Size(1280f, 960f))   // ×2
        assertEquals(Rect(200f, 100f, 400f, 300f), mapper.map(BoundingBox(100, 50, 200, 150)))
    }

    @Test
    fun `wider view crops top and bottom`() {
        // 4:3 image on a 16:9 view: scale = max(2.5, 1.875) = 2.5 → scaled height 1200, offsetY = -150
        val mapper = FillCenterMapper(640, 480, Size(1600f, 900f))
        assertEquals(Rect(0f, 0f, 1600f, 900f), mapper.map(BoundingBox(0, 60, 640, 420)))
    }
}
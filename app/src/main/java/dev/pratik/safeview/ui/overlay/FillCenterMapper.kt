package dev.pratik.safeview.ui.overlay

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.pratik.safeview.detection.BoundingBox
import kotlin.math.max

/** Maps upright image pixels → view pixels for a centre-cropped ("fill") preview. */
class FillCenterMapper(imageWidth: Int, imageHeight: Int, viewSize: Size) {

    private val scale = max(viewSize.width / imageWidth, viewSize.height / imageHeight)
    private val offsetX = (viewSize.width - imageWidth * scale) / 2f
    private val offsetY = (viewSize.height - imageHeight * scale) / 2f

    fun map(box: BoundingBox): Rect = Rect(
        left = box.left * scale + offsetX,
        top = box.top * scale + offsetY,
        right = box.right * scale + offsetX,
        bottom = box.bottom * scale + offsetY
    )
}
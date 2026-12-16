package dev.pratik.safeview.fusion

import dev.pratik.safeview.detection.BoundingBox
import dev.pratik.safeview.detection.Detection
import dev.pratik.safeview.detection.DetectionFrame
import org.junit.Assert.assertEquals
import org.junit.Test

class ZonesTest {

    private val classifier = ZoneClassifier()
    private fun person(box: BoundingBox, conf: Float = 0.9f) = Detection(box, "person", conf)
    private fun frame(vararg d: Detection) = DetectionFrame(d.toList(), 640, 480, 0, 0)

    @Test fun `small person in centre is green`() =
        assertEquals(Zone.GREEN, classifier.classify(frame(person(BoundingBox(300, 200, 340, 260)))).zone)   // 12.5%

    @Test fun `medium person in centre is yellow`() =
        assertEquals(Zone.YELLOW, classifier.classify(frame(person(BoundingBox(290, 150, 350, 300)))).zone)  // 31%

    @Test fun `large person in centre is red`() =
        assertEquals(Zone.RED, classifier.classify(frame(person(BoundingBox(250, 100, 390, 400)))).zone)     // 62%

    @Test fun `large person at the side is downgraded to yellow`() =
        assertEquals(Zone.YELLOW, classifier.classify(frame(person(BoundingBox(0, 100, 100, 400)))).zone)

    @Test fun `low confidence and irrelevant labels are ignored`() {
        val cup = Detection(BoundingBox(250, 100, 390, 400), "cup", 0.9f)
        val unsure = person(BoundingBox(250, 100, 390, 400), conf = 0.3f)
        assertEquals(Zone.GREEN, classifier.classify(frame(cup, unsure)).zone)
    }

    @Test fun `worst object wins`() {
        val far = person(BoundingBox(300, 200, 340, 260))
        val near = person(BoundingBox(250, 100, 390, 400))
        assertEquals(Zone.RED, classifier.classify(frame(far, near)).zone)
    }

    @Test fun `stabilizer escalates instantly and de-escalates after hold`() {
        val s = ZoneStabilizer(holdMs = 1_000)
        assertEquals(Zone.RED, s.update(Zone.RED, 0))
        assertEquals(Zone.RED, s.update(Zone.GREEN, 100))     // still holding
        assertEquals(Zone.RED, s.update(Zone.GREEN, 900))
        assertEquals(Zone.GREEN, s.update(Zone.GREEN, 1_100)) // 1 s of calm → drop
    }

    @Test fun `stabilizer hold resets if danger returns`() {
        val s = ZoneStabilizer(holdMs = 1_000)
        s.update(Zone.RED, 0)
        s.update(Zone.GREEN, 500)
        s.update(Zone.RED, 800)                               // back → reset
        assertEquals(Zone.RED, s.update(Zone.GREEN, 1_500))   // only 700 ms calm
    }
}
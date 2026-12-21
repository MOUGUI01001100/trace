package com.lahcen.trace

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.math.cos

class ImageMatchTest {
    /** A made-up "photo": soft shapes and stripes, so it has structure like a real picture. */
    private fun scene(w: Int, h: Int, seed: Double, ox: Int = 0, oy: Int = 0, gain: Float = 1f, bias: Float = 0f): FloatArray =
        FloatArray(w * h) { i ->
            val x = (i % w + ox).toDouble(); val y = (i / w + oy).toDouble()
            val v = 128 + 60 * sin(x / (9 + seed) + seed) * cos(y / (13 - seed / 2)) + 40 * sin((x + 2 * y) / (21 + 3 * seed)) +
                (if (((x - 70) * (x - 70) + (y - 60) * (y - 60)) < 600 + 100 * seed) 50.0 else 0.0)
            (v * gain + bias).toFloat().coerceIn(0f, 255f)
        }

    @Test fun samePictureCroppedAndDarkerMatches() {
        val a = ImageMatch.prepareGray(scene(128, 96, 1.0), 128, 96)
        // A crop of it (moved 20/12 px, 100×80) that is darker and less contrasted.
        val b = ImageMatch.prepareGray(scene(100, 80, 1.0, 20, 12, 0.8f, -10f), 100, 80)
        val m = ImageMatch.compare(a, b)
        assertTrue("coarse ${m.coarse} fine ${m.fine}", ImageMatch.same(m))
    }

    @Test fun differentPictureDoesNotMatch() {
        val a = ImageMatch.prepareGray(scene(128, 96, 1.0), 128, 96)
        val b = ImageMatch.prepareGray(scene(128, 96, 4.0), 128, 96)
        val m = ImageMatch.compare(a, b)
        assertFalse("coarse ${m.coarse} fine ${m.fine}", ImageMatch.same(m))
    }
}

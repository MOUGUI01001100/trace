package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScreenshotTrimTest {
    private fun shot(w: Int, h: Int, pic: (Int, Int) -> Int, top: Int, bottom: Int): IntArray =
        IntArray(w * h) { i -> val x = i % w; val y = i / w
            when {
                y < top -> if (x in 40..200 && y in top / 3..top * 2 / 3) 0xFF3C3C3C.toInt() else 0xFF1F1F1F.toInt() // bar with a grey pill
                y >= h - bottom -> 0xFF121212.toInt()
                else -> pic(x, y)
            } }

    // A colourful "photo": smooth colour changes in both directions.
    private val photo = { x: Int, y: Int -> (0xFF shl 24) or (((x * 3) % 256) shl 16) or (((y * 2) % 256) shl 8) or ((x + y) % 256) }

    @Test fun trimsBarsAroundAPicture() {
        val w = 270; val h = 600
        val box = ScreenshotTrim.pictureBox(shot(w, h, photo, 90, 40), w, h)
        assertNotNull(box)
        assertEquals(90f / h, box!!.top, 0.02f)
        assertEquals((h - 40f) / h, box.bottom, 0.02f)
        assertEquals(0f, box.left, 0.01f)
    }

    @Test fun leavesAPlainPictureWhole() {
        val w = 270; val h = 600
        assertNull(ScreenshotTrim.pictureBox(IntArray(w * h) { i -> photo(i % w, i / w) }, w, h))
    }

    @Test fun leavesAGreyPageAlone() {
        val w = 270; val h = 600
        assertNull(ScreenshotTrim.pictureBox(IntArray(w * h) { 0xFFFFFFFF.toInt() }, w, h))
    }
}

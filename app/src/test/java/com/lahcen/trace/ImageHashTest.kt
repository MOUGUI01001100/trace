package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageHashTest {
    @org.junit.Test
    fun bigFingerprintSeesShape() {
        val ramp = IntArray(17 * 16) { (it % 17) * 10 }
        val flipped = IntArray(17 * 16) { 170 - (it % 17) * 10 }
        assertEquals(0, ImageHash.distance(ImageHash.bigFromGray(ramp), ImageHash.bigFromGray(IntArray(17 * 16) { (it % 17) * 10 + 5 })))
        assertEquals(256, ImageHash.distance(ImageHash.bigFromGray(ramp), ImageHash.bigFromGray(flipped)))
    }

    private fun gradient(shift: Int) = IntArray(72) { i -> 255 - (i % 9) * 25 + shift }

    @Test fun samePictureBrighterStillMatches() {
        assertEquals(0, ImageHash.distance(ImageHash.dHash(gradient(0)), ImageHash.dHash(gradient(10))))
    }

    @Test fun differentPicturesAreFar() {
        val a = ImageHash.dHash(gradient(0))
        val b = ImageHash.dHash(IntArray(72) { i -> (i % 9) * 25 })
        assertTrue(ImageHash.distance(a, b) > ImageHash.SAME)
    }
}

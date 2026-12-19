package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageHashTest {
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

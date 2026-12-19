package com.lahcen.trace

/**
 * A tiny picture fingerprint (difference hash): the picture shrunk to 9×8 greys, one bit per pair of
 * neighbours (is the left one brighter?). Copies of the same picture, even resized or recompressed,
 * differ in only a few of the 64 bits; different pictures differ in about half.
 */
object ImageHash {
    /** Bits that may differ for two pictures to count as the same picture. */
    const val SAME = 10

    /** [gray] is 9×8 brightness values, row by row. */
    fun dHash(gray: IntArray): Long {
        require(gray.size == 72)
        var h = 0L
        var bit = 0
        for (y in 0 until 8) for (x in 0 until 8) {
            if (gray[y * 9 + x] > gray[y * 9 + x + 1]) h = h or (1L shl bit)
            bit++
        }
        return h
    }

    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    fun of(bmp: android.graphics.Bitmap): Long {
        val s = android.graphics.Bitmap.createScaledBitmap(bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 9, 8, true)
        val px = IntArray(72); s.getPixels(px, 0, 9, 0, 0, 9, 8)
        return dHash(IntArray(72) { i -> val c = px[i]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000 })
    }
}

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

    /**
     * A finer fingerprint (256 bits, 17×16 greys) of the picture with its plain margins cut off, used to confirm
     * "exact copy". Product photos on white look alike to the small fingerprint and to the picture model;
     * this one sees the shape itself, so a different model of the same kind of thing doesn't pass.
     */
    fun big(bmp: android.graphics.Bitmap): LongArray {
        val t = trimmed(bmp)
        val s = android.graphics.Bitmap.createScaledBitmap(t.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 17, 16, true)
        val px = IntArray(17 * 16); s.getPixels(px, 0, 17, 0, 0, 17, 16)
        val g = IntArray(px.size) { i -> val c = px[i]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000 }
        return bigFromGray(g)
    }

    /** [gray] is 17×16 brightness values, row by row. */
    fun bigFromGray(gray: IntArray): LongArray {
        require(gray.size == 17 * 16)
        val out = LongArray(4)
        var bit = 0
        for (y in 0 until 16) for (x in 0 until 16) {
            if (gray[y * 17 + x] > gray[y * 17 + x + 1]) out[bit / 64] = out[bit / 64] or (1L shl (bit % 64))
            bit++
        }
        return out
    }

    fun distance(a: LongArray, b: LongArray): Int = (0 until 4).sumOf { java.lang.Long.bitCount(a[it] xor b[it]) }

    /** The picture without plain borders (white or one flat colour around the subject). */
    fun trimmed(bmp: android.graphics.Bitmap): android.graphics.Bitmap {
        val n = 64
        val small = android.graphics.Bitmap.createScaledBitmap(bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false), n, n, true)
        val px = IntArray(n * n); small.getPixels(px, 0, n, 0, 0, n, n)
        val bg = px[0]
        fun far(c: Int) = Math.abs(((c shr 16) and 255) - ((bg shr 16) and 255)) + Math.abs(((c shr 8) and 255) - ((bg shr 8) and 255)) + Math.abs((c and 255) - (bg and 255)) > 48
        var l = n; var t = n; var r = -1; var b = -1
        for (y in 0 until n) for (x in 0 until n) if (far(px[y * n + x])) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y }
        if (r < l || b < t || (r - l) < 8 || (b - t) < 8) return bmp
        val sx = bmp.width / n.toFloat(); val sy = bmp.height / n.toFloat()
        val x0 = (l * sx).toInt().coerceIn(0, bmp.width - 1); val y0 = (t * sy).toInt().coerceIn(0, bmp.height - 1)
        val x1 = ((r + 1) * sx).toInt().coerceIn(x0 + 1, bmp.width); val y1 = ((b + 1) * sy).toInt().coerceIn(y0 + 1, bmp.height)
        return android.graphics.Bitmap.createBitmap(bmp, x0, y0, x1 - x0, y1 - y0)
    }

    fun of(bmp: android.graphics.Bitmap): Long {
        val s = android.graphics.Bitmap.createScaledBitmap(bmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false), 9, 8, true)
        val px = IntArray(72); s.getPixels(px, 0, 9, 0, 0, 9, 8)
        return dHash(IntArray(72) { i -> val c = px[i]; (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000 })
    }
}

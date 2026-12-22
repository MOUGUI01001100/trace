package com.lahcen.trace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF

/**
 * Phone screenshots: the picture without the phone's and the app's parts around it (status bar, browser address
 * bar, page header, navigation bar). Those parts are grey, white or black bands with a few flat colours; Trace only
 * trims such bands from the edges inwards and stops at the first real picture. When unsure, nothing is trimmed.
 * The result is offered as the circled part, so "Whole photo" still searches everything.
 */
object ScreenshotTrim {
    private const val W = 270

    /** A screenshot of this phone: same shape as its screen (either way round). */
    fun isScreenshot(ctx: Context, bmp: Bitmap): Boolean {
        val (sw, sh) = screenSize(ctx)
        if (sw <= 0 || sh <= 0) return false
        val a = maxOf(bmp.width, bmp.height).toFloat() / minOf(bmp.width, bmp.height)
        val s = maxOf(sw, sh).toFloat() / minOf(sw, sh)
        return kotlin.math.abs(a - s) / s < 0.02f
    }

    private fun screenSize(ctx: Context): Pair<Int, Int> = runCatching {
        val wm = ctx.getSystemService(android.view.WindowManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        else @Suppress("DEPRECATION") android.util.DisplayMetrics().also { wm.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
    }.getOrDefault(0 to 0)

    /** The picture inside a screenshot (0..1 box), or null when nothing clear is to be trimmed. */
    fun pictureBox(ctx: Context, bmp: Bitmap): RectF? = if (!isScreenshot(ctx, bmp)) null else pictureBox(bmp)

    fun pictureBox(bmp: Bitmap): RectF? {
        val h = maxOf(1, bmp.height * W / bmp.width)
        val small = Bitmap.createScaledBitmap(bmp.copy(Bitmap.Config.ARGB_8888, false), W, h, true)
        val px = IntArray(W * h); small.getPixels(px, 0, W, 0, 0, W, h)
        return pictureBox(px, W, h)
    }

    /** Same, on raw ARGB pixels (w × h). */
    fun pictureBox(px: IntArray, w: Int, h: Int): RectF? {
        val counts = IntArray(4096)
        val line = IntArray(maxOf(w, h))
        val rowUi = BooleanArray(h) { y -> for (x in 0 until w) line[x] = px[y * w + x]; uiLike(line, w, counts) }
        val y0 = edge(rowUi, maxOf(2, h / 50))
        val y1 = h - edge(rowUi.reversedArray(), maxOf(2, h / 50))
        if (y1 - y0 < h * 0.2f) return null
        val colUi = BooleanArray(w) { x -> var n = 0; for (y in y0 until y1) line[n++] = px[y * w + x]; uiLike(line, n, counts) }
        var x0 = edge(colUi, maxOf(2, w / 50))
        var x1 = w - edge(colUi.reversedArray(), maxOf(2, w / 50))
        // Sides are trimmed only when most of the width stays (side panels, black bars). White page margins around
        // a product made a thin tall strip that cut its name and price: keep the full width then.
        if (x1 - x0 < w * 0.6f) { x0 = 0; x1 = w }
        // Nothing worth trimming (less than ~7 % of the screenshot): leave it whole.
        if ((x1 - x0).toFloat() * (y1 - y0) > 0.93f * w * h) return null
        return RectF(x0.toFloat() / w, y0.toFloat() / h, x1.toFloat() / w, y1.toFloat() / h)
    }

    /** How many lines from the start are app parts (short picture-looking gaps inside them are tolerated). */
    private fun edge(ui: BooleanArray, gap: Int): Int {
        var i = 0
        while (i < ui.size) {
            if (ui[i]) { i++; continue }
            var k = i
            while (k < ui.size && !ui[k]) k++
            if (k - i > gap) return i
            i = k
        }
        return ui.size
    }

    /** An app-part line: at least 80 % of it is in its three most common colours, and those are grey/white/black. */
    private fun uiLike(line: IntArray, n: Int, counts: IntArray): Boolean {
        if (n == 0) return true
        java.util.Arrays.fill(counts, 0)
        for (i in 0 until n) { val c = line[i]; counts[((c shr 20) and 15) * 256 + ((c shr 12) and 15) * 16 + ((c shr 4) and 15)]++ }
        var neutral = 0
        repeat(3) {
            var bi = 0; var bc = -1
            for (k in counts.indices) if (counts[k] > bc) { bc = counts[k]; bi = k }
            if (bc <= 0) return@repeat
            val r = bi / 256; val g = (bi / 16) % 16; val b = bi % 16
            if (maxOf(r, g, b) - minOf(r, g, b) <= 1) neutral += bc
            counts[bi] = -1
        }
        return neutral >= n * 0.8f
    }
}

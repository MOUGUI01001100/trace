package com.lahcen.trace

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * "Is this the same picture?" — tolerant of what happens to pictures online, strict about different ones.
 *
 * Same picture even when it was resized, re-saved, recoloured (brightness, contrast, warmth, grey), blurred,
 * cropped or only partly overlapping (down to ~55 %), moved, given borders, or mirrored, and close-ups: your
 * photo can be a zoomed-in part of the result, up to 4× (past ~2.2× it must match more strictly).
 * Not the same: another photo of the same thing, or a similar product on a white background.
 *
 * How: both pictures become small grey images (colour and blur hardly matter there). Trace tries how one
 * could sit on the other (size, position, mirrored) and, over the part they share, compares where brightness
 * goes up or down between neighbouring cells. Flat areas (white backgrounds) are ignored, so two different
 * products on white don't look alike just because of their backgrounds. The best fit is then checked again
 * on a grid four times finer. Tested on real results: same pictures differ 3–23 %, different ones 40 %+.
 */
object ImageMatch {
    const val SIDE = 128
    private const val FLAT = 3f

    class Prepared internal constructor(val w: Int, val h: Int, internal val sum: DoubleArray)

    fun prepare(bmp: Bitmap): Prepared {
        val s = SIDE.toFloat() / maxOf(bmp.width, bmp.height)
        val w = maxOf(8, (bmp.width * s).roundToInt()); val h = maxOf(8, (bmp.height * s).roundToInt())
        val small = Bitmap.createScaledBitmap(bmp.copy(Bitmap.Config.ARGB_8888, false), w, h, true)
        val px = IntArray(w * h); small.getPixels(px, 0, w, 0, 0, w, h)
        val g = FloatArray(w * h) { i -> val c = px[i]; ((c shr 16) and 255) * 0.299f + ((c shr 8) and 255) * 0.587f + (c and 255) * 0.114f }
        return prepareGray(g, w, h)
    }

    fun prepareGray(gray: FloatArray, w: Int, h: Int): Prepared {
        val W = w + 1
        val sum = DoubleArray(W * (h + 1))
        for (y in 0 until h) {
            var row = 0.0
            for (x in 0 until w) { row += gray[y * w + x]; sum[(y + 1) * W + x + 1] = sum[y * W + x + 1] + row }
        }
        return Prepared(w, h, sum)
    }

    /** Box averages over a grid with the given edges (rounded to pixels, at least one pixel per box). */
    private fun cells(p: Prepared, xs: FloatArray, ys: FloatArray, n: Int, out: FloatArray, flipCols: Boolean) {
        val xi = IntArray(n + 1); val yi = IntArray(n + 1)
        for (i in 0..n) {
            xi[i] = xs[i].roundToInt().coerceIn(0, p.w); if (i > 0 && xi[i] < xi[i - 1]) xi[i] = xi[i - 1]
            yi[i] = ys[i].roundToInt().coerceIn(0, p.h); if (i > 0 && yi[i] < yi[i - 1]) yi[i] = yi[i - 1]
        }
        val W = p.w + 1
        for (r in 0 until n) {
            var b = yi[r]; var d = maxOf(yi[r + 1], b + 1); d = minOf(d, p.h); b = minOf(b, d - 1)
            for (c in 0 until n) {
                var a = xi[c]; var e = maxOf(xi[c + 1], a + 1); e = minOf(e, p.w); a = minOf(a, e - 1)
                val tot = p.sum[d * W + e] - p.sum[b * W + e] - p.sum[d * W + a] + p.sum[b * W + a]
                out[r * n + (if (flipCols) n - 1 - c else c)] = (tot / ((d - b) * (e - a))).toFloat()
            }
        }
    }

    /** Up (+1), down (−1) or flat (0) between each pair of neighbouring cells, across and down. */
    private fun tern(cell: FloatArray, n: Int, out: ByteArray) {
        var k = 0
        for (r in 0 until n) for (c in 0 until n - 1) { val d = cell[r * n + c] - cell[r * n + c + 1]; out[k++] = if (abs(d) > FLAT) (if (d > 0) 1 else -1) else 0 }
        for (r in 0 until n - 1) for (c in 0 until n) { val d = cell[r * n + c] - cell[(r + 1) * n + c]; out[k++] = if (abs(d) > FLAT) (if (d > 0) 1 else -1) else 0 }
    }

    private class Work(n: Int) {
        val xs = FloatArray(n + 1); val ys = FloatArray(n + 1); val bx = FloatArray(n + 1); val by = FloatArray(n + 1)
        val ca = FloatArray(n * n); val cb = FloatArray(n * n); val ta = ByteArray(2 * n * (n - 1)); val tb = ByteArray(2 * n * (n - 1))
    }

    /** Share of the informative up/down pairs that disagree, where [b] is placed on [a] at scale [s], offset (tx, ty). */
    private fun score(a: Prepared, b: Prepared, s: Float, tx: Float, ty: Float, n: Int, mirror: Boolean, wk: Work): Float {
        val x0 = maxOf(0f, tx); val y0 = maxOf(0f, ty); val x1 = minOf(a.w.toFloat(), tx + s * b.w); val y1 = minOf(a.h.toFloat(), ty + s * b.h)
        if (x1 - x0 < 24f || y1 - y0 < 24f) return 1f
        for (i in 0..n) {
            wk.xs[i] = x0 + (x1 - x0) * i / n; wk.ys[i] = y0 + (y1 - y0) * i / n
            wk.by[i] = (wk.ys[i] - ty) / s
        }
        if (mirror) for (i in 0..n) wk.bx[i] = b.w - (wk.xs[n - i] - tx) / s else for (i in 0..n) wk.bx[i] = (wk.xs[i] - tx) / s
        cells(a, wk.xs, wk.ys, n, wk.ca, false)
        cells(b, wk.bx, wk.by, n, wk.cb, mirror)
        tern(wk.ca, n, wk.ta); tern(wk.cb, n, wk.tb)
        var inf = 0; var bad = 0
        for (i in wk.ta.indices) { val p = wk.ta[i]; val q = wk.tb[i]; if (p.toInt() != 0 || q.toInt() != 0) { inf++; if (p != q) bad++ } }
        if (inf < n * n / 4) return 1f
        return bad.toFloat() / inf
    }

    /** [coarse]: share that differs at the best fit (8×8 grid); [fine]: the same fit on a 16×16 grid. 0 = identical. */
    class Match(val coarse: Float, val fine: Float, val scale: Float = 1f)

    fun compare(a: Prepared, b: Prepared): Match {
        val wk = Work(8)
        var best = 1f; var bs = 1f; var btx = 0f; var bty = 0f; var bm = false
        // Sizes from 0.45× to 4× (a close-up of the result), evenly spread on a log scale.
        for (m in booleanArrayOf(false, true)) for (si in 0 until SCALES) {
            val s = exp(ln(0.45f) + (ln(MAX_ZOOM) - ln(0.45f)) * si / (SCALES - 1f))
            val step = if (s > 2.2f) 8f else 6f
            val bArea = s * s * b.w * b.h
            var tx = -s * b.w + 24f
            while (tx < a.w - 24f) {
                var ty = -s * b.h + 24f
                while (ty < a.h - 24f) {
                    val ow = minOf(a.w.toFloat(), tx + s * b.w) - maxOf(0f, tx); val oh = minOf(a.h.toFloat(), ty + s * b.h) - maxOf(0f, ty)
                    // Only fits where the two share most of the smaller picture.
                    if (ow >= 24f && oh >= 24f && ow * oh / minOf(a.w * a.h.toFloat(), bArea) >= 0.55f) {
                        val d = score(a, b, s, tx, ty, 8, m, wk)
                        if (d < best) { best = d; bs = s; btx = tx; bty = ty; bm = m }
                    }
                    ty += step
                }
                tx += step
            }
        }
        if (best >= 1f) return Match(1f, 1f)
        // Fine-tune around the best fit.
        var rs = bs; var rx = btx; var ry = bty
        for (ds in floatArrayOf(-0.06f, -0.03f, 0f, 0.03f, 0.06f)) for (dx in floatArrayOf(-4f, -2.5f, -1f, 0.5f, 2f, 3.5f)) for (dy in floatArrayOf(-4f, -2.5f, -1f, 0.5f, 2f, 3.5f)) {
            val s = bs * exp(ds)
            val d = score(a, b, s, btx + dx, bty + dy, 8, bm, wk)
            if (d < best) { best = d; rs = s; rx = btx + dx; ry = bty + dy }
        }
        val fine = score(a, b, rs, rx, ry, 16, bm, Work(16))
        return Match(best, fine, rs)
    }

    /** Same picture? Limits can be changed over the air (copyCoarse, copyFine). */
    fun same(m: Match, coarse: Float = 0.16f, fine: Float = 0.30f): Boolean =
        if (m.scale > ZOOM_STRICT) m.coarse <= coarse * 0.75f && m.fine <= fine * 0.8f // big close-ups: less detail left, so stricter
        else m.coarse <= coarse && m.fine <= fine

    private const val SCALES = 21
    private const val MAX_ZOOM = 4f
    private const val ZOOM_STRICT = 2.3f
}

package com.lahcen.trace

import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * Google Lens keeps the part of the photo it searches in the results address: `vsint` is a small protobuf
 * (base64url) whose field 7.1 holds the region as centre x, centre y, width, height (fractions of the photo).
 * Lens picks a part by itself; setting that region to 0.5, 0.5, 1, 1 makes it search the whole photo
 * on the first load, with no touches on the page.
 */
object LensWhole {
    private const val EPS = 0.01f

    /** True for a Lens results address with a region that is already the whole photo. */
    fun isWhole(url: String): Boolean {
        val r = region(vsint(url) ?: return false) ?: return false
        return near(r[0], .5f) && near(r[1], .5f) && r[2] >= 1f - EPS && r[3] >= 1f - EPS
    }

    /** The same address searching the whole photo, or null if it's not a Lens results page or already whole. */
    fun rewrite(url: String): String? {
        val raw = vsint(url) ?: return null
        if (isWhole(url)) return null
        val bytes = runCatching { Base64.getUrlDecoder().decode(raw.trimEnd('=')) }.getOrNull() ?: return null
        val fixed = runCatching { patchTop(bytes) }.getOrNull() ?: return null
        val enc = Base64.getUrlEncoder().withoutPadding().encodeToString(fixed)
        return replaceParam(url, "vsint", enc)
    }

    /** Short test text for the area in a Lens address, e.g. "area 50,50 100×100%". */
    fun describe(url: String): String? {
        val r = region(vsint(url) ?: return null) ?: return "area ?"
        fun pc(f: Float) = (f * 100).toInt()
        return "area ${pc(r[0])},${pc(r[1])} ${pc(r[2])}×${pc(r[3])}%"
    }

    /** The `vsrid` of a Lens results address (which photo search it is), or null. */
    fun searchId(url: String): String? = param(url, "vsrid")

    private fun near(a: Float, b: Float) = kotlin.math.abs(a - b) < EPS

    private fun vsint(url: String): String? {
        if (!url.contains("google.") || !url.contains("/search")) return null
        return param(url, "vsint")
    }

    private fun param(url: String, name: String): String? {
        val q = url.substringAfter('?', "").substringBefore('#')
        for (p in q.split('&')) {
            val i = p.indexOf('=')
            if (i > 0 && p.substring(0, i) == name) return runCatching { URLDecoder.decode(p.substring(i + 1), "UTF-8") }.getOrNull()
        }
        return null
    }

    private fun replaceParam(url: String, name: String, value: String): String {
        val hash = url.substringAfter('#', "").let { if (it.isEmpty()) "" else "#$it" }
        val base = url.substringBefore('#')
        val head = base.substringBefore('?')
        val q = base.substringAfter('?', "")
        val parts = q.split('&').map { p ->
            if (p.substringBefore('=') == name) "$name=${URLEncoder.encode(value, "UTF-8")}" else p
        }
        return "$head?${parts.joinToString("&")}$hash"
    }

    // ---- tiny protobuf reader / writer ----

    private class Field(val num: Int, val wire: Int, val raw: ByteArray, val body: ByteArray)

    private fun fields(b: ByteArray): List<Field> {
        val out = ArrayList<Field>()
        var i = 0
        fun varint(): Long {
            var v = 0L; var s = 0
            while (true) { val c = b[i++].toInt() and 0xff; v = v or ((c and 0x7f).toLong() shl s); s += 7; if (c < 0x80) return v }
        }
        while (i < b.size) {
            val start = i
            val key = varint().toInt()
            val wire = key and 7
            val bodyStart: Int
            when (wire) {
                0 -> { bodyStart = i; varint() }
                1 -> { bodyStart = i; i += 8 }
                5 -> { bodyStart = i; i += 4 }
                2 -> { val len = varint().toInt(); bodyStart = i; i += len }
                else -> error("wire $wire")
            }
            require(i <= b.size)
            out += Field(key shr 3, wire, b.copyOfRange(start, i), b.copyOfRange(bodyStart, i))
        }
        return out
    }

    private fun ByteArrayOutputStream.varint(v: Long) {
        var x = v
        while (true) { if (x and 0x7fL.inv() == 0L) { write(x.toInt()); return }; write(((x and 0x7f) or 0x80).toInt()); x = x ushr 7 }
    }
    private fun ByteArrayOutputStream.msg(num: Int, body: ByteArray) { varint(((num shl 3) or 2).toLong()); varint(body.size.toLong()); write(body) }
    private fun ByteArrayOutputStream.f32(num: Int, v: Float) {
        varint(((num shl 3) or 5).toLong())
        val bits = java.lang.Float.floatToIntBits(v)
        for (s in 0 until 4) write((bits ushr (8 * s)) and 0xff)
    }
    private fun f32(body: ByteArray): Float =
        java.lang.Float.intBitsToFloat((0 until 4).fold(0) { a, s -> a or ((body[s].toInt() and 0xff) shl (8 * s)) })

    /** Region floats (cx, cy, w, h) from a vsint message, or null when it has none. */
    private fun region(raw: String): FloatArray? = runCatching {
        val b = Base64.getUrlDecoder().decode(raw.trimEnd('='))
        val f7 = fields(b).firstOrNull { it.num == 7 && it.wire == 2 } ?: return null
        val f1 = fields(f7.body).firstOrNull { it.num == 1 && it.wire == 2 } ?: return null
        val r = floatArrayOf(-1f, -1f, -1f, -1f)
        for (f in fields(f1.body)) if (f.num in 1..4 && f.wire == 5) r[f.num - 1] = f32(f.body)
        if (r.any { it < 0f }) null else r
    }.getOrNull()

    private fun patchTop(b: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var done = false
        for (f in fields(b)) {
            if (f.num == 7 && f.wire == 2 && !done) { out.msg(7, patchSeven(f.body)); done = true } else out.write(f.raw)
        }
        require(done)
        return out.toByteArray()
    }

    private fun patchSeven(b: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var done = false
        for (f in fields(b)) {
            if (f.num == 1 && f.wire == 2 && !done) { out.msg(1, wholeRegion(f.body)); done = true } else out.write(f.raw)
        }
        require(done)
        return out.toByteArray()
    }

    private fun wholeRegion(b: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.f32(1, .5f); out.f32(2, .5f); out.f32(3, 1f); out.f32(4, 1f)
        for (f in fields(b)) if (!(f.num in 1..4 && f.wire == 5)) out.write(f.raw)
        return out.toByteArray()
    }
}

package com.lahcen.trace

import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * Google Lens: search the whole photo, not the part Lens picks by itself.
 *
 * What was found on a phone (Chrome DevTools, Dec 2026):
 * - The results address carries `vsint` (base64url protobuf; field 7.1 = region centre x, centre y, width, height)
 *   and `vsrid` (field 2 = step of the search, 2 on the first results page; field 4 = a request id).
 * - The first address already says 0.5, 0.5, 1, 1, yet Lens searches only the part it picked: an exactly
 *   whole region means "not chosen, pick one". Editing the address and loading it again changes nothing either:
 *   the searched part belongs to the `vsrid`, kept by Google.
 * - Lens's own box drag calls `lens.google.com/processimage` with step + 1, a new request id and the new region,
 *   then shows the results of step + 2. Doing the same from the page with a region of 0.999 (not exactly whole)
 *   searches the whole photo, in about half a second, with no touches. [JS] does that.
 */
object LensWhole {
    private const val EPS = 0.01f

    /**
     * Run in the first Lens results page (step 2): asks Lens for the whole photo like its box drag does, then
     * opens those results (the page's address changes to step 4). Answers at once ("asked" or why not);
     * when the request fails it logs to the console and leaves the page as it is.
     */
    const val JS = """(function(){try{
var u=new URL(location.href),p=u.searchParams;
var vsrid=p.get('vsrid'),vsint=p.get('vsint'),lsid=p.get('lsessionid');
if(!vsrid||!vsint||!lsid)return 'not a Lens page';
function dec(s){s=s.replace(/-/g,'+').replace(/_/g,'/');while(s.length%4)s+='=';return Uint8Array.from(atob(s),function(c){return c.charCodeAt(0)});}
function enc(b){var s='';for(var i=0;i<b.length;i++)s+=String.fromCharCode(b[i]);return btoa(s).replace(/\+/g,'-').replace(/\//g,'_').replace(/=+$/,'');}
function read(b){var out=[],i=0;
 function vi(){var r=0n,s=0n,c;do{c=b[i++];r|=BigInt(c&127)<<s;s+=7n;}while(c&128);return r;}
 while(i<b.length){var st=i,k=Number(vi()),n=k>>3,w=k&7,v=null,body=null;
  if(w===0)v=vi();else if(w===1){body=b.slice(i,i+8);i+=8;}else if(w===5){body=b.slice(i,i+4);i+=4;}
  else if(w===2){var l=Number(vi());body=b.slice(i,i+l);i+=l;}else throw new Error('wire '+w);
  out.push({n:n,w:w,v:v,body:body,raw:Array.from(b.slice(st,i))});}
 return out;}
function varint(x){x=BigInt.asUintN(64,BigInt(x));var o=[];do{var c=Number(x&127n);x>>=7n;if(x)c|=128;o.push(c);}while(x);return o;}
function key(n,w){return varint((n<<3)|w);}
function lenf(n,bytes){return key(n,2).concat(varint(bytes.length),bytes);}
function f32(n,f){return key(n,5).concat(Array.from(new Uint8Array(new Float32Array([f]).buffer)));}
var rid=read(dec(vsrid)),stepF=rid.find(function(f){return f.n===2});
if(!stepF||stepF.v!==2n)return 'not the first results page';
var id=Array.from(new TextEncoder().encode(crypto.randomUUID().toUpperCase()));
function ridAt(s){return enc(rid.flatMap(function(f){return f.n===2?key(2,0).concat(varint(s)):f.n===4?lenf(4,id):f.raw;}));}
var whole=enc(read(dec(vsint)).flatMap(function(f){
 if(f.n!==7)return f.raw;
 return lenf(7,read(f.body).flatMap(function(g){
  if(g.n!==1)return g.raw;
  var rest=read(g.body).filter(function(h){return !(h.n<=4&&h.w===5)}).flatMap(function(h){return h.raw});
  return lenf(1,f32(1,.5).concat(f32(2,.5),f32(3,.999),f32(4,.999),rest));}));}));
var pi='https://lens.google.com/processimage?vsrid='+ridAt(3n)+'&gsessionid='+encodeURIComponent(lsid)+'&vsint='+whole+'&s=26';
var ac=new AbortController();setTimeout(function(){ac.abort()},4000);
fetch(pi,{credentials:'include',signal:ac.signal}).then(function(r){
 if(!r.ok){console.log('TraceLens processimage '+r.status);return;}
 p.set('vsrid',ridAt(4n));p.set('vsint',whole);location.replace(u.toString());
}).catch(function(e){console.log('TraceLens processimage '+e);});
return 'asked';
}catch(e){return 'error '+(e&&e.message);}})()"""

    /** The step of a Lens search in its results address (`vsrid` field 2: 2 on the first results page), or null. */
    fun step(url: String): Long? = vsridField(url, 2)?.let { if (it.wire == 0) readVarint(it.body) else null }

    /** Which photo search a Lens results address belongs to, the same for every step of it (`vsrid` field 1). */
    fun searchKey(url: String): String? = vsridField(url, 1)?.body?.joinToString("") { "%02x".format(it) }

    private fun vsridField(url: String, num: Int): Field? {
        if (vsint(url) == null) return null
        val raw = param(url, "vsrid") ?: return null
        return runCatching { fields(Base64.getUrlDecoder().decode(raw.trimEnd('='))).firstOrNull { it.num == num } }.getOrNull()
    }

    private fun readVarint(b: ByteArray): Long {
        var v = 0L; var s = 0
        for (c in b) { v = v or ((c.toLong() and 0x7f) shl s); s += 7; if (c.toInt() and 0x80 == 0) break }
        return v
    }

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

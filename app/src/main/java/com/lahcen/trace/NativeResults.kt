package com.lahcen.trace
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.setValue

import androidx.compose.ui.graphics.asAndroidBitmap

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import android.webkit.WebView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL

/** One result read out of an engine's page: a picture, where it links to, and a short title. */
class NativeItem(val href: String, val img: String, val title: String, val site: String, val price: String = "")

/**
 * Native results (beta, Settings → "Native results"). The engine pages still load in the background;
 * this script reads their result cards (links to other sites that carry a picture) so Trace can show
 * them in its own list. It can be replaced over the air: texts.nativeJs in config/remote.json.
 */
private val DEFAULT_JS = """
(function(){
  var se=['google.','gstatic.','bing.','microsoft.','msn.','yandex.','yastatic.','ya.ru'];
  function isEngine(h){for(var i=0;i<se.length;i++){if(h.indexOf(se[i])>=0)return true;}return false;}
  function unwrap(h){
    try{var u=new URL(h,location.href);
      var keys=['imgrefurl','url','u','q','target','purl','rurl','mediaurl','img_url'];
      if(isEngine(u.hostname)){for(var i=0;i<keys.length;i++){var v=u.searchParams.get(keys[i]);if(v&&v.indexOf('http')==0)return v;}}
      return u.href;}catch(e){return '';}
  }
  function srcOf(img){
    var s=img.currentSrc||img.getAttribute('src')||'';
    if(!s||(s.indexOf('data:')==0&&s.length<400)){s=img.getAttribute('data-src')||img.getAttribute('data-iurl')||img.getAttribute('data-lazy-src')||'';
      var ss=img.getAttribute('srcset')||img.getAttribute('data-srcset');if(!s&&ss)s=ss.split(',')[0].trim().split(' ')[0];}
    if(s&&s.indexOf('//')==0)s='https:'+s;
    try{if(s&&s.indexOf('data:')!=0)s=new URL(s,location.href).href;}catch(e){}
    return s;
  }
  // Nudge lazy pictures to load: run to the bottom once, then back to the top.
  if(!window.__traceScrolled){window.__traceScrolled=1;var y=0,H=document.documentElement.scrollHeight;
    var t=setInterval(function(){y+=window.innerHeight;window.scrollTo(0,y);if(y>=H||y>12000){clearInterval(t);setTimeout(function(){window.scrollTo(0,0)},400);}},120);}
  var out=[],seen={},imgs=document.querySelectorAll('img');
  for(var i=0;i<imgs.length&&out.length<60;i++){
    var img=imgs[i];var w=img.naturalWidth||parseInt(img.getAttribute('width')||'0')||img.getBoundingClientRect().width;
    var h=img.naturalHeight||parseInt(img.getAttribute('height')||'0')||img.getBoundingClientRect().height;
    if(w&&w<56)continue; if(h&&h<56)continue;
    var a=img.closest('a[href]');
    // Yandex (and some Bing cards) put the picture next to the link, not inside it: look a few levels up.
    if(!a){var p=img.parentElement;for(var k=0;k<4&&p&&!a;k++){var c=p.querySelectorAll('a[href]');for(var j=0;j<c.length;j++){var hh=unwrap(c[j].getAttribute('href'));try{if(hh&&!isEngine(new URL(hh).hostname)){a=c[j];break;}}catch(e){}}p=p.parentElement;}}
    if(!a)continue;
    var href=unwrap(a.getAttribute('href'));if(!href||href.indexOf('http')!=0)continue;
    var src=srcOf(img);if(!src)continue;
    // Key on link + picture: Yandex's similar-images grid gives many cards the same link.
    var key=href.split('#')[0]+'|'+src.split('?')[0];if(seen[key])continue;seen[key]=1;
    var host='';try{host=new URL(href).hostname.replace(/^www\./,'');}catch(e){continue;}
    var box=a.closest('div,li,article')||a;
    var t=(a.getAttribute('aria-label')||a.getAttribute('title')||a.innerText||img.alt||box.innerText||'').replace(/\s+/g,' ').trim();
    if(t.length>140)t=t.slice(0,140);
    var pm=(box.innerText||'').match(/(?:[$€£¥₹₽]|MAD|DH|Dhs|USD|EUR)\s?\d[\d\s.,]{0,9}\d|\d[\d\s.,]{0,9}\s?(?:€|\$|MAD|DH|Dhs|руб\.?|₽|zł|TL)/i);
    out.push({href:href,img:src,title:t,site:isEngine(host)?'':host,price:pm?pm[0].replace(/\s+/g,' ').trim():''});
  }
  return JSON.stringify(out);
})()
""".trimIndent()

/** Reads the result cards out of [wv] and hands them to [done] (empty when nothing was found). */
fun extractNative(wv: WebView, done: (List<NativeItem>) -> Unit) {
    val js = Remote.config.text("nativeJs", DEFAULT_JS)
    runCatching {
        wv.evaluateJavascript(js) { raw ->
            val items = runCatching {
                // evaluateJavascript hands back the returned string as a JSON string literal.
                val text = JSONTokener(raw).nextValue() as? String ?: return@runCatching emptyList()
                val arr = JSONArray(text)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    NativeItem(o.optString("href"), o.optString("img"), o.optString("title"), o.optString("site"), o.optString("price"))
                }.filter { it.href.isNotBlank() && it.img.isNotBlank() }
            }.getOrDefault(emptyList())
            done(items)
        }
    }.onFailure { done(emptyList()) }
}

private val thumbCache = LruCache<String, ImageBitmap>(80)

/** A small picture from a web address or a data: URI, shrunk for the grid (WebP and AVIF too). */
private suspend fun loadThumb(src: String, ua: String): ImageBitmap? = thumbCache.get(src) ?: withContext(Dispatchers.IO) {
    runCatching {
        val bytes = if (src.startsWith("data:")) {
            Base64.decode(src.substringAfter("base64,", ""), Base64.DEFAULT)
        } else {
            val c = (URL(src).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 15_000
                setRequestProperty("User-Agent", ua)
                // Engine picture servers want to see they're loaded from the engine's own page.
                val host = URL(src).host
                val ref = when {
                    host.contains("bing") -> "https://www.bing.com/"
                    host.contains("yandex") || host.contains("yastatic") -> "https://yandex.com/"
                    host.contains("google") || host.contains("gstatic") -> "https://www.google.com/"
                    else -> null
                }
                if (ref != null) setRequestProperty("Referer", ref)
                android.webkit.CookieManager.getInstance().getCookie(src)?.let { setRequestProperty("Cookie", it) }
            }
            c.inputStream.use { it.readBytes() }
        }
        val source = android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))
        val bmp = android.graphics.ImageDecoder.decodeBitmap(source) { dec, info, _ ->
            val m = maxOf(info.size.width, info.size.height)
            if (m > 360) { val k = 360f / m; dec.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1)) }
            dec.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
        bmp.asImageBitmap().also { thumbCache.put(src, it) }
    }.getOrNull()
}

/**
 * The native results list for one engine: a short header with "Open full page", then a 2-column grid of
 * pictures with their title and site. Tapping one opens that page (in the engine's page view).
 */
@Composable
fun NativeResultsView(
    engine: Engine, list: List<NativeItem>?, ua: String, onOpenFull: () -> Unit, onOpenItem: (NativeItem) -> Unit,
    sections: List<String> = emptyList(), section: Int = 0, onSection: (Int) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val line = if (cs.surface.luminance() < 0.5f) Color(0xFF393939) else cs.outlineVariant
    // Results whose picture can't be loaded are left out, so the grid has no empty grey tiles.
    val failed = androidx.compose.runtime.remember(list) { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    // V2 filters: All · Shopping (has a price) · Sites (pages on other websites).
    // Concept 1: the engine's own sections as chips (Google: All · Exact matches · Visual matches…),
    // then Shopping, which keeps only results with a price.
    val loaded = list?.filter { failed[it.img] != true }
    val shown = loaded
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            shown == null -> "Reading ${engine.title} results…"
                            shown.isEmpty() -> "Couldn't read ${engine.title} here"
                            else -> "${shown.size} result${if (shown.size == 1) "" else "s"} from ${engine.title}"
                        },
                        color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.height(36.dp).clip(CircleShape).border(1.dp, line, CircleShape)
                            .clickable(onClickLabel = "Open full page") { haptics.tap(); onOpenFull() }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Open full page", color = cs.onSurface, fontSize = 14.sp) }
                }
            }
            if (sections.isNotEmpty()) item(span = { GridItemSpan(2) }) {
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sections.forEachIndexed { i, label ->
                        AppChip(selected = section == i, onClick = { if (section != i) { haptics.tick(); onSection(i) } }, label = label)
                    }
                }
            }
            if (shown != null) items(shown, key = { it.href }) { it ->
                Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Open ${it.site}") { haptics.tap(); onOpenItem(it) }) {
                    val bmp by produceState<ImageBitmap?>(null, it.img) { value = loadThumb(it.img, ua); if (value == null) failed[it.img] = true }
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHigh)) {
                        bmp?.let { b -> Image(b, it.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        if (it.price.isNotBlank()) Text(
                            it.price, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(CircleShape)
                                .background(Color(0xCC1A1A1A)).padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                    if (it.title.isNotBlank()) Text(
                        it.title, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
                    )
                    if (it.site.isNotBlank()) Text(it.site, color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
                }
            }
        }
    }
}

/**
 * Share results: one picture (your photo on top, the first matches under it) plus the links as text,
 * so the person you send it to can open the same search and the top pages.
 */
fun shareResults(ctx: android.content.Context, photo: ImageBitmap, items: List<NativeItem>, searchLink: String?, engineTitle: String) {
    runCatching {
        val src = photo.asAndroidBitmap()
        val w = 1080
        val thumbs = items.mapNotNull { thumbCache.get(it.img)?.asAndroidBitmap() }.take(6)
        val photoH = (src.height * w / src.width.toFloat()).toInt().coerceIn(400, 1000)
        val cell = (w - 4 * 24) / 3
        val rows = (thumbs.size + 2) / 3
        val h = photoH + (if (rows > 0) 24 + rows * (cell + 24) else 0) + 90
        val out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(0xFF1A1A1A.toInt())
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        fun drawCrop(b: android.graphics.Bitmap, dst: android.graphics.RectF, r: Float) {
            val k = maxOf(dst.width() / b.width, dst.height() / b.height)
            val sw = dst.width() / k; val sh = dst.height() / k
            val srcR = android.graphics.Rect(((b.width - sw) / 2).toInt(), ((b.height - sh) / 2).toInt(), ((b.width + sw) / 2).toInt(), ((b.height + sh) / 2).toInt())
            c.save(); c.clipPath(android.graphics.Path().apply { addRoundRect(dst, r, r, android.graphics.Path.Direction.CW) })
            c.drawBitmap(b, srcR, dst, paint); c.restore()
        }
        drawCrop(src, android.graphics.RectF(0f, 0f, w.toFloat(), photoH.toFloat()), 0f)
        thumbs.forEachIndexed { i, t ->
            val x = 24f + (i % 3) * (cell + 24); val y = photoH + 24f + (i / 3) * (cell + 24)
            drawCrop(t, android.graphics.RectF(x, y, x + cell, y + cell), 28f)
        }
        paint.color = 0xFFB0B0B0.toInt(); paint.textSize = 34f
        c.drawText("Found with Trace · $engineTitle", 24f, h - 36f, paint)
        val f = java.io.File(java.io.File(ctx.filesDir, "store").apply { mkdirs() }, "share_results.jpg")
        java.io.FileOutputStream(f).use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val text = buildString {
            append("Found with Trace")
            if (searchLink != null) append("\n").append(engineTitle).append(": ").append(searchLink)
            items.filter { it.site.isNotBlank() }.take(5).forEachIndexed { i, it ->
                append("\n").append(i + 1).append(". ").append(it.title.ifBlank { it.site }.take(70)).append(" — ").append(it.href)
            }
        }
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/jpeg")
            .putExtra(android.content.Intent.EXTRA_STREAM, uri).putExtra(android.content.Intent.EXTRA_TEXT, text)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * Each engine's own sections, as they're named on its page. Tapping one clicks that tab on the page and the list
 * is read again. Changeable over the air: texts.sections_GOOGLE = "All|Exact matches|Visual matches", etc.
 */
fun engineSections(e: Engine): List<String> = Remote.config.text("sections_${e.name}", when (e) {
    Engine.GOOGLE -> "All|Exact matches|Visual matches"
    Engine.BING -> "Overview|Visual matches|Pages with this image"
    Engine.YANDEX -> "Search|Similar images|Sites"
    else -> ""
}).split("|").map { it.trim() }.filter { it.isNotEmpty() }

/** Clicks the tab whose text is [label] on the engine's page (links, tabs and buttons first), and lets lazy pictures load again. */
fun sectionClickJs(label: String): String {
    val l = org.json.JSONObject.quote(label.lowercase())
    return """(function(){var want=$l;window.__traceScrolled=0;
  var els=[].slice.call(document.querySelectorAll('a,[role=tab],[role=link],button,[role=button],span,div'));
  function txt(e){return (e.innerText||e.textContent||'').replace(/\s+/g,' ').trim().toLowerCase();}
  var hit=els.filter(function(e){var r=e.getBoundingClientRect();return r.width>0&&r.height>0&&txt(e)==want;});
  hit.sort(function(a,b){var p=function(e){return e.tagName=='A'||e.getAttribute('role')=='tab'?0:e.tagName=='BUTTON'?1:2};return p(a)-p(b);});
  var t=hit[0];if(!t)return 'none';var c=t.closest('a,[role=tab],button,[role=button],[role=link]')||t;c.click();window.scrollTo(0,0);return 'ok';})()"""
}

/**
 * The address of section [i] for engines whose sections are separate pages: the same search with one
 * parameter changed (Yandex cbir_page, Google udm). Null = switch by tapping the tab on the page instead (Bing).
 * OTA: texts.sectionParams_YANDEX = "cbir_page=|cbir_page=similar|cbir_page=sites" (empty value removes it).
 */
fun sectionUrl(e: Engine, current: String?, i: Int): String? {
    val spec = Remote.config.text("sectionParams_${e.name}", when (e) {
        Engine.YANDEX -> "cbir_page=|cbir_page=similar|cbir_page=sites"
        Engine.GOOGLE -> "udm=|udm=48|udm=44"
        else -> ""
    }).split("|").getOrNull(i)?.trim() ?: return null
    if (spec.isEmpty() && i > 0) return null
    val url = current ?: return null
    val key = spec.substringBefore("=").ifEmpty { return null }
    val value = spec.substringAfter("=", "")
    val u = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return null
    val b = u.buildUpon().clearQuery()
    u.queryParameterNames.filter { it != key }.forEach { n -> u.getQueryParameters(n).forEach { v -> b.appendQueryParameter(n, v) } }
    if (value.isNotEmpty()) b.appendQueryParameter(key, value)
    return b.build().toString()
}

/** The section a tab opens on: Yandex starts on Sites (Sources is merged into it), otherwise Similar images; others on the first. */
fun defaultSection(e: Engine): Int = when (e) {
    Engine.YANDEX -> if (Remote.config.feature("mergeSources", true)) 2 else 1
    else -> 0
}

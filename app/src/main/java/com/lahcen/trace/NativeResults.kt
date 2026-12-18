package com.lahcen.trace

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
class NativeItem(val href: String, val img: String, val title: String, val site: String)

/**
 * Native results (beta, Settings → "Native results"). The engine pages still load in the background;
 * this script reads their result cards (links to other sites that carry a picture) so Trace can show
 * them in its own list. It can be replaced over the air: texts.nativeJs in config/remote.json.
 */
private val DEFAULT_JS = """
(function(){
  var base=location.hostname.split('.').slice(-2).join('.');
  var out=[], seen={};
  function unwrap(h){
    try{ var u=new URL(h);
      var keys=['url','u','q','imgrefurl','target'];
      for(var i=0;i<keys.length;i++){ var v=u.searchParams.get(keys[i]); if(v && v.indexOf('http')==0 && u.hostname.indexOf(base)>=0) return v; }
    }catch(e){}
    return h;
  }
  var links=document.querySelectorAll('a[href]');
  for(var i=0;i<links.length && out.length<48;i++){
    var a=links[i], href=unwrap(a.href||'');
    if(!href || href.indexOf('http')!=0) continue;
    var host=''; try{ host=new URL(href).hostname; }catch(e){ continue; }
    if(host.indexOf(base)>=0 || host.indexOf('google.')>=0 || host.indexOf('bing.')>=0 || host.indexOf('yandex.')>=0 || host.indexOf('microsoft.')>=0) continue;
    var img=a.querySelector('img'); if(!img) continue;
    var src=img.currentSrc||img.src||img.getAttribute('data-src')||'';
    if(!src || (src.indexOf('data:')==0 && src.length<300)) continue;
    var r=img.getBoundingClientRect(); if(r.width<36||r.height<36) continue;
    if(seen[href]) continue; seen[href]=1;
    var t=(a.getAttribute('aria-label')||a.innerText||img.alt||'').replace(/\s+/g,' ').trim();
    out.push({href:href,img:src,title:t.slice(0,140),site:host.replace(/^www\./,'')});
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
                    NativeItem(o.optString("href"), o.optString("img"), o.optString("title"), o.optString("site"))
                }.filter { it.href.isNotBlank() && it.img.isNotBlank() }
            }.getOrDefault(emptyList())
            done(items)
        }
    }.onFailure { done(emptyList()) }
}

private val thumbCache = LruCache<String, ImageBitmap>(80)

/** A small picture from a web address or a data: URI, shrunk for the grid. */
private suspend fun loadThumb(src: String, ua: String): ImageBitmap? = thumbCache.get(src) ?: withContext(Dispatchers.IO) {
    runCatching {
        val bytes = if (src.startsWith("data:")) {
            Base64.decode(src.substringAfter("base64,", ""), Base64.DEFAULT)
        } else {
            val c = (URL(src).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 15_000
                setRequestProperty("User-Agent", ua)
            }
            c.inputStream.use { it.readBytes() }
        }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 360) sample *= 2
        val bmp: Bitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        bmp?.asImageBitmap()?.also { thumbCache.put(src, it) }
    }.getOrNull()
}

/**
 * The native results list for one engine: a short header with "Open full page", then a 2-column grid of
 * pictures with their title and site. Tapping one opens that page (in the engine's page view).
 */
@Composable
fun NativeResultsView(engine: Engine, list: List<NativeItem>?, ua: String, onOpenFull: () -> Unit, onOpenItem: (NativeItem) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val line = if (cs.surface.luminance() < 0.5f) Color(0xFF393939) else cs.outlineVariant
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
                            list == null -> "Reading ${engine.title} results…"
                            list.isEmpty() -> "Couldn't read ${engine.title} here"
                            else -> "${list.size} results from ${engine.title}"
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
            if (list != null) items(list, key = { it.href }) { it ->
                Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Open ${it.site}") { haptics.tap(); onOpenItem(it) }) {
                    val bmp by produceState<ImageBitmap?>(null, it.img) { value = loadThumb(it.img, ua) }
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHigh)) {
                        bmp?.let { b -> Image(b, it.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                    }
                    if (it.title.isNotBlank()) Text(
                        it.title, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
                    )
                    Text(it.site, color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
                }
            }
        }
    }
}

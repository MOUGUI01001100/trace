// Pieces of the results screen that don't need its state: the page cache, page scripts, cards and helpers.
package com.lahcen.trace
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.URLEncoder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Shown on the results screen while working through several photos. */
class BatchInfo(val index: Int, val thumbs: List<androidx.compose.ui.graphics.ImageBitmap>, val onPick: (Int) -> Unit)

/**
 * Result pages of the last few photos, kept alive: switching between photos of a set shows the pages
 * already loaded instead of searching again. A single search is closed as before when you leave it.
 */
internal const val NAME_JS = """(function(){
  var q=document.querySelector('textarea[name=q],input[name=q]'); if(q&&q.value&&q.value.length<60) return q.value;
  var h=document.querySelector('[data-attrid="title"], [role=heading][aria-level="2"], h2'); return h?h.innerText:'';
})()"""
/**
 * Google's AI Overview on the Lens page, for the top of "All": its first sentence-long paragraph, and the first
 * bold name in it as a title ("Spirited Away", "Hydraxyl"). Lens pages are opened in English (hl=en).
 */
internal const val OVERVIEW_JS = """(function(){try{
  var hs=[].slice.call(document.querySelectorAll('div,span,h1,h2,h3')).filter(function(e){return (e.innerText||'').trim()==='AI Overview'});
  for(var i=0;i<hs.length;i++){var p=hs[i];
    for(var k=0;k<7&&p;k++){p=p.parentElement;if(!p)break;
      var lines=(p.innerText||'').split('\n').map(function(x){return x.trim()}).filter(function(x){return x.length>50&&x!=='AI Overview'});
      if(lines.length){var t=lines[0];var b=null;
        [].slice.call(p.querySelectorAll('b,strong,mark')).some(function(x){var v=(x.innerText||'').trim();if(v.length>1&&v.length<40&&t.indexOf(v)>=0){b=v;return true}return false});
        return JSON.stringify({text:t.slice(0,420),title:b||''});}
    }}
  return JSON.stringify({text:'',title:''});
}catch(e){return JSON.stringify({text:'',title:''})}})()"""
internal val BORING_NAMES = listOf("Product", "Object", "Thing", "Searching", "Searching…", "Searching...", "Loading", "Loading…", "Please wait", "Visual matches", "Exact matches", "Results", "Search", "Google", "About this image", "Products", "All", "Images", "Search results", "Google Search", "AI Overview", "AI Mode", "Overview")

/** A name worth showing: real words, not just a size or a percentage like "(30 ml)" or "15%". */
internal fun goodName(t: String): Boolean {
    val letters = t.count { it.isLetter() }
    val sizeOnly = Regex("^[\\s(]*\\d+([.,]\\d+)?\\s*(ml|mg|g|kg|cm|mm|m|l|oz|lb|in|%|x)\\b.*", RegexOption.IGNORE_CASE)
    return t.length in 2..48 && letters >= 3 && !t.trimStart().startsWith("(") &&
        BORING_NAMES.none { t.equals(it, true) } && !sizeOnly.matches(t)
}

internal object ResultsCache {
    class Entry {
        val progress = mutableStateMapOf<Engine, Int>()
        val ready = mutableStateListOf<Engine>()
        val views = mutableMapOf<Engine, WebView>()
        val holders = mutableMapOf<Engine, SwipeRefreshLayout>()
        val events = mutableMapOf<Engine, PageEvents>()
        val native = mutableStateMapOf<Engine, List<NativeItem>>()
        /** The engine section each tab shows, kept with the page (switching photos keeps it). */
        val section = mutableStateMapOf<Engine, Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        /** How many results screens show this entry right now (never destroyed while on screen). */
        var shown = 0
        fun destroy() { scope.cancel(); views.values.forEach { pageErrors.remove(it); runCatching { it.destroy() } }; views.clear(); holders.clear(); events.clear() }
        /** Pauses every page (JavaScript, videos, timers) while no screen shows this search. */
        fun pauseAll() { views.values.forEach { runCatching { it.onPause() } } }
    }
    // Two searches stay loaded (3 pages each): enough to flip between photos, light enough for any phone.
    private val KEEP get() = (Remote.config.text("keepSearches", "2").toIntOrNull() ?: 2).coerceIn(1, 4)
    private val entries = LinkedHashMap<Query, Entry>(8, 0.75f, true)
    fun get(q: Query): Entry = entries.getOrPut(q) { Entry() }.also {
        while (entries.size > KEEP) {
            val oldest = entries.entries.firstOrNull { it.value.shown == 0 && it.value !== entries[q] }?.key ?: break
            entries.remove(oldest)?.destroy()
        }
    }
    fun drop(q: Query) { entries.remove(q)?.destroy() }
    /** Drops every kept search no screen is showing (Clear engine data). */
    fun dropAllHidden() { entries.filterValues { it.shown == 0 }.keys.toList().forEach { drop(it) } }
    /** Drops a search's pages unless a results screen is showing them right now. */
    fun dropIfHidden(q: Query) { if ((entries[q]?.shown ?: 0) == 0) drop(q) }
}

/** Frees the result pages kept for [q] (a photo removed from a set, or a set cleared). */
fun dropCachedResults(q: Query) = ResultsCache.dropIfHidden(q)

/** "Looks like…" card: on-device labels for the photo; tap one to search that word. */
@Composable
internal fun SummaryCard(
    photo: Query.Photo,
    source: Query.Photo?,
    region: android.graphics.RectF?,
    onLabel: (String) -> Unit,
) {
    var labels by remember(photo) { mutableStateOf<List<String>?>(null) }
    var hidden by remember(photo) { mutableStateOf(false) }
    LaunchedEffect(photo) { labels = runCatching { labelImage(photo.bitmap) }.getOrDefault(emptyList()) }
    val l = labels
    if (hidden || (l != null && l.isEmpty())) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(CardShape).background(Card).padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (source != null && region != null) {
            // The whole photo, with the searched part outlined.
            val accent = Accent
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))) {
                Image(source.preview, null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val r = androidx.compose.ui.geometry.Rect(
                        region.left * size.width, region.top * size.height,
                        region.right * size.width, region.bottom * size.height,
                    )
                    drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.4f))
                    drawRect(accent, r.topLeft, r.size, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                }
            }
        } else {
            Image(
                photo.preview, null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(str(R.string.looks_like), color = Muted, fontSize = TextSize.Caption)
            if (l == null) {
                Shimmer(Modifier.padding(top = 6.dp).width(160.dp).height(22.dp))
            } else {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    l.forEach { label ->
                        AppChip(false, { onLabel(label) }, label)
                    }
                }
            }
        }
        AppIconButton(onClick = { hidden = true }) { Icon(LineIcons.Close, str(R.string.hide), tint = Muted) }
    }
}

/** Placeholder shapes shown while an engine's results are loading. */
@Composable
internal fun ResultsSkeleton(title: String) {
    Column(Modifier.fillMaxSize().background(Bg).padding(16.dp)) {
        Text(str(R.string.searching_x, title), color = Muted, fontSize = TextSize.Footnote)
        Spacer(Modifier.height(14.dp))
        Shimmer(Modifier.fillMaxWidth().height(160.dp), RoundedCornerShape(20.dp))
        Spacer(Modifier.height(14.dp))
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Shimmer(Modifier.weight(1f).height(130.dp), RoundedCornerShape(16.dp))
                Shimmer(Modifier.weight(1f).height(130.dp), RoundedCornerShape(16.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
        Shimmer(Modifier.fillMaxWidth(0.7f).height(16.dp))
        Spacer(Modifier.height(8.dp))
        Shimmer(Modifier.fillMaxWidth(0.5f).height(16.dp))
    }
}

fun translatePageUrl(url: String, lang: TranslateLang): String =
    "https://translate.google.com/translate?sl=auto&tl=${lang.code}&u=" + URLEncoder.encode(url, "UTF-8")

fun translateTextUrl(text: String, lang: TranslateLang): String =
    "https://translate.google.com/?sl=auto&tl=${lang.code}&op=translate&text=" + URLEncoder.encode(text.take(4000), "UTF-8")


/** A newer read of the same page: results already shown keep their place, new ones are added after them. */
internal fun keepOrder(old: List<NativeItem>?, new: List<NativeItem>): List<NativeItem> {
    if (old.isNullOrEmpty()) return new
    val fresh = new.associateBy { it.href + it.img }
    val kept = old.mapNotNull { fresh[it.href + it.img] }
    val keys = kept.map { it.href + it.img }.toHashSet()
    return kept + new.filter { (it.href + it.img) !in keys }
}

/** The middle 76% of a picture (drops borders, corners and edge crops before comparing). */
internal fun middleOf(b: android.graphics.Bitmap): android.graphics.Bitmap {
    val w = b.width; val h = b.height
    if (w < 20 || h < 20) return b
    val dx = (w * 0.12f).toInt(); val dy = (h * 0.12f).toInt()
    return runCatching { android.graphics.Bitmap.createBitmap(b, dx, dy, w - 2 * dx, h - 2 * dy) }.getOrDefault(b)
}

/** Watches the page for changes (once per page) and answers how long it has been quiet, in ms. */
internal const val QUIET_JS = """(function(){try{if(!window.__tq){window.__tq=Date.now();new MutationObserver(function(){window.__tq=Date.now()})
.observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['src','srcset']});return 0}
return Date.now()-window.__tq}catch(e){return -1}})()"""

/** Waits at most [maxMs], but returns early (after at least 0.5 s) once the page has been quiet for 0.45 s, so a
 *  fast page is read as soon as its results are in. A page that can't be watched just waits the full time. */
internal suspend fun waitUntilQuiet(wv: WebView, maxMs: Long) {
    val start = System.currentTimeMillis()
    delay(minOf(500L, maxMs))
    while (System.currentTimeMillis() - start < maxMs) {
        val quiet = CompletableDeferred<Long>()
        wv.evaluateJavascript(QUIET_JS) { quiet.complete(it?.toLongOrNull() ?: -1L) }
        val q = withTimeoutOrNull(300) { quiet.await() } ?: -1L
        if (q >= 450) return
        delay(minOf(250L, maxOf(0L, maxMs - (System.currentTimeMillis() - start))))
    }
}


/**
 * A name for a search from its results' titles, when Google gives none: the two-word phrase most pages share
 * ("Charcoal Grill" from "Char-Griller Super Pro Charcoal Grill", "33 Best Charcoal Grills"…). Needs 3+ pages.
 */
internal fun nameFromTitles(titles: List<String>): String? {
    val stop = setOf("the", "and", "with", "for", "from", "buy", "online", "best", "sale", "price", "prices", "new", "shop", "your",
        "free", "shipping", "black", "white", "size", "inch", "pack", "set", "item", "items", "amazon", "ebay", "walmart", "review",
        "reviews", "guide", "how", "what", "this", "that", "are", "you", "top", "our", "all", "les", "des", "pour", "avec", "une", "the",
        "image", "images", "photo", "photos", "picture", "stock", "png", "jpg", "vector", "free", "download", "wallpaper", "com", "www")
    fun norm(w: String) = w.lowercase().let { if (it.length > 4 && it.endsWith("s") && !it.endsWith("ss")) it.dropLast(1) else it }
    val counts = HashMap<String, Int>(); val shown = HashMap<String, String>()
    titles.take(30).forEach { t ->
        val words = Regex("[\\p{L}][\\p{L}'-]+").findAll(t).map { it.value.trim('-', '\'') }.filter { it.length >= 3 }.toList()
        val seen = HashSet<String>()
        for (i in 0 until words.size - 1) {
            val a = norm(words[i]); val b = norm(words[i + 1])
            if (a in stop || b in stop || a == b) continue
            val key = "$a $b"
            if (seen.add(key)) { counts[key] = (counts[key] ?: 0) + 1; shown.putIfAbsent(key, "${words[i]} ${words[i + 1]}") }
        }
    }
    // One word shared by many pages (a brand or product name like "MYCODERME") when no phrase is shared enough.
    val single = HashMap<String, Int>()
    titles.take(30).forEach { t ->
        Regex("[\\p{L}][\\p{L}'-]+").findAll(t).map { norm(it.value) }.filter { it.length >= 4 && it !in stop }.toSet().forEach { single[it] = (single[it] ?: 0) + 1 }
    }
    val word = single.entries.filter { it.value >= 4 }.maxWithOrNull(compareBy({ it.value }, { it.key.length }))
    val best = counts.entries.filter { it.value >= 3 }.maxWithOrNull(compareBy({ it.value }, { it.key.length }))
    if (best != null && (word == null || best.value * 10 >= word.value * 6))
        return best.key.split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }
    return word?.key?.replaceFirstChar { it.titlecase() }
}

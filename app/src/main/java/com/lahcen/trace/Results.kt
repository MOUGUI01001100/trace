@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.lahcen.trace

import androidx.compose.ui.layout.positionInWindow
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Browsing the results stays neutral like Claude's app: white accents, not orange. */
@Composable
fun ResultsScreen(
    query: Query,
    onClose: () -> Unit,
    onOcr: (Query.Photo) -> Unit,
    batch: BatchInfo? = null,
    source: Query.Photo? = null,
    region: android.graphics.RectF? = null,
    onEdit: (() -> Unit)? = null,
    onNew: (() -> Unit)? = null,
) = MonoAccent { ResultsContent(query, onClose, onOcr, batch, source, region, onEdit ?: onClose, onNew) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultsContent(
    query: Query,
    onClose: () -> Unit,
    onOcr: (Query.Photo) -> Unit,
    batch: BatchInfo?,
    source: Query.Photo?,
    region: android.graphics.RectF?,
    onEdit: () -> Unit,
    onNew: (() -> Unit)?,
) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val prefs = remember { Prefs(ctx) }
    val engines = remember { SearchSession.take()?.takeIf { it.isNotEmpty() } ?: prefs.visibleEngines() }
    val cached = remember(query) { ResultsCache.get(query) }
    remember(query) { applySafeSearchCookies(); 0 }
    val webScope = cached.scope
    val uiScope = rememberCoroutineScope()
    val upload = remember(query) { (query as? Query.Photo)?.let { Uploads.forPhoto(it, browserUserAgent(ctx)) } }

    val pager = rememberPagerState(initialPage = engines.indexOf(prefs.firstEngine()).coerceAtLeast(0)) { engines.size }
    val engine = engines[pager.currentPage]
    val progress = cached.progress
    val ready = cached.ready
    val views = cached.views
    val holders = cached.holders
    var menu by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    var celebrated by remember { mutableStateOf(false) }

    DisposableEffect(query) {
        cached.shown++
        // Photos of a set stay loaded so switching back is instant; anything else is closed as before.
        onDispose {
            cached.shown--
            if (!Batch.contains(query) && !Batch.contains(source)) ResultsCache.drop(query)
            else if (cached.shown == 0) cached.pauseAll() }
    }

    fun restart(e: Engine) {
        val wv = views[e] ?: return
        ready.remove(e)
        views[e]?.let { pageErrors.remove(it); it.onResume() }
        cached.section.remove(e) // "Search again" opens the engine's first view again
        upload?.reset()
        start(wv, e, query, webScope, upload)
    }

    // Trace's own results list: what was read from each engine's page, and whether its full page is showing.
    val native = cached.native
    // Speed: time from this search to each engine's first results (Settings shows the typical time).
    LaunchedEffect(query) {
        if (cached.views.isEmpty()) Diagnostics.searchStarted()
        androidx.compose.runtime.snapshotFlow { native.filterValues { it.isNotEmpty() }.keys.toList() }
            .collect { es -> es.forEach { Diagnostics.firstResults(ctx, it.title) } }
    }
    // "Open full page" is chosen per engine: opening Google's page keeps Trace's list on Bing and Yandex.
    val fullPage = remember(query) { mutableStateMapOf<Engine, Boolean>() }
    // "All": one list merged from every engine (shown over the engine pages, which keep loading underneath).
    val mergedOn = engines.size > 1
    // Real pages (features.realPages): results open on "All"; an engine's tab shows its real page, so a page is
    // "full" exactly while its tab is on screen. Pages out of sight are read for "All" (never the one you look at).
    val realPages = mergedOn
    var showAll by remember(query) { mutableStateOf(realPages) }
    fun isFull(e: Engine) = if (realPages) !showAll && e == engine else fullPage[e] == true
    // Find the original, on the phone: each result's picture is compared with your photo; exact copies get a badge
    // and move to the top of their list. img address → bits that differ from your photo.
    var findingOriginal by remember(query) { mutableStateOf(false) }
    val sameness = remember(query) { mutableStateMapOf<String, Int>() }
    LaunchedEffect(findingOriginal, native.values.sumOf { it.size }) {
        val photo = query as? Query.Photo
        if (!findingOriginal || photo == null) return@LaunchedEffect
        val ua = browserUserAgent(ctx)
        val mine = withContext(Dispatchers.Default) { runCatching { ImageHash.of(photo.bitmap) }.getOrNull() } ?: return@LaunchedEffect
        native.values.flatten().map { it.img }.distinct().filter { it !in sameness }.forEach { img ->
            val bmp = loadThumb(img, ua) ?: return@forEach
            val d = withContext(Dispatchers.Default) { runCatching { ImageHash.distance(mine, ImageHash.of(bmp.asAndroidBitmap())) }.getOrNull() }
            if (d != null) sameness[img] = d
        }
    }

    // "All" sorted by likeness to your photo (Similar, on the phone): picture address → similarity, and copies.
    val likeness = remember(query) { mutableStateMapOf<String, Float>() }
    val copies = remember(query) { mutableStateListOf<String>() }
    var comparing by remember(query) { mutableStateOf(false) }
    // The order shown: worked out again only after a whole batch was compared, so tiles don't jump one by one.
    var ranked by remember(query) { mutableStateOf<Pair<List<Merged>, Set<String>>?>(null) }
    // The order on screen is fixed once shown: later arrivals only join at the end, so tiles never jump under
    // your finger. Shown when every engine was read and compared, or after a few seconds at the latest.
    var frozen by remember(query) { mutableStateOf<List<String>?>(null) }
    var waitedEnough by remember(query) { mutableStateOf(false) }
    val anyResults = native.values.any { it.isNotEmpty() }
    LaunchedEffect(query, anyResults) { if (anyResults) { delay(Remote.config.text("allWaitMs", "3000").toLongOrNull() ?: 3000L); waitedEnough = true } }
    LaunchedEffect(query, mergedOn, native.values.sumOf { it.size }) {
        val photo = query as? Query.Photo
        if (!mergedOn || photo == null || Remote.config.text("rankAll", "on") != "on") return@LaunchedEffect
        delay(250) // let a burst of engine reads settle
        val merged = Merge.merge(engines.mapNotNull { e -> native[e]?.let { e.title.removeSuffix(" Lens") to it } })
        if (merged.isEmpty()) return@LaunchedEffect
        val ua = browserUserAgent(ctx)
        val threshold = Remote.config.text("closeMatch", "0.62").toFloatOrNull() ?: 0.62f
        val mineVec = withContext(Dispatchers.Default) { Similar.embed(ctx, photo.bitmap) }
        val mineHash = withContext(Dispatchers.Default) { runCatching { ImageHash.of(photo.bitmap) }.getOrNull() }
        // Also the middle of each picture: a part circled in a screenshot carries edges (corners, dark borders) that
        // the engines' thumbnails don't have, and engines crop their thumbnails too.
        val mineMid = withContext(Dispatchers.Default) { runCatching { ImageHash.of(middleOf(photo.bitmap)) }.getOrNull() }
        val minePrep = withContext(Dispatchers.Default) { runCatching { ImageMatch.prepare(photo.bitmap) }.getOrNull() }
        if (mineVec == null && mineHash == null) return@LaunchedEffect
        // The first 48 results are enough to put the best on top (the rest keep the engines' order): faster.
        // Low-end phones compare fewer pictures, so the list stays smooth.
        val todo = merged.take(if (Perf.light(ctx)) 32 else 64).map { it.item.img }.distinct().filter { it !in likeness && it !in copies }
        if (todo.isNotEmpty()) {
            comparing = true
            try {
                // A few pictures at a time (they're downloading anyway for the grid).
                todo.chunked(8).forEach { chunk ->
                    chunk.map { img ->
                        async {
                            val bmp = loadThumb(img, ua)?.asAndroidBitmap() ?: return@async
                            withContext(Dispatchers.Default) {
                                val v = mineVec?.let { Similar.embed(ctx, bmp) }
                                val cos = if (v != null && mineVec != null) Similar.cosine(mineVec, v) else null
                                if (cos != null) likeness[img] = cos
                                // The same picture, even resized, re-coloured, blurred, cropped, moved or mirrored
                                // (ImageMatch finds where one sits inside the other). The picture model only vetoes
                                // when it says the two are clearly unrelated.
                                val coarseMax = Remote.config.text("copyCoarse", "0.16").toFloatOrNull() ?: 0.16f
                                val fineMax = Remote.config.text("copyFine", "0.30").toFloatOrNull() ?: 0.30f
                                val veto = Remote.config.text("copyVeto", "0.5").toFloatOrNull() ?: 0.5f
                                // Clearly unrelated by the picture model: skip the (slower) exact check.
                                val m = if (minePrep != null && (cos == null || cos >= veto)) runCatching { ImageMatch.compare(minePrep, ImageMatch.prepare(bmp)) }.getOrNull() else null
                                val same = m != null && ImageMatch.same(m, coarseMax, fineMax)
                                if (same) copies += img
                            }
                        }
                    }.forEach { it.await() }
                }
            } finally { comparing = false }
        }
        // Each picture's best place in its own engine's list (0 = that engine's first result).
        val engineTop = HashMap<String, Int>()
        engines.forEach { e -> native[e]?.take(3)?.forEachIndexed { i, it -> engineTop[it.img] = minOf(engineTop[it.img] ?: 9, i) } }
        ranked = Merge.rank(merged, likeness.toMap(), copies.toSet(), threshold, engineTop = engineTop)
    }
    // Where the photo thumbnail sits in the top pill (the photo flies into it).
    var thumbBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // A result you tap opens over the list in its own page, so the engine's page (and the list read from it) stays as it was.
    var openItem by remember { mutableStateOf<NativeItem?>(null) }
    // A few of the results' pictures and how many there are, for the website rail's "your results" stack.
    var openStack by remember { mutableStateOf<Pair<List<String>, Int>>(emptyList<String>() to 0) }
    // No internet: one calm card over everything instead of three error pages.
    var offline by remember { mutableStateOf(!isOnline(ctx)) }
    // Which of the engine's own sections each tab shows (Visual matches, Pages with this image…).
    val section = cached.section
    val lastSig = remember(query) { HashMap<Engine, String?>() }
    val autoRetried = remember(query) { HashSet<Engine>() }
    /** Engines whose page is being read right now (so leaving and coming back doesn't start a second reader). */
    val readingNow = remember(query) { HashSet<Engine>() }
    fun readNative(e: Engine, replace: Boolean = false) {
        // Never read (or scroll) a page you're looking at: on the full page the reader made it shake.
        if (isFull(e)) return
        readingNow += e
        uiScope.launch { try {
            // After switching section, wait for the page to change, then take each read as it comes.
            if (replace) for (wait in listOf(1800L, 1500L, 2000L)) {
                delay(wait)
                val wv = views[e] ?: return@launch
                if (isFull(e) || !isEngineResultsUrl(currentUrl(wv))) return@launch
                extractNative(wv) { list -> if (list.isNotEmpty() && !isFull(e)) native[e] = list }
            }
            if (replace) {
                // Still nothing (slow page): keep "Reading…" a little longer, then say so.
                delay(6000)
                if (native[e] == null) { native[e] = emptyList(); Diagnostics.note(ctx, "${e.title}: no results read") }
                return@launch
            }
            // Read once the page is up, then again only if the page actually changed since (more pictures loaded in).
            var prevCount = -1 // results found by the previous read (to spot a small list that has settled)
            // Reads at about 1 s, 2.8 s and 5.3 s after the page is up (were 1.5 s, 4 s and 7 s). OTA texts.readWaits.
            val waits = Remote.config.text("readWaits", "1000,1800,2500").split(',').mapNotNull { it.trim().toLongOrNull() }
                .takeIf { it.size == 3 } ?: listOf(1000L, 1800L, 2500L)
            for ((i, wait) in waits.withIndex()) { // the first read also scrolls the page so lazy pictures load
                // Up to [wait] ms, but sooner once the page has stopped changing (no new elements for ~0.45 s).
                views[e]?.let { waitUntilQuiet(it, wait) } ?: delay(wait)
                val wv = views[e] ?: return@launch
                // The full page was opened meanwhile: never read (or scroll) the page you're looking at.
                if (isFull(e)) return@launch
                // Only read the engine's own results page — never a site opened from it (that replaced the
                // results with the site's products and scrolled the site up and down).
                if (!isEngineResultsUrl(currentUrl(wv))) return@launch
                val last = i == waits.lastIndex
                val sig = CompletableDeferred<String?>()
                wv.evaluateJavascript(PAGE_SIG_JS) { sig.complete(it) }
                val now = sig.await()
                // Nothing new on the page: skip the read, unless nothing is shown yet (then an unchanged page means the list is complete).
                if (now != null && now == lastSig[e] && native[e] != null) continue
                lastSig[e] = now
                // Never show "Couldn't read" while reads are still coming: an empty read only counts on the last try.
                extractNative(wv) { list ->
                    if (isFull(e) || !isEngineResultsUrl(currentUrl(wv))) return@extractNative
                    val old = native[e]
                    // A first read that caught only a few results (the page still loading) isn't shown: the list
                    // stays "Reading…" until there's a real batch, two reads agree (a small list that's complete),
                    // or this is the last try.
                    val settled = list.isNotEmpty() && list.size == prevCount
                    prevCount = list.size
                    if (old == null && list.size < 12 && !settled && !last) return@extractNative
                    if (list.isEmpty() && last && e !in autoRetried) {
                        // Nothing found on the last read: the page may just be slow. Read once more by itself.
                        autoRetried += e
                        uiScope.launch { delay(3500); if (native[e].isNullOrEmpty()) { lastSig.remove(e); views[e]?.evaluateJavascript("window.__traceScrolled=0;", null); readNative(e, replace = true) } }
                        return@extractNative
                    }
                    if (list.size >= (old?.size ?: 0) && (list.isNotEmpty() || last)) native[e] = keepOrder(old, list)
                }
            }
        } finally { readingNow -= e } }
    }

    // Better history names: once Google has answered, use its guess ("Nike Air Max 90") instead of the
    // phone's rough label ("Shoe").
    var named by remember(query) { mutableStateOf(false) }
    // Whether Google gave this search a name; if not, the results' titles do (not the phone's own guess, like "Chair").
    var googleNamed by remember(query) { mutableStateOf(false) }
    LaunchedEffect(query, ranked != null) {
        if (query !is Query.Photo) return@LaunchedEffect
        delay(7000)
        if (googleNamed) return@LaunchedEffect
        val titles = ranked?.first?.map { it.item.title }?.filter { it.isNotBlank() } ?: return@LaunchedEffect
        val name = nameFromTitles(titles) ?: return@LaunchedEffect
        Store.idOf(query)?.let { if (!Store.renamedByYou(it)) Store.setLabel(it, name) }
    }
    fun nameFromGoogle() {
        if (named || query !is Query.Photo) return
        val id = Store.idOf(query) ?: return
        val wv = views[Engine.GOOGLE] ?: return
        named = true
        uiScope.launch {
            delay(1200)
            wv.evaluateJavascript(NAME_JS) { raw ->
                val name = runCatching { org.json.JSONTokener(raw).nextValue() as? String }.getOrNull()?.trim()?.lines()?.firstOrNull()?.trim()
                if (name != null && goodName(name)) { Store.setLabel(id, name); googleNamed = true }
            }
        }
    }

    // Top of "All": Google's overview of the photo and the name in it (read from the Lens page after each load).
    var overview by remember(query) { mutableStateOf<Pair<String, String>?>(null) }
    fun readOverview() {
        val wv = views[Engine.GOOGLE] ?: return
        uiScope.launch {
            // Earlier and more often (was 1.5 s, 4 s, 7.5 s): the name and overview show sooner.
            for (wait in listOf(800L, 1000L, 1400L, 2000L, 2800L)) {
                delay(wait)
                val raw = CompletableDeferred<String?>()
                wv.evaluateJavascript(OVERVIEW_JS) { raw.complete(it) }
                val o = runCatching { org.json.JSONObject(org.json.JSONTokener(raw.await()).nextValue() as String) }.getOrNull() ?: continue
                val text = o.optString("text")
                // Sometimes the page's own code is read instead of the overview: skip that and look again.
                val code = listOf("function(", "window.", "=>", "{var ", "try{").any { text.contains(it) } || text.count { it == '{' } > 2
                if (text.isNotBlank() && !code) {
                    val t = o.optString("title").trim().trim('"', '“', '”', '«', '»', '\'').trim()
                    // Steady top: once a name and overview are showing, a later re-read never swaps them (that made the
                    // big title vanish and the text change while you were reading). Only a missing name can be filled in.
                    val had = overview
                    if (had != null && (had.first.isNotBlank() || t.isBlank())) return@launch
                    overview = t to text
                    // A better name in Recent and History than the phone's guess ("Sky", "Product").
                    if (goodName(t)) Store.idOf(query)?.let { Store.setLabel(it, t); googleNamed = true }
                    return@launch
                }
            }
        }
    }

    var widened by remember(query) { mutableStateOf(false) }
    fun delay2Reread(e: Engine) = uiScope.launch {
        delay(1000) // Lens searches again after the box moves
        native.remove(e); lastSig.remove(e)
        views[e]?.evaluateJavascript("window.__traceScrolled=0;", null)
        readNative(e, replace = true)
    }
    fun eventsFor(e: Engine) = PageEvents(
            onProgress = { p ->
                progress[e] = p
                if (p >= 100) holders[e]?.isRefreshing = false
            },
            onReady = {
                if (e !in ready) ready.add(e)
                readNative(e)
                if (realPages) views[e]?.let { wv ->
                    wv.evaluateJavascript(TIDY_PAGE_JS, null)
                    // Lens searched the whole photo: its drawn box is only its old pick, so hide it.
                    if (e == Engine.GOOGLE && wv in lensWholeAsked) wv.evaluateJavascript(HIDE_LENS_BOX_JS, null)
                }
                if (e == Engine.GOOGLE) { nameFromGoogle(); readOverview() }
                // Google Lens chose a part of the photo: widen its box to the whole photo, once per search, then read again.
                if (e == Engine.GOOGLE && Flags.googleWholePhoto && !widened && query is Query.Photo) {
                    widened = true
                    uiScope.launch {
                        delay(600) // let Lens draw its box (expandLensBox keeps looking until it shows)
                        val wv = views[e] ?: return@launch
                        val u = currentUrl(wv)
                        if (!isEngineResultsUrl(u)) return@launch
                        // Normally Lens was already asked for the whole photo by request (LensWhole.JS): its box is then
                        // only a picture, and dragging it would search a part again. The touches are a fallback for when
                        // that request didn't work.
                        if (wv in lensWholeAsked) { lensNote.value = null; return@launch }
                        expandLensBox(wv, uiScope) { ok -> if (ok && !isFull(e)) { delay2Reread(e) } }
                    }
                }
                if (!celebrated && e == engines[pager.currentPage]) { celebrated = true; haptics.success() }
            },
            onRetry = { restart(e) },
            onFailed = { msg -> if (e !in ready) ready.add(e); if (!isOnline(ctx)) offline = true; views[e]?.let { showError(it, e, msg) } },
        )
    // Pages kept from before now report to this screen.
    remember(query) { cached.events.forEach { (e, ev) -> val n = eventsFor(e); ev.onProgress = n.onProgress; ev.onReady = n.onReady; ev.onRetry = n.onRetry; ev.onFailed = n.onFailed }; 0 }

    fun holderFor(e: Engine): SwipeRefreshLayout = holders.getOrPut(e) {
        val events = eventsFor(e).also { cached.events[e] = it }
        val wv = makeWebView(ctx, events)
        views[e] = wv
        start(wv, e, query, webScope, upload)
        // Swipe left/right on the page to change engine. It only counts a clear, quick sideways swipe, and never
        // one that starts on something in the page that scrolls sideways itself (image carousels, chips).
        val watcher = SwipeWatcher(ctx, wv) { dir ->
            val next = (engines.indexOf(e) + dir).coerceIn(0, engines.lastIndex)
            if (next != engines.indexOf(e) && engines[pager.currentPage] == e) { haptics.tick(); uiScope.launch { pager.animateScrollToPage(next) } }
        }.apply { addView(wv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) }
        SwipeRefreshLayout(ctx).apply {
            // Pull-to-refresh fights Google's own scrolling (its page scrolls inside, so the WebView always looks
            // "at the top"). Off by default; "Search again" is in the ⋯ menu. features.pullRefresh = true brings it back.
            isEnabled = false
            setColorSchemeColors(Accent.toArgb())
            setProgressBackgroundColorSchemeColor(Card.toArgb())
            addView(watcher, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            setOnRefreshListener {
                haptics.tick()
                if (currentUrl(wv) != null) wv.reload() else restart(e)
            }
        }
    }

    fun withPage(action: (String) -> Unit) {
        val url = currentUrl(views[engine])
        if (url == null) Notice.show(str(R.string.wait_for_the_results_to_load))
        else action(url)
    }

    // A small tick each time the user lands on another engine.
    var firstPage by remember { mutableStateOf(true) }
    LaunchedEffect(pager.currentPage) { if (firstPage) firstPage = false else haptics.tick() }

    BackHandler {
        val wv = views[engine]
        if (wv != null && canGoBackSafely(wv)) wv.goBack() else onClose()
    }

    // Native results: Back on a full page goes back inside it, then returns to Trace's own list.
    // Back on Trace's list: read the pages again (nothing was read while the full page was showing).
    BackHandler(enabled = isFull(engine)) {
        val wv = views[engine]
        if (realPages) {
            // Real page: Back goes back inside it (a site opened from the results), then to "All".
            if (wv != null && !isEngineResultsUrl(currentUrl(wv)) && canGoBackSafely(wv)) wv.goBack() else showAll = true
            return@BackHandler
        }
        if (wv != null && !isEngineResultsUrl(currentUrl(wv)) && canGoBackSafely(wv)) wv.goBack() // a site opened from the page: back to the results
        else {
            fullPage[engine] = false
            views[engine]?.evaluateJavascript(RESUME_READER_JS, null)
            if (engine in ready && native[engine].isNullOrEmpty()) { lastSig.remove(engine); readNative(engine) }
        }
    }

    // Real pages: the page on screen is never read or scrolled; a page you leave is read for "All" if it wasn't yet.
    LaunchedEffect(realPages, showAll, pager.currentPage, ready.size) {
        if (!realPages) return@LaunchedEffect
        engines.forEach { e ->
            val wv = views[e] ?: return@forEach
            if (isFull(e)) wv.evaluateJavascript(STOP_READER_JS, null)
            else {
                wv.evaluateJavascript(RESUME_READER_JS, null)
                if (e in ready && native[e] == null && e !in readingNow) { lastSig.remove(e); readNative(e) }
            }
        }
    }

    // Pages of other engines pause once they've loaded and been read (no JavaScript or videos running out of
    // sight); the engine on screen always runs. features.pauseHidden = false keeps every page running.
    LaunchedEffect(pager.currentPage, ready.size, native.size) {
        if (!Flags.pauseHidden) return@LaunchedEffect
        views.forEach { (e, wv) ->
            val done = e in ready && native[e] != null
            runCatching { if (e == engine || !done) wv.onResume() else wv.onPause() }
        }
    }

    /** Show the engine's section [i] (Exact matches, Similar images…), in Trace's list and on the page. */
    fun switchSection(e: Engine, i: Int) {
        val label = engineSections(e).getOrNull(i) ?: return
        section[e] = i
        native.remove(e) // shows "Reading…" until the section's results are in
        val wv = views[e]
        // Yandex and Google: open the section's own address (reliable). Bing: tap its tab on the page.
        val url = sectionUrl(e, currentUrl(wv), i)
        if (url != null) wv?.loadUrl(url) else wv?.evaluateJavascript(sectionClickJs(label), null)
        readNative(e, replace = true)
    }
    /** Find the original: exact copies of the picture (Google Exact matches, Yandex Sites with sizes and dates). */
    fun findOriginal() {
        if (Flags.originalOnPhone && query is Query.Photo) findingOriginal = true
        if (Engine.YANDEX in engines) switchSection(Engine.YANDEX, 2)
        val g = engines.indexOf(Engine.GOOGLE)
        if (g >= 0) { switchSection(Engine.GOOGLE, 1); if (realPages) showAll = false; uiScope.launch { pager.animateScrollToPage(g) } }
        Notice.show(str(R.string.exact_copies_the_biggest_and_oldest), long = true)
    }
    fun menuEntries(): List<MenuEntry> = buildList {
                val savedHere = Store.favorites.any { it.url == currentUrl(views[engine]) }
                add(MenuEntry(if (savedHere) str(R.string.saved) else str(R.string.save), if (savedHere) LineIcons.BookmarkFilled else LineIcons.Bookmark) { withPage { saveDialog = true } })
                // Google Lens and Yandex results only exist inside Trace (the photo was uploaded here), so their
                // links open empty in a browser. For those, hand the photo to the engine's own app instead.
                val photoQ = query as? Query.Photo
                val sessionOnly = photoQ != null // Bing's link also turns into a plain text search in a browser
                // Order by use: open elsewhere · share · copy text · search again.
                if (sessionOnly && photoQ != null) {
                    // A link that works in any browser: Yandex's own results address, and for Google and Bing
                    // a search by the public copy of the photo (the one Yandex hosts).
                    fun withBrowserLink(action: (String) -> Unit) {
                        val up = upload ?: return
                        uiScope.launch {
                            val link = runCatching {
                                val u = up.get()
                                when (engine) {
                                    Engine.YANDEX -> u.sourcesUrl
                                    Engine.SOURCES -> u.sourcesUrl
                                    else -> u.imageUrl?.let { engine.linkSearch(it) }
                                }
                            }.getOrNull()
                            if (link != null) action(link)
                            else Notice.show(str(R.string.couldn_t_make_a_link_for))
                        }
                    }
                    add(MenuEntry(str(R.string.open_in_browser), LineIcons.Link) { withBrowserLink { openInBrowser(ctx, it) } })
                    add(MenuEntry(str(R.string.share_link), LineIcons.Share) { withBrowserLink { shareLink(ctx, it) } })
                    add(MenuEntry(str(R.string.share_results), LineIcons.Share) {
                        val items = native[engine].orEmpty()
                        withBrowserLink { link -> shareResults(ctx, photoQ.preview, items, link, engine.title) }
                    })
                    add(MenuEntry(str(R.string.share_photo), LineIcons.Photo) { sendPhoto(ctx, photoQ, emptyList()) })
                } else {
                    add(MenuEntry(str(R.string.open_in_browser), LineIcons.Link) { withPage { openInBrowser(ctx, it) } })
                    add(MenuEntry(str(R.string.share_link), LineIcons.Share) { withPage { shareLink(ctx, it) } })
                    add(MenuEntry(str(R.string.translate_page_x, prefs.translateLang.label), TraceIcons.Translate) { withPage { translatePageUrl(it, prefs.translateLang).let { u -> OpenInTrace.go?.invoke(u) ?: openInBrowser(ctx, u) } } })
                }
                if (photoQ != null) add(MenuEntry(str(R.string.find_the_original), LineIcons.Search) { findOriginal() })
                if (photoQ != null) add(MenuEntry(str(R.string.copy_text_from_photo), TraceIcons.Text) { onOcr(photoQ) })
                add(MenuEntry(str(R.string.search_again), LineIcons.Refresh) { restart(engine) })
                // (The 24 h ad-free video lives on home now: the button beside incognito.)
    }
    @Composable fun MoreButton() {
        Box {
            AppIconButton(onClick = { haptics.tap(); menu = true }) {
                Icon(LineIcons.MoreH, str(R.string.more_options), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            }
            AppMenu(menu, { menu = false }, menuEntries())
        }
    }
    @Composable fun SaveButton() {
        val savedHere = Store.favorites.any { it.url == currentUrl(views[engine]) }
        AppIconButton(onClick = { haptics.tap(); withPage { saveDialog = true } }) {
            Icon(if (savedHere) LineIcons.BookmarkFilled else LineIcons.Bookmark, if (savedHere) str(R.string.saved) else str(R.string.save), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
    @Composable fun FloatingEngineSwitch() {
        // A white highlight slides under the chosen engine with a spring (and follows a swipe between pages).
        // With the merged list on, the first pill is "All".
        val cs = MaterialTheme.colorScheme
        val widths = remember { mutableStateMapOf<Int, Int>() }
        val lead = if (mergedOn) 1 else 0
        val target = if (showAll) 0 else pager.currentPage + lead
        val x by animateIntAsState(
            (0 until target).sumOf { widths[it] ?: 0 },
            spring(dampingRatio = 0.78f, stiffness = 520f), label = "hlX",
        )
        val w by animateIntAsState(
            widths[target] ?: 0, spring(dampingRatio = 0.78f, stiffness = 520f), label = "hlW",
        )
        val d = androidx.compose.ui.platform.LocalDensity.current
        // Refined glass: a see-through pill with a soft shadow. With many engines (TinEye added) it scrolls
        // sideways and keeps the chosen one in view.
        val scroll = rememberScrollState()
        // Tallest engine label (large text makes them taller): the white highlight matches it.
        var itemH by remember { mutableStateOf(0) }
        LaunchedEffect(target, x) { scroll.animateScrollTo((x - with(d) { 40.dp.roundToPx() }).coerceAtLeast(0)) }
        val labels = (if (mergedOn) listOf(str(R.string.all_engines)) else emptyList()) + engines.map { if (it == Engine.GOOGLE) str(R.string.engine_lens_short) else it.title }
        // Up to 5 engines share the bar evenly; more than that, or with large text (so no name is cut), it scrolls sideways.
        val even = labels.size <= 5 && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
        Box(
            // Same size as the top card: 62 dp tall, full width with the same 10 dp side margins, same colours.
            Modifier.fillMaxWidth().padding(horizontal = 10.dp).heightIn(min = Ui.BarHeight)
                .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f)).clip(CircleShape)
                .background(Cards.solid)
                .border(1.dp, Cards.edge, CircleShape).padding(9.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
          Box(if (even) Modifier.fillMaxWidth() else Modifier.horizontalScroll(scroll)) {
            if (w > 0) Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset(x, 0) }.width(with(d) { w.toDp() }).height(with(d) { maxOf(itemH, with(d) { 44.dp.roundToPx() }).toDp() })
                    .clip(CircleShape).background(cs.onSurface),
            )
            Row(if (even) Modifier.fillMaxWidth() else Modifier) {
                labels.forEachIndexed { i, label ->
                    val on = i == target
                    // The text turns dark only as far as the white highlight actually sits under it, so a name is
                    // never dark-on-dark while the highlight is still sliding towards it.
                    val start = (0 until i).sumOf { widths[it] ?: 0 }
                    val mine = widths[i] ?: 0
                    val overlap = if (mine == 0) (if (on) 1f else 0f)
                        else ((minOf(x + w, start + mine) - maxOf(x, start)).coerceAtLeast(0) / mine.toFloat()).coerceIn(0f, 1f)
                    val color = androidx.compose.ui.graphics.lerp(cs.onSurfaceVariant, cs.surface, overlap)
                    Box(
                        // 44 dp pill inside 4 dp of padding: a 48 dp touch target.
                        (if (even) Modifier.weight(1f) else Modifier).heightIn(min = 44.dp).onSizeChanged { widths[i] = it.width; if (it.height > itemH) itemH = it.height }.clip(CircleShape)
                            .clickable(onClickLabel = str(R.string.show_x, label)) {
                                haptics.tick()
                                if (i < lead) showAll = true
                                else { showAll = false; uiScope.launch { pager.animateScrollToPage(i - lead) } }
                            }
                            .semantics { selected = on }
                            .padding(horizontal = if (even) 6.dp else 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = color, fontSize = TextSize.Subhead, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false) }
                }
            }
          }
        }
    }
    @Composable fun ProgressLine() {
        val p = progress[engine] ?: 0
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (p in 1..99 || engine !in ready) Box(
                Modifier.fillMaxWidth(((if (p in 1..99) p else 8) / 100f).coerceIn(0.03f, 1f)).height(2.dp).background(MaterialTheme.colorScheme.onSurface),
            )
        }
    }
    @Composable fun EnginePage(e: Engine, modifier: Modifier) {
        Box(modifier) {
        // While Trace's own list covers the page, the engine page is moved far off screen (and its videos paused).
        // Hiding it in place wasn't enough: the WebView can draw on its own layer above the app, so the full page
        // suddenly covered the list while it was being read. Off screen, it keeps its size, so reading still works.
        val coverList = !isFull(e)
        // Once its results are read, a covered page is paused (animations, image decoding) to save battery;
        // JavaScript still answers, so later reads keep working. It wakes up when it is shown again.
        val doneReading = e in ready && e !in readingNow
        AndroidView(
            factory = { holderFor(e).also { (it.parent as? ViewGroup)?.removeView(it) } },
            update = { h ->
                h.visibility = android.view.View.VISIBLE
                h.translationX = if (coverList) 100_000f else 0f
                if (coverList) views[e]?.evaluateJavascript(PAUSE_MEDIA_JS, null)
                if (coverList && doneReading) views[e]?.onPause() else views[e]?.onResume()
            },
            modifier = Modifier.fillMaxSize().clipToBounds(),
        )
        // Hide only the upload step; the engine's page shows as soon as it starts drawing.
        if (e !in ready && (progress[e] ?: 0) < 10 && currentUrl(views[e]) == null) {
            ResultsSkeleton(e.title)
        }
        if (!isFull(e)) {
            val ua = remember { browserUserAgent(ctx) }
            NativeResultsView(
                e, native[e], ua,
                onOpenFull = { views[e]?.evaluateJavascript(STOP_READER_JS, null); fullPage[e] = true },
                onRetry = { native.remove(e); lastSig.remove(e); views[e]?.onResume(); readNative(e, replace = true) },
                onOpenItem = { item -> if (!(Flags.socialInApp && openInItsApp(ctx, item.href))) { openStack = emptyList<String>() to 0; openItem = item } },
                sections = remember(e) { engineSections(e) }, section = section[e] ?: defaultSection(e),
                guess = Store.idOf(query)?.let { id -> Store.history.firstOrNull { it.id == id }?.label },
                onSection = { i -> switchSection(e, i) },
                sameness = if (findingOriginal) sameness else null,
            )
        }
        // An engine that failed shows Trace's own card (over its plain error page) with Try again.
        val err = views[e]?.let { pageErrors[it] }
        if (err != null) Column(
            Modifier.fillMaxSize().background(Bg).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            EmptyState(err, if (engines.size > 1) str(R.string.try_again_or_look_at_another) else str(R.string.check_your_connection_and_try_again), LineIcons.Refresh, fill = false)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (engines.size > 1) ClaudeButton(str(R.string.other_engine), {
                    haptics.tap(); uiScope.launch { pager.animateScrollToPage((engines.indexOf(e) + 1) % engines.size) }
                }, Modifier.weight(1f), true, null, false)
                ClaudeButton(str(R.string.try_again), { haptics.tap(); restart(e) }, Modifier.weight(1f), true, LineIcons.Refresh, true)
            }
        }
        }
    }

    // On an engine's full page the switch sits in its own row under the page, so it never covers the
    // engine's own bottom bar (Google Lens has one); over Trace's list it floats.
    val docked = engines.size > 1 && isFull(engine) && !showAll
    // Scrolling down through results slides the engine bar away for more room; scrolling up brings it back.
    var barAway by remember { mutableStateOf(false) }
    val barShift by animateFloatAsState(if (barAway) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 500f), label = "barAway")
    val hideOnScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (available.y < -12f) barAway = true else if (available.y > 12f) barAway = false
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    LaunchedEffect(engine, showAll) { barAway = false }
    // Opening a site brings the bar back (under the site), so "Back to results" morphs straight into it;
    // it slides away again only when you scroll down.
    LaunchedEffect(openItem) { if (openItem != null) barAway = false }
    Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
    Column(Modifier.fillMaxSize().background(Bg)) {
        // Full screen: one small pill at the top (back · engine · save · ⋯); engines float at the bottom.
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
            // Floating card (Claude style): one rounded card with a fine edge and soft shadow, matching the glass
            // engine bar below. Two shades inside: the card, and lighter round buttons; New is the white one.
            val cardBg = Cards.bg
            val btnBg = Cards.button
            val edge = Cards.edge
            val barTitle = overview?.first?.takeIf { t -> t.isNotBlank() && BORING_NAMES.none { it.equals(t, true) } }
                ?: Store.idOf(query)?.let { id -> Store.history.firstOrNull { it.id == id }?.label }?.takeIf { l -> l.length > 1 && BORING_NAMES.none { it.equals(l, true) } }
                ?: if (showAll) str(R.string.all_engines) else engine.title
            Row(
                Modifier.padding(horizontal = 10.dp).fillMaxWidth().heightIn(min = Ui.BarHeight)
                    .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
                    .clip(CircleShape).background(cardBg).border(1.dp, edge, CircleShape).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(50.dp).clip(CircleShape).background(btnBg).clickable(onClickLabel = str(R.string.back)) { haptics.tap(); onClose() },
                    contentAlignment = Alignment.Center,
                ) { Icon(LineIcons.Back, str(R.string.back), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp)) }
                // What you searched: your photo (or the whole photo with the searched part outlined); tap to change it.
                (query as? Query.Photo)?.let { p ->
                    val whole = if (source != null && region != null) source else null
                    Box(
                        Modifier.padding(start = 8.dp).size(38.dp).clip(RoundedCornerShape(11.dp))
                            .onGloballyPositioned { thumbBounds = it.boundsInRoot() }
                            .clickable(onClickLabel = str(R.string.circle_what_to_search)) { haptics.tap(); onEdit() },
                    ) {
                        androidx.compose.foundation.Image(
                            (whole ?: p).preview, str(R.string.your_photo),
                            contentScale = if (whole != null) androidx.compose.ui.layout.ContentScale.FillBounds else androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (whole != null && region != null) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            val rr = androidx.compose.ui.geometry.Rect(region.left * size.width, region.top * size.height, region.right * size.width, region.bottom * size.height)
                            drawRect(Color.Black.copy(alpha = 0.45f))
                            drawRect(Color.White, rr.topLeft, rr.size, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()))
                        }
                    }
                }
                Text(
                    barTitle, color = MaterialTheme.colorScheme.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                // Save lives in ⋯ now: the bar keeps only your photo, new search and ⋯ (simpler for new users).
                // New search without going home: latest photos, Camera, All photos.
                if (onNew != null) Box(
                    Modifier.size(50.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface)
                        .clickable(onClickLabel = str(R.string.new_search)) { haptics.tap(); onNew() },
                    contentAlignment = Alignment.Center,
                ) { Icon(LineIcons.Plus, str(R.string.new_search), tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(22.dp)) }
                Box(Modifier.padding(start = 6.dp)) {
                    Box(
                        Modifier.size(50.dp).clip(CircleShape).background(btnBg).clickable(onClickLabel = str(R.string.more_options)) { haptics.tap(); menu = true },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.MoreH, str(R.string.more_options), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
                    AppMenu(menu, { menu = false }, menuEntries())
                }
            }
        }
        // First time a part was searched for you: how to change it.
        if (source != null && region != null) Tip("editAfter", str(R.string.tap_your_photo_to_change), Modifier.padding(horizontal = 16.dp))
        ProgressLine()
        if (batch != null) BatchStrip(batch, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
        // Swipe left/right between engines. Every page is kept alive, so all engines load at once.
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = engines.size,
            userScrollEnabled = false,
            key = { engines[it].name },
            modifier = Modifier.fillMaxSize().then(if (docked) Modifier else Modifier.navigationBarsPadding()),
        ) { page ->
            val e = engines[page]
            EnginePage(e, Modifier.fillMaxSize())
        }
        if (showAll) {
            val ua = remember { browserUserAgent(ctx) }
            val merged = Merge.merge(engines.mapNotNull { e -> native[e]?.let { e.title.removeSuffix(" Lens") to it } })
            // Sorted by likeness when that's done: the ranked list, plus anything that arrived since at the end.
            val canRank = query is Query.Photo && Remote.config.text("rankAll", "on") == "on"
            val base = ranked?.let { (order, _) ->
                val keys = order.map { Merge.key(it.item.href) }.toHashSet()
                order + merged.filter { Merge.key(it.item.href) !in keys }
            } ?: merged
            val reading = engines.any { native[it] == null }
            val rankedAll = ranked?.let { r -> !comparing && r.first.size >= minOf(merged.size, 48) } == true
            val ready = merged.isNotEmpty() && (!canRank || waitedEnough || (!reading && rankedAll))
            LaunchedEffect(ready) { if (ready && frozen == null) frozen = base.map { Merge.key(it.item.href) } }
            val list = frozen?.let { fz ->
                val byKey = base.associateBy { Merge.key(it.item.href) }; val fzSet = fz.toHashSet()
                fz.mapNotNull { byKey[it] } + base.filter { Merge.key(it.item.href) !in fzSet }
            } ?: base
            // Close matches only when they really narrow the list (not "86 of 89").
            val close = ranked?.let { (order, c) -> c.takeIf { it.size <= order.size * 3 / 4 } }
            // Calm grid header: a name for the photo (Google's, else the history label) and Google's overview.
            val label = Store.idOf(query)?.let { id -> Store.history.firstOrNull { it.id == id }?.label }
            val title = overview?.first?.takeIf { t -> t.isNotBlank() && BORING_NAMES.none { it.equals(t, true) } }
                ?: label?.takeIf { l -> BORING_NAMES.none { it.equals(l, ignoreCase = true) } && !l.equals("Screenshot", true) && !l.equals("Photo", true) }
            Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                // Pull down at the top of "All" to search every engine again (like refreshing a feed).
                var again by remember(query) { mutableStateOf(false) }
                LaunchedEffect(again) { if (again) { delay(900); again = false } }
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = again,
                    onRefresh = {
                        haptics.tick(); again = true
                        frozen = null; ranked = null
                        engines.forEach { native.remove(it); restart(it) }
                    },
                ) {
                MergedResultsView(
                    list, reading, ua, close, comparing, title = title, overview = overview?.second, copies = copies.toSet(), engineCount = engines.size,
                    ordering = frozen == null && !ready && merged.isNotEmpty(),
                    headerPending = overview == null && engines.contains(Engine.GOOGLE) && native[Engine.GOOGLE] == null && query is Query.Photo,
                ) { item ->
                    if (!(Flags.socialInApp && openInItsApp(ctx, item.href))) {
                        openStack = list.map { it.item.img }.filter { it != item.img }.take(4) to list.size
                        openItem = item
                    }
                }
                }
            }
            BackHandler { if (realPages) onClose() else showAll = false }
        }
        }
        if (docked) Box(Modifier.fillMaxWidth().background(Bg).navigationBarsPadding().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            FloatingEngineSwitch()
        }
    }
    // The engine switch floats at the bottom.
    if (engines.size > 1 && !docked) Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)
            .graphicsLayer { translationY = barShift * 110.dp.toPx() },
    ) { FloatingEngineSwitch() }
    // First results ever: three short tips (exact copies, your photo at the edge, press and hold), once.
    if (ranked?.first?.isNotEmpty() == true && openItem == null) FirstResultsTips(
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 10.dp, end = 10.dp, bottom = 86.dp),
    )
    // A new photo search: the photo shrinks from the middle of the screen into its thumbnail in the top pill.
    val fresh = remember(query) { query is Query.Photo && cached.views.isEmpty() }
    val fly = remember(query) { Animatable(0f) }
    var flown by remember(query) { mutableStateOf(!fresh) }
    LaunchedEffect(query) {
        if (flown) return@LaunchedEffect
        withTimeoutOrNull(400) { while (thumbBounds == null) delay(16) } // wait for the pill to be placed
        // A spring, like a native shared-element move: quick start, soft landing.
        fly.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 260f))
        flown = true
    }
    if (!flown) (query as? Query.Photo)?.let { p ->
        var boxAt by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { boxAt = it.positionInWindow() }) {
            val d = androidx.compose.ui.platform.LocalDensity.current
            val boxW = constraints.maxWidth.toFloat(); val boxH = constraints.maxHeight.toFloat()
            val ratio = p.preview.width.toFloat() / p.preview.height.coerceAtLeast(1)
            // Start exactly where the photo was on the photo screen (else from the middle of the screen).
            val from = PhotoFlight.from?.takeIf { it.width > 10f && it.height > 10f }
            var sw = from?.width ?: (boxW * 0.82f); var sh = from?.height ?: (sw / ratio)
            if (from == null && sh > boxH * 0.6f) { sh = boxH * 0.6f; sw = sh * ratio }
            val startL = from?.let { it.left - boxAt.x } ?: ((boxW - sw) / 2); val startT = from?.let { it.top - boxAt.y } ?: ((boxH - sh) / 2)
            val end = thumbBounds ?: with(d) { androidx.compose.ui.geometry.Rect(boxW / 2 - 14.dp.toPx(), 60.dp.toPx(), boxW / 2 + 14.dp.toPx(), 88.dp.toPx()) }
            val t = fly.value
            fun mix(a: Float, b: Float) = a + (b - a) * t
            val w = mix(sw, end.width); val h = mix(sh, end.height)
            androidx.compose.foundation.Image(
                p.preview, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier
                    .absoluteOffset { androidx.compose.ui.unit.IntOffset(mix(startL, end.left).toInt(), mix(startT, end.top).toInt()) }
                    .size(with(d) { w.toDp() }, with(d) { h.toDp() })
                    .clip(RoundedCornerShape(mix(20f, 8f).dp)),
            )
        }
    }
    // Offline: the search starts by itself as soon as the connection is back (checked every 2 s, nothing else runs).
    LaunchedEffect(offline) {
        while (offline) {
            delay(2000)
            if (isOnline(ctx)) { offline = false; engines.forEach { restart(it) } }
        }
    }
    if (offline) Column(
        Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(str(R.string.you_re_offline), str(R.string.trace_needs_the_internet_to_search), LineIcons.Link, fill = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ClaudeButton(str(R.string.back), { haptics.tap(); onClose() }, Modifier.weight(1f), true, null, false)
            ClaudeButton(str(R.string.try_again), {
                haptics.tap()
                if (isOnline(ctx)) { offline = false; engines.forEach { restart(it) } }
                else Notice.show(str(R.string.still_offline))
            }, Modifier.weight(1f), true, LineIcons.Refresh, true)
        }
    }
    openItem?.let { item ->
        val myPhoto = remember(query) { (query as? Query.Photo)?.bitmap?.let { b -> b.asImageBitmap() } }
        SavedPageScreen(
            Favorite("", System.currentTimeMillis(), item.site.ifBlank { item.title.take(40) }, item.href, engine.title, "", null),
            // Back to the results grid (where the ad tiles are). The full-screen ad here is off unless ad_every_visits is set.
            onBack = { openItem = null; Ads.afterVisit(ctx as? android.app.Activity) }, onSearchAgain = null,
            fromResults = true, photo = myPhoto, pictureUrl = item.img, stack = openStack.first, count = openStack.second,
        )
    }
    }

    if (saveDialog) {
        // Empty with "Saved" as the hint (typing used to land in front of a pre-filled "Saved").
        var name by remember { mutableStateOf(Store.collections().firstOrNull() ?: "") }
        val existing = remember { Store.collections() }
        AppDialog(
            onDismiss = { saveDialog = false },
            title = str(R.string.save_to_favorites),
            confirm = str(R.string.save),
            onConfirm = {
                val wv = views[engine]
                val url = currentUrl(wv)
                if (url != null) {
                    Store.addFavorite(
                        // "Two miners digging · Yandex" reads better than the engine's own "Yandex Images: search for…".
                        title = (overview?.first?.takeIf { it.isNotBlank() }
                            ?: Store.idOf(query)?.let { id -> Store.history.firstOrNull { it.id == id }?.label }?.takeIf { l -> l.length > 1 && BORING_NAMES.none { it.equals(l, true) } })
                            ?.let { "$it · ${engine.title}" }
                            ?: wv?.title?.takeIf { it.isNotBlank() } ?: engine.title,
                        url = url,
                        engine = engine,
                        collection = name.trim().ifEmpty { "Saved" },
                        photo = query as? Query.Photo,
                    )
                    haptics.success()
                    Notice.show(str(R.string.saved))
                }
                saveDialog = false
            },
        ) {
            Column {
                if (existing.isNotEmpty()) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        existing.forEach { c -> AppChip(c == name, { name = c }, c) }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                AppTextField(name, { name = it }, placeholder = str(R.string.saved), label = str(R.string.collection))
            }
        }
    }
}

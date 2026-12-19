package com.lahcen.trace
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues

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
import android.widget.Toast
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

/** Shown on the results screen while working through several photos. */
class BatchInfo(val index: Int, val thumbs: List<androidx.compose.ui.graphics.ImageBitmap>, val onPick: (Int) -> Unit)

/** Callbacks from one engine's web page back to the screen. */
private class PageEvents(
    var onProgress: (Int) -> Unit,
    var onReady: () -> Unit,
    var onRetry: () -> Unit,
    var onFailed: (String) -> Unit,
)

/**
 * Result pages of the last few photos, kept alive: switching between photos of a set shows the pages
 * already loaded instead of searching again. A single search is closed as before when you leave it.
 */
private const val NAME_JS = """(function(){
  var q=document.querySelector('textarea[name=q],input[name=q]'); if(q&&q.value&&q.value.length<60) return q.value;
  var h=document.querySelector('[data-attrid="title"], [role=heading][aria-level="2"], h2'); return h?h.innerText:'';
})()"""
private val BORING_NAMES = listOf("Visual matches", "Exact matches", "Results", "Search", "Google", "About this image", "Products", "All", "Images", "Search results", "Google Search")

private object ResultsCache {
    class Entry {
        val progress = androidx.compose.runtime.mutableStateMapOf<Engine, Int>()
        val ready = androidx.compose.runtime.mutableStateListOf<Engine>()
        val views = mutableMapOf<Engine, WebView>()
        val holders = mutableMapOf<Engine, SwipeRefreshLayout>()
        val events = mutableMapOf<Engine, PageEvents>()
        val native = androidx.compose.runtime.mutableStateMapOf<Engine, List<NativeItem>>()
        /** The engine section each tab shows, kept with the page (switching photos keeps it). */
        val section = androidx.compose.runtime.mutableStateMapOf<Engine, Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        /** How many results screens show this entry right now (never destroyed while on screen). */
        var shown = 0
        fun destroy() { scope.cancel(); views.values.forEach { runCatching { it.destroy() } }; views.clear(); holders.clear(); events.clear() }
    }
    init { ResultsCacheHook.drop = { q -> if ((entries[q]?.shown ?: 0) == 0) drop(q) } }
    private const val KEEP = 4
    private val entries = LinkedHashMap<Query, Entry>(8, 0.75f, true)
    fun get(q: Query): Entry = entries.getOrPut(q) { Entry() }.also {
        while (entries.size > KEEP) {
            val oldest = entries.entries.firstOrNull { it.value.shown == 0 && it.value !== entries[q] }?.key ?: break
            entries.remove(oldest)?.destroy()
        }
    }
    fun drop(q: Query) { entries.remove(q)?.destroy() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    query: Query,
    onClose: () -> Unit,
    onOcr: (Query.Photo) -> Unit,
    batch: BatchInfo? = null,
    source: Query.Photo? = null,
    region: android.graphics.RectF? = null,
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
            if (!Batch.contains(query) && !Batch.contains(source)) ResultsCache.drop(query) }
    }

    fun restart(e: Engine) {
        val wv = views[e] ?: return
        ready.remove(e)
        cached.section.remove(e) // "Search again" opens the engine's first view again
        upload?.reset()
        start(wv, e, query, webScope, upload)
    }

    // Native results (beta): what was read from each engine's page, and whether its full page is showing.
    val nativeOn = remember { prefs.nativeResults }
    val native = cached.native
    // One choice for every tab: once you open the full page, the other engines show their full page too.
    var fullPage by remember { mutableStateOf(false) }
    // A result you tap opens over the list in its own page, so the engine's page (and the list read from it) stays as it was.
    var openItem by remember { mutableStateOf<NativeItem?>(null) }
    // No internet: one calm card over everything instead of three error pages.
    var offline by remember { mutableStateOf(!isOnline(ctx)) }
    // Which of the engine's own sections each tab shows (Visual matches, Pages with this image…).
    val section = cached.section
    fun readNative(e: Engine, replace: Boolean = false) {
        // Never read (or scroll) a page you're looking at: on the full page the reader made it shake.
        if (!nativeOn || fullPage) return
        uiScope.launch {
            // After switching section, wait for the page to change, then take each read as it comes.
            if (replace) for (wait in listOf(1800L, 1500L, 2000L)) {
                delay(wait)
                val wv = views[e] ?: return@launch
                if (!isEngineResultsUrl(currentUrl(wv))) return@launch
                extractNative(wv) { list -> if (list.isNotEmpty()) native[e] = list }
            }
            if (replace) {
                // Still nothing (slow page): keep "Reading…" a little longer, then say so.
                delay(6000)
                if (native[e] == null) native[e] = emptyList()
                return@launch
            }
            // Read twice: once the page is up, and again after its pictures have loaded in.
            for (wait in listOf(1500L, 2500L, 3000L)) { // the first read also scrolls the page so lazy pictures load
                delay(wait)
                val wv = views[e] ?: return@launch
                // Only read the engine's own results page — never a site opened from it (that replaced the
                // results with the site's products and scrolled the site up and down).
                if (!isEngineResultsUrl(currentUrl(wv))) return@launch
                // Never show "Couldn't read" while reads are still coming: an empty read only counts on the last try.
                extractNative(wv) { list ->
                    if (isEngineResultsUrl(currentUrl(wv)) && list.size >= (native[e]?.size ?: 0) && (list.isNotEmpty() || wait == 3000L)) native[e] = list
                }
            }
        }
    }

    // Better history names: once Google has answered, use its guess ("Nike Air Max 90") instead of the
    // phone's rough label ("Shoe"). The reader is tunable OTA as texts.nameJs.
    var named by remember(query) { mutableStateOf(false) }
    fun nameFromGoogle() {
        if (named || query !is Query.Photo) return
        val id = Store.idOf(query) ?: return
        val wv = views[Engine.GOOGLE] ?: return
        named = true
        uiScope.launch {
            kotlinx.coroutines.delay(1200)
            wv.evaluateJavascript(Remote.config.text("nameJs", NAME_JS)) { raw ->
                val name = runCatching { org.json.JSONTokener(raw).nextValue() as? String }.getOrNull()?.trim()?.lines()?.firstOrNull()?.trim()
                if (name != null && name.length in 2..48 && BORING_NAMES.none { name.equals(it, ignoreCase = true) }) Store.setLabel(id, name)
            }
        }
    }

    fun eventsFor(e: Engine) = PageEvents(
            onProgress = { p ->
                progress[e] = p
                if (p >= 100) holders[e]?.isRefreshing = false
            },
            onReady = {
                if (e !in ready) ready.add(e)
                readNative(e)
                if (e == Engine.GOOGLE) nameFromGoogle()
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
            isEnabled = Remote.config.feature("pullRefresh", false)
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
        if (url == null) Toast.makeText(ctx, "Wait for the results to load", Toast.LENGTH_SHORT).show()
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
    LaunchedEffect(fullPage) { if (nativeOn && !fullPage) engines.filter { it in ready && native[it].isNullOrEmpty() }.forEach { readNative(it) } }
    BackHandler(enabled = nativeOn && fullPage) {
        val wv = views[engine]
        if (wv != null && !isEngineResultsUrl(currentUrl(wv)) && canGoBackSafely(wv)) wv.goBack() // a site opened from the page: back to the results
        else fullPage = false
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
        if (Engine.YANDEX in engines) switchSection(Engine.YANDEX, 2)
        val g = engines.indexOf(Engine.GOOGLE)
        if (g >= 0) { switchSection(Engine.GOOGLE, 1); uiScope.launch { pager.animateScrollToPage(g) } }
        Toast.makeText(ctx, "Exact copies — the biggest and oldest is usually the original", Toast.LENGTH_LONG).show()
    }
    val rs = Palette.resultsStyle
    var compareB by remember { mutableIntStateOf(if (engines.size > 1) 1 else 0) }
    var dockShown by remember { mutableStateOf(true) }
    val lastScroll = remember { longArrayOf(0L) }
    if (rs == ResultsStyles.DOCK) LaunchedEffect(Unit) {
        while (true) { delay(250); if (!dockShown && android.os.SystemClock.uptimeMillis() - lastScroll[0] > 700) dockShown = true }
    }
    fun menuEntries(): List<MenuEntry> = buildList {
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
                                    Engine.YANDEX -> if (Remote.config.feature("mergeSources", true)) u.sourcesUrl else u.resultsUrl
                                    Engine.SOURCES -> u.sourcesUrl
                                    else -> u.imageUrl?.let { engine.linkSearch(it) }
                                }
                            }.getOrNull()
                            if (link != null) action(link)
                            else Toast.makeText(ctx, "Couldn't make a link for this search", Toast.LENGTH_SHORT).show()
                        }
                    }
                    add(MenuEntry("Open in browser", LineIcons.Link) { withBrowserLink { openInBrowser(ctx, it) } })
                    add(MenuEntry("Share link", LineIcons.Share) { withBrowserLink { shareLink(ctx, it) } })
                    add(MenuEntry("Share results", LineIcons.Share) {
                        val items = native[engine].orEmpty()
                        withBrowserLink { link -> shareResults(ctx, photoQ.preview, items, link, engine.title) }
                    })
                    add(MenuEntry("Share photo", LineIcons.Photo) { sendPhoto(ctx, photoQ, emptyList()) })
                } else {
                    add(MenuEntry("Open in browser", LineIcons.Link) { withPage { openInBrowser(ctx, it) } })
                    add(MenuEntry("Share link", LineIcons.Share) { withPage { shareLink(ctx, it) } })
                    add(MenuEntry("Translate page (${prefs.translateLang.label})", TraceIcons.Translate) { withPage { openInBrowser(ctx, translatePageUrl(it, prefs.translateLang)) } })
                }
                if (photoQ != null) add(MenuEntry("Find the original", LineIcons.Search) { findOriginal() })
                if (photoQ != null) add(MenuEntry("Copy text from photo", TraceIcons.Text) { onOcr(photoQ) })
                add(MenuEntry("Search again", LineIcons.Refresh) { restart(engine) })
    }
    @Composable fun MoreButton() {
        Box {
            AppIconButton(onClick = { haptics.tap(); menu = true }) {
                Icon(LineIcons.MoreH, "More options", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            }
            AppMenu(menu, { menu = false }, menuEntries())
        }
    }
    @Composable fun SaveButton() {
        val savedHere = Store.favorites.any { it.url == currentUrl(views[engine]) }
        AppIconButton(onClick = { haptics.tap(); withPage { saveDialog = true } }) {
            Icon(if (savedHere) LineIcons.BookmarkFilled else LineIcons.Bookmark, if (savedHere) "Saved" else "Save", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
    /** The main actions as icons (Thumb zone bar, Floating dock): Save, then the menu's first actions. */
    @Composable fun ActionIcons() {
        SaveButton()
        menuEntries().filter { it.icon != null && it.text != "Search again" }.take(3).forEach { m ->
            AppIconButton(onClick = { haptics.tap(); m.onClick() }) { Icon(m.icon!!, m.text, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
        }
        AppIconButton(onClick = { haptics.tap(); restart(engine) }) { Icon(LineIcons.Refresh, "Search again", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
    }
    @Composable fun EngineSwitchTabs() {
        EngineTabs(
            engines.map { it.title }, pager.currentPage,
            { i -> if (i != pager.currentPage) haptics.tick(); uiScope.launch { pager.animateScrollToPage(i) } },
            engines = engines,
            loading = engines.indices.filter { engines[it] !in ready }.toSet(),
        )
    }
    @Composable fun FloatingEngineSwitch() {
        Row(
            Modifier.clip(CircleShape).background(if (Palette.dark) Color(0xFF2B2B2B) else DialogBg)
                .border(1.dp, if (Palette.dark) Color(0xFF393939) else MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(4.dp),
        ) {
            engines.forEachIndexed { i, en ->
                val on = i == pager.currentPage
                Text(
                    en.title, color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(CircleShape).background(if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                        .clickable { haptics.tick(); uiScope.launch { pager.animateScrollToPage(i) } }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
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
        val coverList = nativeOn && !fullPage
        AndroidView(
            factory = { holderFor(e).also { (it.parent as? ViewGroup)?.removeView(it) } },
            update = { h ->
                h.visibility = android.view.View.VISIBLE
                h.translationX = if (coverList) 100_000f else 0f
                if (coverList) views[e]?.evaluateJavascript(PAUSE_MEDIA_JS, null)
                if (rs == ResultsStyles.DOCK) views[e]?.setOnScrollChangeListener { _, _, _, _, _ ->
                    lastScroll[0] = android.os.SystemClock.uptimeMillis(); if (dockShown) dockShown = false
                }
            },
            modifier = Modifier.fillMaxSize().clipToBounds(),
        )
        // Hide only the upload step; the engine's page shows as soon as it starts drawing.
        if (e !in ready && (progress[e] ?: 0) < 10 && currentUrl(views[e]) == null) {
            if (Pixel) Box(Modifier.fillMaxSize().background(Bg))
            else ResultsSkeleton(e.title)
        }
        if (nativeOn && !fullPage) {
            val ua = remember { browserUserAgent(ctx) }
            NativeResultsView(
                e, native[e], ua,
                onOpenFull = { fullPage = true },
                onOpenItem = { item -> if (!openInItsApp(ctx, item.href)) openItem = item },
                sections = remember(e) { engineSections(e) }, section = section[e] ?: defaultSection(e),
                guess = Store.idOf(query)?.let { id -> Store.history.firstOrNull { it.id == id }?.label },
                onSection = { i -> switchSection(e, i) },
            )
        }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Bg)) {
        if (rs == ResultsStyles.FULL) Row(Modifier.fillMaxWidth().statusBarsPadding().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
            Row(Modifier.clip(CircleShape).background(ClaudeFill).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(onClick = { haptics.tap(); onClose() }) { Icon(LineIcons.Back, "Back", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) }
                Text(engine.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 6.dp))
                SaveButton(); MoreButton()
            }
        }
        if (rs == ResultsStyles.THUMB) Row(Modifier.fillMaxWidth().statusBarsPadding().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(LineIcons.Back, "Back", onClose)
            (query as? Query.Photo)?.let { ph -> androidx.compose.foundation.Image(ph.preview, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.padding(start = 12.dp).size(36.dp).clip(RoundedCornerShape(10.dp))) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Results", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(if (region != null) "Circled part · ${engines.size} engines" else "${engines.size} engines", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            MoreButton()
        }
        if (rs == ResultsStyles.COMPARE || rs == ResultsStyles.CARDS) ScreenBar(if (rs == ResultsStyles.COMPARE) "Compare" else "Results", onClose, height = 52.dp) {
            if (rs == ResultsStyles.CARDS) Text(engines.indices.joinToString(" ") { if (it == pager.currentPage) "●" else "○" }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(end = 6.dp))
            SaveButton(); MoreButton()
        }
        if (rs != ResultsStyles.CLASSIC && rs != ResultsStyles.PHOTO && rs != ResultsStyles.DOCK) ProgressLine()
        if (rs == ResultsStyles.CLASSIC || rs == ResultsStyles.PHOTO || rs == ResultsStyles.DOCK)
        Column(Modifier.background(if (Fam == Family.IOS) Glass else Bg)) {
            ScreenBar("Results", onClose, height = 52.dp) {
                val savedHere = Store.favorites.any { it.url == currentUrl(views[engine]) }
                AppIconButton(onClick = { haptics.tap(); withPage { saveDialog = true } }) {
                    Icon(if (savedHere) LineIcons.BookmarkFilled else LineIcons.Bookmark, if (savedHere) "Saved" else "Save to favorites", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                }
                Box {
                    AppIconButton(onClick = { haptics.tap(); menu = true }) {
                        Icon(LineIcons.MoreH, "More options", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                    }
                    AppMenu(menu, { menu = false }, menuEntries())
                }
            }

            // Engines you haven't opened since they became ready get a small dot.
            val seen = remember { mutableStateListOf<Engine>() }
            LaunchedEffect(pager.currentPage) { engines.getOrNull(pager.currentPage)?.let { if (it !in seen) seen.add(it) } }
            EngineTabs(
                engines.map { it.title }, pager.currentPage,
                { i -> if (i != pager.currentPage) haptics.tick(); uiScope.launch { pager.animateScrollToPage(i) } },
                engines = engines,
                loading = engines.indices.filter { engines[it] !in ready }.toSet(),
                unseen = engines.indices.filter { engines[it] in ready && engines[it] !in seen }.toSet(),
            )

            val p = progress[engine] ?: 0
            if (Pixel) {
                // A thin white line under the tabs while the page loads (no full-screen loader).
                Box(Modifier.fillMaxWidth().height(2.dp).padding(horizontal = 0.dp)) {
                    if (p in 1..99 || engine !in ready) Box(
                        Modifier.fillMaxWidth(((if (p in 1..99) p else 8) / 100f).coerceIn(0.03f, 1f)).height(2.dp)
                            .background(MaterialTheme.colorScheme.onSurface),
                    )
                }
                Spacer(Modifier.height(4.dp))
            } else if (p in 1..99) {
                AppLinearProgress(p / 100f, Modifier.fillMaxWidth())
            } else {
                Spacer(Modifier.fillMaxWidth().height(2.dp).background(Line))
            }
        }


        if (rs == ResultsStyles.PHOTO) (query as? Query.Photo)?.let { ph ->
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ClaudeRow)
                    .clickable(onClickLabel = "Circle again") { haptics.tap(); onClose() }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.Image(ph.preview, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(if (region != null) "Searching this part" else "Searching this photo", color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
                    Text("Tap to circle again or crop", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                Text("Edit", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, modifier = Modifier.clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(horizontal = 12.dp, vertical = 5.dp))
            }
        }
        if (batch != null) BatchStrip(batch, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        // Results page style (Settings → Appearance → Results page): Compare shows two engines stacked.
        if (rs == ResultsStyles.COMPARE && engines.size > 1) {
            Column(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1).forEach { slot ->
                    val idx = if (slot == 0) pager.currentPage else compareB.let { if (it == pager.currentPage) (it + 1) % engines.size else it }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        engines.forEachIndexed { i, en ->
                            AppChip(selected = i == idx, onClick = {
                                haptics.tick()
                                if (slot == 0) uiScope.launch { pager.scrollToPage(i) } else compareB = i
                            }, label = en.title)
                        }
                    }
                    EnginePage(engines[idx], Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)))
                }
            }
        } else {
        // Swipe left/right between engines. Every page is kept alive, so all engines load at once.
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = engines.size,
            userScrollEnabled = rs == ResultsStyles.CARDS || Remote.config.feature("swipeTabs"),
            key = { engines[it].name },
            contentPadding = if (rs == ResultsStyles.CARDS) PaddingValues(horizontal = 22.dp) else PaddingValues(0.dp),
            pageSpacing = if (rs == ResultsStyles.CARDS) 10.dp else 0.dp,
            modifier = Modifier.weight(1f).fillMaxWidth().then(if (rs == ResultsStyles.THUMB) Modifier else Modifier.navigationBarsPadding()),
        ) { page ->
            val e = engines[page]
            EnginePage(e, if (rs == ResultsStyles.CARDS) Modifier.fillMaxSize().padding(bottom = 10.dp).clip(RoundedCornerShape(20.dp)) else Modifier.fillMaxSize())
        }
        }
        if (rs == ResultsStyles.THUMB) Column(Modifier.background(Bg).navigationBarsPadding().padding(top = 6.dp, bottom = 6.dp)) {
            EngineSwitchTabs()
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) { ActionIcons() }
        }
    }
    // Floating parts (Full screen: engine switch; Floating dock: actions that hide while you scroll).
    if (rs == ResultsStyles.FULL && engines.size > 1) Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)) { FloatingEngineSwitch() }
    if (rs == ResultsStyles.DOCK) androidx.compose.animation.AnimatedVisibility(
        dockShown, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it }, exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it },
    ) {
        Row(
            Modifier.clip(CircleShape).background(if (Palette.dark) Color(0xFF2B2B2B) else DialogBg)
                .border(1.dp, if (Palette.dark) Color(0xFF393939) else MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { ActionIcons() }
    }
    if (offline) Column(
        Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyState("You're offline", "Trace needs the internet to search Google, Bing and Yandex. Check Wi-Fi or mobile data.", LineIcons.Link, fill = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ClaudeButton("Back", { haptics.tap(); onClose() }, Modifier.weight(1f), true, null, false)
            ClaudeButton("Try again", {
                haptics.tap()
                if (isOnline(ctx)) { offline = false; engines.forEach { restart(it) } }
                else Toast.makeText(ctx, "Still offline", Toast.LENGTH_SHORT).show()
            }, Modifier.weight(1f), true, LineIcons.Refresh, true)
        }
    }
    openItem?.let { item ->
        SavedPageScreen(
            Favorite("", System.currentTimeMillis(), item.site.ifBlank { item.title.take(40) }, item.href, engine.title, "", null),
            onBack = { openItem = null }, onSearchAgain = null,
        )
    }
    }

    if (saveDialog) {
        var name by remember { mutableStateOf(Store.collections().firstOrNull() ?: "Saved") }
        val existing = remember { Store.collections() }
        AppDialog(
            onDismiss = { saveDialog = false },
            title = "Save to favorites",
            confirm = "Save",
            onConfirm = {
                val wv = views[engine]
                val url = currentUrl(wv)
                if (url != null) {
                    Store.addFavorite(
                        title = wv?.title?.takeIf { it.isNotBlank() } ?: engine.title,
                        url = url,
                        engine = engine,
                        collection = name.trim().ifEmpty { "Saved" },
                        photo = query as? Query.Photo,
                    )
                    haptics.success()
                    Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show()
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
                AppTextField(name, { name = it }, placeholder = "Collection", label = "Collection")
            }
        }
    }
}

/** "Looks like…" card: on-device labels for the photo; tap one to search that word. */
@Composable
private fun SummaryCard(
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
            Text("Looks like", color = Muted, fontSize = 11.sp)
            if (l == null) {
                Shimmer(Modifier.padding(top = 6.dp).width(160.dp).height(22.dp))
            } else {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    l.forEach { label ->
                        if (IsIos) AppChip(false, { onLabel(label) }, label) else AssistChip(
                            onClick = { onLabel(label) },
                            label = { Text(label, fontSize = 13.sp) },
                            colors = AssistChipDefaults.assistChipColors(labelColor = Ink),
                            border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = Line),
                        )
                    }
                }
            }
        }
        AppIconButton(onClick = { hidden = true }) { Icon(LineIcons.Close, "Hide", tint = Muted) }
    }
}

/** Placeholder shapes shown while an engine's results are loading. */
@Composable
private fun ResultsSkeleton(title: String) {
    Column(Modifier.fillMaxSize().background(Bg).padding(16.dp)) {
        Text("Searching $title…", color = Muted, fontSize = 13.sp)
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

/** Turn a technical failure into words people understand. */
private fun friendly(e: Engine, msg: String): String = when {
    msg.contains("Unable to resolve host", true) || msg.contains("ERR_INTERNET", true) ||
        msg.contains("ERR_NAME_NOT_RESOLVED", true) -> "You seem to be offline"
    msg.contains("timeout", true) || msg.contains("TIMED_OUT", true) -> "${e.title} is taking too long"
    else -> "${e.title} couldn't search this photo"
}

private fun showError(wv: WebView, e: Engine, msg: String) {
    runCatching {
        wv.loadDataWithBaseURL(
            e.origin + Engine.ERROR_PATH, Engine.errorPage(friendly(e, msg), msg), "text/html", "utf-8", null,
        )
    }
}

private fun start(wv: WebView, e: Engine, q: Query, scope: CoroutineScope, upload: SharedUpload?) {
    when (q) {
        is Query.Photo -> {
            wv.loadDataWithBaseURL(
                e.stubUrl, e.uploadPage(q.jpeg, q.preview.width, q.preview.height), "text/html", "utf-8", null,
            )
            if (e.mode == Upload.FORM || upload == null) return
            scope.launch {
                try {
                    val up = upload.get()
                    val url = when (e.mode) {
                        Upload.VIA_HOSTED -> up.imageUrl?.let { e.linkSearch(it) }
                            ?: throw IllegalStateException("No public copy of the photo to search")
                        Upload.YANDEX_SOURCES -> up.sourcesUrl
                        // Yandex opens on "Sites" (where the picture appears); its own switch still has Similar images.
                        else -> if (Remote.config.feature("mergeSources", true)) up.sourcesUrl else up.resultsUrl
                    }
                    runCatching { wv.loadUrl(url) }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    showError(wv, e, ex.message ?: ex.toString())
                }
            }
        }
        is Query.Link -> wv.loadUrl(e.linkSearch(q.url))
    }
}

/** The phone's normal mobile-Chrome identity (without the WebView marker). */
fun browserUserAgent(ctx: Context): String =
    WebSettings.getDefaultUserAgent(ctx)
        .replace("; wv", "")
        .replace(Regex("""Version/[\d.]+ """), "")

private fun isStub(url: String?) =
    url == null || url.contains(Engine.STUB_PATH) || url.contains(Engine.ERROR_PATH) ||
        url.startsWith("about:") || url.startsWith("data:")

/** Don't let Back land on the local upload page — that would upload the photo again. */
private fun canGoBackSafely(wv: WebView): Boolean {
    val list = wv.copyBackForwardList()
    val i = list.currentIndex - 1
    return i >= 0 && !isStub(list.getItemAtIndex(i)?.url)
}

private fun currentUrl(wv: WebView?): String? = wv?.url?.takeUnless { isStub(it) }

/** Sends the photo to the first installed app in [pkgs], or to the share sheet when [pkgs] is empty. */
fun sendPhoto(ctx: Context, photo: Query.Photo, pkgs: List<String>): Boolean = runCatching {
    val f = java.io.File(java.io.File(ctx.filesDir, "store").apply { mkdirs() }, "share_photo.jpg")
    java.io.FileOutputStream(f).use { photo.bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    fun send() = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    if (pkgs.isEmpty()) {
        ctx.startActivity(Intent.createChooser(send(), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } else pkgs.any { pkg -> runCatching { ctx.startActivity(send().setPackage(pkg)) }.isSuccess }
}.getOrDefault(false)

fun openInBrowser(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun shareLink(ctx: Context, url: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@SuppressLint("SetJavaScriptEnabled")
private fun makeWebView(ctx: Context, events: PageEvents): WebView = WebView(ctx).apply {
    setBackgroundColor(Bg.toArgb())
    with(settings) {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        isAlgorithmicDarkeningAllowed = Palette.dark
        // Look like regular mobile Chrome so engines serve their full mobile site.
        userAgentString = browserUserAgent(ctx)
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) = events.onProgress(newProgress)
    }
    webViewClient = object : WebViewClient() {
        private var cleared = false

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            return when (uri.scheme) {
                "http", "https" -> {
                    // SafeSearch (Settings → Searching): engine pages always carry the chosen setting.
                    val safe = if (request.isForMainFrame && request.method == "GET") withSafeSearch(uri.toString()) else null
                    if (safe != null) { view.loadUrl(safe); true } else false
                }
                "trace" -> { events.onRetry(); true }
                "intent" -> {
                    // e.g. Google trying to hand off to its app: stay here, use the web fallback.
                    runCatching {
                        val i = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                        i.getStringExtra("browser_fallback_url")?.let { view.loadUrl(it) }
                    }
                    true
                }
                else -> {
                    runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    true
                }
            }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) events.onFailed(error.description?.toString() ?: "Network error")
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
            // Pages reached by an upload (a POST) or a redirect: reopen them with the SafeSearch setting.
            val safe = url?.let { withSafeSearch(it) }
            if (safe != null) { view.stopLoading(); view.loadUrl(safe) }
        }

        override fun onPageFinished(view: WebView, url: String?) {
            if (url != null && url.contains(Engine.ERROR_PATH)) { events.onReady(); return }
            if (!isStub(url)) {
                if (!cleared) { view.clearHistory(); cleared = true }
                events.onReady()
            }
        }
    }
}


/**
 * Watches touches on a results page (without taking them) and reports a deliberate sideways swipe:
 * at least 28% of the width, three times more sideways than up/down, within half a second, and not
 * starting on a part of the page that scrolls sideways by itself. features.swipeEngines = false turns it off.
 */
private class SwipeWatcher(ctx: Context, private val wv: WebView, private val onSwipe: (Int) -> Unit) : android.widget.FrameLayout(ctx) {
    private var downX = 0f
    private var downY = 0f
    private var downT = 0L
    private var blocked = false
    private var done = false
    private var multi = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (Remote.config.feature("swipeEngines", true)) watch(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun watch(ev: android.view.MotionEvent) {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = ev.x; downY = ev.y; downT = ev.eventTime; blocked = false; done = false; multi = false
                val d = resources.displayMetrics.density
                val js = "(function(x,y){var e=document.elementFromPoint(x,y);while(e&&e!==document.body&&e!==document.documentElement){" +
                    "var s=getComputedStyle(e);if((s.overflowX=='auto'||s.overflowX=='scroll'||s.overflowX=='overlay')&&e.scrollWidth>e.clientWidth+4)return true;" +
                    "e=e.parentElement;}return false;})(${ev.x / d},${ev.y / d})"
                runCatching { wv.evaluateJavascript(js) { r -> if (r == "true") blocked = true } }
            }
            android.view.MotionEvent.ACTION_POINTER_DOWN -> multi = true // pinch zoom, not a swipe
            android.view.MotionEvent.ACTION_MOVE, android.view.MotionEvent.ACTION_UP -> {
                if (done || blocked || multi) return
                val dx = ev.x - downX
                val dy = ev.y - downY
                val quick = ev.eventTime - downT < 500
                if (quick && kotlin.math.abs(dx) > width * 0.28f && kotlin.math.abs(dx) > 3 * kotlin.math.abs(dy)) {
                    done = true
                    onSwipe(if (dx < 0) 1 else -1)
                }
            }
        }
    }
}

/** True on an engine's own pages (Google, Bing, Yandex), false on sites opened from the results. */
fun isEngineResultsUrl(url: String?): Boolean {
    val host = runCatching { android.net.Uri.parse(url ?: return false).host }.getOrNull()?.lowercase() ?: return false
    return listOf("google.", "bing.com", "yandex.", "ya.ru").any { host.contains(it) }
}

private const val PAUSE_MEDIA_JS = "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();m.muted=true}catch(e){}})"

/** YouTube, Instagram, Facebook, TikTok… results open straight in their app (if it's installed). */
fun openInItsApp(ctx: Context, url: String): Boolean {
    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return false
    val apps = listOf("youtube.com", "youtu.be", "instagram.com", "facebook.com", "fb.watch", "tiktok.com", "pinterest.com", "pin.it", "x.com", "twitter.com")
    if (apps.none { host == it || host.endsWith(".$it") }) return false
    return runCatching {
        val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)
        ctx.startActivity(i)
    }.isSuccess // no app installed: false, and it opens inside Trace instead
}

/**
 * SafeSearch for all three engines (Settings → Searching): 0 Strict, 1 Moderate, 2 Off.
 * Returns [url] with the engine's own setting added, or null if it already has it / isn't a search page.
 * The parameters can be changed over the air: texts.safe_GOOGLE = "safe=active|-|safe=off" ("-" = leave as is).
 */
fun withSafeSearch(url: String): String? {
    val level = Palette.safeSearch
    val u = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return null
    val host = u.host?.lowercase() ?: return null
    val path = u.path.orEmpty()
    val engine = when {
        host.contains("google.") && path.startsWith("/search") -> "GOOGLE"
        host.contains("bing.com") && (path.startsWith("/images") || path.startsWith("/search") || path.startsWith("/visualsearch")) -> "BING"
        (host.contains("yandex.") || host == "ya.ru") && (path.startsWith("/images") || path.startsWith("/search")) -> "YANDEX"
        else -> return null
    }
    val spec = Remote.config.text("safe_$engine", when (engine) {
        "GOOGLE" -> "safe=active|-|safe=off"
        "BING" -> "adlt=strict|-|adlt=off" // Moderate is Bing's default: add nothing, so its pages never reload
        else -> "family=yes|-|family=no"
    }).split("|").getOrNull(level)?.trim() ?: return null
    if (spec == "-" || spec.isEmpty()) return null
    val key = spec.substringBefore("="); val value = spec.substringAfter("=", "")
    if (u.getQueryParameter(key) == value) return null
    val b = u.buildUpon().clearQuery()
    u.queryParameterNames.filter { it != key }.forEach { n -> u.getQueryParameters(n).forEach { v -> b.appendQueryParameter(n, v) } }
    b.appendQueryParameter(key, value)
    return b.build().toString()
}

/**
 * Yandex keeps its filter in the "yp" cookie (sp.family: 0 no filter, 1 moderate, 2 family) more reliably than in
 * the address, so it's set too. Bing's choice is also saved in its own cookie. Called before each search.
 */
fun applySafeSearchCookies() {
    val cm = android.webkit.CookieManager.getInstance()
    val level = Palette.safeSearch
    val family = when (level) { 0 -> 2; 1 -> 1; else -> 0 }
    val exp = 2147483647L
    if (Remote.config.feature("yandexFamilyCookie", true)) for (d in listOf("yandex.com", "yandex.ru", "ya.ru")) {
        cm.setCookie("https://$d", "yp=$exp.sp.family:$family; Domain=.$d; Path=/; Secure")
    }
    val adlt = when (level) { 0 -> "STRICT"; 1 -> "DEMOTE"; else -> "OFF" }
    cm.setCookie("https://www.bing.com", "SRCHHPGUSR=ADLT=$adlt; Domain=.bing.com; Path=/; Secure")
    cm.flush()
}

/** Results page styles to compare (Settings → Appearance → Results page). */
object ResultsStyles {
    const val CLASSIC = 0; const val FULL = 1; const val THUMB = 2; const val PHOTO = 3; const val COMPARE = 4; const val DOCK = 5; const val CARDS = 6
    val names = listOf("Classic", "Full screen", "Thumb zone", "Photo on top", "Compare", "Floating dock", "Card switcher")
}

/** True when the phone has a working internet connection. */
fun isOnline(ctx: Context): Boolean = runCatching {
    val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(true)

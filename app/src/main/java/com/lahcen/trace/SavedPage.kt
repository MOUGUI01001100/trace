package com.lahcen.trace

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.animateColorAsState

import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import android.content.Context
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * A saved page, opened inside Trace on the exact address it was saved at. It runs in the app's own
 * browser (same sign-in and cookies as the search), which is why engine pages still work here when
 * they open empty in Chrome. If the engine has forgotten the search, "Search again" runs it anew.
 */
/** Websites stay neutral like Claude's app: no orange accents (switches, loaders, selection), white instead. */
@Composable
fun SavedPageScreen(
    fav: Favorite, onBack: () -> Unit, onSearchAgain: (() -> Unit)?,
    fromResults: Boolean = false, photo: androidx.compose.ui.graphics.ImageBitmap? = null, pictureUrl: String? = null,
    stack: List<String> = emptyList(), count: Int = 0,
    // Opened from a link shared to Trace (no results behind it): the rail's top button closes instead.
    fromShare: Boolean = false,
) = MonoAccent { SavedPageContent(fav, onBack, onSearchAgain, fromResults, photo, pictureUrl, stack, count, fromShare) }


@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SavedPageContent(
    fav: Favorite, onBack: () -> Unit, onSearchAgain: (() -> Unit)?,
    // Opened from the results: clean floating controls, one big "Back to results" (other results are picked in
    // the grid, where the ads are), "Show my photo" (scrolls to the picture on the page) and the privacy shield.
    fromResults: Boolean = false, photo: androidx.compose.ui.graphics.ImageBitmap? = null, pictureUrl: String? = null,
    stack: List<String> = emptyList(), count: Int = 0,
    fromShare: Boolean = false,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var progress by remember { mutableIntStateOf(0) }
    var looksEmpty by remember { mutableStateOf(false) }
    // Concept 2: a shimmering page shape until the site draws its first content.
    var drawing by remember { mutableStateOf(false) }
    // The site's own colour (its theme colour, or the colour at the top of the page), for the bar behind the address.
    var siteColor by remember { mutableStateOf<Color?>(null) }
    fun readSiteColor(v: WebView) {
        v.evaluateJavascript(SITE_COLOR_JS) { raw ->
            val p = raw?.trim('"')?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
            if (p != null && p.size == 3) siteColor = Color(p[0], p[1], p[2])
        }
    }
    var failed by remember { mutableStateOf<String?>(null) }
    // The address actually shown, so a look-alike or a redirect to another site is easy to spot.
    var shownUrl by remember { mutableStateOf(fav.url) }
    // Whether the page itself has somewhere to go back to (Back goes there first, else back to the results).
    var canBack by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Where your photo is on the page, once found (null = not found yet, or not on this page).
    var photoAt by remember { mutableStateOf<Int?>(null) }
    val surface = cs.surface.toArgb()
    // The WebView is made one frame after the screen appears, so the top bar and the skeleton show at once
    // (making a WebView takes a moment; before, the whole screen stayed black meanwhile).
    var web by remember { mutableStateOf<WebView?>(null) }
    // A video playing full screen (the site's own fullscreen button): its view, and how to tell the site it closed.
    var fullView by remember { mutableStateOf<android.view.View?>(null) }
    var fullDone by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    // Pull down at the top of the page to reload it.
    val pull = remember { arrayOfNulls<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(1) }
    // Ads blocked on this page (only on sites, never on the engines' own result pages).
    var blocked by remember { mutableStateOf(0) }
    val blockAds = remember(fav.url) { Flags.adBlockSites && !isEngineResultsUrl(fav.url) }
    val cookieMode = remember { Prefs(ctx).cookieMode }
    // The site on screen (read on the network thread, so kept here rather than asked from the WebView there).
    val pageSite = remember { java.util.concurrent.atomic.AtomicReference(AdBlock.siteOf(fav.url)) }
    var blockerOff by remember { mutableStateOf(AdBlock.siteOf(fav.url) in AdBlock.paused) }
    val retried = remember { HashSet<String>() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(16)
        web = WebView(webContext(ctx)).apply {
            // White from the start, like Chrome: no dark empty page while the first site loads.
            setBackgroundColor(android.graphics.Color.WHITE)
            // Engine pages need their own session; other sites get no third-party (tracking) cookies.
            useBrowserSettings(ctx, surface, thirdPartyCookies = isEngineResultsUrl(fav.url))
            // window.open goes to onCreateWindow (where ad pop-ups are dropped) instead of replacing this page.
            settings.setSupportMultipleWindows(true)
            if (cookieMode != "leave" && androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT))
                runCatching { androidx.webkit.WebViewCompat.addDocumentStartJavaScript(this, consentFrameJs(cookieMode), setOf("*")) }
            // Video players inside frames (embedded YouTube, Vimeo, news players) may only go full screen when the frame
            // allows it: allow it on every frame as it's added, like Chrome does for most embeds.
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT))
                runCatching { androidx.webkit.WebViewCompat.addDocumentStartJavaScript(this, ALLOW_FULLSCREEN_JS, setOf("*")) }
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = object : WebChromeClient() {
                // Full-screen video: the site hands over its player view; Trace shows it over everything.
                override fun onShowCustomView(view: android.view.View, callback: CustomViewCallback) {
                    // A new full-screen request replaces any old one (one left behind used to block every next one).
                    fullDone?.let { runCatching { it.onCustomViewHidden() } }
                    fullView = view; fullDone = callback
                }
                override fun onHideCustomView() { fullView = null; fullDone = null }
                // Pop-ups and pop-unders (window.open): ad pop-ups are dropped. A pop-up you tapped that stays on the same
                // site (a login, a bigger picture) opens in this page instead.
                override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message): Boolean {
                    val from = view.url?.let { android.net.Uri.parse(it).host }
                    val probe = WebView(view.context)
                    probe.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                            val to = r.url.host
                            if (AppHandoff.handle(v.context, r.url, view.url, isUserGesture)) { v.post { runCatching { v.destroy() } }; return true }
                            // A link you tapped that opens a "new tab" (very common for links to other sites) opens here;
                            // pop-ups the page opened by itself, or to ad servers, are dropped.
                            if (isUserGesture && to != null && !AdBlock.blocks(to) && !FilterLists.blocks(to, AdBlock.siteKey(to) != AdBlock.siteKey(from))) view.loadUrl(r.url.toString())
                            else view.post { blocked++ }
                            v.post { runCatching { v.destroy() } }
                            return true
                        }
                    }
                    (resultMsg.obj as? WebView.WebViewTransport)?.webView = probe
                    resultMsg.sendToTarget()
                    return true
                }
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    progress = newProgress
                    if (newProgress >= 100) pull[0]?.isRefreshing = false
                    // Accept cookie walls as soon as the page is half loaded, not only at the very end.
                    if (newProgress >= 50) view.url?.takeIf { !isEngineResultsUrl(it) }?.let { view.evaluateJavascript(unlockPageJs(cookieMode), null) }
                }
            }
            val lastTap = longArrayOf(0L)
            webViewClient = object : WebViewClient() {
                // Ad blocker for opened sites: ad and tracking servers get an empty answer (counted for the top bar).
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                    if (!blockAds || request.isForMainFrame || pageSite.get() in AdBlock.paused || !AdBlock.blocksUrl(request.url, pageSite.get())) return null
                    view.post { blocked++ }
                    return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val scheme = request.url.scheme
                    // "Open in app" (X, Instagram…): the app on this page if installed, else the real Play Store app.
                    // Other apps' links never open by themselves: only after your tap.
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (request.hasGesture()) lastTap[0] = now
                    // A redirect right after your tap (t.co → app link) still counts as your tap; an ad's own redirect doesn't.
                    val tapped = request.hasGesture() || (request.isRedirect && now - lastTap[0] < 4_000)
                    // "Open the app" buttons that go through a deep-link redirector (TikTok's onelink.me, branch app.link…):
                    // these pages stay blank inside a website view. Open the site's own app on the page you were on instead.
                    if (isDeepLinkHop(request.url.host)) {
                        val page = appPageOf(view)
                        if (page != null && openInItsApp(view.context, page)) return true
                    }
                    if (AppHandoff.handle(view.context, request.url, view.url, tapped)) return true
                    if (scheme != "http" && scheme != "https") return true
                    if (!blockAds || !request.isForMainFrame || pageSite.get() in AdBlock.paused) return false
                    // Redirect ads: the page sends you to an ad server, or to another site by itself (no tap of yours).
                    val stop = AdBlock.blocks(request.url.host) ||
                        AdBlock.isHijack(view.url?.let { android.net.Uri.parse(it).host }, request.url.host, request.hasGesture(), request.isRedirect)
                    if (stop) view.post { blocked++ }
                    return stop
                }
                /**
                 * Many sites answer "error" (503, 403…) while still sending a full page: a busy server, a bot check
                 * that passes by itself, or a shop's own error page with its menus. Only cover the page with
                 * "This page didn't open" when it really stayed (almost) empty.
                 */
                fun showErrorIfBlank(view: WebView, msg: String) {
                    val at = view.url
                    scope.launch {
                        delay(1500)
                        if (view.url != at) return@launch
                        view.evaluateJavascript(AdBlock.TEXT_JS) { raw ->
                            val n = raw?.trim('"')?.toIntOrNull() ?: 0
                            if (n < 200 && view.url == at) {
                                failed = msg
                                Diagnostics.note(view.context, "site didn't open (${android.net.Uri.parse(at ?: "").host}): $msg")
                            }
                        }
                    }
                }
                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    // A deep-link page ("Open TikTok" → onelink.me…) that got here anyway (script or redirect): it never
                    // finishes inside Trace, so stop it, stay on the page you were on, and open the site's app there.
                    if (isDeepLinkHop(url?.let { android.net.Uri.parse(it).host })) {
                        val page = appPageOf(view)
                        view.stopLoading()
                        if (view.canGoBack()) view.goBack()
                        if (page != null) openInItsApp(view.context, page)
                        return
                    }
                    drawing = false; failed = null
                    if (url != null) { shownUrl = url; val site = AdBlock.siteOf(url); if (site != pageSite.get()) { pageSite.set(site); blocked = 0 }; blockerOff = site in AdBlock.paused }
                }
                override fun onPageCommitVisible(view: WebView, url: String?) {
                    // Like Chrome: under the page a white canvas, not Trace's dark one. Sites without their own dark
                    // look were drawn as dark text on Trace's dark background and looked "forced dark".
                    view.setBackgroundColor(android.graphics.Color.WHITE)
                    drawing = true; pull[0]?.isRefreshing = false; readSiteColor(view)
                }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                    // Say what really happened: offline, the site doesn't exist, or the site refused (works in a browser).
                    if (request.isForMainFrame) showErrorIfBlank(view, when {
                        !isOnline(view.context) -> str(R.string.check_your_connection_and_try_again)
                        error.errorCode == ERROR_HOST_LOOKUP -> str(R.string.site_not_found)
                        else -> str(R.string.site_refused_trace)
                    })
                }
                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                    if (request.isForMainFrame && response.statusCode >= 400) showErrorIfBlank(view, when (response.statusCode) {
                        404, 410 -> str(R.string.page_not_found)
                        401, 403, 429 -> str(R.string.site_refused_trace)
                        else -> str(R.string.the_site_answered_with_an_error, response.statusCode)
                    })
                }
                override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload); canBack = view.canGoBack()
                }
                // Engines forget old searches: if the page came back (almost) empty, offer to search again.
                override fun onPageFinished(view: WebView, url: String?) {
                    readSiteColor(view); view.postDelayed({ runCatching { readSiteColor(view) } }, 1500)
                    drawing = true
                    // Cookie walls that freeze the page: say no where the site offers it, and let the page scroll.
                    if (url != null && !isEngineResultsUrl(url)) view.evaluateJavascript(unlockPageJs(cookieMode), null)
                    val site = AdBlock.siteOf(url)
                    if (blockAds && site !in AdBlock.paused) {
                        view.evaluateJavascript(AdBlock.HIDE_JS, null)
                        // This site's own ad boxes, from the public lists (CSS only).
                        FilterLists.cssFor(site)?.let { view.evaluateJavascript(FilterLists.injectJs(it), null) }
                        // The page came back (almost) empty with ads blocked: the site hides its content until its
                        // ad or consent script runs. Switch the blocker off for this site and load it again, once.
                        scope.launch {
                            delay(3500)
                            view.evaluateJavascript(AdBlock.TEXT_JS) { raw ->
                                val n = raw?.trim('"')?.toIntOrNull() ?: return@evaluateJavascript
                                if (n < 200 && blocked > 0 && site !in retried) {
                                    retried += site; AdBlock.paused += site; blockerOff = true; blocked = 0; view.reload()
                                }
                            }
                        }
                    }
                    scope.launch {
                        delay(2500)
                        view.evaluateJavascript(EMPTY_JS) { raw -> looksEmpty = raw?.trim('"') == "empty" }
                    }
                }
            }
            loadUrl(fav.url)
        }
    }
    // Never leave the skeleton up forever on a slow site.
    // Look for your photo on the page by itself once the page shows, and again a little later for pictures
    // that load late; the button appears only when a real match is found.
    LaunchedEffect(drawing, web, pictureUrl) {
        if (!drawing) { photoAt = null; return@LaunchedEffect }
        val w = web ?: return@LaunchedEffect
        if (!fromResults || pictureUrl == null) return@LaunchedEffect
        for (wait in listOf(1_200L, 3_500L, 6_000L)) {
            delay(wait)
            findPhotoOnPage(w, pictureUrl, photo)?.let { photoAt = it; return@LaunchedEffect }
        }
        // Pictures that load only when scrolled to: look again after you scroll (a few times, then stop).
        var lastY = -1
        repeat(12) {
            delay(2_500)
            val y = w.scrollY
            if (y != lastY) { lastY = y; findPhotoOnPage(w, pictureUrl, photo)?.let { photoAt = it; return@LaunchedEffect } }
        }
    }
    LaunchedEffect(drawing, web) { if (!drawing && web != null) { delay(15_000); drawing = true } }
    DisposableEffect(Unit) { onDispose { web?.let { runCatching { it.stopLoading(); it.destroy() } } } }
    // Liquid split: the results bars split into the website's bars as it opens (0 → 1), and merge back
    // (1 → 0) before returning to the results. Springs, so it feels fluid rather than timed.
    val split = remember { Animatable(if (fromResults) 0f else 1f) }
    // The tapped result's place and picture (taken once): the page grows out of it and shrinks back into it.
    val morphFrom = remember { if (fromResults && !fromShare) OpenFrom.take() else (null to null) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (fromResults) split.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f)) }
    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                split.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 520f))
                onBack()
            }
        }
    }
    BackHandler { val w = web; if (w != null && w.canGoBack()) w.goBack() else if (fromResults) leave() else onBack() }
    // Back gesture preview (Android 14+): while the finger swipes, the page shrinks towards the result it came
    // from; letting go finishes it, swiping back out restores the page.
    androidx.activity.compose.PredictiveBackHandler(enabled = fromResults && !canBack && !leaving) { events ->
        try {
            events.collect { e -> split.snapTo(1f - 0.45f * e.progress) }
            leave()
        } catch (c: kotlin.coroutines.cancellation.CancellationException) {
            scope.launch { split.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 500f)) }
            throw c
        }
    }
    // Back while a video is full screen: leave full screen first (registered last, so it wins).
    BackHandler(enabled = fullView != null) { fullDone?.onCustomViewHidden(); fullView = null; fullDone = null }
    FullScreenVideo(fullView)
    val toggleBlocker: () -> Unit = {
        val site = pageSite.get()
        if (site in AdBlock.paused) AdBlock.paused -= site else AdBlock.paused += site
        blockerOff = site in AdBlock.paused; blocked = 0; web?.reload(); Unit
    }
    if (fromResults) {
        // Below the status bar (the floating controls used to sit under the clock).
        // Like Chrome: the status bar and the strip behind the address take the site's own colour, and the address
        // bar turns light on light sites (dark on dark ones). No black band.
        val band by androidx.compose.animation.animateColorAsState(siteColor ?: cs.surface, tween(250), label = "band")
        val lightSite = band.luminance() > 0.5f
        val act = androidx.activity.compose.LocalActivity.current
        androidx.compose.runtime.DisposableEffect(lightSite, act) {
            val win = act?.window
            val ctl = win?.let { androidx.core.view.WindowCompat.getInsetsController(it, it.decorView) }
            val was = ctl?.isAppearanceLightStatusBars
            ctl?.isAppearanceLightStatusBars = lightSite
            onDispose { if (was != null) ctl.isAppearanceLightStatusBars = was }
        }
        // The website covers the results completely: a tap anywhere on it (gaps in the top bar included) must never
        // reach the results' bar underneath (that opened "Save to favorites" or your photo).
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent() } // only catches taps: nothing is consumed, so the page scrolls as usual
        }.navigationBarsPadding()) {
            // The page grows out of the tapped result (and shrinks back into it) while the bars split and merge.
            MorphFrom(morphFrom.first, morphFrom.second, split.value) {
            Column(Modifier.fillMaxSize().background(band)) {
                Spacer(Modifier.statusBarsPadding().height(82.dp))
                // Thin white loading line, like Claude's.
                BrowserProgress(progress, failed == null)
                // Full height: the only control at the bottom is the small rail in the right corner, and it lifts
                // above anything the site pins to the bottom (cookie and ad notices, "OK", checkout bars).
                Box(Modifier.weight(1f).fillMaxWidth().background(if (failed == null) Color.White else cs.surface)) {
                    web?.let { w -> AndroidView(factory = { c -> pullToRefresh(c, w, pull) }, modifier = Modifier.fillMaxSize()) }
                    // While the site is still blank (Pinterest and other heavy sites draw late), the result's picture
                    // waits in the middle instead of an empty white page; it fades once the page is mostly loaded.
                    val waitPic = remember(pictureUrl) { pictureUrl?.let { thumbCache.get(it) } }
                    // "Loaded" isn't enough: sites like Pinterest finish loading and then draw for seconds more. The
                    // picture stays until the page shows real content (text or pictures), or 12 s at the most.
                    var hasContent by remember { mutableStateOf(false) }
                    LaunchedEffect(drawing, progress >= 80, web) {
                        val w = web
                        if (!drawing || progress < 80 || w == null || hasContent || waitPic == null) return@LaunchedEffect
                        val end = System.currentTimeMillis() + 12_000
                        while (!hasContent && System.currentTimeMillis() < end) {
                            // What the page really shows (text can be in the page but not drawn yet, as on Pinterest).
                            if (webShowsSomething(w)) hasContent = true
                            delay(600)
                        }
                        hasContent = true
                    }
                    val waitA by androidx.compose.animation.core.animateFloatAsState(
                        if (waitPic != null && failed == null && !(drawing && progress >= 80 && hasContent)) 1f else 0f, tween(260), label = "waitPic",
                    )
                    if (waitPic != null && waitA > 0.01f) Box(
                        Modifier.fillMaxSize().graphicsLayer { alpha = waitA }.background(Color.White).padding(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Its own shape, as large as the space allows (it was drawn at its small thumbnail size).
                        val ratio = (waitPic.width.toFloat() / waitPic.height.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
                        Box(Modifier.fillMaxWidth().aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f)) {
                            androidx.compose.foundation.Image(
                                waitPic, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)),
                            )
                            // A soft light sweeping across: it's loading, not frozen.
                            val sweep = androidx.compose.animation.core.rememberInfiniteTransition(label = "waitSweep")
                            val sx by sweep.animateFloat(-0.6f, 1.6f, androidx.compose.animation.core.infiniteRepeatable(tween(1400, easing = androidx.compose.animation.core.LinearEasing)), label = "sx")
                            Box(Modifier.matchParentSize().clip(RoundedCornerShape(18.dp)).drawBehind {
                                drawRect(androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                                    start = androidx.compose.ui.geometry.Offset(size.width * sx, 0f),
                                    end = androidx.compose.ui.geometry.Offset(size.width * sx + size.width * 0.5f, size.height),
                                ))
                            })
                        }
                    }
                    // Like Chrome: no cover while loading. The current page stays until the next one draws, and the
                    // thin line under the bar shows progress.
                    failed?.let { why ->
                        Column(Modifier.fillMaxSize().background(cs.surface).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            EmptyState(str(R.string.this_page_didn_t_open), why, LineIcons.Link, fill = false)
                            ClaudeButton(str(R.string.open_in_browser), { haptics.tap(); openInBrowser(ctx, web?.url ?: fav.url) }, Modifier.fillMaxWidth(), true, null, false)
                        }
                    }
                }
            }
            }
            Box(Modifier.statusBarsPadding()) {
            WebsiteTopBar(
                shownUrl, blocked, if (blockAds) blockerOff else null, light = lightSite,
                onBack = { val w = web; if (w != null && w.canGoBack()) w.goBack() else leave() },
                t = split.value,
                onToggleBlocker = toggleBlocker,
                onCopy = { copyLink(ctx, web?.url ?: fav.url) },
                onBrowser = { openInBrowser(ctx, web?.url ?: fav.url) },
                // Instagram, TikTok… open inside Trace; their own app is one tap away here.
                onApp = if (isAppSite(fav.url)) ({ openInItsApp(ctx, web?.let { appPageOf(it) } ?: fav.url); Unit }) else null,
            )
            }
            // Your photo, tiny, for the "Your photo" tag shown on the page.
            val thumbData = remember(photo) { photo?.let { tagThumb(it) } }
            // How much of the bottom right the site itself covers (fraction of the page height), so the rail can
            // sit just above it. Checked lightly, a few points only, while the page is open.
            var siteBottom by remember { mutableStateOf(0f) }
            LaunchedEffect(web) {
                val w = web ?: return@LaunchedEffect
                while (true) {
                    delay(600)
                    if (!w.isAttachedToWindow) continue
                    val f = CompletableDeferred<Float>()
                    w.evaluateJavascript(BOTTOM_COVER_JS) { r -> f.complete(r?.trim('"')?.toFloatOrNull() ?: 0f) }
                    siteBottom = f.await().coerceIn(0f, 0.6f)
                    // Pull to refresh only on pages that scroll as a whole. Many pages (video sites above all) scroll
                    // inside a box instead: there a pull down meant "scroll back up" and got stuck refreshing.
                    val r = CompletableDeferred<Boolean>()
                    w.evaluateJavascript(ROOT_SCROLLS_JS) { v -> r.complete(v == "true") }
                    pull[0]?.isEnabled = r.await()
                }
            }
            WebsiteRail(
                photo, Modifier.align(Alignment.BottomEnd),
                t = split.value,
                siteBottom = siteBottom,
                stack = stack, count = count,
                closeInstead = fromShare,
                onResults = { haptics.tap(); leave() },
                // Only offered once the photo's exact place on the page is known.
                onShowPhoto = photoAt?.let { i -> { haptics.tick(); web?.evaluateJavascript(scrollToPictureJs(i, thumbData, str(R.string.your_photo)), null); Unit } },
            )
        }
        return
    }
    Column(Modifier.fillMaxSize().background(cs.surface).navigationBarsPadding()) {
        ScreenBar(fav.title, onBack) {
            if (onSearchAgain != null) RoundIconButton(LineIcons.Refresh, str(R.string.search_again), { onSearchAgain() }, Modifier.padding(end = 8.dp))
            RoundIconButton(LineIcons.Link, str(R.string.open_in_browser), { openInBrowser(ctx, web?.url ?: fav.url) })
        }
        AddressLine(shownUrl, blocked, if (blockAds) blockerOff else null) { toggleBlocker() }
        // Thin white line while loading, like the results page.
        BrowserProgress(progress, failed == null)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            web?.let { w -> AndroidView(factory = { c -> pullToRefresh(c, w, pull) }, modifier = Modifier.fillMaxSize()) }
            failed?.let { why ->
                Column(
                    Modifier.fillMaxSize().background(cs.surface).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    EmptyState(str(R.string.this_page_didn_t_open), why, LineIcons.Link, fill = false)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ClaudeButton(str(R.string.open_in_browser), { haptics.tap(); openInBrowser(ctx, web?.url ?: fav.url) }, Modifier.weight(1f), true, null, false)
                        ClaudeButton(str(R.string.try_again), { haptics.tap(); failed = null; drawing = false; web?.reload() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
                    }
                }
            }
            if (looksEmpty && onSearchAgain != null) Column(
                Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp)).background(Tok.popup)
                    .border(1.dp, Tok.popupLine, RoundedCornerShape(24.dp))
                    .padding(20.dp),
            ) {
                Text(str(R.string.this_search_has_expired), color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.Medium)
                Text(str(R.string.x_no_longer_keeps_this_page, fav.engine), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClaudeButton(str(R.string.not_now), { haptics.tap(); looksEmpty = false }, Modifier.weight(1f), true, null, false)
                    ClaudeButton(str(R.string.search_again), { haptics.success(); onSearchAgain() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
                }
            }
        }
    }
}

/**
 * Whether the website view shows anything but a blank page: a small copy of what it draws, with enough pixels
 * that aren't white. (The page's own text can't tell: some sites have it there but keep it invisible for seconds.)
 */
internal fun webShowsSomething(w: WebView): Boolean = runCatching {
    val bw = (w.width / 8).coerceAtLeast(1); val bh = (w.height / 8).coerceAtLeast(1)
    if (w.width == 0 || w.height == 0) return false
    val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp); c.scale(1f / 8f, 1f / 8f); c.translate(-w.scrollX.toFloat(), -w.scrollY.toFloat())
    w.draw(c)
    val px = IntArray(bw * bh); bmp.getPixels(px, 0, bw, 0, 0, bw, bh); bmp.recycle()
    val notWhite = px.count { p -> val r = (p shr 16) and 255; val g = (p shr 8) and 255; val b = p and 255; r + g + b < 700 }
    notWhite > px.size * 0.04f
}.getOrDefault(true)

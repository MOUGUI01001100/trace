package com.lahcen.trace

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

/** Where "Search this frame" sends a picture taken from a website's video (set by the app: a new photo search). */
object FrameSearch { var go: ((android.graphics.Bitmap) -> Unit)? = null }

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SavedPageContent(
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
            // Engine pages need their own session; other sites get no third-party (tracking) cookies.
            useBrowserSettings(ctx, surface, thirdPartyCookies = isEngineResultsUrl(fav.url))
            // window.open goes to onCreateWindow (where ad pop-ups are dropped) instead of replacing this page.
            settings.setSupportMultipleWindows(true)
            if (cookieMode != "leave" && androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT))
                runCatching { androidx.webkit.WebViewCompat.addDocumentStartJavaScript(this, consentFrameJs(cookieMode), setOf("*")) }
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = object : WebChromeClient() {
                // Full-screen video: the site hands over its player view; Trace shows it over everything.
                override fun onShowCustomView(view: android.view.View, callback: CustomViewCallback) {
                    if (fullView != null) { callback.onCustomViewHidden(); return }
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
                            if (n < 200 && view.url == at) failed = msg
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
                    if (request.isForMainFrame) showErrorIfBlank(view, str(R.string.check_your_connection_and_try_again))
                }
                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                    if (request.isForMainFrame && response.statusCode >= 400) showErrorIfBlank(view, str(R.string.the_site_answered_with_an_error, response.statusCode))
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
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (fromResults) split.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 230f)) }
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
            awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final).changes.forEach { it.consume() } } }
        }.navigationBarsPadding()) {
            // The page fades in over the results (and out again) while the bars split and merge.
            Column(Modifier.fillMaxSize().graphicsLayer { alpha = split.value.coerceIn(0f, 1f) }.background(band)) {
                Spacer(Modifier.statusBarsPadding().height(82.dp))
                // Thin white loading line, like Claude's.
                BrowserProgress(progress, failed == null)
                // Full height: the only control at the bottom is the small rail in the right corner, and it lifts
                // above anything the site pins to the bottom (cookie and ad notices, "OK", checkout bars).
                Box(Modifier.weight(1f).fillMaxWidth().background(cs.surface)) {
                    web?.let { w -> AndroidView(factory = { c -> pullToRefresh(c, w, pull) }, modifier = Modifier.fillMaxSize()) }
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
            // "Search a frame" in the ⋯ menu too (set below once a video is on screen).
            var frameAction by remember { mutableStateOf<(() -> Unit)?>(null) }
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
                onFrame = frameAction,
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
                }
            }
            // "Search this frame": the biggest video on screen. While it plays, a picture of it is kept every second
            // (the last 6), so a moment that just passed can still be picked. Pictures are taken of the screen
            // itself, so it works with streamed videos too (protected ones come out black and are refused).
            val act2 = androidx.activity.compose.LocalActivity.current
            var video by remember { mutableStateOf<VideoBox?>(null) }
            val frames = remember { ArrayDeque<android.graphics.Bitmap>() }
            var picking by remember { mutableStateOf<List<android.graphics.Bitmap>?>(null) }
            LaunchedEffect(web) {
                val w = web ?: return@LaunchedEffect
                if (FrameSearch.go == null) return@LaunchedEffect
                var tick = 0
                while (true) {
                    delay(500)
                    if (!w.isAttachedToWindow || picking != null) continue
                    val f = CompletableDeferred<String?>()
                    w.evaluateJavascript(VIDEO_JS) { f.complete(it) }
                    val v = VideoBox.parse(f.await())
                    video = v
                    if (v == null) { frames.clear(); continue }
                    if (v.playing && ++tick % 2 == 0) act2?.let { a ->
                        captureVideo(a, w, v, 720)?.takeUnless { isMostlyBlack(it) }?.let { b ->
                            frames.addLast(b); while (frames.size > 6) frames.removeFirst()
                        }
                    }
                }
            }
            val onFrameTap: () -> Unit = {
                val w = web; val v = video
                if (w != null && v != null && act2 != null) scope.launch {
                    haptics.tap()
                    w.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){try{v.pause()}catch(e){}})", null)
                    delay(150)
                    val now = captureVideo(act2, w, v, 1280)?.takeUnless { isMostlyBlack(it) }
                    val list = frames.toList() + listOfNotNull(now)
                    if (list.isEmpty()) Notice.show(str(R.string.this_video_can_t_be_captured)) else picking = list
                }
            }
            androidx.compose.runtime.SideEffect { frameAction = if (video != null) onFrameTap else null }
            if (picking == null) WebsiteRail(
                photo, Modifier.align(Alignment.BottomEnd),
                t = split.value,
                siteBottom = siteBottom,
                stack = stack, count = count,
                closeInstead = fromShare,
                onFrame = if (video != null) onFrameTap else null,
                onResults = { haptics.tap(); leave() },
                // Only offered once the photo's exact place on the page is known.
                onShowPhoto = photoAt?.let { i -> { haptics.tick(); web?.evaluateJavascript(scrollToPictureJs(i, thumbData, str(R.string.your_photo)), null); Unit } },
            )
            picking?.let { list ->
                BackHandler { picking = null }
                FramePicker(
                    list, Modifier.align(Alignment.BottomCenter),
                    onClose = { haptics.tap(); picking = null },
                    onSearch = { b -> haptics.success(); picking = null; FrameSearch.go?.invoke(b) },
                )
            }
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

/** The full address under the title: a lock for https, the site name in full colour and the rest dimmed. */
@Composable
private fun AddressLine(url: String, blocked: Int = 0, blockerOff: Boolean? = null, onBlocker: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val u = remember(url) { runCatching { android.net.Uri.parse(url) }.getOrNull() }
    val secure = u?.scheme == "https"
    val host = u?.host.orEmpty().removePrefix("www.")
    val rest = (u?.encodedPath.orEmpty() + (u?.encodedQuery?.let { "?$it" } ?: "")).take(200)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (secure) LineIcons.Lock else LineIcons.Info, if (secure) str(R.string.secure_connection) else str(R.string.not_secure),
            tint = if (secure) cs.onSurfaceVariant else Tok.warning, modifier = Modifier.size(14.dp),
        )
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                if (!secure) append(str(R.string.not_secure_2))
                pushStyle(androidx.compose.ui.text.SpanStyle(color = cs.onSurface)); append(host); pop()
                append(rest)
            },
            color = cs.onSurfaceVariant, fontSize = TextSize.Caption, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp).weight(1f, fill = false),
        )
        // How many ads and trackers the blocker stopped on this page.
        val green = if (Palette.dark) androidx.compose.ui.graphics.Color(0xFF6CCB94) else androidx.compose.ui.graphics.Color(0xFF2E7D4F)
        val note = when {
            blockerOff == true -> str(R.string.ad_blocker_off_here)
            blocked > 0 -> plural(R.plurals.ads_blocked, blocked)
            else -> null
        }
        if (note != null) Text(
            note, color = if (blockerOff == true) cs.onSurfaceVariant else green, fontSize = TextSize.Caption, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            maxLines = 1, modifier = Modifier.padding(start = 6.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                .clickable(onClickLabel = str(R.string.ad_blocker)) { onBlocker() }.padding(horizontal = 6.dp, vertical = 6.dp),
        )
    }
}

/** Concept 2: the shape of a page (title, big picture, lines, two cards) with a soft shimmer moving across. */
@Composable
fun PageSkeleton() {
    val cs = MaterialTheme.colorScheme
    val dark = Palette.dark
    val base = Tok.skeleton
    val shine = Tok.skeletonShine
    val t = rememberInfiniteTransition(label = "shimmer")
    val x: Float by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    @Composable
    fun Block(m: Modifier) = Box(m.clip(RoundedCornerShape(12.dp)).drawBehind {
        val w = size.width
        drawRect(androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(base, shine, base),
            start = androidx.compose.ui.geometry.Offset(w * x - w * 0.6f, 0f),
            end = androidx.compose.ui.geometry.Offset(w * x, size.height),
        ))
    })
    Column(Modifier.fillMaxSize().background(cs.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Block(Modifier.fillMaxWidth(0.6f).height(28.dp))
        Block(Modifier.fillMaxWidth().height(220.dp))
        Block(Modifier.fillMaxWidth(0.92f).height(14.dp))
        Block(Modifier.fillMaxWidth(0.78f).height(14.dp))
        Block(Modifier.fillMaxWidth(0.5f).height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Block(Modifier.weight(1f).height(110.dp))
            Block(Modifier.weight(1f).height(110.dp))
        }
    }
}

/** "empty" when a page has almost no pictures and almost no words (an expired search). */
private const val EMPTY_JS = """(function(){
  var imgs=[].slice.call(document.images).filter(function(i){return i.naturalWidth>60&&i.naturalHeight>60}).length;
  var words=(document.body&&document.body.innerText||'').trim().length;
  return (imgs<3&&words<400)?'empty':'ok';
})()"""

/**
 * Sites opened from the results: many show a cookie or sign-up wall that stops the page from scrolling.
 * Choose the most private answer when the wall offers one (only buttons inside a cookie / consent box or dialog,
 * by their exact words), and if the page is taller than the screen but its scrolling is switched off,
 * switch it back on. Runs a few times while the page settles.
 */
/**
 * Cookie banners and "open the app" walls on opened websites. mode (Settings → Cookie banners): "refuse" clicks
 * Reject / Necessary only where the banner offers it and accepts only when there is no way to refuse; "accept"
 * accepts; "leave" never touches cookie banners. "Open in the app" walls are always closed with their own ×.
 */
internal fun unlockPageJs(mode: String): String = UNLOCK_PAGE_JS.replace("__MODE__", mode.filter { it.isLetter() })

/**
 * Consent banners that live in a frame from another site (Sourcepoint, TrustArc, Quantcast…) can't be reached
 * from the page, so the same answer runs inside those frames, from the moment they start loading.
 */
internal fun consentFrameJs(mode: String): String =
    "(function(){if(window.top===window)return;if(!/consent|cmp|privacy|cookie|gdpr|privacy-mgmt|sp-prod|trustarc|quantcast|didomi|usercentrics|onetrust|cookiebot|sourcepoint|choice|truste|evidon/i.test(location.hostname+location.pathname))return;window.__traceFrame=1;})();" +
        unlockPageJs(mode).replace("if(window.__traceUnlock)return;", "if(window.__traceUnlock||(window.top!==window&&!window.__traceFrame))return;")

private const val UNLOCK_PAGE_JS = """(function(){try{
  if(window.__traceUnlock)return;window.__traceUnlock=1;
  var mode='__MODE__';
  // Cookie banners. Known consent tools are pressed by their own buttons; any other banner is found by its
  // words (cookie, consent, privacy…) on a floating box, dialog or consent frame, also inside shadow DOM.
  var known='#onetrust-accept-btn-handler,#accept-recommended-btn-handler,#didomi-notice-agree-button,#CybotCookiebotDialogBodyLevelButtonLevelOptinAllowAll,#CybotCookiebotDialogBodyButtonAccept,.cky-btn-accept,.cmplz-accept,#cookie_action_close_header,.qc-cmp2-summary-buttons button[mode=primary],button[data-testid=uc-accept-all-button],.fc-cta-consent,#L2AGLb,.sp_choice_type_11,#truste-consent-button,.osano-cm-accept-all,#gdpr-banner-accept,.cc-allow,.cc-accept,.cc-btn.cc-dismiss,#tarteaucitronPersonalize2,#tarteaucitronAllAllowed,#axeptio_btn_acceptAll,.iubenda-cs-accept-btn,.cmpboxbtnyes,#cn-accept-cookie,a[data-cookie-accept-all],.cm-btn-accept-all,[data-tid=banner-accept],#_evidon-accept-button,.moove-gdpr-infobar-allow-all,#shopify-pc__banner__btn-accept,#hs-eu-confirmation-button,button[data-hook=consent-banner-apply-button],#ez-accept-all,.sd-cmp-accept,#cookiescript_accept,.cookie-notice-accept,.js-cookie-accept,#wt-cli-accept-all-btn,.cookieconsent-accept,#accept-cookies,#acceptCookies,.accept-cookies';
  var knownReject='#onetrust-reject-all-handler,#didomi-notice-disagree-button,#CybotCookiebotDialogBodyButtonDecline,#CybotCookiebotDialogBodyLevelButtonLevelOptinDeclineAll,.cky-btn-reject,.cmplz-deny,button[data-testid=uc-deny-all-button],.fc-cta-do-not-consent,#W0wltc,.sp_choice_type_13,.osano-cm-denyAll,.cc-deny,#truste-consent-required,#tarteaucitronAllDenied2,#tarteaucitronAllDenied,#axeptio_btn_dismiss,.iubenda-cs-reject-btn,.cmpboxbtnno,#cn-refuse-cookie,a[data-cookie-refuse],.cm-btn-decline,[data-tid=banner-decline],#_evidon-decline-button,.moove-gdpr-infobar-reject-btn,#shopify-pc__banner__btn-decline,#hs-eu-decline-button,button[data-hook=consent-banner-decline-button],#ez-reject-all,.sd-cmp-refuse,#cookiescript_reject,#wt-cli-reject-btn,.qc-cmp2-summary-buttons button[mode=secondary],button[name=reject],button.reject-all';
  var ACC=/^(accept|i accept|agree|i agree|allow( all)?( cookies)?|got it|ok(ay)?|understood|i understand|tout accepter|accepter|j.accepte|oui,? j.accepte|d.accord|alle (akzeptieren|zulassen|erlauben)|akzeptieren|zustimmen|einverstanden|aceptar|acepto|accetta|accetto|aceitar|accepteren|zaakceptuj|kabul et|tamam|قبول|موافق|أوافق|принять|согласен)/i;
  var REJ=/^(reject|decline|deny|refuse|disagree|do not (accept|agree|consent)|don.t (accept|agree)|tout refuser|refuser|continuer sans|je refuse|alle ablehnen|ablehnen|nicht (zustimmen|einverstanden)|rechazar|no acepto|rifiuta|rifiuto|rejeitar|recusar|weigeren|odrzu|reddet|kabul etme|رفض|отклонить|отказаться)|(necessary|essential|required|functional)( cookies)? only|only (the )?(strictly )?(necessary|essential|required)|use (only )?(necessary|essential)|accept (only )?(necessary|essential|required)|without (accepting|agreeing)|nur (notwendige|erforderliche|essenzielle|technisch)|solo (necesarias|esenciales|necessari)|(uniquement|seulement) (les )?(n[ée]cessaires|essentiels)|yaln[ıi]zca (gerekli|zorunlu)|только необходимые/i;
  var COOKIE=/cookie|consent|gdpr|rgpd|privacy|interest-based|personali[sz]ed ads|targeted ads|annonces personnalis|datenschutz|privacidad|privacit|confidentialit|donn[ée]es|traceurs|[çc]erez|ki[şs]isel veri|ملفات تعريف|الكوكيز|الارتباط|الخصوصية|куки/i;
  var box='[id*=cookie i],[class*=cookie i],[id*=consent i],[class*=consent i],[class*=gdpr i],[id*=gdpr i],[id*=didomi],[id*=onetrust],[class*=cmp],[id*=cmp],[id*=tarteaucitron],[id*=axeptio],[class*=iubenda],[class*=privacy i],[id*=privacy i],[role=dialog],[aria-modal=true],[role=alertdialog]';
  var inFrame=!!window.__traceFrame,clicks=0;
  function label(b){return ((b.innerText||b.value||b.getAttribute('aria-label')||'')+'').trim().toLowerCase().replace(/[.!\u2713\u2714]/g,'').replace(/\s+/g,' ').trim();}
  function seen(b){return b.offsetParent!==null||(b.getClientRects&&b.getClientRects().length>0);}
  // Places to look: the page, open shadow DOM (Usercentrics…) and frames of the same site.
  var shadowCache=null,shadowAt=0;
  function roots(){var r=[document];
    // Shadow DOM hosts are looked up at most every 2 s (walking every element is the slow part).
    if(!shadowCache||Date.now()-shadowAt>2000){shadowCache=[];shadowAt=Date.now();
      var all=document.getElementsByTagName('*');for(var i=0;i<all.length&&i<4000;i++)if(all[i].shadowRoot)shadowCache.push(all[i].shadowRoot);}
    r=r.concat(shadowCache);
    [].slice.call(document.querySelectorAll('iframe')).forEach(function(f){try{if(f.contentDocument)r.push(f.contentDocument);}catch(e){}});
    return r;}
  function up(e){return e.parentElement||(e.parentNode&&e.parentNode.host)||null;}
  // A button belongs to a cookie banner when a floating box or dialog around it talks about cookies.
  function inBanner(b){if(inFrame)return true;
    for(var e=up(b),k=0;e&&e!==document.body&&k<16;e=up(e),k++){
      var st=getComputedStyle(e),floaty=st.position==='fixed'||st.position==='sticky'||(e.matches&&e.matches(box));
      if(floaty&&COOKIE.test((e.innerText||'').slice(0,2000)))return true;}
    return false;}
  function press(sel,re,R){
    if(clicks>=3)return false;
    for(var i=0;i<R.length;i++){var k=R[i].querySelectorAll(sel);for(var j=0;j<k.length;j++)if(seen(k[j])){k[j].click();clicks++;return true;}}
    for(var i2=0;i2<R.length;i2++){var bs=R[i2].querySelectorAll('button,a,[role=button],input[type=button],input[type=submit]');
      for(var j2=0;j2<bs.length;j2++){var b=bs[j2],t=label(b);
        if(t&&t.length<50&&re.test(t)&&seen(b)&&inBanner(b)){b.click();clicks++;return true;}}}
    return false;
  }
  // Last resort (after a few seconds): a banner nothing could answer is hidden. Hidden means no consent given.
  function hideBanners(R){var vw=innerWidth;
    R.forEach(function(r){[].slice.call(r.querySelectorAll('div,section,aside,dialog,form,footer,[role=dialog]')).forEach(function(e){
      if(!seen(e))return;var st=getComputedStyle(e);if(st.position!=='fixed'&&st.position!=='sticky'&&e.getAttribute('role')!=='dialog'&&e.getAttribute('aria-modal')!=='true')return;
      var rc=e.getBoundingClientRect();if(rc.width<vw*0.4||rc.height<30)return;
      var t=(e.innerText||'');if(t.length>3000||!COOKIE.test(t.slice(0,1500))||!e.querySelector('button,a,[role=button]'))return;
      e.style.setProperty('display','none','important');});});
  }
  // Light on the page: the places to look are found once per pass, the work stops once the banner is answered
  // (one more pass for two-step banners), and hiding is tried only twice.
  var cdone=false,after=0;
  function cookies(n){
    if(mode==='leave'||cdone)return;
    var R=roots(),hit=false;
    if(!(mode==='refuse'&&(hit=press(knownReject,REJ,R)))){
      // Refuse first when there is a way; accept only when it is the only way to close the banner.
      if(mode!=='refuse'||n>=3)hit=press(known,ACC,R);
    }
    if(hit)after=1;else if(after>0&&++after>2)cdone=true;
    if(!hit&&(n===5||n===7))hideBanners(R);
  }
  // "Open in the app" walls on any site (Instagram, TikTok, Reddit, Pinterest, Quora, news sites…): a floating
  // sheet, bar or dialog asking you to install or open the app. Trace presses its own "Not now" / "Continue in
  // browser" when there is one, else hides it, removes the dark backdrop and blur, and lets the page scroll again.
  var appWord=/open (in )?(the )?app|use (the )?app|get (the )?app|download (the )?app|install (the )?app|continue in (the )?app|see (more|this post|it) (in|on) (the )?(app|instagram|tiktok|reddit|pinterest)|better in the app|log in to (see|continue|view)|sign up to (see|continue|view)|ouvrir (dans )?l.app|télécharger l.app|continuer dans l.app|in der app öffnen|app öffnen|abrir (en )?la app|abrir no app|apri (nell.)?app|افتح التطبيق|حمّل التطبيق|تحميل التطبيق|открыть в приложении|uygulamada aç/i;
  var notNow=/^(not now|no thanks|no, thanks|maybe later|later|continue (in|on|with) (the )?(browser|web|website|mobile web)|stay (in|on) (the )?(browser|web)|use (the )?(website|web|browser)|go to (the )?website|continue to (the )?site|pas maintenant|non merci|plus tard|continuer (dans|sur) le navigateur|rester sur le web|nicht jetzt|später|ahora no|más tarde|agora não|non ora|ليس الآن|لاحقاً|не сейчас|şimdi değil|close|dismiss|fermer|✕|×)$/i;
  var storeLink='a[href*="play.google.com"],a[href*="apps.apple.com"],a[href*="itunes.apple.com"],a[href^="intent:"],a[href^="market:"],a[href*="app.link"],a[href*="onelink.me"],a[href*="adj.st"],a[href*="smart.link"]';
  function appWalls(){
    var vh=innerHeight,vw=innerWidth,all=document.body?document.body.getElementsByTagName('*'):[],hit=false;
    for(var i=0;i<all.length&&i<5000;i++){var e=all[i];if(e.offsetParent!==null)continue;
      var st=getComputedStyle(e);if(st.position!=='fixed'&&st.position!=='sticky'&&e.getAttribute('role')!=='dialog'&&e.getAttribute('aria-modal')!=='true')continue;
      if(st.display==='none'||st.visibility==='hidden')continue;
      var r=e.getBoundingClientRect();if(r.width<vw*0.4||r.height<36)continue;
      var txt=(e.innerText||'').slice(0,600);
      if(!(appWord.test(txt)||e.querySelector(storeLink)))continue;
      // The site's own way out first.
      var out=null;[].slice.call(e.querySelectorAll('button,a,[role=button],div[tabindex],span[tabindex]')).forEach(function(b){
        if(out)return;var t=((b.innerText||b.getAttribute('aria-label')||'')+'').trim();if(t&&t.length<40&&notNow.test(t))out=b;});
      if(!out)out=e.querySelector('[aria-label=Close i],[aria-label=Fermer i],[aria-label=Dismiss i],button[aria-label*=close i]');
      if(out){(out.closest('button,a,[role=button]')||out).click();}
      else e.style.setProperty('display','none','important');
      hit=true;
    }
    if(hit)window.__traceWall=Date.now();
    if(window.__traceWall&&Date.now()-window.__traceWall<30000)cleanBackdrops();
  }
  // What a removed wall leaves behind (checked on every pass for a while, as sites add it back): a see-through
  // grey or dark layer over the whole page (often the wall's own container), a blur or dimming on the page,
  // frozen scrolling, or taps switched off. Anything that covers the screen and shows little of its own goes.
  function alphaOf(c){var m=/rgba?\(([^)]+)\)/.exec(c||'');if(!m)return 0;var p=m[1].split(',');return p.length>3?parseFloat(p[3]):1;}
  function cleanBackdrops(){
    var vh=innerHeight,vw=innerWidth,all=document.body?document.body.getElementsByTagName('*'):[];
    for(var j=0;j<all.length&&j<5000;j++){var b=all[j];
      var bs=getComputedStyle(b);
      if(bs.filter&&/blur|brightness|grayscale/.test(bs.filter))b.style.setProperty('filter','none','important');
      if(bs.position!=='fixed'&&bs.position!=='absolute')continue;
      if(bs.display==='none'||bs.visibility==='hidden')continue;
      var br=b.getBoundingClientRect();if(br.width<vw*0.9||br.height<vh*0.85)continue;
      if(b.querySelector('video,iframe'))continue; // never a player
      var a=alphaOf(bs.backgroundColor),see=(a>0.02&&a<0.97)||parseFloat(bs.opacity)<0.97||(bs.backdropFilter&&bs.backdropFilter!=='none');
      var txt=(b.innerText||'').trim().length;
      // A screen-wide layer that is see-through, or blocks taps while showing almost nothing.
      if((see&&txt<200)||(txt<20&&b.children.length<3&&!b.querySelector('img,video,canvas,iframe')))
        b.style.setProperty('display','none','important');
    }
    [document.documentElement,document.body].forEach(function(x){if(!x)return;var xs=getComputedStyle(x);
      if(xs.overflow==='hidden'||xs.overflowY==='hidden')x.style.setProperty('overflow','auto','important');
      if(x===document.body&&xs.position==='fixed')x.style.setProperty('position','static','important');
      if(parseFloat(xs.opacity)<1)x.style.setProperty('opacity','1','important');
      x.style.setProperty('pointer-events','auto','important');});
    // The page's main block, if the site switched taps off on it.
    [].slice.call(document.querySelectorAll('body > div, #root, #__next, main')).forEach(function(x){
      if(getComputedStyle(x).pointerEvents==='none')x.style.setProperty('pointer-events','auto','important');});
  }
  var runs=0;
  function run(){
    if(!inFrame&&document.body)appWalls();
    cookies(runs++);
    if(mode==='leave'||inFrame)return;
    var d=document.documentElement,b=document.body;if(!b)return;
    var H=Math.max(d.scrollHeight,b.scrollHeight);
    if(H>innerHeight+50)[d,b].forEach(function(e){
      var s=getComputedStyle(e);
      if(s.overflowY==='hidden'||s.overflow==='hidden')e.style.setProperty('overflow-y','auto','important');
      if(e===b&&s.position==='fixed'){e.style.setProperty('position','static','important');}
      e.style.setProperty('touch-action','auto','important');
    });
  }
  // A few passes spread over ~9 s (not every 450 ms), so the page itself loads and scrolls at full speed.
  run();[400,900,1600,2500,4000,6000,9000].forEach(function(t){setTimeout(run,t);});
  // Walls that show up later (after a few seconds, or on scrolling) are caught too, for 30 s.
  var last=0;try{new MutationObserver(function(){var now=Date.now();if(now-last<1500||now-window.__traceT0>30000)return;last=now;if(!inFrame&&document.body)appWalls();cookies(-1);}).observe(document.documentElement,{childList:true,subtree:true});window.__traceT0=Date.now();}catch(e){}
}catch(e){}})()"""

/** Glass-like surface for the floating controls over a website. */
@Composable
private fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val cs = MaterialTheme.colorScheme
    return this.shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
        .clip(shape).background(cs.surfaceContainerHigh.copy(alpha = 0.96f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), shape)
}

/** The results' card colours, so the website's bars are the same cards (Mirror). */
private val webCardBg: Color get() = Cards.bg
private val webBtnBg: Color get() = Cards.button
private val webEdge: Color get() = Cards.edge

@Composable
private fun Modifier.webCard(): Modifier = this
    .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
    .clip(CircleShape).background(webCardBg).border(1.dp, webEdge, CircleShape)

/**
 * Top of a website opened from the results, mirroring the results' floating card:
 * Back · site (icon, name, lock) · shield with the blocked count · More. With [t] (0 → 1) the pieces spring
 * outwards from the middle as the page opens (liquid split) and gather again on the way back.
 */
@Composable
private fun WebsiteTopBar(
    url: String, blocked: Int, blockerOff: Boolean?, onBack: () -> Unit, onToggleBlocker: () -> Unit, onCopy: () -> Unit, onBrowser: () -> Unit,
    onApp: (() -> Unit)? = null,
    t: Float = 1f,
    light: Boolean = false,
    onFrame: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    // On light sites the address bar is light with dark text; on dark sites it keeps Trace's dark card.
    val ink = if (light) Color(0xFF1A1A1A) else cs.onSurface
    val muted = if (light) Color(0xFF6E6C66) else cs.onSurfaceVariant
    val cardBg = if (light) Color(0xFFF1EFE8) else webCardBg
    val btnBg = if (light) Color(0xFFE6E3DB) else webBtnBg
    val edge = if (light) Color(0xFFE0DDD5) else webEdge
    val haptics = rememberHaptics()
    val d = androidx.compose.ui.platform.LocalDensity.current
    val u = remember(url) { runCatching { android.net.Uri.parse(url) }.getOrNull() }
    val host = u?.host.orEmpty().removePrefix("www.")
    val secure = u?.scheme == "https"
    val green = if (Palette.dark && !light) Color(0xFF7FD39B) else Color(0xFF2E7D4F)
    var menu by remember { mutableStateOf(false) }
    val k = t.coerceIn(0f, 1.2f)
    val g = 1f - k
    fun Modifier.piece(dx: Float) = graphicsLayer {
        translationX = with(d) { dx.dp.toPx() } * g
        val sc = 0.86f + 0.14f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc
        alpha = (k * 1.6f).coerceIn(0f, 1f)
    }
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 10.dp).fillMaxWidth().height(62.dp)
            .shadow(if (light) 0.dp else 14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
            .clip(CircleShape).background(cardBg).border(1.dp, edge, CircleShape).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.piece(40f).size(50.dp).clip(CircleShape).background(btnBg).clickable(onClickLabel = str(R.string.back)) { haptics.tap(); onBack() },
            contentAlignment = Alignment.Center,
        ) { Icon(LineIcons.Back, str(R.string.back), tint = ink, modifier = Modifier.size(21.dp)) }
        Row(Modifier.piece(14f).weight(1f).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SiteDot(host, 22, plain = true)
            Text(host, color = ink, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false))
            Icon(if (secure) LineIcons.Lock else LineIcons.Info, if (secure) str(R.string.secure_connection) else str(R.string.not_secure),
                tint = if (secure) muted else Tok.warning, modifier = Modifier.padding(start = 6.dp).size(13.dp))
        }
        // The privacy shield: light, like Save on the results card; tap for the ad blocker switch.
        Row(
            Modifier.piece(-14f).height(44.dp).clip(CircleShape).clickable(onClickLabel = str(R.string.ad_blocker)) { haptics.tick(); menu = true }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Shield, str(R.string.ad_blocker), tint = if (blockerOff == true) muted else green, modifier = Modifier.size(19.dp))
            if (blockerOff != true && blocked > 0) Text("$blocked", color = green, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp))
        }
        Box(Modifier.piece(-40f).padding(start = 4.dp)) {
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(btnBg).clickable(onClickLabel = str(R.string.more_options)) { haptics.tap(); menu = true },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.MoreH, str(R.string.more_options), tint = ink, modifier = Modifier.size(22.dp)) }
            androidx.compose.material3.DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = cs.surfaceContainerHigh) {
                if (blockerOff != null) androidx.compose.material3.DropdownMenuItem(
                    text = { Column {
                        Text(str(R.string.ad_blocker_on_this_site), fontSize = TextSize.Body)
                        Text(if (blockerOff) str(R.string.ad_blocker_off_here) else plural(R.plurals.ads_blocked, blocked), color = cs.onSurfaceVariant, fontSize = TextSize.Caption)
                    } },
                    trailingIcon = { androidx.compose.material3.Switch(checked = !blockerOff, onCheckedChange = { menu = false; onToggleBlocker() }) },
                    onClick = { menu = false; onToggleBlocker() },
                )
                androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.copy_link)) }, leadingIcon = { Icon(LineIcons.Link, null, Modifier.size(18.dp)) }, onClick = { menu = false; onCopy() })
                if (onApp != null) androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.open_in_app)) }, leadingIcon = { Icon(LineIcons.Phone, null, Modifier.size(18.dp)) }, onClick = { menu = false; onApp() })
                if (onFrame != null) androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.search_this_frame)) }, leadingIcon = { Icon(LineIcons.Lens, null, Modifier.size(18.dp)) }, onClick = { menu = false; onFrame() })
                androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.open_in_browser)) }, leadingIcon = { Icon(LineIcons.ChevronRight, null, Modifier.size(18.dp)) }, onClick = { menu = false; onBrowser() })
            }
        }
    }
}

/**
 * The website's control, opened from the results: the results bar morphs (t 0 → 1) into a small rail in the
 * bottom-right corner. On it: a tiny stack of your own results with their count (back to the results) and,
 * once your photo is found on the page, your photo. The first few times, it slides out its words ("Back to
 * results", "Show my photo") so new users learn it, then folds back to icons.
 * It springs up above anything the site pins to the bottom (siteBottom = covered fraction of the page).
 */
@Composable
private fun WebsiteRail(
    photo: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier, t: Float, siteBottom: Float,
    stack: List<String>, count: Int, onResults: () -> Unit, onShowPhoto: (() -> Unit)?,
    closeInstead: Boolean = false, onFrame: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val k = t.coerceIn(0f, 1f)
    val show = onShowPhoto != null
    // Each time a website opens, the rail says what its buttons do, then folds back to icons.
    var words by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(650); words = true; delay(3_200); words = false }
    // When a video shows up, its frame button says what it does for a moment too.
    var frameWords by remember { mutableStateOf(false) }
    val hasFrame = onFrame != null
    LaunchedEffect(hasFrame) { if (hasFrame) { delay(300); frameWords = true; delay(2_600); frameWords = false } else frameWords = false }
    val frameA by androidx.compose.animation.core.animateFloatAsState(if (frameWords || words) 1f else 0f, tween(220), label = "railFrameA")
    val wordsW by androidx.compose.animation.core.animateDpAsState(
        if (words || frameWords) 222.dp else 62.dp, spring(dampingRatio = 0.82f, stiffness = 260f), label = "railWords",
    )
    val wordsA by androidx.compose.animation.core.animateFloatAsState(if (words) 1f else 0f, tween(if (words) 260 else 160, delayMillis = if (words) 120 else 0), label = "railWordsA")
    val pageDp = (conf.screenHeightDp - 110).coerceAtLeast(300)
    val lift by androidx.compose.animation.core.animateDpAsState(
        if (siteBottom > 0.02f) maxOf(24f, pageDp * siteBottom + 14f).dp else 24.dp,
        spring(dampingRatio = 0.72f, stiffness = 380f), label = "railLift",
    )
    val railH by androidx.compose.animation.core.animateDpAsState(
        (62 + (if (show) 63 else 0) + (if (hasFrame) 63 else 0)).dp, spring(dampingRatio = 0.7f, stiffness = 360f), label = "railH",
    )
    val fullW = (conf.screenWidthDp - 20).dp
    val w = androidx.compose.ui.unit.lerp(fullW, wordsW, k)
    val h = androidx.compose.ui.unit.lerp(62.dp, railH, k)
    val bottom = androidx.compose.ui.unit.lerp(12.dp, lift, k)
    val corner = RoundedCornerShape(31.dp)
    val thumbs = remember(stack) { stack.mapNotNull { thumbCache.get(it) } }
    Box(
        modifier.padding(end = 10.dp, bottom = bottom).size(w, h)
            .shadow(14.dp, RoundedCornerShape(31.dp), clip = false)
            .clip(corner).background(webCardBg).border(1.dp, webEdge, corner),
    ) {
        // The bar's look while it is still wide (start of the morph, and on the way back).
        if (k < 0.6f) Row(
            Modifier.fillMaxSize().graphicsLayer { alpha = (1f - k / 0.45f).coerceIn(0f, 1f) }.clickable(onClick = onResults).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Several, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
            Text(str(R.string.back_to_results), color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
        }
        if (k > 0.3f) Column(
            Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = ((k - 0.35f) / 0.5f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.End,
        ) {
            if (onFrame != null) {
                RailRow(str(R.string.search_this_frame), frameA, Modifier.padding(top = 6.dp), onFrame) {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFFD97757)), contentAlignment = Alignment.Center) {
                        Icon(LineIcons.Lens, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Box(Modifier.padding(vertical = 6.dp).padding(end = 16.dp).width(26.dp).height(1.dp).background(webEdge))
            }
            val backLabel = if (closeInstead) str(R.string.close) else str(R.string.back_to_results)
            RailRow(backLabel, wordsA, if (onFrame != null) Modifier else Modifier.padding(top = 6.dp), onResults) {
                if (closeInstead) Icon(LineIcons.Close, null, tint = cs.onSurface, modifier = Modifier.size(19.dp))
                else ResultsStack(thumbs, count)
            }
            if (show) {
                Box(Modifier.padding(vertical = 6.dp).padding(end = 16.dp).width(26.dp).height(1.dp).background(webEdge))
                RailRow(str(R.string.show_my_photo), wordsA, Modifier, { onShowPhoto?.invoke() }) {
                    // Your photo: Trace's orange ring, so it never looks like the results mosaic above it.
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFFD97757)).padding(2.5.dp)) {
                        if (photo != null) androidx.compose.foundation.Image(photo, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                    }
                }
            }
        }
    }
}

/** One rail button: its words (while they're shown) to the left of a 46 dp round icon; the whole row taps. */
@Composable
private fun RailRow(label: String, wordsA: Float, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.padding(horizontal = 6.dp).height(50.dp).clip(CircleShape).springPress().clickable(onClick = onClick)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (wordsA > 0.01f) Text(
            label, color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
            modifier = Modifier.graphicsLayer { alpha = wordsA }.padding(start = 12.dp, end = 10.dp),
        )
        // Not clipped: the results count badge sits on the icon's edge (each icon rounds itself).
        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) { icon() }
    }
}

/** "Your results": a tiny 2×2 mosaic of your own result pictures (reads as "many") with their count; the grid
 *  icon when there are none. Kept inside the round button. */
@Composable
private fun ResultsStack(thumbs: List<androidx.compose.ui.graphics.ImageBitmap>, count: Int) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
        if (thumbs.isEmpty()) Icon(LineIcons.Several, null, tint = cs.onSurface, modifier = Modifier.size(19.dp))
        else Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (c in 0..1) {
                    val bmp = thumbs.getOrNull(r * 2 + c)
                    val m = Modifier.size(13.dp).clip(RoundedCornerShape(4.dp))
                    if (bmp != null) androidx.compose.foundation.Image(bmp, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = m)
                    else Box(m.background(webBtnBg))
                }
            }
        }
        if (count > 0) Box(
            Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 4.dp).height(15.dp).widthIn(min = 15.dp)
                .clip(CircleShape).background(Color(0xFFD97757)).border(1.5.dp, webCardBg, CircleShape).padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center,
        ) { Text(if (count > 99) "99+" else "$count", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 9.sp) }
    }
}

/** "Pick the moment": the pictures of the last seconds of the video (newest last, picked), then search one. */
@Composable
private fun FramePicker(frames: List<android.graphics.Bitmap>, modifier: Modifier, onClose: () -> Unit, onSearch: (android.graphics.Bitmap) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var sel by remember(frames) { mutableStateOf(frames.lastIndex) }
    val images = remember(frames) { frames.map { it.asImageBitmap() } }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(frames) { list.scrollToItem(frames.lastIndex.coerceAtLeast(0)) }
    Column(
        modifier.padding(horizontal = 10.dp, vertical = 16.dp).fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(24.dp), clip = false)
            .clip(RoundedCornerShape(24.dp)).background(webCardBg).border(1.dp, webEdge, RoundedCornerShape(24.dp))
            .padding(12.dp),
    ) {
        Text(str(R.string.pick_the_moment), color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        // The picked picture, big enough to check it's the right moment.
        androidx.compose.foundation.Image(
            images[sel], null, contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black),
        )
        androidx.compose.foundation.lazy.LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
            items(images.size) { i ->
                val on = i == sel
                androidx.compose.foundation.Image(
                    images[i], null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(64.dp, 44.dp).clip(RoundedCornerShape(8.dp))
                        .border(if (on) 2.5.dp else 0.dp, if (on) Color(0xFFD97757) else Color.Transparent, RoundedCornerShape(8.dp))
                        .graphicsLayer { alpha = if (on) 1f else 0.7f }.clickable { sel = i },
                )
            }
        }
        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).border(1.dp, webEdge, CircleShape).springPress().clickable(onClick = onClose)
                    .semantics { contentDescription = str(R.string.close) },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Close, null, tint = cs.onSurface, modifier = Modifier.size(18.dp)) }
            Row(
                Modifier.weight(1f).height(46.dp).clip(CircleShape).background(Color(0xFFD97757)).springPress().clickable { onSearch(frames[sel]) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(LineIcons.Lens, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text(str(R.string.search_this_frame), color = Color.White, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** The biggest video on screen, in the page's CSS pixels (cssW = the page's width), and whether it's playing. */
private class VideoBox(val x: Float, val y: Float, val w: Float, val h: Float, val playing: Boolean, val cssW: Float) {
    companion object {
        fun parse(r: String?): VideoBox? {
            val p = r?.trim('"')?.split(',')?.mapNotNull { it.toFloatOrNull() } ?: return null
            if (p.size < 6 || p[5] <= 0f) return null
            return VideoBox(p[0], p[1], p[2], p[3], p[4] > 0f, p[5])
        }
    }
}

private const val VIDEO_JS = """(function(){try{var vs=document.querySelectorAll('video'),W=innerWidth,H=innerHeight,best=null,ba=0;
for(var i=0;i<vs.length;i++){var v=vs[i];if(v.readyState<2)continue;var r=v.getBoundingClientRect();
var x=Math.max(0,r.left),y=Math.max(0,r.top),x2=Math.min(W,r.right),y2=Math.min(H,r.bottom);if(x2-x<80||y2-y<60)continue;
var a=(x2-x)*(y2-y);if(a>ba){ba=a;best=[x,y,x2-x,y2-y,(!v.paused&&!v.ended)?1:0]}}
if(!best||ba<W*H*0.06)return '';return best.join(',')+','+W}catch(e){return ''}})()"""

/** A picture of the video exactly as it shows on screen (the window's pixels), at most maxW wide. */
private suspend fun captureVideo(a: android.app.Activity, w: WebView, v: VideoBox, maxW: Int): android.graphics.Bitmap? {
    if (w.width <= 0 || v.cssW <= 0f) return null
    val loc = IntArray(2); w.getLocationInWindow(loc)
    val k = w.width / v.cssW
    val r = android.graphics.Rect(
        (loc[0] + v.x * k).toInt(), (loc[1] + v.y * k).toInt(),
        (loc[0] + (v.x + v.w) * k).toInt().coerceAtMost(loc[0] + w.width), (loc[1] + (v.y + v.h) * k).toInt().coerceAtMost(loc[1] + w.height),
    )
    if (r.width() < 40 || r.height() < 30) return null
    val bmp = android.graphics.Bitmap.createBitmap(r.width(), r.height(), android.graphics.Bitmap.Config.ARGB_8888)
    val ok = kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { c ->
        runCatching {
            android.view.PixelCopy.request(a.window, r, bmp, { res -> if (c.isActive) c.resumeWith(Result.success(res == android.view.PixelCopy.SUCCESS)) },
                android.os.Handler(android.os.Looper.getMainLooper()))
        }.onFailure { if (c.isActive) c.resumeWith(Result.success(false)) }
    }
    if (!ok) { bmp.recycle(); return null }
    if (bmp.width <= maxW) return bmp
    val s = android.graphics.Bitmap.createScaledBitmap(bmp, maxW, (bmp.height.toLong() * maxW / bmp.width).toInt().coerceAtLeast(1), true)
    bmp.recycle(); return s
}

/** Protected videos come out as a black picture: those can't be searched. */
private fun isMostlyBlack(b: android.graphics.Bitmap): Boolean {
    var dark = 0; var n = 0
    val sx = (b.width / 12).coerceAtLeast(1); val sy = (b.height / 12).coerceAtLeast(1)
    var y = sy / 2
    while (y < b.height) { var x = sx / 2; while (x < b.width) { val c = b.getPixel(x, y); if (((c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) < 30) dark++; n++; x += sx }; y += sy }
    return n > 0 && dark > n * 0.97
}

/** Deep-link redirectors used by "Open in app" buttons; inside a website view they never finish. */
private fun isDeepLinkHop(host: String?): Boolean {
    val h = host?.lowercase() ?: return false
    return listOf("onelink.me", "app.link", "page.link", "adj.st", "app.adjust.com", "sng.link", "smart.link", "go.link", "applink.tiktok.com")
        .any { h == it || h.endsWith(".$it") }
}

/** The last page in this website view that belongs to an app's site (the TikTok video, the post…), newest first. */
private fun appPageOf(w: WebView): String? {
    w.url?.takeIf { isAppSite(it) }?.let { return it }
    val list = runCatching { w.copyBackForwardList() }.getOrNull() ?: return null
    for (i in list.currentIndex downTo 0) list.getItemAtIndex(i)?.url?.takeIf { isAppSite(it) }?.let { return it }
    return null
}

private fun copyLink(ctx: Context, url: String) {
    runCatching {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("link", url))
        Notice.show(str(R.string.link_copied))
    }
}


/** While a site loads: its icon, softly breathing, and its name; calm like Claude's own loading. */
/** A browser's loading line: glides forward as the page loads, fills up, then fades away. */
@Composable
private fun BrowserProgress(progress: Int, show: Boolean) {
    val cs = MaterialTheme.colorScheme
    val loading = show && progress in 0..99
    val p by androidx.compose.animation.core.animateFloatAsState(
        if (loading) progress.coerceAtLeast(8) / 100f else 1f, tween(if (loading) 300 else 180), label = "loadLine",
    )
    val a by androidx.compose.animation.core.animateFloatAsState(if (loading) 1f else 0f, tween(if (loading) 0 else 350, delayMillis = if (loading) 0 else 150), label = "loadFade")
    Box(Modifier.fillMaxWidth().height(2.dp)) {
        Box(Modifier.fillMaxWidth(p).height(2.dp).graphicsLayer { alpha = a }.background(cs.onSurface))
    }
}



/** Every picture on the page big enough to matter, tagged so one can be scrolled to afterwards. */
private const val PAGE_PICTURES_JS = """(function(){try{var out=[];
  [].slice.call(document.images).forEach(function(im,i){var r=im.getBoundingClientRect();var w=Math.max(r.width,im.naturalWidth||0),h=Math.max(r.height,im.naturalHeight||0);
    var lazy=im.getAttribute('data-src')||im.getAttribute('data-lazy-src')||im.getAttribute('data-original')||((im.getAttribute('data-srcset')||im.getAttribute('srcset')||'').split(' ')[0]);
    var src=im.currentSrc||im.src||'';if(!src||src.indexOf('data:')==0)src=lazy||'';
    if(src&&src.indexOf('//')==0)src=location.protocol+src;else if(src&&src.indexOf('http')!=0){try{src=new URL(src,location.href).href}catch(e){}}
    if(w<90||h<90||!src||src.indexOf('data:')==0)return;im.setAttribute('data-trace-i',String(i));out.push({i:i,src:src,a:r.width*r.height});});
  out.sort(function(a,b){return b.a-a.a});return JSON.stringify(out.slice(0,14));}catch(e){return '[]'}})()"""

/** Your photo as a tiny JPEG data address (44 px), for the tag on the page. */
private fun tagThumb(photo: androidx.compose.ui.graphics.ImageBitmap): String? = runCatching {
    val b = photo.asAndroidBitmap()
    val s = 44f / maxOf(b.width, b.height)
    val small = android.graphics.Bitmap.createScaledBitmap(
        if (b.config == android.graphics.Bitmap.Config.HARDWARE) b.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else b,
        (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true,
    )
    val out = java.io.ByteArrayOutputStream()
    small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
    "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
}.getOrNull()

/**
 * Show my photo (concept E, small tag): scrolls softly to your photo and puts a small white "Your photo" tag with
 * your thumbnail in its corner. The page itself is left exactly as the site made it; the tag fades after 4 s.
 */
@Suppress("UNUSED_PARAMETER")
private fun scrollToPictureJs(i: Int, thumb: String?, label: String) = """(function(){try{
  // Show my photo: scroll to the picture and draw an orange outline around it (nothing else on top of it).
  var im=document.querySelector('[data-trace-i="$i"]');if(!im)return;
  im.scrollIntoView({behavior:'smooth',block:'center'});
  var old=document.getElementById('__traceTag');if(old)old.remove();
  setTimeout(function(){
    var r=im.getBoundingClientRect(),t=document.createElement('div');t.id='__traceTag';
    var rad=getComputedStyle(im).borderRadius||'0px';
    t.style.cssText='position:absolute;z-index:2147483647;left:'+(r.left+scrollX-4)+'px;top:'+(r.top+scrollY-4)+'px;width:'+(r.width+8)+'px;height:'+(r.height+8)+'px;'+
      'box-sizing:border-box;border:3px solid #D97757;border-radius:calc('+rad+' + 4px);pointer-events:none;opacity:0;'+
      'box-shadow:0 0 0 0 rgba(217,119,87,.55);transition:opacity .3s ease,box-shadow .7s ease';
    document.body.appendChild(t);
    requestAnimationFrame(function(){t.style.opacity='1';t.style.boxShadow='0 0 0 10px rgba(217,119,87,0)';});
    setTimeout(function(){t.style.opacity='0';setTimeout(function(){t.remove();},400);},5000);
  },550);
}catch(e){}})()"""

/**
 * Finds your photo on the page: each picture is compared with the result's picture (and your photo) the same way
 * "All" is sorted, on the phone. Gives the picture's mark only for a real match (near-identical), else null.
 */
private suspend fun findPhotoOnPage(wv: WebView, pictureUrl: String, photo: androidx.compose.ui.graphics.ImageBitmap?): Int? {
    val ctx = wv.context
    val raw = CompletableDeferred<String?>()
    wv.evaluateJavascript(PAGE_PICTURES_JS) { raw.complete(it) }
    val list = runCatching { org.json.JSONArray(org.json.JSONTokener(raw.await()).nextValue() as String) }.getOrNull() ?: return null
    if (list.length() == 0) return null
    val ua = browserUserAgent(ctx)
    val targets = listOfNotNull(loadThumb(pictureUrl, ua)?.asAndroidBitmap(), photo?.asAndroidBitmap())
    if (targets.isEmpty()) return null
    val tVec = withContext(kotlinx.coroutines.Dispatchers.Default) { targets.map { Similar.embed(ctx, it) } }
    val tHash = withContext(kotlinx.coroutines.Dispatchers.Default) { targets.map { runCatching { ImageHash.of(it) }.getOrNull() } }
    var best: Int? = null; var bestScore = 0f
    for (k in 0 until list.length()) {
        val o = list.getJSONObject(k)
        val bmp = loadThumb(o.getString("src"), ua)?.asAndroidBitmap() ?: continue
        val score = withContext(kotlinx.coroutines.Dispatchers.Default) {
            val v = Similar.embed(ctx, bmp)
            val h = runCatching { ImageHash.of(bmp) }.getOrNull()
            val byVec = tVec.mapNotNull { t -> if (t != null && v != null) Similar.cosine(t, v) else null }.maxOrNull() ?: 0f
            val near = tHash.any { t -> t != null && h != null && ImageHash.distance(t, h) <= ImageHash.SAME }
            // Same picture (copy or resize): hash nearly equal, or the picture model is very sure.
            if (near) 2f + byVec else if (byVec >= 0.86f) byVec else 0f
        }
        if (score > bestScore) { bestScore = score; best = o.getInt("i") }
    }
    return best
}


/** The page inside a pull-to-refresh: pulling down at the very top of the page reloads it. */
private fun pullToRefresh(
    ctx: Context, w: WebView, holder: Array<androidx.swiperefreshlayout.widget.SwipeRefreshLayout?>,
): android.view.View {
    (w.parent as? android.view.ViewGroup)?.removeView(w)
    return androidx.swiperefreshlayout.widget.SwipeRefreshLayout(ctx).apply {
        addView(w, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        setColorSchemeColors(if (Palette.dark) 0xFFF5F4EF.toInt() else 0xFF1F1E1D.toInt())
        setProgressBackgroundColorSchemeColor(if (Palette.dark) 0xFF353431.toInt() else 0xFFE4E1D8.toInt())
        // Only when the page itself is at the top (not while scrolling up inside it).
        setOnChildScrollUpCallback { _, _ -> w.scrollY > 0 || w.canScrollVertically(-1) }
        setOnRefreshListener { w.reload() }
        holder[0] = this
    }
}

/** A full-screen video from a website: over the whole screen, system bars hidden; turning the phone works. */
@Composable
private fun FullScreenVideo(view: android.view.View?) {
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    DisposableEffect(view) {
        if (view == null) return@DisposableEffect onDispose { }
        val decor = activity.window.decorView as android.view.ViewGroup
        val frame = android.widget.FrameLayout(activity).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            addView(view, android.widget.FrameLayout.LayoutParams(-1, -1, android.view.Gravity.CENTER))
        }
        decor.addView(frame, android.view.ViewGroup.LayoutParams(-1, -1))
        val bars = androidx.core.view.WindowCompat.getInsetsController(activity.window, decor)
        bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        val before = activity.requestedOrientation
        activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        onDispose {
            bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = before
            frame.removeAllViews(); decor.removeView(frame)
        }
    }
}


/** The site's colour: its theme colour if it sets one, else the colour at the top of the page, else the page's. "r,g,b". */
// Fraction of the page height that the site covers at the bottom-right corner with something pinned there
// (fixed or sticky: cookie and ad notices, checkout bars, chat buttons). Looks at a few points only.
private const val BOTTOM_COVER_JS = """(function(){try{var H=innerHeight,W=innerWidth,top=H;
var xs=[W-12,W-40,W-70];for(var a=0;a<xs.length;a++){for(var y=H-4;y>H*0.4;y-=24){var st=document.elementsFromPoint(xs[a],y),hit=null;
for(var i=0;i<st.length&&!hit;i++){var e=st[i],d=0;while(e&&e!==document.body&&e!==document.documentElement&&d<8){
if(!(e.id&&e.id.indexOf('__trace')===0)){var s=getComputedStyle(e);if((s.position==='fixed'||s.position==='sticky')&&s.visibility!=='hidden'&&+s.opacity>0.05){var r=e.getBoundingClientRect();
if(r.bottom>=H-24&&r.height<H*0.6&&r.height>6){hit=r;break}}}e=e.parentElement;d++}}
if(!hit)break;top=Math.min(top,hit.top);y=Math.min(y,hit.top)}}
return Math.max(0,(H-top)/H)}catch(e){return 0}})()"""

private const val SITE_COLOR_JS = """(function(){try{
  function rgb(c){var m=/rgba?\(([^)]+)\)/.exec(c||'');if(!m)return null;var p=m[1].split(',').map(parseFloat);if(p.length>3&&p[3]<0.9)return null;return p;}
  var c=null,m=document.querySelector('meta[name="theme-color"]:not([media]),meta[name="theme-color"]');
  if(m&&m.content&&document.body){var d=document.createElement('div');d.style.color=m.content;document.body.appendChild(d);c=rgb(getComputedStyle(d).color);d.remove();}
  if(!c){var e=document.elementFromPoint(innerWidth/2,4);while(e&&!c){c=rgb(getComputedStyle(e).backgroundColor);e=e.parentElement;}}
  if(!c&&document.body)c=rgb(getComputedStyle(document.body).backgroundColor);
  if(!c)c=rgb(getComputedStyle(document.documentElement).backgroundColor)||[255,255,255];
  return c.slice(0,3).map(Math.round).join(',');
}catch(e){return '';}})()"""

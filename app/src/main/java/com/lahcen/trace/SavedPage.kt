package com.lahcen.trace
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import android.content.Context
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
) = MonoAccent { SavedPageContent(fav, onBack, onSearchAgain, fromResults, photo, pictureUrl) }

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SavedPageContent(
    fav: Favorite, onBack: () -> Unit, onSearchAgain: (() -> Unit)?,
    // Opened from the results: clean floating controls, one big "Back to results" (other results are picked in
    // the grid, where the ads are), "Show my photo" (scrolls to the picture on the page) and the privacy shield.
    fromResults: Boolean = false, photo: androidx.compose.ui.graphics.ImageBitmap? = null, pictureUrl: String? = null,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var progress by remember { mutableIntStateOf(0) }
    var looksEmpty by remember { mutableStateOf(false) }
    // Concept 2: a shimmering page shape until the site draws its first content.
    var drawing by remember { mutableStateOf(false) }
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
    // Ads blocked on this page (only on sites, never on the engines' own result pages).
    var blocked by remember { mutableStateOf(0) }
    val blockAds = remember(fav.url) { Flags.adBlockSites && !isEngineResultsUrl(fav.url) }
    // The site on screen (read on the network thread, so kept here rather than asked from the WebView there).
    val pageSite = remember { java.util.concurrent.atomic.AtomicReference(AdBlock.siteOf(fav.url)) }
    var blockerOff by remember { mutableStateOf(AdBlock.siteOf(fav.url) in AdBlock.paused) }
    val retried = remember { HashSet<String>() }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        kotlinx.coroutines.delay(16)
        web = WebView(ctx).apply {
            IncognitoWeb.apply(this)
            setBackgroundColor(surface)
            with(settings) {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                isAlgorithmicDarkeningAllowed = Palette.dark
                userAgentString = browserUserAgent(ctx)
            }
            // Engine pages need their own session; other sites get no third-party (tracking) cookies.
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, isEngineResultsUrl(fav.url))
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    progress = newProgress
                    // Accept cookie walls as soon as the page is half loaded, not only at the very end.
                    if (newProgress >= 50) view.url?.takeIf { !isEngineResultsUrl(it) }?.let { view.evaluateJavascript(UNLOCK_PAGE_JS, null) }
                }
            }
            webViewClient = object : WebViewClient() {
                // Ad blocker for opened sites: ad and tracking servers get an empty answer (counted for the top bar).
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                    if (!blockAds || request.isForMainFrame || pageSite.get() in AdBlock.paused || !AdBlock.blocks(request.url.host)) return null
                    view.post { blocked++ }
                    return android.webkit.WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
                }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme != "http" && request.url.scheme != "https"
                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    drawing = false; failed = null
                    if (url != null) { shownUrl = url; val site = AdBlock.siteOf(url); if (site != pageSite.get()) { pageSite.set(site); blocked = 0 }; blockerOff = site in AdBlock.paused }
                }
                override fun onPageCommitVisible(view: WebView, url: String?) { drawing = true }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                    if (request.isForMainFrame) failed = str(R.string.check_your_connection_and_try_again)
                }
                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                    if (request.isForMainFrame && response.statusCode >= 400) failed = str(R.string.the_site_answered_with_an_error, response.statusCode)
                }
                // Engines forget old searches: if the page came back (almost) empty, offer to search again.
                override fun onPageFinished(view: WebView, url: String?) {
                    drawing = true
                    // Cookie walls that freeze the page: say no where the site offers it, and let the page scroll.
                    if (url != null && !isEngineResultsUrl(url)) view.evaluateJavascript(UNLOCK_PAGE_JS, null)
                    val site = AdBlock.siteOf(url)
                    if (blockAds && site !in AdBlock.paused) {
                        view.evaluateJavascript(AdBlock.HIDE_JS, null)
                        // The page came back (almost) empty with ads blocked: the site hides its content until its
                        // ad or consent script runs. Switch the blocker off for this site and load it again, once.
                        scope.launch {
                            kotlinx.coroutines.delay(3500)
                            view.evaluateJavascript(AdBlock.TEXT_JS) { raw ->
                                val n = raw?.trim('"')?.toIntOrNull() ?: return@evaluateJavascript
                                if (n < 200 && blocked > 0 && site !in retried) {
                                    retried += site; AdBlock.paused += site; blockerOff = true; blocked = 0; view.reload()
                                }
                            }
                        }
                    }
                    scope.launch {
                        kotlinx.coroutines.delay(2500)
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
            kotlinx.coroutines.delay(wait)
            findPhotoOnPage(w, pictureUrl, photo)?.let { photoAt = it; return@LaunchedEffect }
        }
        // Pictures that load only when scrolled to: look again after you scroll (a few times, then stop).
        var lastY = -1
        repeat(12) {
            kotlinx.coroutines.delay(2_500)
            val y = w.scrollY
            if (y != lastY) { lastY = y; findPhotoOnPage(w, pictureUrl, photo)?.let { photoAt = it; return@LaunchedEffect } }
        }
    }
    LaunchedEffect(drawing, web) { if (!drawing && web != null) { kotlinx.coroutines.delay(15_000); drawing = true } }
    DisposableEffect(Unit) { onDispose { web?.let { runCatching { it.stopLoading(); it.destroy() } } } }
    // Liquid split: the results bars split into the website's bars as it opens (0 → 1), and merge back
    // (1 → 0) before returning to the results. Springs, so it feels fluid rather than timed.
    val split = remember { androidx.compose.animation.core.Animatable(if (fromResults) 0f else 1f) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (fromResults) split.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.74f, stiffness = 230f)) }
    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                split.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 520f))
                onBack()
            }
        }
    }
    BackHandler { val w = web; if (w != null && w.canGoBack()) w.goBack() else if (fromResults) leave() else onBack() }
    val toggleBlocker: () -> Unit = {
        val site = pageSite.get()
        if (site in AdBlock.paused) AdBlock.paused -= site else AdBlock.paused += site
        blockerOff = site in AdBlock.paused; blocked = 0; web?.reload(); Unit
    }
    if (fromResults) {
        // Below the status bar (the floating controls used to sit under the clock).
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // The page fades in over the results (and out again) while the bars split and merge.
            Column(Modifier.fillMaxSize().graphicsLayer { alpha = split.value.coerceIn(0f, 1f) }.background(cs.surface)) {
                Spacer(Modifier.height(64.dp))
                // Thin white loading line, like Claude's.
                Box(Modifier.fillMaxWidth().height(2.dp)) {
                    if (progress in 0..99 && failed == null) Box(Modifier.fillMaxWidth((progress.coerceAtLeast(6) / 100f)).height(2.dp).background(cs.onSurface))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    web?.let { w -> AndroidView(factory = { w }, modifier = Modifier.fillMaxSize()) }
                    androidx.compose.animation.AnimatedVisibility(!drawing && failed == null, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut(tween(250))) { SiteLoading(shownUrl) }
                    failed?.let { why ->
                        Column(Modifier.fillMaxSize().background(cs.surface).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            EmptyState(str(R.string.this_page_didn_t_open), why, LineIcons.Link, fill = false)
                            ClaudeButton(str(R.string.open_in_browser), { haptics.tap(); openInBrowser(ctx, web?.url ?: fav.url) }, Modifier.fillMaxWidth(), true, null, false)
                        }
                    }
                }
            }
            WebsiteTopBar(
                shownUrl, blocked, if (blockAds) blockerOff else null,
                onBack = { val w = web; if (w != null && w.canGoBack()) w.goBack() else leave() },
                t = split.value,
                onToggleBlocker = toggleBlocker,
                onCopy = { copyLink(ctx, web?.url ?: fav.url) },
                onBrowser = { openInBrowser(ctx, web?.url ?: fav.url) },
                // Instagram, TikTok… open inside Trace; their own app is one tap away here.
                onApp = if (isAppSite(fav.url)) ({ openInItsApp(ctx, web?.url ?: fav.url); Unit }) else null,
            )
            WebsiteDock(
                photo, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
                t = split.value,
                onResults = { haptics.tap(); leave() },
                // Only offered once the photo's exact place on the page is known.
                onShowPhoto = photoAt?.let { i -> { haptics.tick(); web?.evaluateJavascript(scrollToPictureJs(i), null); Unit } },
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
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (progress in 0..99 && failed == null) Box(
                Modifier.fillMaxWidth((progress.coerceAtLeast(6) / 100f)).height(2.dp).background(cs.onSurface),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            web?.let { w -> AndroidView(factory = { w }, modifier = Modifier.fillMaxSize()) }
            androidx.compose.animation.AnimatedVisibility(
                !drawing && failed == null, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut(tween(250)),
            ) { PageSkeleton() }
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
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer")
    val x: Float by t.animateFloat(-1f, 2f, androidx.compose.animation.core.infiniteRepeatable(tween(1300, easing = androidx.compose.animation.core.LinearEasing)), label = "x")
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
internal const val UNLOCK_PAGE_JS = """(function(){try{
  if(window.__traceUnlock)return;window.__traceUnlock=1;
  // Cookie walls are accepted by themselves (fast, and they no longer hide under Trace's bottom buttons).
  var accept=['accept all','accept all cookies','accept cookies','accept','i accept','agree','i agree','agree and close','agree & close','allow all','allow all cookies','allow cookies','allow','got it','ok','okay','tout accepter','accepter','accepter et fermer','j\'accepte','oui, j\'accepte','alle akzeptieren','akzeptieren','zustimmen','einverstanden','aceptar','aceptar todo','aceptar todas','accetta','accetta tutto','accetto','aceitar','aceitar todos','accepteren','alles accepteren','zaakceptuj','kabul et','\u0642\u0628\u0648\u0644','\u0645\u0648\u0627\u0641\u0642','\u0623\u0648\u0627\u0641\u0642','\u043f\u0440\u0438\u043d\u044f\u0442\u044c','\u0441\u043e\u0433\u043b\u0430\u0441\u0435\u043d'];
  var known='#onetrust-accept-btn-handler,#accept-recommended-btn-handler,#didomi-notice-agree-button,#CybotCookiebotDialogBodyLevelButtonLevelOptinAllowAll,#CybotCookiebotDialogBodyButtonAccept,.cky-btn-accept,.cmplz-accept,#cookie_action_close_header,.qc-cmp2-summary-buttons button[mode=primary],button[data-testid=uc-accept-all-button],.fc-cta-consent,#L2AGLb,button[aria-label*=accept i][class*=cookie i],.sp_choice_type_11,#truste-consent-button,.osano-cm-accept-all,#gdpr-banner-accept,.cc-allow,.cc-accept,.cc-btn.cc-dismiss';
  var words=accept;
  var box='[id*=cookie i],[class*=cookie i],[id*=consent i],[class*=consent i],[class*=gdpr i],[id*=gdpr i],[id*=didomi],[id*=onetrust],[class*=cmp],[role=dialog],[aria-modal=true]';
  function run(){
    // "See this post in the app" walls (Instagram, Reddit, Pinterest…): close them with their own × button.
    [].slice.call(document.querySelectorAll('[role=dialog],[aria-modal=true]')).forEach(function(d){
      var t=(d.innerText||'').toLowerCase();
      if(t.indexOf('in the app')<0&&t.indexOf('open app')<0&&t.indexOf('dans l\'app')<0&&t.indexOf('get the app')<0)return;
      var x=d.querySelector('[aria-label=Close i],[aria-label=Fermer i],[aria-label=Dismiss i],button[aria-label*=close i]');
      if(x){(x.closest('button,[role=button]')||x).click();}
    });
    var hit=false;
    [].slice.call(document.querySelectorAll(known)).forEach(function(b){if(!hit&&b.offsetParent!==null){b.click();hit=true;}});
    // Consent frames inside an iframe of the same site (Sourcepoint, TCF…) are reached too.
    [].slice.call(document.querySelectorAll('iframe')).forEach(function(f){try{var dd=f.contentDocument;if(!dd)return;
      [].slice.call(dd.querySelectorAll(known+',button')).forEach(function(b){var t=(b.innerText||'').trim().toLowerCase();
        if(!hit&&(b.matches(known)||(t&&t.length<40&&words.indexOf(t)>=0))){b.click();hit=true;}});}catch(e){}});
    if(!hit)[].slice.call(document.querySelectorAll('button,a,[role=button],input[type=button],input[type=submit]')).forEach(function(b){
      var t=((b.innerText||b.value||'')+'').trim().toLowerCase().replace(/[.!\u2713\u2714]/g,'').trim();
      if(!hit&&t&&t.length<40&&words.indexOf(t)>=0&&b.offsetParent!==null&&b.closest(box)){b.click();hit=true;}
    });
    var d=document.documentElement,b=document.body;if(!b)return;
    var H=Math.max(d.scrollHeight,b.scrollHeight);
    if(H>innerHeight+50)[d,b].forEach(function(e){
      var s=getComputedStyle(e);
      if(s.overflowY==='hidden'||s.overflow==='hidden')e.style.setProperty('overflow-y','auto','important');
      if(e===b&&s.position==='fixed'){e.style.setProperty('position','static','important');}
      e.style.setProperty('touch-action','auto','important');
    });
  }
  run();var n=0,id=setInterval(function(){run();if(++n>=16)clearInterval(id);},450);
}catch(e){}})()"""

/** Glass-like surface for the floating controls over a website. */
@Composable
private fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val cs = MaterialTheme.colorScheme
    return this.shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
        .clip(shape).background(cs.surfaceContainerHigh.copy(alpha = 0.96f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), shape)
}

/** Top of a website opened from the results: back, the site (icon, name, lock), and the privacy shield. */
@Composable
private fun WebsiteTopBar(
    url: String, blocked: Int, blockerOff: Boolean?, onBack: () -> Unit, onToggleBlocker: () -> Unit, onCopy: () -> Unit, onBrowser: () -> Unit,
    onApp: (() -> Unit)? = null,
    t: Float = 1f,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val d = androidx.compose.ui.platform.LocalDensity.current
    val u = remember(url) { runCatching { android.net.Uri.parse(url) }.getOrNull() }
    val host = u?.host.orEmpty().removePrefix("www.")
    val secure = u?.scheme == "https"
    val green = if (Palette.dark) Color(0xFF7FD39B) else Color(0xFF2E7D4F)
    var menu by remember { mutableStateOf(false) }
    // Liquid split: one pill (the results' top bar) pulls apart into Back · site · shield. The pieces start
    // gathered in the middle and spring outwards; the joined pill fades as they separate.
    val k = t.coerceIn(0f, 1.2f)
    val gather = (1f - k)
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
    if (t < 0.999f) Box(
        Modifier.align(Alignment.Center).width((300f + 60f * k.coerceAtMost(1f)).dp).height((50f - 6f * k.coerceAtMost(1f)).dp)
            .graphicsLayer { alpha = (1f - k).coerceIn(0f, 1f) }.floating(CircleShape),
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.graphicsLayer {
                translationX = with(d) { 34.dp.toPx() } * gather; val sc = 0.86f + 0.14f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc
                alpha = (k * 1.6f).coerceIn(0f, 1f)
            }.size(44.dp).floating(CircleShape).clickable(onClickLabel = str(R.string.back)) { haptics.tap(); onBack() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(LineIcons.Back, str(R.string.back), tint = cs.onSurface, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.graphicsLayer { val sc = 0.9f + 0.1f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc; alpha = (k * 1.4f).coerceIn(0f, 1f) }
                .height(40.dp).floating(CircleShape).padding(start = 9.dp, end = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SiteDot(host, 22)
            Text(host, color = cs.onSurface, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).widthIn(max = 170.dp))
            Icon(if (secure) LineIcons.Lock else LineIcons.Info, if (secure) str(R.string.secure_connection) else str(R.string.not_secure),
                tint = if (secure) cs.onSurfaceVariant else Tok.warning, modifier = Modifier.padding(start = 6.dp).size(13.dp))
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.graphicsLayer {
            translationX = -with(d) { 34.dp.toPx() } * gather; val sc = 0.86f + 0.14f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc
            alpha = (k * 1.6f).coerceIn(0f, 1f)
        }) {
            Row(
                Modifier.height(44.dp).floating(CircleShape).clickable(onClickLabel = str(R.string.ad_blocker)) { haptics.tick(); menu = true }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.Shield, str(R.string.ad_blocker), tint = if (blockerOff == true) cs.onSurfaceVariant else green, modifier = Modifier.size(18.dp))
                if (blockerOff != true && blocked > 0) Text("$blocked", color = green, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp))
            }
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
                androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.open_in_browser)) }, leadingIcon = { Icon(LineIcons.ChevronRight, null, Modifier.size(18.dp)) }, onClick = { menu = false; onBrowser() })
            }
        }
    }
    }
}

/** Bottom of a website opened from the results: "Back to results" and, once found, "Show my photo". */
@Composable
private fun WebsiteDock(photo: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier, t: Float = 1f, onResults: () -> Unit, onShowPhoto: (() -> Unit)?) {
    val cs = MaterialTheme.colorScheme
    val d = androidx.compose.ui.platform.LocalDensity.current
    val k = t.coerceIn(0f, 1.2f)
    val show = onShowPhoto != null
    // Liquid split: the engine bar (a wide glass pill with its white highlight on the left) narrows into
    // "Back to results", while the white highlight drops out and slides right: it becomes "Show my photo"
    // when your photo was found, else it melts back into the bar.
    Box(modifier, contentAlignment = Alignment.Center) {
        if (t < 0.999f) {
            Box(
                Modifier.width((340f - 120f * k.coerceAtMost(1f)).dp).height(52.dp)
                    .graphicsLayer { alpha = (1f - k).coerceIn(0f, 1f) }.floating(CircleShape),
            )
            Box(
                Modifier.graphicsLayer {
                    val from = -140f; val to = if (show) 96f else -60f
                    translationX = with(d) { (from + (to - from) * k.coerceAtMost(1f)).dp.toPx() }
                    alpha = if (show) (1.6f - k).coerceIn(0f, 1f) else (1f - k * 1.4f).coerceIn(0f, 1f)
                }.width((52f + (if (show) 96f else 0f) * k.coerceAtMost(1f)).dp).height(44.dp).clip(CircleShape).background(cs.onSurface),
            )
        }
        Row(
            Modifier.graphicsLayer { alpha = ((k - 0.35f) * 1.6f).coerceIn(0f, 1f); val sc = 0.92f + 0.08f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.height(52.dp).floating(CircleShape).clickable(onClick = onResults).padding(start = 18.dp, end = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.Several, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
                Text(str(R.string.back_to_results), color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
            }
            // Found later: it drips out of the bar with a soft spring.
            androidx.compose.animation.AnimatedVisibility(
                show,
                enter = androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 320f), expandFrom = Alignment.Start) +
                    androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 320f), initialScale = 0.6f) +
                    androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.shrinkHorizontally(shrinkTowards = Alignment.Start) + androidx.compose.animation.fadeOut(),
            ) {
                Row(
                    Modifier.height(52.dp).shadow(10.dp, CircleShape).clip(CircleShape).background(cs.onSurface)
                        .clickable { onShowPhoto?.invoke() }.padding(start = 8.dp, end = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (photo != null) androidx.compose.foundation.Image(photo, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(36.dp).clip(CircleShape))
                    Text(str(R.string.show_my_photo), color = cs.surface, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

private fun copyLink(ctx: Context, url: String) {
    runCatching {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("link", url))
        android.widget.Toast.makeText(ctx, str(R.string.link_copied), android.widget.Toast.LENGTH_SHORT).show()
    }
}

/**
 * Scroll to the result's picture on the page and outline it: the image whose file name matches the result's
 * picture, else the biggest picture on the page (usually the product or the post).
 */
internal fun findPhotoJs(pictureUrl: String): String = """(function(src){try{
  var f=(src||'').split('?')[0].split('/').pop().toLowerCase(),best=null,bs=-1;
  [].slice.call(document.images).forEach(function(im){var r=im.getBoundingClientRect();if(r.width<80||r.height<80)return;
    var s=r.width*r.height/1e4,u=(im.currentSrc||im.src||'').toLowerCase();if(f.length>5&&u.indexOf(f)>=0)s+=1e4;if(s>bs){bs=s;best=im;}});
  if(!best)return 'none';
  best.scrollIntoView({behavior:'smooth',block:'center'});
  best.style.setProperty('outline','3px solid #FFFFFF','important');best.style.setProperty('box-shadow','0 0 0 9px rgba(0,0,0,.55)','important');best.style.setProperty('outline-offset','3px','important');
  return 'ok';
}catch(e){return 'err'}})(""" + org.json.JSONObject.quote(pictureUrl) + ")"

/** While a site loads: its icon, softly breathing, and its name; calm like Claude's own loading. */
@Composable
private fun SiteLoading(url: String) {
    val cs = MaterialTheme.colorScheme
    val host = remember(url) { runCatching { android.net.Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("") }
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "breathe")
    val a: Float by t.animateFloat(0.45f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(900), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    Column(Modifier.fillMaxSize().background(cs.surface), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.graphicsLayer { alpha = a; scaleX = 0.94f + 0.06f * a; scaleY = 0.94f + 0.06f * a }) { SiteDot(host, 44) }
        Text(host, color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.padding(top = 14.dp))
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

private fun scrollToPictureJs(i: Int) = """(function(){var im=document.querySelector('[data-trace-i="$i"]');if(!im)return;
  im.scrollIntoView({behavior:'smooth',block:'center'});
  im.style.setProperty('outline','3px solid #FFFFFF','important');im.style.setProperty('outline-offset','3px','important');im.style.setProperty('box-shadow','0 0 0 9px rgba(0,0,0,.55)','important');})()"""

/**
 * Finds your photo on the page: each picture is compared with the result's picture (and your photo) the same way
 * "All" is sorted, on the phone. Gives the picture's mark only for a real match (near-identical), else null.
 */
private suspend fun findPhotoOnPage(wv: WebView, pictureUrl: String, photo: androidx.compose.ui.graphics.ImageBitmap?): Int? {
    val ctx = wv.context
    val raw = kotlinx.coroutines.CompletableDeferred<String?>()
    wv.evaluateJavascript(PAGE_PICTURES_JS) { raw.complete(it) }
    val list = runCatching { org.json.JSONArray(org.json.JSONTokener(raw.await()).nextValue() as String) }.getOrNull() ?: return null
    if (list.length() == 0) return null
    val ua = browserUserAgent(ctx)
    val targets = listOfNotNull(loadThumb(pictureUrl, ua)?.asAndroidBitmap(), photo?.asAndroidBitmap())
    if (targets.isEmpty()) return null
    val tVec = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { targets.map { Similar.embed(ctx, it) } }
    val tHash = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { targets.map { runCatching { ImageHash.of(it) }.getOrNull() } }
    var best: Int? = null; var bestScore = 0f
    for (k in 0 until list.length()) {
        val o = list.getJSONObject(k)
        val bmp = loadThumb(o.getString("src"), ua)?.asAndroidBitmap() ?: continue
        val score = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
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

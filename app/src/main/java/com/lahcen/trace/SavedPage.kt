package com.lahcen.trace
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
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SavedPageScreen(fav: Favorite, onBack: () -> Unit, onSearchAgain: (() -> Unit)?) {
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
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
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
    LaunchedEffect(drawing, web) { if (!drawing && web != null) { kotlinx.coroutines.delay(15_000); drawing = true } }
    DisposableEffect(Unit) { onDispose { web?.let { runCatching { it.stopLoading(); it.destroy() } } } }
    BackHandler { val w = web; if (w != null && w.canGoBack()) w.goBack() else onBack() }
    Column(Modifier.fillMaxSize().background(cs.surface).navigationBarsPadding()) {
        ScreenBar(fav.title, onBack) {
            if (onSearchAgain != null) RoundIconButton(LineIcons.Refresh, str(R.string.search_again), { onSearchAgain() }, Modifier.padding(end = 8.dp))
            RoundIconButton(LineIcons.Link, str(R.string.open_in_browser), { openInBrowser(ctx, web?.url ?: fav.url) })
        }
        AddressLine(shownUrl, blocked, if (blockAds) blockerOff else null) {
            // Tap the blocker note: switch it off (or on again) for this site and reload.
            val site = pageSite.get()
            if (site in AdBlock.paused) AdBlock.paused -= site else AdBlock.paused += site
            blockerOff = site in AdBlock.paused; blocked = 0; web?.reload()
        }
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
  var words=['reject all','refuse all','reject','decline','only necessary','necessary only','tout refuser','refuser','continuer sans accepter','ablehnen','alle ablehnen','nur notwendige','rechazar todo','rifiuta tutto','\u0631\u0641\u0636','\u0631\u0641\u0636 \u0627\u0644\u0643\u0644'];
  var box='[id*=cookie i],[class*=cookie i],[id*=consent i],[class*=consent i],[class*=gdpr i],[id*=gdpr i],[id*=didomi],[id*=onetrust],[class*=cmp],[role=dialog],[aria-modal=true]';
  function run(){
    [].slice.call(document.querySelectorAll('button,a,[role=button]')).forEach(function(b){
      var t=(b.innerText||'').trim().toLowerCase();
      if(t&&t.length<40&&words.indexOf(t)>=0&&b.offsetParent&&b.closest(box))b.click();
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
  run();var n=0,id=setInterval(function(){run();if(++n>=10)clearInterval(id);},800);
}catch(e){}})()"""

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
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        kotlinx.coroutines.delay(16)
        web = WebView(ctx).apply {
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
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme != "http" && request.url.scheme != "https"
                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) { drawing = false; failed = null; if (url != null) shownUrl = url }
                override fun onPageCommitVisible(view: WebView, url: String?) { drawing = true }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                    if (request.isForMainFrame) failed = "Check your connection and try again."
                }
                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: android.webkit.WebResourceResponse) {
                    if (request.isForMainFrame && response.statusCode >= 400) failed = "The site answered with an error (${response.statusCode})."
                }
                // Engines forget old searches: if the page came back (almost) empty, offer to search again.
                override fun onPageFinished(view: WebView, url: String?) {
                    drawing = true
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
            if (onSearchAgain != null) RoundIconButton(LineIcons.Refresh, "Search again", { onSearchAgain() }, Modifier.padding(end = 8.dp))
            RoundIconButton(LineIcons.Link, "Open in browser", { openInBrowser(ctx, web?.url ?: fav.url) })
        }
        AddressLine(shownUrl)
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
                    EmptyState("This page didn't open", why, LineIcons.Link, fill = false)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ClaudeButton("Open in browser", { haptics.tap(); openInBrowser(ctx, web?.url ?: fav.url) }, Modifier.weight(1f), true, null, false)
                        ClaudeButton("Try again", { haptics.tap(); failed = null; drawing = false; web?.reload() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
                    }
                }
            }
            if (looksEmpty && onSearchAgain != null) Column(
                Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp)).background(if (Palette.dark) Color(0xFF262626) else DialogBg)
                    .border(1.dp, if (Palette.dark) Color(0xFF393939) else cs.outlineVariant, RoundedCornerShape(24.dp))
                    .padding(20.dp),
            ) {
                Text("This search has expired", color = cs.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text("${fav.engine} no longer keeps this page. Run the same photo again to get fresh results.", color = cs.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClaudeButton("Not now", { haptics.tap(); looksEmpty = false }, Modifier.weight(1f), true, null, false)
                    ClaudeButton("Search again", { haptics.success(); onSearchAgain() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
                }
            }
        }
    }
}

/** The full address under the title: a lock for https, the site name in full colour and the rest dimmed. */
@Composable
private fun AddressLine(url: String) {
    val cs = MaterialTheme.colorScheme
    val u = remember(url) { runCatching { android.net.Uri.parse(url) }.getOrNull() }
    val secure = u?.scheme == "https"
    val host = u?.host.orEmpty().removePrefix("www.")
    val rest = (u?.encodedPath.orEmpty() + (u?.encodedQuery?.let { "?$it" } ?: "")).take(200)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (secure) LineIcons.Lock else LineIcons.Info, if (secure) "Secure connection" else "Not secure",
            tint = if (secure) cs.onSurfaceVariant else Color(0xFFE5A50A), modifier = Modifier.size(14.dp),
        )
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                if (!secure) append("Not secure · ")
                pushStyle(androidx.compose.ui.text.SpanStyle(color = cs.onSurface)); append(host); pop()
                append(rest)
            },
            color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** Concept 2: the shape of a page (title, big picture, lines, two cards) with a soft shimmer moving across. */
@Composable
fun PageSkeleton() {
    val cs = MaterialTheme.colorScheme
    val dark = Palette.dark
    val base = if (dark) Color(0xFF1F1F1F) else Color(0xFFECEAE4)
    val shine = if (dark) Color(0xFF2E2E2E) else Color(0xFFF7F6F2)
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

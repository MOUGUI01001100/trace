package com.lahcen.trace
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
    val scope = rememberCoroutineScope()
    val web = remember {
        WebView(ctx).apply {
            setBackgroundColor(cs.surface.toArgb())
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
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme != "http" && request.url.scheme != "https"
                // Engines forget old searches: if the page came back (almost) empty, offer to search again.
                override fun onPageFinished(view: WebView, url: String?) {
                    scope.launch {
                        kotlinx.coroutines.delay(2500)
                        view.evaluateJavascript(EMPTY_JS) { raw -> looksEmpty = raw?.trim('"') == "empty" }
                    }
                }
            }
            loadUrl(fav.url)
        }
    }
    BackHandler { if (web.canGoBack()) web.goBack() else onBack() }
    Column(Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenBar(fav.title, onBack) {
            if (onSearchAgain != null) AppIconButton(onClick = { haptics.tap(); onSearchAgain() }) {
                Icon(LineIcons.Refresh, "Search again", tint = cs.onSurface)
            }
            AppIconButton(onClick = { haptics.tap(); openInBrowser(ctx, web.url ?: fav.url) }) {
                Icon(LineIcons.Link, "Open in browser", tint = cs.onSurface)
            }
        }
        if (progress in 1..99) WavyProgress(progress / 100f, Modifier.fillMaxWidth())
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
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

/** "empty" when a page has almost no pictures and almost no words (an expired search). */
private const val EMPTY_JS = """(function(){
  var imgs=[].slice.call(document.images).filter(function(i){return i.naturalWidth>60&&i.naturalHeight>60}).length;
  var words=(document.body&&document.body.innerText||'').trim().length;
  return (imgs<3&&words<400)?'empty':'ok';
})()"""

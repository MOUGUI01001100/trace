package com.lahcen.trace

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun ResultsScreen(query: Query, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val upload = remember(query) {
        (query as? Query.Photo)?.let { SharedUpload(scope, it.jpeg, browserUserAgent(ctx)) }
    }
    var engine by rememberSaveable { mutableStateOf(Engine.GOOGLE) }
    val progress = remember { mutableStateMapOf<Engine, Int>() }
    val views = remember { mutableMapOf<Engine, WebView>() }

    DisposableEffect(Unit) {
        onDispose { scope.cancel(); views.values.forEach { it.destroy() }; views.clear() }
    }

    fun viewFor(e: Engine): WebView = views.getOrPut(e) {
        makeWebView(ctx) { progress[e] = it }.also { start(it, e, query, scope, upload) }
    }

    BackHandler {
        val wv = views[engine]
        if (wv != null && canGoBackSafely(wv)) wv.goBack() else onClose()
    }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Ink)
            }
            Text(
                "Results",
                color = Ink, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { views[engine]?.let { upload?.reset(); start(it, engine, query, scope, upload) } }) {
                Icon(Icons.Default.Refresh, "Search again", tint = Muted)
            }
            IconButton(onClick = { currentUrl(views[engine])?.let { shareLink(ctx, it) } }) {
                Icon(Icons.Default.Share, "Share results", tint = Muted)
            }
            TextButton(onClick = { currentUrl(views[engine])?.let { openInBrowser(ctx, it) } }) {
                Text("Browser", color = Accent)
            }
        }

        TabRow(
            selectedTabIndex = engine.ordinal,
            containerColor = Bg,
            contentColor = Accent,
            divider = {},
        ) {
            Engine.entries.forEach { e ->
                Tab(
                    selected = e == engine,
                    onClick = { engine = e },
                    selectedContentColor = Ink,
                    unselectedContentColor = Muted,
                    text = { Text(e.title, fontSize = 14.sp) },
                )
            }
        }

        val p = progress[engine] ?: 0
        if (p in 1..99) {
            LinearProgressIndicator(
                progress = { p / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Accent,
                trackColor = Line,
            )
        } else {
            Spacer(Modifier.fillMaxWidth().height(2.dp).background(Line))
        }

        key(engine) {
            AndroidView(
                factory = { viewFor(engine).also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            )
        }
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
                        else -> up.resultsUrl
                    }
                    runCatching { wv.loadUrl(url) }
                } catch (ex: CancellationException) {
                    throw ex
                } catch (ex: Exception) {
                    runCatching {
                        wv.loadDataWithBaseURL(
                            e.stubUrl,
                            Engine.messagePage("${e.title} search failed.\n\n${ex.message ?: ex}"),
                            "text/html", "utf-8", null,
                        )
                    }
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
    url == null || url.contains(Engine.STUB_PATH) || url.startsWith("about:") || url.startsWith("data:")

/** Don't let Back land on the local upload page — that would upload the photo again. */
private fun canGoBackSafely(wv: WebView): Boolean {
    val list = wv.copyBackForwardList()
    val i = list.currentIndex - 1
    return i >= 0 && !isStub(list.getItemAtIndex(i)?.url)
}

private fun currentUrl(wv: WebView?): String? = wv?.url?.takeUnless { isStub(it) }

private fun openInBrowser(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun shareLink(ctx: Context, url: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@SuppressLint("SetJavaScriptEnabled")
private fun makeWebView(ctx: Context, onProgress: (Int) -> Unit): WebView = WebView(ctx).apply {
    setBackgroundColor(0xFF0A0B0E.toInt())
    with(settings) {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        isAlgorithmicDarkeningAllowed = true
        // Look like regular mobile Chrome so engines serve their full mobile site.
        userAgentString = browserUserAgent(ctx)
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) = onProgress(newProgress)
    }
    webViewClient = object : WebViewClient() {
        private var cleared = false

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            return when (uri.scheme) {
                "http", "https" -> false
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

        override fun onPageFinished(view: WebView, url: String?) {
            if (!cleared && !isStub(url)) {
                view.clearHistory()
                cleared = true
            }
        }
    }
}

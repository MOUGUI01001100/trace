package com.lahcen.trace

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
class BatchInfo(val index: Int, val total: Int, val onNext: () -> Unit)

/** Callbacks from one engine's web page back to the screen. */
private class PageEvents(
    val onProgress: (Int) -> Unit,
    val onReady: () -> Unit,
    val onRetry: () -> Unit,
    val onFailed: (String) -> Unit,
)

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
    val engines = remember { prefs.visibleEngines() }
    val webScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val uiScope = rememberCoroutineScope()
    val upload = remember(query) { (query as? Query.Photo)?.let { Uploads.forPhoto(it, browserUserAgent(ctx)) } }

    val pager = rememberPagerState(initialPage = engines.indexOf(prefs.firstEngine()).coerceAtLeast(0)) { engines.size }
    val engine = engines[pager.currentPage]
    val progress = remember { mutableStateMapOf<Engine, Int>() }
    val ready = remember { mutableStateListOf<Engine>() }
    val views = remember { mutableMapOf<Engine, WebView>() }
    val holders = remember { mutableMapOf<Engine, SwipeRefreshLayout>() }
    var menu by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    var celebrated by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { webScope.cancel(); views.values.forEach { it.destroy() }; views.clear(); holders.clear() }
    }

    fun restart(e: Engine) {
        val wv = views[e] ?: return
        ready.remove(e)
        upload?.reset()
        start(wv, e, query, webScope, upload)
    }

    fun holderFor(e: Engine): SwipeRefreshLayout = holders.getOrPut(e) {
        val events = PageEvents(
            onProgress = { p ->
                progress[e] = p
                if (p >= 100) holders[e]?.isRefreshing = false
            },
            onReady = {
                if (e !in ready) ready.add(e)
                if (!celebrated && e == engines[pager.currentPage]) { celebrated = true; haptics.success() }
            },
            onRetry = { restart(e) },
            onFailed = { msg -> if (e !in ready) ready.add(e); views[e]?.let { showError(it, e, msg) } },
        )
        val wv = makeWebView(ctx, events)
        views[e] = wv
        start(wv, e, query, webScope, upload)
        SwipeRefreshLayout(ctx).apply {
            setColorSchemeColors(Accent.toArgb())
            setProgressBackgroundColorSchemeColor(Card.toArgb())
            addView(wv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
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

    Column(Modifier.fillMaxSize().background(Bg)) {
        Column(Modifier.background(Glass).statusBarsPadding()) {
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
                IconButton(onClick = { haptics.tap(); withPage { saveDialog = true } }) {
                    Icon(Icons.Default.Star, "Save to favorites", tint = Accent)
                }
                Box {
                    IconButton(onClick = { haptics.tap(); menu = true }) {
                        Icon(Icons.Default.MoreVert, "More options", tint = Muted)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Search again") },
                            onClick = { menu = false; restart(engine) },
                        )
                        DropdownMenuItem(
                            text = { Text("Translate page (${prefs.translateLang.label})") },
                            leadingIcon = { Icon(TraceIcons.Translate, null) },
                            onClick = { menu = false; withPage { openInBrowser(ctx, translatePageUrl(it, prefs.translateLang)) } },
                        )
                        if (query is Query.Photo) {
                            DropdownMenuItem(
                                text = { Text("Copy text from photo") },
                                leadingIcon = { Icon(TraceIcons.Text, null) },
                                onClick = { menu = false; onOcr(query) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Share link") },
                            leadingIcon = { Icon(TraceIcons.Link, null) },
                            onClick = { menu = false; withPage { shareLink(ctx, it) } },
                        )
                        DropdownMenuItem(
                            text = { Text("Open in browser") },
                            onClick = { menu = false; withPage { openInBrowser(ctx, it) } },
                        )
                    }
                }
            }

            TabRow(
                selectedTabIndex = pager.currentPage,
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = Accent,
                divider = {},
            ) {
                engines.forEachIndexed { i, e ->
                    Tab(
                        selected = i == pager.currentPage,
                        onClick = { uiScope.launch { pager.animateScrollToPage(i) } },
                        selectedContentColor = Ink,
                        unselectedContentColor = Muted,
                        text = { Text(e.title, fontSize = 13.sp, maxLines = 1) },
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
        }

        if (query is Query.Photo && Remote.config.feature("summaryCard")) SummaryCard(query, source, region, onLabel = { label ->
            haptics.tap()
            views[engine]?.loadUrl("https://www.google.com/search?tbm=isch&q=" + URLEncoder.encode(label, "UTF-8"))
        })

        if (batch != null) {
            Row(
                Modifier.fillMaxWidth().background(Card).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Photo ${batch.index + 1} of ${batch.total}",
                    color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f),
                )
                if (batch.index < batch.total - 1) {
                    TextButton(onClick = { haptics.tap(); batch.onNext() }) { Text("Next photo", color = Accent) }
                }
            }
        }

        // Swipe left/right between engines. Every page is kept alive, so all engines load at once.
        HorizontalPager(
            state = pager,
            beyondViewportPageCount = engines.size,
            userScrollEnabled = Remote.config.feature("swipeTabs"),
            key = { engines[it].name },
            modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
        ) { page ->
            val e = engines[page]
            Box(Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { holderFor(e).also { (it.parent as? ViewGroup)?.removeView(it) } },
                    modifier = Modifier.fillMaxSize(),
                )
                if (e !in ready) ResultsSkeleton(e.title)
            }
        }
    }

    if (saveDialog) {
        var name by remember { mutableStateOf(Store.collections().firstOrNull() ?: "Saved") }
        val existing = remember { Store.collections() }
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            containerColor = Card,
            title = { Text("Save to favorites", color = Ink) },
            text = {
                Column {
                    if (existing.isNotEmpty()) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            existing.forEach { c ->
                                FilterChip(selected = c == name, onClick = { name = c }, label = { Text(c) })
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text("Collection") },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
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
                }) { Text("Save", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { saveDialog = false }) { Text("Cancel", color = Muted) }
            },
        )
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
            .clip(RoundedCornerShape(18.dp)).background(Card).padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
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
                        AssistChip(
                            onClick = { onLabel(label) },
                            label = { Text(label, fontSize = 13.sp) },
                            colors = AssistChipDefaults.assistChipColors(labelColor = Ink),
                            border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = Line),
                        )
                    }
                }
            }
        }
        IconButton(onClick = { hidden = true }) { Icon(Icons.Default.Close, "Hide", tint = Muted) }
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
                        else -> up.resultsUrl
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
                "http", "https" -> false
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

        override fun onPageFinished(view: WebView, url: String?) {
            if (url != null && url.contains(Engine.ERROR_PATH)) { events.onReady(); return }
            if (!isStub(url)) {
                if (!cleared) { view.clearHistory(); cleared = true }
                events.onReady()
            }
        }
    }
}

package com.lahcen.trace

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import java.net.URLEncoder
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

/** Shown on the results screen while working through several photos. */
class BatchInfo(val index: Int, val total: Int, val onNext: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    query: Query,
    onClose: () -> Unit,
    onOcr: (Query.Photo) -> Unit,
    batch: BatchInfo? = null,
) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val engines = remember { prefs.visibleEngines() }
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val upload = remember(query) {
        (query as? Query.Photo)?.let { SharedUpload(scope, it.jpeg, browserUserAgent(ctx)) }
    }
    var engine by rememberSaveable { mutableStateOf(prefs.firstEngine()) }
    val progress = remember { mutableStateMapOf<Engine, Int>() }
    val views = remember { mutableMapOf<Engine, WebView>() }
    var menu by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { scope.cancel(); views.values.forEach { it.destroy() }; views.clear() }
    }

    fun viewFor(e: Engine): WebView = views.getOrPut(e) {
        makeWebView(ctx) { progress[e] = it }.also { start(it, e, query, scope, upload) }
    }

    fun withPage(action: (String) -> Unit) {
        val url = currentUrl(views[engine])
        if (url == null) Toast.makeText(ctx, "Wait for the results to load", Toast.LENGTH_SHORT).show()
        else action(url)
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
            IconButton(onClick = { withPage { saveDialog = true } }) {
                Icon(Icons.Default.Star, "Save to favorites", tint = Accent)
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, "More", tint = Muted)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Search again") },
                        onClick = {
                            menu = false
                            views[engine]?.let { upload?.reset(); start(it, engine, query, scope, upload) }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Translate page (${prefs.translateLang.label})") },
                        onClick = { menu = false; withPage { openInBrowser(ctx, translatePageUrl(it, prefs.translateLang)) } },
                    )
                    if (query is Query.Photo) {
                        DropdownMenuItem(
                            text = { Text("Copy text from photo") },
                            onClick = { menu = false; onOcr(query) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Share link") },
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
            selectedTabIndex = engines.indexOf(engine).coerceAtLeast(0),
            containerColor = Bg,
            contentColor = Accent,
            divider = {},
        ) {
            engines.forEach { e ->
                Tab(
                    selected = e == engine,
                    onClick = { engine = e },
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
                    TextButton(onClick = batch.onNext) { Text("Next photo", color = Accent) }
                }
            }
        }

        key(engine) {
            AndroidView(
                factory = { viewFor(engine).also { (it.parent as? ViewGroup)?.removeView(it) } },
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            )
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
                                FilterChip(
                                    selected = c == name,
                                    onClick = { name = c },
                                    label = { Text(c) },
                                )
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

fun translatePageUrl(url: String, lang: TranslateLang): String =
    "https://translate.google.com/translate?sl=auto&tl=${lang.code}&u=" + URLEncoder.encode(url, "UTF-8")

fun translateTextUrl(text: String, lang: TranslateLang): String =
    "https://translate.google.com/?sl=auto&tl=${lang.code}&op=translate&text=" + URLEncoder.encode(text.take(4000), "UTF-8")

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

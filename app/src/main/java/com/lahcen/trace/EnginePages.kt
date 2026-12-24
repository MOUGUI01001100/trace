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

/* The engine web pages behind the results screen: set-up, upload start, errors and helpers. */

/** Callbacks from one engine's web page back to the screen. */
internal class PageEvents(
    var onProgress: (Int) -> Unit,
    var onReady: () -> Unit,
    var onRetry: () -> Unit,
    var onFailed: (String) -> Unit,
)


/** Turn a technical failure into words people understand. */
internal fun friendly(e: Engine, msg: String): String = when {
    msg.contains("Unable to resolve host", true) || msg.contains("ERR_INTERNET", true) ||
        msg.contains("ERR_NAME_NOT_RESOLVED", true) -> str(R.string.you_seem_to_be_offline)
    msg.contains("timeout", true) || msg.contains("TIMED_OUT", true) -> str(R.string.x_is_taking_too_long, e.title)
    else -> str(R.string.x_couldn_t_search_this_photo, e.title)
}

/** Engines whose page failed, with the friendly reason; the results screen shows its own card for them. */
internal val pageErrors = androidx.compose.runtime.mutableStateMapOf<WebView, String>()

/** A robot check in the page itself (reCAPTCHA, Yandex SmartCaptcha, Google's "unusual traffic" page). */
internal const val ROBOT_CHECK_JS = "(function(){try{return !!document.querySelector('#captcha-form,form[action*=captcha],iframe[src*=recaptcha],.CheckboxCaptcha,.SmartCaptcha')||/unusual traffic from your computer/i.test((document.body&&document.body.innerText||'').slice(0,3000));}catch(e){return false}})()"

/** Engine pages that show a robot check ("I'm not a robot") instead of results. */
internal val pageChecks = androidx.compose.runtime.mutableStateMapOf<WebView, Boolean>()

/** Whether an engine's address is its robot check (Google's /sorry/, Yandex's showcaptcha, Bing's captcha pages). */
internal fun isRobotCheck(url: String?): Boolean {
    val u = url?.lowercase() ?: return false
    return "/sorry/" in u || "showcaptcha" in u || "captcha" in u && ("bing.com" in u || "yandex" in u)
}

/** A cheap fingerprint of a page (pictures and size), to skip reading it again when nothing changed. */
internal const val PAGE_SIG_JS = "(function(){var b=document.body;return document.images.length+':'+(b?b.childElementCount+':'+b.scrollHeight:0)})()"

internal fun showError(wv: WebView, e: Engine, msg: String) {
    pageErrors[wv] = friendly(e, msg)
    runCatching {
        wv.loadDataWithBaseURL(
            e.origin + Engine.ERROR_PATH, Engine.errorPage(friendly(e, msg), msg), "text/html", "utf-8", null,
        )
    }
}

internal fun start(wv: WebView, e: Engine, q: Query, scope: CoroutineScope, upload: SharedUpload?) {
    pageErrors.remove(wv)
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
                        else -> up.sourcesUrl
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

internal fun isStub(url: String?) =
    url == null || url.contains(Engine.STUB_PATH) || url.contains(Engine.ERROR_PATH) ||
        url.startsWith("about:") || url.startsWith("data:")

/** Don't let Back land on the local upload page — that would upload the photo again. */
internal fun canGoBackSafely(wv: WebView): Boolean {
    val list = wv.copyBackForwardList()
    val i = list.currentIndex - 1
    return i >= 0 && !isStub(list.getItemAtIndex(i)?.url)
}

internal fun currentUrl(wv: WebView?): String? = wv?.url?.takeUnless { isStub(it) }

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

/**
 * A context whose light/dark theme matches Trace's own mode. Web pages read it for "prefers-color-scheme",
 * so sites with a real dark design use it in dark mode and their normal look in light mode.
 */
internal fun webContext(ctx: Context): Context = android.view.ContextThemeWrapper(
    ctx, if (Palette.dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar,
)

/** The settings every Trace WebView shares (engine pages and opened websites): one place, so a fix lands in both. */
@SuppressLint("SetJavaScriptEnabled")
internal fun WebView.useBrowserSettings(ctx: Context, background: Int, thirdPartyCookies: Boolean) {
    IncognitoWeb.apply(this)
    setBackgroundColor(background)
    with(settings) {
        javaScriptEnabled = true
        domStorageEnabled = true
        useWideViewPort = true
        loadWithOverviewMode = true
        builtInZoomControls = true
        displayZoomControls = false
        // Never repaint sites dark: pages without their own dark look came out ugly. Sites that have a dark
        // version still switch to it, because the page context follows Trace's light/dark mode (webContext).
        isAlgorithmicDarkeningAllowed = false
        // Look like regular mobile Chrome so sites serve their full mobile version.
        userAgentString = browserUserAgent(ctx)
        // No local files or content from other apps inside web pages.
        allowFileAccess = false
        allowContentAccess = false
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, thirdPartyCookies)
}

@SuppressLint("SetJavaScriptEnabled")
internal fun makeWebView(ctx: Context, events: PageEvents): WebView = WebView(webContext(ctx)).apply {
    useBrowserSettings(ctx, Bg.toArgb(), thirdPartyCookies = true)

    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) = events.onProgress(newProgress)
    }
    webViewClient = object : WebViewClient() {
        private var cleared = false

        /** Pages already reopened with SafeSearch (engine page → when). If the engine drops the setting again
         *  (e.g. a country that forces Strict), the page is let through instead of reloading forever. */
        private val safeTried = HashMap<String, Long>()
        /** Lens searches already asked for the whole photo (by LensWhole.searchKey): once each, so a later change
         *  of area (the person moving the box on the full page) is theirs. */
        private val wholeDone = HashSet<String>()
        /** The search whose first results page waits for the whole-photo results (that page isn't read). */
        private var wholePending: String? = null
        /** The script is running in the page and hasn't answered yet. */
        private var asking = false
        /** The current page has finished loading. */
        private var finished = false
        /** The search already asked a second time (the first script ran before the Lens page was there). */
        private var retried: String? = null
        /** Test note of the first page and the request, kept when Lens moves on to the whole-photo page. */
        private var wholeNote = ""

        /**
         * Google Lens: on its first results page, ask Lens for the whole photo from inside the page (LensWhole.JS);
         * the page then moves on to the whole-photo results by itself. Called when the page starts (after the
         * SafeSearch check, so that page isn't reopened under the request) and again when it finishes (in case the
         * script ran too early). True while this page's results shouldn't be read: the whole-photo ones are coming.
         */
        private fun askWhole(view: WebView, url: String): Boolean {
            if (!Flags.googleWholePhoto) return false
            val key = LensWhole.searchKey(url) ?: return false
            val step = LensWhole.step(url)
            // Test note: the first page's area, then (after the request) the area Lens moved on to, e.g.
            // "area 50,50 100×100%, step 2 → asked whole → area 50,50 99×99%, step 4".
            LensWhole.describe(url)?.let {
                if (key != wholePending) lensAddr.value = "$it, step $step"
                else if (step != 2L) lensAddr.value = "$wholeNote → $it, step $step"
            }
            if (Flags.webDebug) android.util.Log.i("TraceLens", "address ${LensWhole.describe(url)} step $step $url")
            if (key == wholePending) return step == 2L
            if (key in wholeDone || step != 2L) return false
            if (asking) return true
            asking = true
            view.evaluateJavascript(LensWhole.JS) { raw ->
                asking = false
                val r = raw?.trim('"') ?: "no answer"
                if (Flags.webDebug) android.util.Log.i("TraceLens", "whole photo: $r")
                when {
                    r == "asked" -> {
                        wholeDone += key; wholePending = key; lensWholeAsked += view
                        wholeNote = (lensAddr.value ?: "") + " → asked whole"
                        lensAddr.value = wholeNote
                        // The request failed or is slow: show this page's results after all (the box fallback may run).
                        view.postDelayed({
                            val now = view.url
                            if (wholePending == key && now != null && LensWhole.searchKey(now) == key && LensWhole.step(now) == 2L) giveUpWhole(view, key)
                        }, 5000)
                    }
                    // Ran before the Lens page was there: ask once more when it finishes (now, if it already has).
                    r == "not a Lens page" && retried != key -> {
                        retried = key
                        if (finished && !askWhole(view, view.url ?: "")) events.onReady()
                    }
                    else -> {
                        wholeDone += key
                        lensAddr.value = (lensAddr.value ?: "") + " → whole: $r"
                        if (finished) events.onReady()
                    }
                }
            }
            return true
        }
        private fun giveUpWhole(view: WebView, key: String) {
            if (wholePending != key) return
            wholePending = null
            lensWholeAsked -= view
            lensAddr.value = (lensAddr.value ?: "") + " → kept Lens's part"
            events.onReady()
        }
        private fun safeOnce(url: String): String? {
            val safe = withSafeSearch(url) ?: return null
            // The same rewritten address asked for again means the engine stripped the setting: let it be.
            val now = System.currentTimeMillis()
            val last = safeTried[safe]
            if (last != null && now - last < 15_000) return null
            safeTried[safe] = now
            return safe
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            return when (uri.scheme) {
                "http", "https" -> {
                    // SafeSearch (Settings → Searching): engine pages always carry the chosen setting.
                    val safe = if (request.isForMainFrame && request.method == "GET") safeOnce(uri.toString()) else null
                    if (safe != null) { view.loadUrl(safe); true } else false
                }
                "trace" -> { events.onRetry(); true }
                "intent" -> {
                    // e.g. Google trying to hand off to its app: stay here, use the web fallback.
                    runCatching {
                        val i = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                        // Only a web address: a fallback can't run script or open another scheme.
                        i.getStringExtra("browser_fallback_url")?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { view.loadUrl(it) }
                    }
                    true
                }
                else -> {
                    // Another app (store, phone, mail, an app's own link) opens only after a real tap, never from a
                    // page that redirects by itself; javascript:, file: and content: links are never handed out.
                    if (request.hasGesture() && uri.scheme !in setOf("javascript", "file", "content", "data", "about")) runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    true
                }
            }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) events.onFailed(error.description?.toString() ?: "Network error")
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
            finished = false
            // Pages reached by an upload (a POST) or a redirect: reopen them with the SafeSearch setting.
            val safe = url?.let { safeOnce(it) }
            if (safe != null) { view.stopLoading(); view.loadUrl(safe) } else if (url != null) askWhole(view, url)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            if (isRobotCheck(url)) pageChecks[view] = true else {
                pageChecks.remove(view)
                // Google shows its robot check at the search's own address: look for it in the page.
                view.evaluateJavascript(ROBOT_CHECK_JS) { r -> if (r == "true") pageChecks[view] = true }
            }
            if (url != null && url.contains(Engine.ERROR_PATH)) { events.onReady(); return }
            finished = true
            // Lens's first results (only the part it picked) while the whole-photo results are on their way: don't read them.
            if (url != null && askWhole(view, url)) return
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
internal class SwipeWatcher(ctx: Context, private val wv: WebView, private val onSwipe: (Int) -> Unit) : android.widget.FrameLayout(ctx) {
    private var downX = 0f
    private var downY = 0f
    private var downT = 0L
    private var blocked = false
    private var done = false
    private var multi = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (Flags.swipeEngines) watch(ev)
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

/**
 * Real incognito: while it's on, engine pages and sites opened from them run in their own WebView profile,
 * signed out and with their own cookies and cache. Turning incognito off erases that profile.
 * Needs a recent Android System WebView (multi-profile); without it incognito keeps History off only.
 */
object IncognitoWeb {
    private const val PROFILE = "trace-incognito"
    val supported: Boolean
        get() = runCatching { androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)

    /** Call on a new WebView before it loads anything. */
    fun apply(wv: WebView) {
        if (Store.incognito && supported) runCatching { androidx.webkit.WebViewCompat.setProfile(wv, PROFILE) }
    }

    /** Pages kept from before belong to the other mode, so they're closed; leaving incognito erases its profile. */
    fun switched(turnedOff: Boolean) {
        ResultsCache.dropAllHidden()
        if (turnedOff && supported) runCatching { androidx.webkit.ProfileStore.getInstance().deleteProfile(PROFILE) }
    }
}

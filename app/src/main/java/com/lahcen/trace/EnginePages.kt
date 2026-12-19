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
                        else -> if (Flags.mergeSources) up.sourcesUrl else up.resultsUrl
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

@SuppressLint("SetJavaScriptEnabled")
internal fun makeWebView(ctx: Context, events: PageEvents): WebView = WebView(ctx).apply {
    IncognitoWeb.apply(this)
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

        /** Pages already reopened with SafeSearch (engine page → when). If the engine drops the setting again
         *  (e.g. a country that forces Strict), the page is let through instead of reloading forever. */
        private val safeTried = HashMap<String, Long>()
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

        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
            // Pages reached by an upload (a POST) or a redirect: reopen them with the SafeSearch setting.
            val safe = url?.let { safeOnce(it) }
            if (safe != null) { view.stopLoading(); view.loadUrl(safe) }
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

/** True on an engine's own pages (Google, Bing, Yandex), false on sites opened from the results. */
fun isEngineResultsUrl(url: String?): Boolean {
    val host = runCatching { android.net.Uri.parse(url ?: return false).host }.getOrNull()?.lowercase() ?: return false
    return listOf("google.", "bing.com", "yandex.", "ya.ru", "tineye.com").any { host.contains(it) }
}

internal const val PAUSE_MEDIA_JS = "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();m.muted=true}catch(e){}})"

/** YouTube, Instagram, Facebook, TikTok… results open straight in their app (if it's installed). */
fun openInItsApp(ctx: Context, url: String): Boolean {
    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return false
    val apps = listOf("youtube.com", "youtu.be", "instagram.com", "facebook.com", "fb.watch", "tiktok.com", "pinterest.com", "pin.it", "x.com", "twitter.com")
    if (apps.none { host == it || host.endsWith(".$it") }) return false
    return runCatching {
        val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)
        ctx.startActivity(i)
    }.isSuccess // no app installed: false, and it opens inside Trace instead
}

/**
 * True when the phone has a working internet connection. A network Android hasn't validated yet
 * (a hotel or café Wi-Fi that still wants its login page) counts as offline.
 */
fun isOnline(ctx: Context): Boolean = runCatching {
    val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
        !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
}.getOrDefault(true)

/**
 * Settings → Privacy → Clear engine data: signs Trace out of Google, Bing and Yandex and forgets their cookies,
 * cache and site storage, plus the pages kept from recent searches. History and saved pages are kept.
 */
fun clearEngineData(ctx: Context, done: () -> Unit = {}) {
    ResultsCache.dropAllHidden()
    runCatching { android.webkit.WebStorage.getInstance().deleteAllData() }
    runCatching { WebView(ctx).apply { clearCache(true); destroy() } }
    runCatching { ctx.deleteDatabase("webview.db"); ctx.deleteDatabase("webviewCache.db") }
    val cm = CookieManager.getInstance()
    cm.removeAllCookies { cm.flush(); applySafeSearchCookies(); done() }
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

/**
 * Google Lens picks the main object and searches only that box. To search the whole photo, Trace finds the
 * photo on the page, then finds Lens's selection box: first from the page's own elements, otherwise from a
 * picture of the page (the four white corner brackets). It then drags the box's corners out to the photo's
 * corners with real touches, and Lens searches again. features.googleWholePhoto = false turns it off;
 * texts.lensDebug = "on" shows a short note of what was found (for testing over the air).
 */
private const val LENS_BOX_JS = """(function(){
  var H=window.innerHeight,W=window.innerWidth;
  // Where a picture's pixels really are: an <img> shown "fitted" (object-fit: contain) inside a wider frame
  // only fills part of its own rectangle.
  function content(e){
    var r=e.getBoundingClientRect(),nw=e.naturalWidth||e.width,nh=e.naturalHeight||e.height;
    if(!nw||!nh)return r;
    var fit=getComputedStyle(e).objectFit;
    if(fit!='contain'&&fit!='scale-down'&&Math.abs(r.width/r.height-nw/nh)<0.02)return r;
    if(fit!='contain'&&fit!='scale-down')return r;
    var k=Math.min(r.width/nw,r.height/nh),w=nw*k,h=nh*k;
    return {left:r.left+(r.width-w)/2,top:r.top+(r.height-h)/2,width:w,height:h,right:r.left+(r.width+w)/2,bottom:r.top+(r.height+h)/2};
  }
  function big(r){return r.width>120&&r.height>120&&r.top<H*0.75&&r.bottom>0;}
  var pics=[].slice.call(document.querySelectorAll('img,canvas')).map(function(e){return {e:e,r:content(e)}}).filter(function(o){return big(o.r)});
  if(!pics.length)return JSON.stringify({vw:W,why:'no photo'});
  pics.sort(function(a,b){return b.r.width*b.r.height-a.r.width*a.r.height});
  var ph=pics[0],im=ph.r,A=im.width*im.height,best=null,bA=0,n=0;
  // The box: the largest element on the photo between 1% and 90% of its area: Lens's frame, or the bright
  // cut-out of the selected part that Lens lays over the photo.
  [].slice.call(document.querySelectorAll('div,span,svg,img,canvas')).forEach(function(e){
    if(e===ph.e)return;
    var s=getComputedStyle(e);if(e.tagName!='IMG'&&e.tagName!='CANVAS'&&s.position!='absolute'&&s.position!='fixed')return;
    var r=e.getBoundingClientRect();
    if(r.width<30||r.height<30)return;
    if(r.left<im.left-8||r.top<im.top-8||r.right>im.right+8||r.bottom>im.bottom+8)return;
    var a=r.width*r.height;if(a<A*0.01||a>A*0.9)return;
    n++;if(a>bA){bA=a;best=r;}
  });
  var o={vw:W,il:im.left,it:im.top,ir:im.right,ib:im.bottom,tag:ph.e.tagName,n:n,pw:Math.round(im.width),ph:Math.round(im.height)};
  if(best){o.bl=best.left;o.bt=best.top;o.br=best.right;o.bb=best.bottom;}
  return JSON.stringify(o);
})()"""

/** Photo and selection box on the Lens page, in view pixels (box null when it can't be found). */
private class LensRects(val photo: android.graphics.RectF, val box: android.graphics.RectF?, val fromPage: Boolean, val info: String)

private suspend fun readLens(wv: WebView): LensRects? = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
    wv.evaluateJavascript(LENS_BOX_JS) { raw ->
        val o = runCatching { org.json.JSONObject(org.json.JSONTokener(raw).nextValue() as String) }.getOrNull()
        if (o == null || wv.width <= 0 || !o.has("il")) { if (cont.isActive) cont.resumeWith(Result.success(null)); return@evaluateJavascript }
        val k = wv.width / o.getDouble("vw").toFloat() // page pixels → view pixels
        fun p(key: String) = o.getDouble(key).toFloat() * k
        val photo = android.graphics.RectF(p("il"), p("it"), p("ir"), p("ib"))
        val box = if (o.has("bl")) android.graphics.RectF(p("bl"), p("bt"), p("br"), p("bb")) else bracketsIn(wv, photo)
        val info = "${o.optString("tag")} ${o.optInt("pw")}×${o.optInt("ph")}, ${o.optInt("n")} boxes"
        if (cont.isActive) cont.resumeWith(Result.success(LensRects(photo, box, o.has("bl"), info)))
    }
}

internal fun expandLensBox(wv: WebView, scope: CoroutineScope, done: (Boolean) -> Unit) {
    val debug = Remote.config.text("lensDebug", "off") == "on"
    fun note(t: String) { if (debug) android.widget.Toast.makeText(wv.context, "Lens: $t", android.widget.Toast.LENGTH_LONG).show() }
    val k = wv.resources.displayMetrics.density
    scope.launch {
        var r = readLens(wv)
        val photo = r?.photo
        if (r == null || photo == null) { note("page not read"); done(false); return@launch }
        var box = r.box
        if (box == null) { note("no box (photo ${r.info})"); done(false); return@launch }
        fun whole(b: android.graphics.RectF) = b.width() >= photo.width() * 0.93f && b.height() >= photo.height() * 0.93f
        if (whole(box)) { note("already whole"); done(false); return@launch }
        // 1. Move the box (dragging its middle moves it) so its top-left sits on the photo's top-left.
        val dx = photo.left - box.left; val dy = photo.top - box.top
        if (kotlin.math.abs(dx) > 2 * k || kotlin.math.abs(dy) > 2 * k) {
            drag(wv, box.centerX(), box.centerY(), box.centerX() + dx, box.centerY() + dy)
            kotlinx.coroutines.delay(700)
            box = readLens(wv)?.box ?: android.graphics.RectF(photo.left, photo.top, photo.left + box.width(), photo.top + box.height())
        }
        // 2. Stretch the bottom-right corner to the photo's bottom-right. The handle is the white arc, a little
        //    inside the box's corner: try a few touch points, checking after each whether the box grew.
        for (inset in listOf(9f, 14f, 5f, 20f)) {
            val b = box ?: break
            val sx = b.right - inset * k; val sy = b.bottom - inset * k
            drag(wv, sx, sy, sx + (photo.right - b.right), sy + (photo.bottom - b.bottom))
            kotlinx.coroutines.delay(700)
            val now = readLens(wv)?.box
            if (now == null) { note("box lost after stretch"); done(true); return@launch }
            if (whole(now)) { note("whole photo (inset ${inset.toInt()})"); done(true); return@launch }
            val grew = now.width() > b.width() + 4 * k || now.height() > b.height() + 4 * k
            if (!grew && (kotlin.math.abs(now.left - b.left) > 2 * k || kotlin.math.abs(now.top - b.top) > 2 * k)) {
                // That touch moved the box instead: put it back on the photo's top-left and try the next point.
                drag(wv, now.centerX(), now.centerY(), now.centerX() + (photo.left - now.left), now.centerY() + (photo.top - now.top))
                kotlinx.coroutines.delay(700)
                box = readLens(wv)?.box ?: now
            } else box = now
        }
        note("could not stretch (box ${box?.width()?.toInt()}×${box?.height()?.toInt()}, photo ${photo.width().toInt()}×${photo.height().toInt()})")
        done(true)
    }
}

/**
 * Finds Lens's selection box in a picture of the page: the bounding box of the bright white corner brackets
 * inside the photo area (thick pure-white strokes; single white specks in the photo are ignored).
 */
private fun bracketsIn(wv: WebView, photo: android.graphics.RectF): android.graphics.RectF? = runCatching {
    val scale = 0.5f
    val bw = (wv.width * scale).toInt().coerceAtLeast(1); val bh = (photo.bottom * scale + 8).toInt().coerceIn(1, (wv.height * scale).toInt().coerceAtLeast(1))
    val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp); c.scale(scale, scale); wv.draw(c)
    val x0 = (photo.left * scale).toInt().coerceIn(1, bw - 2); val x1 = (photo.right * scale).toInt().coerceIn(1, bw - 2)
    val y0 = (photo.top * scale).toInt().coerceIn(1, bh - 2); val y1 = (photo.bottom * scale).toInt().coerceIn(1, bh - 2)
    val w = x1 - x0 + 3; val h = y1 - y0 + 3
    val px = IntArray(w * h); bmp.getPixels(px, 0, w, x0 - 1, y0 - 1, w, h)
    fun white(i: Int): Boolean { val v = px[i]; return (v shr 16 and 255) >= 245 && (v shr 8 and 255) >= 245 && (v and 255) >= 245 }
    var l = Int.MAX_VALUE; var t = Int.MAX_VALUE; var r = -1; var b = -1
    for (y in 1 until h - 1) for (x in 1 until w - 1) {
        val i = y * w + x
        if (!white(i)) continue
        // Part of a thick stroke: most neighbours are white too.
        var n = 0
        for (dy in -1..1) for (dx in -1..1) if (white(i + dy * w + dx)) n++
        if (n < 6) continue
        if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
    }
    bmp.recycle()
    if (r < 0 || r - l < 20 || b - t < 20) null
    else android.graphics.RectF((x0 - 1 + l) / scale, (y0 - 1 + t) / scale, (x0 - 1 + r) / scale, (y0 - 1 + b) / scale)
}.getOrNull()

/** A real finger drag on [wv] from (x1, y1) to (x2, y2), in view pixels. */
private suspend fun drag(wv: WebView, x1: Float, y1: Float, x2: Float, y2: Float) {
    val t0 = android.os.SystemClock.uptimeMillis()
    fun ev(action: Int, x: Float, y: Float, t: Long) =
        android.view.MotionEvent.obtain(t0, t, action, x, y, 0).apply { source = android.view.InputDevice.SOURCE_TOUCHSCREEN }
    fun send(e: android.view.MotionEvent) { runCatching { wv.dispatchTouchEvent(e) }; e.recycle() }
    send(ev(android.view.MotionEvent.ACTION_DOWN, x1, y1, t0))
    kotlinx.coroutines.delay(80)
    for (i in 1..10) {
        val f = i / 10f
        send(ev(android.view.MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * f, y1 + (y2 - y1) * f, android.os.SystemClock.uptimeMillis()))
        kotlinx.coroutines.delay(24)
    }
    send(ev(android.view.MotionEvent.ACTION_UP, x2, y2, android.os.SystemClock.uptimeMillis()))
}

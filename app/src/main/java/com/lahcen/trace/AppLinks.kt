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

/** True on an engine's own pages (Google, Bing, Yandex), false on sites opened from the results. */
fun isEngineResultsUrl(url: String?): Boolean {
    val host = runCatching { android.net.Uri.parse(url ?: return false).host }.getOrNull()?.lowercase() ?: return false
    return listOf("google.", "bing.com", "yandex.", "ya.ru", "tineye.com").any { host.contains(it) }
}

/**
 * An engine's front page rather than results for your photo (an upload that didn't take lands there).
 * Its pictures are "trending" ones (rainforests, wallpapers…), so they must never be read as results.
 */
fun isEngineFrontPage(url: String?): Boolean {
    val u = url?.lowercase() ?: return false
    val host = runCatching { android.net.Uri.parse(u).host }.getOrNull() ?: return false
    if ("bing.com" in host) return "/images" in u && listOf("detailv2", "sbisrc", "iss=sbi", "insightstoken", "q=", "imgurl").none { it in u }
    if ("yandex." in host || "ya.ru" in host) return "/images" in u && listOf("rpt=imageview", "cbir_id", "url=", "text=").none { it in u }
    return false
}

/** An engine page that shows results for your photo (not its front page). */
fun isEngineResultsForPhoto(url: String?): Boolean = isEngineResultsUrl(url) && !isEngineFrontPage(url)

internal const val PAUSE_MEDIA_JS = "document.querySelectorAll('video,audio').forEach(function(m){try{m.pause();m.muted=true}catch(e){}})"

/** YouTube, Instagram, Facebook, TikTok… results open straight in their app (if it's installed). */
/** A site with its own app (Instagram, YouTube…), where "Open in app" makes sense. */
fun isAppSite(url: String): Boolean {
    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return false
    val apps = listOf("youtube.com", "youtu.be", "instagram.com", "facebook.com", "fb.watch", "tiktok.com", "pinterest.com", "pin.it", "x.com", "twitter.com")
    return apps.any { host == it || host.endsWith(".$it") }
}

fun openInItsApp(ctx: Context, url: String): Boolean {
    if (!isAppSite(url)) return false
    val uri = android.net.Uri.parse(url)
    // 1. The link straight to an app that handles it (not a browser).
    val direct = runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER))
    }.isSuccess
    if (direct) return true
    // 2. The site's own app by name, on the same page (when the app isn't set to open those links by itself,
    //    step 1 refuses: Android would offer browsers too).
    val host = uri.host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: return false
    val packages = APP_PACKAGES.entries.firstOrNull { (h, _) -> host == h || host.endsWith(".$h") }?.value ?: return false
    for (pkg in packages) {
        val ok = runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (ok) return true
    }
    // 3. Just open the app (its home) if the page itself can't be handed over.
    for (pkg in packages) {
        val launch = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        if (runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
    }
    return false // no app installed: it opens inside Trace instead
}

/** The apps behind the sites Trace can hand over to (main package first). */
internal val APP_PACKAGES = mapOf(
    "tiktok.com" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
    "instagram.com" to listOf("com.instagram.android"),
    "facebook.com" to listOf("com.facebook.katana", "com.facebook.lite"),
    "fb.watch" to listOf("com.facebook.katana", "com.facebook.lite"),
    "youtube.com" to listOf("com.google.android.youtube"),
    "youtu.be" to listOf("com.google.android.youtube"),
    "pinterest.com" to listOf("com.pinterest"),
    "pin.it" to listOf("com.pinterest"),
    "x.com" to listOf("com.twitter.android"),
    "twitter.com" to listOf("com.twitter.android"),
)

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

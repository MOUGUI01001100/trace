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

/**
 * SafeSearch for all three engines (Settings → Searching): 0 Strict, 1 Moderate, 2 Off.
 * Returns [url] with the engine's own setting added, or null if it already has it / isn't a search page.
 * The parameters can be changed over the air: texts.safe_GOOGLE = "safe=active|-|safe=off" ("-" = leave as is).
 */
fun withSafeSearch(url: String): String? {
    val safe = safeSearchUrl(url, Palette.safeSearch) { engine -> Remote.config.text("safe_$engine", defaultSafeSpec(engine)) }
    return withBingMarket(safe ?: url) ?: safe
}

/**
 * Bing forces Strict SafeSearch in some countries (Morocco among them), whatever you choose. Asking Bing for the
 * US market lifts that, so Moderate and Off work. Only when SafeSearch isn't Strict; OTA texts.bingMarket
 * ("en-US" by default, "off" to stop).
 */
fun bingMarket(): String? = Remote.config.text("bingMarket", "en-US").takeIf { it.isNotBlank() && it != "off" && Palette.safeSearch != 0 }

/** [url] with Bing's market added (a Bing search page without it), else null. */
fun withBingMarket(url: String): String? {
    val m = bingMarket() ?: return null
    val host = UrlParams.host(url) ?: return null
    val path = UrlParams.path(url)
    if (!host.contains("bing.com") || !(path.startsWith("/images") || path.startsWith("/search") || path.startsWith("/visualsearch"))) return null
    if (UrlParams.get(url, "mkt").equals(m, true)) return null
    return UrlParams.set(url, "mkt", m)
}

/** Built-in SafeSearch parameters per engine, for Strict | Moderate | Off ("-" = add nothing). */
fun defaultSafeSpec(engine: String): String = when (engine) {
    "GOOGLE" -> "safe=active|-|safe=off"
    "BING" -> "adlt=strict|-|adlt=off" // Moderate is Bing's default: add nothing, so its pages never reload
    else -> "family=yes|-|family=no"
}

/** The pure part of [withSafeSearch] (no Android, no app state), so it can be unit-tested. */
fun safeSearchUrl(url: String, level: Int, specOf: (String) -> String): String? {
    val host = UrlParams.host(url) ?: return null
    val path = UrlParams.path(url)
    val engine = when {
        host.contains("google.") && path.startsWith("/search") -> "GOOGLE"
        host.contains("bing.com") && (path.startsWith("/images") || path.startsWith("/search") || path.startsWith("/visualsearch")) -> "BING"
        (host.contains("yandex.") || host == "ya.ru") && (path.startsWith("/images") || path.startsWith("/search")) -> "YANDEX"
        else -> return null
    }
    val spec = specOf(engine).split("|").getOrNull(level)?.trim() ?: return null
    if (spec == "-" || spec.isEmpty()) return null
    val key = spec.substringBefore("="); val value = spec.substringAfter("=", "")
    if (UrlParams.get(url, key) == value) return null
    return UrlParams.set(url, key, value)
}

/**
 * Yandex keeps its filter in the "yp" cookie (sp.family: 0 no filter, 1 moderate, 2 family) more reliably than in
 * the address, so it's set too. Bing's choice is also saved in its own cookie. Called before each search.
 */
fun applySafeSearchCookies() {
    val cm = android.webkit.CookieManager.getInstance()
    val level = Palette.safeSearch
    val family = when (level) { 0 -> 2; 1 -> 1; else -> 0 }
    val exp = 2147483647L
    if (Flags.yandexFamilyCookie) for (d in listOf("yandex.com", "yandex.ru", "ya.ru")) {
        cm.setCookie("https://$d", "yp=$exp.sp.family:$family; Domain=.$d; Path=/; Secure")
    }
    val adlt = when (level) { 0 -> "STRICT"; 1 -> "DEMOTE"; else -> "OFF" }
    cm.setCookie("https://www.bing.com", "SRCHHPGUSR=ADLT=$adlt; Domain=.bing.com; Path=/; Secure")
    // Bing's region (see bingMarket): the US market, where SafeSearch isn't forced to Strict.
    bingMarket()?.lowercase()?.let { m -> cm.setCookie("https://www.bing.com", "_EDGE_CD=m=$m&u=$m; Domain=.bing.com; Path=/; Secure") }
    cm.flush()
}

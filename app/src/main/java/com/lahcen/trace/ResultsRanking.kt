package com.lahcen.trace
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import kotlinx.coroutines.async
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.coroutineScope

/** Compares the results' pictures with your photo (likeness and exact copies), then gives the order for "All". */
internal suspend fun rankAll(
    ctx: android.content.Context, photo: Query.Photo, merged: List<Merged>, engines: List<Engine>,
    native: Map<Engine, List<NativeItem>>, likeness: MutableMap<String, Float>, copies: MutableList<String>,
    threshold: Float, setComparing: (Boolean) -> Unit,
): Pair<List<Merged>, Set<String>>? = coroutineScope {
    val ua = browserUserAgent(ctx)
    val mineVec = withContext(Dispatchers.Default) { Similar.embed(ctx, photo.bitmap) }
    val mineHash = withContext(Dispatchers.Default) { Diagnostics.guard("comparing photos (hash)") { ImageHash.of(photo.bitmap) }.getOrNull() }
    // Also the middle of each picture: a part circled in a screenshot carries edges (corners, dark borders) that
    // the engines' thumbnails don't have, and engines crop their thumbnails too.
    val mineMid = withContext(Dispatchers.Default) { runCatching { ImageHash.of(middleOf(photo.bitmap)) }.getOrNull() }
    val minePrep = withContext(Dispatchers.Default) { Diagnostics.guard("comparing photos (match)") { ImageMatch.prepare(photo.bitmap) }.getOrNull() }
    if (mineVec == null && mineHash == null) return@coroutineScope null
    // The first 48 results are enough to put the best on top (the rest keep the engines' order): faster.
    // Low-end phones compare fewer pictures, so the list stays smooth.
    val todo = merged.take(if (Perf.light(ctx)) 32 else 64).map { it.item.img }.distinct().filter { it !in likeness && it !in copies }
    if (todo.isNotEmpty()) {
        setComparing(true)
        try {
            // A few pictures at a time (they're downloading anyway for the grid).
            todo.chunked(8).forEach { chunk ->
                chunk.map { img ->
                    async {
                        val bmp = loadThumb(img, ua)?.asAndroidBitmap() ?: return@async
                        withContext(Dispatchers.Default) {
                            val v = mineVec?.let { Similar.embed(ctx, bmp) }
                            val cos = if (v != null && mineVec != null) Similar.cosine(mineVec, v) else null
                            if (cos != null) likeness[img] = cos
                            // The same picture, even resized, re-coloured, blurred, cropped, moved or mirrored
                            // (ImageMatch finds where one sits inside the other). The picture model only vetoes
                            // when it says the two are clearly unrelated.
                            val coarseMax = Remote.config.text("copyCoarse", "0.16").toFloatOrNull() ?: 0.16f
                            val fineMax = Remote.config.text("copyFine", "0.30").toFloatOrNull() ?: 0.30f
                            val veto = Remote.config.text("copyVeto", "0.5").toFloatOrNull() ?: 0.5f
                            // Clearly unrelated by the picture model: skip the (slower) exact check.
                            val m = if (minePrep != null && (cos == null || cos >= veto)) runCatching { ImageMatch.compare(minePrep, ImageMatch.prepare(bmp)) }.getOrNull() else null
                            val same = m != null && ImageMatch.same(m, coarseMax, fineMax)
                            if (same) copies += img
                        }
                    }
                }.forEach { it.await() }
            }
        } finally { setComparing(false) }
    }
    // Each picture's best place in its own engine's list (0 = that engine's first result).
    val engineTop = HashMap<String, Int>()
    engines.forEach { e -> native[e]?.take(3)?.forEachIndexed { i, it -> engineTop[it.img] = minOf(engineTop[it.img] ?: 9, i) } }
    Merge.rank(merged, likeness.toMap(), copies.toSet(), threshold, engineTop = engineTop)
}

/**
 * The picture behind an image link, for comparing results with it: at most 10 MB, scaled to 1280 px, and any
 * see-through parts (logos, PNGs) put on white, as engines and sites show them. Null if it can't be fetched.
 */
internal suspend fun fetchLinkPhoto(url: String, userAgent: String): Query.Photo? =
    // Some picture hosts refuse a browser's name but accept an app that says who it is (Wikimedia asks for that).
    fetchLinkPhotoAs(url, userAgent) ?: fetchLinkPhotoAs(url, "Trace/1.0 (Android; https://github.com/MOUGUI01001100/trace)")

private suspend fun fetchLinkPhotoAs(url: String, userAgent: String): Query.Photo? = withContext(Dispatchers.IO) {
    Diagnostics.guard("fetching the linked picture") {
        val c = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 8000; readTimeout = 12000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
        }
        val bytes = c.inputStream.use { inp ->
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16 * 1024); var total = 0
            while (true) { val n = inp.read(buf); if (n < 0) break; total += n; if (total > 10_000_000) error("too big"); out.write(buf, 0, n) }
            out.toByteArray()
        }
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var sample = 1; while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 1280) sample *= 2
        val raw = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("not a picture")
        val flat = android.graphics.Bitmap.createBitmap(raw.width, raw.height, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(flat).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(raw, 0f, 0f, null) }
        val jpeg = java.io.ByteArrayOutputStream().also { flat.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        Query.Photo(jpeg, flat.asImageBitmap())
    }.getOrNull()
}

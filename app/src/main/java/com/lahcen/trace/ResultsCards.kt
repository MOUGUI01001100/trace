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

/** No internet: one calm card over everything, with Back and Try again. */
@Composable
internal fun OfflineCard(onBack: () -> Unit, onRetry: () -> Unit) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(str(R.string.you_re_offline), str(R.string.trace_needs_the_internet_to_search), LineIcons.Link, fill = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ClaudeButton(str(R.string.back), { haptics.tap(); onBack() }, Modifier.weight(1f), true, null, false)
            ClaudeButton(str(R.string.try_again), { haptics.tap(); onRetry() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
        }
    }
}

/** An engine that failed: Trace's own card (over its plain error page) with Other engine and Try again. */
@Composable
internal fun EngineErrorCard(err: String, several: Boolean, onOther: () -> Unit, onRetry: () -> Unit) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().background(Bg).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(err, if (several) str(R.string.try_again_or_look_at_another) else str(R.string.check_your_connection_and_try_again), LineIcons.Refresh, fill = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (several) ClaudeButton(str(R.string.other_engine), { haptics.tap(); onOther() }, Modifier.weight(1f), true, null, false)
            ClaudeButton(str(R.string.try_again), { haptics.tap(); onRetry() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
        }
    }
}

/** A new photo search: the photo shrinks from where it was into its thumbnail in the top pill ([progress] 0 → 1). */
@Composable
internal fun PhotoFlyIn(p: Query.Photo, progress: Float, thumbBounds: androidx.compose.ui.geometry.Rect?) {
    var boxAt by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { boxAt = it.positionInWindow() }) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        val boxW = constraints.maxWidth.toFloat(); val boxH = constraints.maxHeight.toFloat()
        val ratio = p.preview.width.toFloat() / p.preview.height.coerceAtLeast(1)
        // Start exactly where the photo was on the photo screen (else from the middle of the screen).
        val from = PhotoFlight.from?.takeIf { it.width > 10f && it.height > 10f }
        var sw = from?.width ?: (boxW * 0.82f); var sh = from?.height ?: (sw / ratio)
        if (from == null && sh > boxH * 0.6f) { sh = boxH * 0.6f; sw = sh * ratio }
        val startL = from?.let { it.left - boxAt.x } ?: ((boxW - sw) / 2); val startT = from?.let { it.top - boxAt.y } ?: ((boxH - sh) / 2)
        val end = thumbBounds ?: with(d) { androidx.compose.ui.geometry.Rect(boxW / 2 - 14.dp.toPx(), 60.dp.toPx(), boxW / 2 + 14.dp.toPx(), 88.dp.toPx()) }
        val t = progress
        fun mix(a: Float, b: Float) = a + (b - a) * t
        val w = mix(sw, end.width); val h = mix(sh, end.height)
        androidx.compose.foundation.Image(
            p.preview, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier
                .absoluteOffset { androidx.compose.ui.unit.IntOffset(mix(startL, end.left).toInt(), mix(startT, end.top).toInt()) }
                .size(with(d) { w.toDp() }, with(d) { h.toDp() })
                .clip(RoundedCornerShape(mix(20f, 8f).dp)),
        )
    }
}

/** Save the engine's page to a collection: pick one of yours or type a new name ("Saved" when empty). */
@Composable
internal fun SaveToFavoritesDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    // Empty with "Saved" as the hint (typing used to land in front of a pre-filled "Saved").
    var name by remember { mutableStateOf(Store.collections().firstOrNull() ?: "") }
    val existing = remember { Store.collections() }
    AppDialog(
        onDismiss = onDismiss,
        title = str(R.string.save_to_favorites),
        confirm = str(R.string.save),
        onConfirm = { onSave(name.trim().ifEmpty { "Saved" }); onDismiss() },
    ) {
        Column {
            if (existing.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    existing.forEach { c -> AppChip(c == name, { name = c }, c) }
                }
                Spacer(Modifier.height(12.dp))
            }
            AppTextField(name, { name = it }, placeholder = str(R.string.saved), label = str(R.string.collection))
        }
    }
}

/** An engine wants a robot check: said plainly, with Continue (shows the check) or Other engine. */
@Composable
internal fun EngineCheckCard(engine: String, several: Boolean, onContinue: () -> Unit, onOther: () -> Unit) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().background(Bg).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(str(R.string.x_wants_a_check, engine), str(R.string.x_wants_a_check_body), LineIcons.Shield, fill = false)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (several) ClaudeButton(str(R.string.other_engine), { haptics.tap(); onOther() }, Modifier.weight(1f), true, null, false)
            ClaudeButton(str(R.string.continue_check), { haptics.tap(); onContinue() }, Modifier.weight(1f), true, null, true)
        }
    }
}

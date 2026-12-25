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

/** The engine switch: a pill per engine with a white highlight that slides under the chosen one with a spring. */
@Composable
internal fun EngineSwitch(labels: List<String>, target: Int, counts: List<Int?> = emptyList(), attention: List<Boolean> = emptyList(), onPick: (Int) -> Unit) {
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    val widths = remember { mutableStateMapOf<Int, Int>() }
    val x by animateIntAsState(
        (0 until target).sumOf { widths[it] ?: 0 },
        spring(dampingRatio = 0.78f, stiffness = 520f), label = "hlX",
    )
    val w by animateIntAsState(
        widths[target] ?: 0, spring(dampingRatio = 0.78f, stiffness = 520f), label = "hlW",
    )
    val d = androidx.compose.ui.platform.LocalDensity.current
    // Refined glass: a see-through pill with a soft shadow. With many engines (TinEye added) it scrolls
    // sideways and keeps the chosen one in view.
    val scroll = rememberScrollState()
    // Tallest engine label (large text makes them taller): the white highlight matches it.
    var itemH by remember { mutableStateOf(0) }
    LaunchedEffect(target, x) { scroll.animateScrollTo((x - with(d) { 40.dp.roundToPx() }).coerceAtLeast(0)) }
    // Up to 5 engines share the bar evenly; more than that, or with large text (so no name is cut), it scrolls sideways.
    val even = labels.size <= 5 && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
    Box(
        // Same size as the top card: 62 dp tall, full width with the same 10 dp side margins, same colours.
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).heightIn(min = Ui.BarHeight)
            .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f)).clip(CircleShape)
            .background(Cards.solid)
            .border(1.dp, Cards.edge, CircleShape).padding(9.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
      Box(if (even) Modifier.fillMaxWidth() else Modifier.horizontalScroll(scroll)) {
        if (w > 0) Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(x, 0) }.width(with(d) { w.toDp() }).height(with(d) { maxOf(itemH, with(d) { 44.dp.roundToPx() }).toDp() })
                .clip(CircleShape).background(cs.onSurface),
        )
        Row(if (even) Modifier.fillMaxWidth() else Modifier) {
            labels.forEachIndexed { i, label ->
                val on = i == target
                // The text turns dark only as far as the white highlight actually sits under it, so a name is
                // never dark-on-dark while the highlight is still sliding towards it.
                val start = (0 until i).sumOf { widths[it] ?: 0 }
                val mine = widths[i] ?: 0
                val overlap = if (mine == 0) (if (on) 1f else 0f)
                    else ((minOf(x + w, start + mine) - maxOf(x, start)).coerceAtLeast(0) / mine.toFloat()).coerceIn(0f, 1f)
                val color = androidx.compose.ui.graphics.lerp(cs.onSurfaceVariant, cs.surface, overlap)
                Box(
                    // 44 dp pill inside 4 dp of padding: a 48 dp touch target.
                    (if (even) Modifier.weight(1f) else Modifier).heightIn(min = 44.dp).onSizeChanged { widths[i] = it.width; if (it.height > itemH) itemH = it.height }.springPress(0.94f).clip(CircleShape)
                        .clickable(onClickLabel = str(R.string.show_x, label)) {
                            haptics.tick()
                            onPick(i)
                        }
                        .semantics { selected = on }
                        .padding(horizontal = if (even) 6.dp else 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // How many results each engine gave, small beside its name (where results came from).
                    val n = counts.getOrNull(i)?.takeIf { it > 0 }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = color, fontSize = TextSize.Subhead.barCapped(), fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        // An engine that needs you (robot check, error): a small orange dot instead of a count.
                        if (attention.getOrNull(i) == true) Box(Modifier.padding(start = 5.dp).size(7.dp).clip(CircleShape).background(Ui.Accent))
                        else if (n != null) Text(
                            if (n > 99) "99+" else "$n", color = color.copy(alpha = 0.6f), fontSize = TextSize.Caption.barCapped(),
                            fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        }
      }
    }
}


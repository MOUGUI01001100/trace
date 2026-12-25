package com.lahcen.trace

import androidx.compose.animation.animateColorAsState

import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import android.content.Context
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The full address under the title: a lock for https, the site name in full colour and the rest dimmed. */
@Composable
internal fun AddressLine(url: String, blocked: Int = 0, blockerOff: Boolean? = null, onBlocker: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val u = remember(url) { runCatching { android.net.Uri.parse(url) }.getOrNull() }
    val secure = u?.scheme == "https"
    val host = u?.host.orEmpty().removePrefix("www.")
    val rest = (u?.encodedPath.orEmpty() + (u?.encodedQuery?.let { "?$it" } ?: "")).take(200)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (secure) LineIcons.Lock else LineIcons.Info, if (secure) str(R.string.secure_connection) else str(R.string.not_secure),
            tint = if (secure) cs.onSurfaceVariant else Tok.warning, modifier = Modifier.size(14.dp),
        )
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                if (!secure) append(str(R.string.not_secure_2))
                pushStyle(androidx.compose.ui.text.SpanStyle(color = cs.onSurface)); append(host); pop()
                append(rest)
            },
            color = cs.onSurfaceVariant, fontSize = TextSize.Caption, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp).weight(1f, fill = false),
        )
        // How many ads and trackers the blocker stopped on this page.
        val green = if (Palette.dark) androidx.compose.ui.graphics.Color(0xFF6CCB94) else androidx.compose.ui.graphics.Color(0xFF2E7D4F)
        val note = when {
            blockerOff == true -> str(R.string.ad_blocker_off_here)
            blocked > 0 -> plural(R.plurals.ads_blocked, blocked)
            else -> null
        }
        if (note != null) Text(
            note, color = if (blockerOff == true) cs.onSurfaceVariant else green, fontSize = TextSize.Caption, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            maxLines = 1, modifier = Modifier.padding(start = 6.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                .clickable(onClickLabel = str(R.string.ad_blocker)) { onBlocker() }.padding(horizontal = 6.dp, vertical = 6.dp),
        )
    }
}

/** Concept 2: the shape of a page (title, big picture, lines, two cards) with a soft shimmer moving across. */
@Composable
fun PageSkeleton() {
    val cs = MaterialTheme.colorScheme
    val dark = Palette.dark
    val base = Tok.skeleton
    val shine = Tok.skeletonShine
    val t = rememberInfiniteTransition(label = "shimmer")
    val x: Float by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    @Composable
    fun Block(m: Modifier) = Box(m.clip(RoundedCornerShape(12.dp)).drawBehind {
        val w = size.width
        drawRect(androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(base, shine, base),
            start = androidx.compose.ui.geometry.Offset(w * x - w * 0.6f, 0f),
            end = androidx.compose.ui.geometry.Offset(w * x, size.height),
        ))
    })
    Column(Modifier.fillMaxSize().background(cs.surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Block(Modifier.fillMaxWidth(0.6f).height(28.dp))
        Block(Modifier.fillMaxWidth().height(220.dp))
        Block(Modifier.fillMaxWidth(0.92f).height(14.dp))
        Block(Modifier.fillMaxWidth(0.78f).height(14.dp))
        Block(Modifier.fillMaxWidth(0.5f).height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Block(Modifier.weight(1f).height(110.dp))
            Block(Modifier.weight(1f).height(110.dp))
        }
    }
}

/** Glass-like surface for the floating controls over a website. */
@Composable
internal fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val cs = MaterialTheme.colorScheme
    return this.shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
        .clip(shape).background(cs.surfaceContainerHigh.copy(alpha = 0.96f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.35f), shape)
}

/** The results' card colours, so the website's bars are the same cards (Mirror). */
internal val webCardBg: Color get() = Cards.bg
internal val webBtnBg: Color get() = Cards.button
internal val webEdge: Color get() = Cards.edge

@Composable
internal fun Modifier.webCard(): Modifier = this
    .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
    .clip(CircleShape).background(webCardBg).border(1.dp, webEdge, CircleShape)

/**
 * Top of a website opened from the results, mirroring the results' floating card:
 * Back · site (icon, name, lock) · shield with the blocked count · More. With [t] (0 → 1) the pieces spring
 * outwards from the middle as the page opens (liquid split) and gather again on the way back.
 */
@Composable
internal fun WebsiteTopBar(
    url: String, blocked: Int, blockerOff: Boolean?, onBack: () -> Unit, onToggleBlocker: () -> Unit, onCopy: () -> Unit, onBrowser: () -> Unit,
    onApp: (() -> Unit)? = null,
    t: Float = 1f,
    light: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    // On light sites the address bar is light with dark text; on dark sites it keeps Trace's dark card.
    val ink = if (light) Color(0xFF1A1A1A) else cs.onSurface
    val muted = if (light) Color(0xFF6E6C66) else cs.onSurfaceVariant
    val cardBg = if (light) Color(0xFFF1EFE8) else webCardBg
    val btnBg = if (light) Color(0xFFE6E3DB) else webBtnBg
    val edge = if (light) Color(0xFFE0DDD5) else webEdge
    val haptics = rememberHaptics()
    val d = androidx.compose.ui.platform.LocalDensity.current
    val u = remember(url) { runCatching { android.net.Uri.parse(url) }.getOrNull() }
    val host = u?.host.orEmpty().removePrefix("www.")
    val secure = u?.scheme == "https"
    val green = if (Palette.dark && !light) Color(0xFF7FD39B) else Color(0xFF2E7D4F)
    var menu by remember { mutableStateOf(false) }
    val k = t.coerceIn(0f, 1.2f)
    val g = 1f - k
    // Pieces slide in from where they sit in the results bar: mirrored when the app is right-to-left (Arabic).
    val dir = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1f else 1f
    fun Modifier.piece(dx: Float) = graphicsLayer {
        translationX = with(d) { dx.dp.toPx() } * g * dir
        val sc = 0.86f + 0.14f * k.coerceAtMost(1f); scaleX = sc; scaleY = sc
        alpha = (k * 1.6f).coerceIn(0f, 1f)
    }
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 10.dp).fillMaxWidth().heightIn(min = Ui.BarHeight)
            .shadow(if (light) 0.dp else 14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
            .clip(CircleShape).background(cardBg).border(1.dp, edge, CircleShape).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.piece(40f).size(50.dp).clip(CircleShape).background(btnBg).clickable(onClickLabel = str(R.string.back)) { haptics.tap(); onBack() },
            contentAlignment = Alignment.Center,
        ) { Icon(LineIcons.Back, str(R.string.back), tint = ink, modifier = Modifier.size(21.dp)) }
        Row(Modifier.piece(14f).weight(1f).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SiteDot(host, 22, plain = true)
            Text(host, color = ink, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false))
            Icon(if (secure) LineIcons.Lock else LineIcons.Info, if (secure) str(R.string.secure_connection) else str(R.string.not_secure),
                tint = if (secure) muted else Tok.warning, modifier = Modifier.padding(start = 6.dp).size(13.dp))
        }
        // The privacy shield: light, like Save on the results card; tap for the ad blocker switch.
        Row(
            Modifier.piece(-14f).height(44.dp).clip(CircleShape).clickable(onClickLabel = str(R.string.ad_blocker)) { haptics.tick(); menu = true }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Shield, str(R.string.ad_blocker), tint = if (blockerOff == true) muted else green, modifier = Modifier.size(19.dp))
            if (blockerOff != true && blocked > 0) Text("$blocked", color = green, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp))
        }
        Box(Modifier.piece(-40f).padding(start = 4.dp)) {
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(btnBg).clickable(onClickLabel = str(R.string.more_options)) { haptics.tap(); menu = true },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.MoreH, str(R.string.more_options), tint = ink, modifier = Modifier.size(22.dp)) }
            androidx.compose.material3.DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = cs.surfaceContainerHigh) {
                if (blockerOff != null) androidx.compose.material3.DropdownMenuItem(
                    text = { Column {
                        Text(str(R.string.ad_blocker_on_this_site), fontSize = TextSize.Body)
                        Text(if (blockerOff) str(R.string.ad_blocker_off_here) else plural(R.plurals.ads_blocked, blocked), color = cs.onSurfaceVariant, fontSize = TextSize.Caption)
                    } },
                    trailingIcon = { androidx.compose.material3.Switch(checked = !blockerOff, onCheckedChange = { menu = false; onToggleBlocker() }) },
                    onClick = { menu = false; onToggleBlocker() },
                )
                androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.copy_link)) }, leadingIcon = { Icon(LineIcons.Link, null, Modifier.size(18.dp)) }, onClick = { menu = false; onCopy() })
                if (onApp != null) androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.open_in_app)) }, leadingIcon = { Icon(LineIcons.Phone, null, Modifier.size(18.dp)) }, onClick = { menu = false; onApp() })
                androidx.compose.material3.DropdownMenuItem(text = { Text(str(R.string.open_in_browser)) }, leadingIcon = { Icon(LineIcons.ChevronRight, null, Modifier.size(18.dp)) }, onClick = { menu = false; onBrowser() })
            }
        }
    }
}

/**
 * The website's control, opened from the results: the results bar morphs (t 0 → 1) into a small rail in the
 * bottom-right corner. On it: a tiny stack of your own results with their count (back to the results) and,
 * once your photo is found on the page, your photo. The first few times, it slides out its words ("Back to
 * results", "Show my photo") so new users learn it, then folds back to icons.
 * It springs up above anything the site pins to the bottom (siteBottom = covered fraction of the page).
 */
@Composable
internal fun WebsiteRail(
    photo: androidx.compose.ui.graphics.ImageBitmap?, modifier: Modifier, t: Float, siteBottom: Float,
    stack: List<String>, count: Int, onResults: () -> Unit, onShowPhoto: (() -> Unit)?,
    closeInstead: Boolean = false, onFrame: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val k = t.coerceIn(0f, 1f)
    val show = onShowPhoto != null
    // Each time a website opens, the rail says what its buttons do, then folds back to icons.
    var words by remember { mutableStateOf(false) }
    // The words show the first 3 times a site opens (to learn what the button does), then only the icons.
    val ctxW = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        val sp = ctxW.getSharedPreferences("trace_prefs", android.content.Context.MODE_PRIVATE)
        val n = sp.getInt("railWordsShown", 0)
        if (n >= 3) return@LaunchedEffect
        sp.edit().putInt("railWordsShown", n + 1).apply()
        delay(650); words = true; delay(3_200); words = false
    }
    // When a video shows up, its frame button says what it does for a moment too.
    var frameWords by remember { mutableStateOf(false) }
    val hasFrame = onFrame != null
    LaunchedEffect(hasFrame) { if (hasFrame) { delay(300); frameWords = true; delay(2_600); frameWords = false } else frameWords = false }
    val frameA by androidx.compose.animation.core.animateFloatAsState(if (frameWords || words) 1f else 0f, tween(220), label = "railFrameA")
    val wordsW by androidx.compose.animation.core.animateDpAsState(
        if (words || frameWords) 222.dp else Ui.BarHeight, spring(dampingRatio = 0.82f, stiffness = 260f), label = "railWords",
    )
    val wordsA by androidx.compose.animation.core.animateFloatAsState(if (words) 1f else 0f, tween(if (words) 260 else 160, delayMillis = if (words) 120 else 0), label = "railWordsA")
    val pageDp = (conf.screenHeightDp - 110).coerceAtLeast(300)
    val lift by androidx.compose.animation.core.animateDpAsState(
        if (siteBottom > 0.02f) maxOf(24f, pageDp * siteBottom + 14f).dp else 24.dp,
        spring(dampingRatio = 0.72f, stiffness = 380f), label = "railLift",
    )
    val railH by androidx.compose.animation.core.animateDpAsState(
        (62 + (if (show) 63 else 0) + (if (hasFrame) 63 else 0)).dp, spring(dampingRatio = 0.7f, stiffness = 360f), label = "railH",
    )
    val fullW = (conf.screenWidthDp - 20).dp
    val w = androidx.compose.ui.unit.lerp(fullW, wordsW, k)
    val h = androidx.compose.ui.unit.lerp(Ui.BarHeight, railH, k)
    val bottom = androidx.compose.ui.unit.lerp(12.dp, lift, k)
    val corner = Ui.BarShape
    val thumbs = remember(stack) { stack.mapNotNull { thumbCache.get(it) } }
    Box(
        modifier.padding(end = 10.dp, bottom = bottom).size(w, h)
            .shadow(14.dp, Ui.BarShape, clip = false)
            // In dark mode a lighter outline, so the rail stays easy to find on dark sites.
            .clip(corner).background(webCardBg).border(1.dp, if (Palette.dark) Color.White.copy(alpha = 0.22f) else webEdge, corner),
    ) {
        // The bar's look while it is still wide (start of the morph, and on the way back).
        if (k < 0.6f) Row(
            Modifier.fillMaxSize().graphicsLayer { alpha = (1f - k / 0.45f).coerceIn(0f, 1f) }.clickable(onClick = onResults).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Several, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
            Text(str(R.string.back_to_results), color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
        }
        if (k > 0.3f) Column(
            Modifier.align(Alignment.TopEnd).graphicsLayer { alpha = ((k - 0.35f) / 0.5f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.End,
        ) {
            if (onFrame != null) {
                RailRow(str(R.string.search_this_frame), frameA, Modifier.padding(top = 6.dp), onFrame) {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(Ui.Accent), contentAlignment = Alignment.Center) {
                        Icon(LineIcons.Lens, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Box(Modifier.padding(vertical = 6.dp).padding(end = 16.dp).width(26.dp).height(1.dp).background(webEdge))
            }
            val backLabel = if (closeInstead) str(R.string.close) else str(R.string.back_to_results)
            RailRow(backLabel, wordsA, if (onFrame != null) Modifier else Modifier.padding(top = 6.dp), onResults) {
                if (closeInstead) Icon(LineIcons.Close, null, tint = cs.onSurface, modifier = Modifier.size(19.dp))
                else ResultsStack(thumbs, count)
            }
            if (show) {
                Box(Modifier.padding(vertical = 6.dp).padding(end = 16.dp).width(26.dp).height(1.dp).background(webEdge))
                RailRow(str(R.string.show_my_photo), wordsA, Modifier, { onShowPhoto?.invoke() }) {
                    // Your photo: Trace's orange ring, so it never looks like the results mosaic above it.
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(Ui.Accent).padding(2.5.dp)) {
                        if (photo != null) androidx.compose.foundation.Image(photo, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                    }
                }
            }
        }
    }
}

/** One rail button: its words (while they're shown) to the left of a 46 dp round icon; the whole row taps. */
@Composable
internal fun RailRow(label: String, wordsA: Float, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.padding(horizontal = 6.dp).heightIn(min = Ui.BarButton).clip(CircleShape).springPress().clickable(onClick = onClick)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (wordsA > 0.01f) Text(
            label, color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false,
            modifier = Modifier.graphicsLayer { alpha = wordsA }.padding(start = 12.dp, end = 10.dp),
        )
        // Not clipped: the results count badge sits on the icon's edge (each icon rounds itself).
        Box(Modifier.size(Ui.BarButton), contentAlignment = Alignment.Center) { icon() }
    }
}

/** "Your results": a tiny 2×2 mosaic of your own result pictures (reads as "many") with their count; the grid
 *  icon when there are none. Kept inside the round button. */
@Composable
internal fun ResultsStack(thumbs: List<androidx.compose.ui.graphics.ImageBitmap>, count: Int) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(Ui.BarButton), contentAlignment = Alignment.Center) {
        if (thumbs.isEmpty()) Icon(LineIcons.Several, null, tint = cs.onSurface, modifier = Modifier.size(19.dp))
        else Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (c in 0..1) {
                    val bmp = thumbs.getOrNull(r * 2 + c)
                    val m = Modifier.size(13.dp).clip(RoundedCornerShape(4.dp))
                    if (bmp != null) androidx.compose.foundation.Image(bmp, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = m)
                    else Box(m.background(webBtnBg))
                }
            }
        }
        if (count > 0) Box(
            Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 4.dp).height(Ui.BadgeHeight).widthIn(min = Ui.BadgeHeight)
                .clip(CircleShape).background(Ui.Accent).border(1.5.dp, webCardBg, CircleShape).padding(horizontal = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            // The number rolls up when it changes (new results arrived while you browse).
            androidx.compose.animation.AnimatedContent(
                if (count > 99) "99+" else "$count",
                transitionSpec = {
                    (androidx.compose.animation.slideInVertically(spring(dampingRatio = 0.8f, stiffness = 600f)) { it } + androidx.compose.animation.fadeIn())
                        .togetherWith(androidx.compose.animation.slideOutVertically(spring(dampingRatio = 0.8f, stiffness = 600f)) { -it } + androidx.compose.animation.fadeOut())
                },
                label = "badge",
            ) { n -> Text(n, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 9.sp) }
        }
    }
}

internal fun copyLink(ctx: Context, url: String) {
    runCatching {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText(str(R.string.link), url))
        Notice.show(str(R.string.link_copied))
    }
}


/** A browser's loading line: glides forward as the page loads, fills up, then fades away. */
@Composable
internal fun BrowserProgress(progress: Int, show: Boolean) {
    val cs = MaterialTheme.colorScheme
    val loading = show && progress in 0..99
    val p by androidx.compose.animation.core.animateFloatAsState(
        if (loading) progress.coerceAtLeast(8) / 100f else 1f, tween(if (loading) 300 else 180), label = "loadLine",
    )
    val a by androidx.compose.animation.core.animateFloatAsState(if (loading) 1f else 0f, tween(if (loading) 0 else 350, delayMillis = if (loading) 0 else 150), label = "loadFade")
    Box(Modifier.fillMaxWidth().height(2.dp)) {
        Box(Modifier.fillMaxWidth(p).height(2.dp).graphicsLayer { alpha = a }.background(cs.onSurface))
    }
}



/** The page inside a pull-to-refresh: pulling down at the very top of the page reloads it. */
internal fun pullToRefresh(
    ctx: Context, w: WebView, holder: Array<androidx.swiperefreshlayout.widget.SwipeRefreshLayout?>,
): android.view.View {
    (w.parent as? android.view.ViewGroup)?.removeView(w)
    return androidx.swiperefreshlayout.widget.SwipeRefreshLayout(ctx).apply {
        addView(w, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        setColorSchemeColors(if (Palette.dark) 0xFFF5F4EF.toInt() else 0xFF1F1E1D.toInt())
        setProgressBackgroundColorSchemeColor(if (Palette.dark) 0xFF353431.toInt() else 0xFFE4E1D8.toInt())
        // Only when the page itself is at the top (not while scrolling up inside it).
        setOnChildScrollUpCallback { _, _ -> w.scrollY > 0 || w.canScrollVertically(-1) }
        setOnRefreshListener { w.reload() }
        holder[0] = this
    }
}

/** A full-screen video from a website: over the whole screen, system bars hidden; turning the phone works. */
@Composable
internal fun FullScreenVideo(view: android.view.View?) {
    val activity = androidx.activity.compose.LocalActivity.current ?: return
    DisposableEffect(view) {
        if (view == null) return@DisposableEffect onDispose { }
        val decor = activity.window.decorView as android.view.ViewGroup
        val frame = android.widget.FrameLayout(activity).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            addView(view, android.widget.FrameLayout.LayoutParams(-1, -1, android.view.Gravity.CENTER))
        }
        decor.addView(frame, android.view.ViewGroup.LayoutParams(-1, -1))
        val bars = androidx.core.view.WindowCompat.getInsetsController(activity.window, decor)
        bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        val before = activity.requestedOrientation
        activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        onDispose {
            bars.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = before
            frame.removeAllViews(); decor.removeView(frame)
        }
    }
}

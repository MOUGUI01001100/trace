package com.lahcen.trace

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.foundation.gestures.awaitEachGesture

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.delay

/**
 * Trace's own results for one engine: a header ("24 results from Google" · Open full page), the engine's
 * sections as chips, then the results in the layout picked in Settings.
 */
@Composable
fun NativeResultsView(
    engine: Engine, list: List<NativeItem>?, ua: String, onOpenFull: () -> Unit, onOpenItem: (NativeItem) -> Unit,
    onRetry: () -> Unit = {},
    /** Find the original: how far each result's picture is from your photo (img → differing bits). */
    sameness: Map<String, Int>? = null,
    sections: List<String> = emptyList(), section: Int = 0, onSection: (Int) -> Unit = {},
    guess: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val haptics = rememberHaptics()
    val line = Tok.line
    // Results whose picture can't be loaded are left out, so there are no empty grey tiles.
    val failed = remember(list) { mutableStateMapOf<String, Boolean>() }
    var filter by remember(engine) { mutableStateOf("") }
    val all = list?.filter { failed[it.img] != true }
    // Long lists get a small filter field: type a site or a word from the titles.
    val filtered = all?.let { l -> if (filter.isBlank()) l else l.filter { r -> r.site.contains(filter, true) || r.title.contains(filter, true) || r.href.contains(filter, true) } }
    // Exact copies of your photo first (stable: the engine's order is kept otherwise).
    val shown = if (sameness == null) filtered else filtered?.sortedBy { r -> if ((sameness[r.img] ?: 99) <= ImageHash.SAME) 0 else 1 }
    val onFail: (NativeItem) -> Unit = { failed[it.img] = true }
    Column(Modifier.fillMaxSize().background(cs.surface)) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    shown == null -> str(R.string.reading_x_results, engine.title)
                    shown.isEmpty() && filter.isNotBlank() -> str(R.string.nothing_matches_x, filter)
                    shown.isEmpty() -> str(R.string.no_results_from_x_yet, engine.title)
                    else -> plural(R.plurals.results_from, shown.size, engine.title)
                },
                color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.minimumInteractiveComponentSize().height(36.dp).clip(CircleShape).border(1.dp, line, CircleShape)
                    .clickable(onClickLabel = str(R.string.open_full_page)) { haptics.tap(); onOpenFull() }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(str(R.string.open_full_page), color = cs.onSurface, fontSize = TextSize.Subhead) }
        }
        if (sections.isNotEmpty()) Row(
            Modifier.padding(top = 10.dp, bottom = 4.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sections.forEachIndexed { i, label ->
                AppChip(selected = section == i, onClick = { if (section != i) { haptics.tick(); onSection(i) } }, label = label)
            }
        }
        // Debug builds only: what the Google Lens widening did.
        val lens = listOfNotNull(lensAddr.value?.let { "Address: $it" }, lensNote.value).joinToString("\n").ifEmpty { null }
        if (engine == Engine.GOOGLE && lens != null && isDebugBuild(androidx.compose.ui.platform.LocalContext.current)) Text(
            lens, color = cs.onSurfaceVariant, fontSize = TextSize.Caption,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(8.dp)).background(cs.surfaceContainerHigh).padding(8.dp),
        )
        if ((all?.size ?: 0) >= 12) AppTextField(
            filter, { filter = it }, str(R.string.filter_by_site_or_word), Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            leading = LineIcons.Search, autoFocus = false,
            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        )
        // First-time tip, then the results. Long-press any result for a quick preview.
        if (!shown.isNullOrEmpty()) Tip("preview", str(R.string.long_press_a_result_to_preview), Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        var preview by remember { mutableStateOf<NativeItem?>(null) }
        preview?.let { p -> ItemPreview(p, ua, { preview = null }, onOpenItem) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalItemPreview provides { preview = it }) {
            if (list == null) ReadingSkeleton()
            if (!shown.isNullOrEmpty()) Masonry(shown, ua, onOpenItem, onFail, badge = { r ->
                if (sameness != null && (sameness[r.img] ?: 99) <= ImageHash.SAME) str(R.string.exact_copy) else null
            })
            }
            // Nothing could be read: say what to do instead of a dead end.
            if (all != null && all.isEmpty()) Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(str(R.string.no_results_to_show_here_yet), color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.Medium)
                Text(
                    str(R.string.x_may_still_be_loading_or, engine.title),
                    color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, lineHeight = 20.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClaudeButton(str(R.string.open_full_page), { haptics.tap(); onOpenFull() }, Modifier.weight(1f), true, null, false)
                    ClaudeButton(str(R.string.try_again), { haptics.tap(); onRetry() }, Modifier.weight(1f), true, LineIcons.Refresh, true)
                }
            }
        }
    }
}

/** A result's picture; [natural] lets the box take the picture's own shape (masonry). */
@Composable
private fun Thumb(it: NativeItem, ua: String, onFail: (NativeItem) -> Unit, modifier: Modifier, natural: Boolean = false, fit: Boolean = false, priceTag: Boolean = false, corner: Int = 14) {
    val cs = MaterialTheme.colorScheme
    // Start from the picture already in memory (no empty frame), and from its known shape, so a tile that comes
    // back into view has its final height at once: otherwise the grid re-flows and jumps while scrolling up.
    val cached = remember(it.img) { thumbCache.get(it.img) }
    val bmp by produceState(cached, it.img) { if (value == null) { value = loadThumb(it.img, ua); if (value == null) onFail(it) } }
    val ratio = (bmp?.let { b -> b.width.toFloat() / b.height } ?: thumbRatio[it.img] ?: 1f).coerceIn(0.62f, 1.6f)
    // A picture that arrives fades in and settles (a touch of zoom), instead of popping onto a grey box.
    val shownA = remember(it.img) { Animatable(if (cached != null) 1f else 0f) }
    LaunchedEffect(bmp != null) { if (bmp != null && shownA.value < 1f) shownA.animateTo(1f, tween(320, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
    Box(
        (if (natural) modifier.aspectRatio(ratio) else modifier).clip(RoundedCornerShape(corner.dp)).background(cs.surfaceContainerHigh)
            // In dark mode a faint edge, so product photos on white don't glare out of the black page.
            .then(if (Palette.dark) Modifier.border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(corner.dp)) else Modifier),
    ) {
        bmp?.let { b ->
            Image(b, it.title, contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shownA.value; val z = 1.04f - 0.04f * shownA.value; scaleX = z; scaleY = z })
        }
        // Still loading: a soft shimmer instead of a flat grey box.
        if (bmp == null) Shimmer(Modifier.matchParentSize(), RoundedCornerShape(corner.dp))
        if (priceTag && it.price.isNotBlank()) PriceTag(it.price, Modifier.align(Alignment.BottomStart).padding(7.dp))
    }
}

@Composable
private fun PriceTag(p: String, modifier: Modifier) = Text(
    p, color = Color.White, fontSize = TextSize.Caption, fontWeight = FontWeight.SemiBold, maxLines = 1,
    modifier = modifier.clip(CircleShape).background(Color(0xCC1A1A1A)).padding(horizontal = 9.dp, vertical = 3.dp),
)

/**
 * The site's real icon (its favicon, through Google's icon service, cached like the thumbnails). Until it loads,
 * or when the site has none (Google then answers with a small generic globe), the site's coloured letter shows.
 */
@Composable
/** A site's icon. [plain] = the icon alone, no white tile behind it (the website screen's top bar). */
internal fun SiteDot(site: String, size: Int = 16, plain: Boolean = false) {
    val url = remember(site) { "https://www.google.com/s2/favicons?sz=64&domain=" + android.net.Uri.encode(site) }
    val ctx = LocalContext.current
    val ua = remember { browserUserAgent(ctx) }
    val icon by produceState(thumbCache.get(url)?.takeIf { it.width > 16 }, url) {
        if (value == null && Flags.siteIcons) value = loadThumb(url, ua)?.takeIf { it.width > 16 } // 16 px = the generic globe
    }
    val ic = icon
    if (ic != null) androidx.compose.foundation.Image(
        ic, null, contentScale = if (plain) ContentScale.Fit else ContentScale.Crop,
        modifier = if (plain) Modifier.size(size.dp) else Modifier.size(size.dp).clip(RoundedCornerShape((size / 4).dp)).background(Color.White),
    ) else {
        val hue = (site.hashCode().toLong() and 0xFFFF).toFloat() / 0xFFFF * 360f
        Box(
            Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(Color.hsv(hue, 0.55f, 0.78f)),
            contentAlignment = Alignment.Center,
        ) { Text(site.firstOrNull()?.uppercase() ?: "•", color = Color.White, fontSize = TextSize.Caption, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SiteLine(it: NativeItem, withPrice: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (it.site.isNotBlank()) { SiteDot(it.site); Spacer(Modifier.width(6.dp)) }
        Text(prettySite(it).ifBlank { str(R.string.image) }, color = cs.onSurfaceVariant, fontSize = TextSize.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (withPrice && it.price.isNotBlank()) Text(" · ${it.price}", color = cs.onSurface, fontSize = TextSize.Caption, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun Title(it: NativeItem, lines: Int = 2, size: Int = 14) {
    if (it.title.isNotBlank()) Text(
        it.title, color = MaterialTheme.colorScheme.onSurface, fontSize = size.sp, fontWeight = FontWeight.Medium,
        maxLines = lines, overflow = TextOverflow.Ellipsis,
    )
}

/** The page's title, Lens-style: the engine card's text cleaned, else the web page's own title, read once. */
@Composable
private fun PageTitle(it: NativeItem, ua: String) {
    val first = remember(it.href) { PageTitles.clean(it.title, it.site).ifBlank { PageTitles.known(it.href).orEmpty() } }
    val t by produceState(first, it.href) {
        if (value.isBlank() && Flags.pageTitles && it.href.startsWith("http")) value = PageTitles.fetch(it.href, ua)
    }
    if (t.isNotBlank()) Text(
        t, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium,
        maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}


// ---- 1 · Masonry ----
@Composable
private fun Masonry(items: List<NativeItem>, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit, badge: (NativeItem) -> String? = { null }, header: (@Composable () -> Unit)? = null) {
    val appeared = remember { mutableSetOf<String>() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Ad tiles sit among the results like one more result: the 5th tile, then every 12th.
    val withAds = Flags.ads && Flags.adsNative && !Ads.adFree(ctx) && items.size >= 6
    LaunchedEffect(withAds) { if (withAds) Ads.fillNatives() }
    val adSlots = if (withAds && Ads.natives.isNotEmpty()) generateSequence(4) { it + 12 }.takeWhile { it < items.size }.toList() else emptyList()
    val cs = MaterialTheme.colorScheme
    // The ad tile takes the grid's own colours: title like a result's, label like a site line, button like a chip.
    val adInk = cs.onSurface.toArgb(); val adMuted = cs.onSurfaceVariant.toArgb(); val adChip = ClaudeFill.toArgb()
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        // Room at the bottom for the floating engine switch.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        // A little more air between cards (premium feel).
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalItemSpacing = 22.dp,
    ) {
        // A header across both columns that scrolls away with the grid (the "All" calm-grid top).
        if (header != null) item(key = "header", span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) { header() }
        // Each ad tile goes right before the result whose place it takes.
        val order = buildList<Any> {
            var next = 0
            items.indices.forEach { i ->
                if (next < adSlots.size && adSlots[next] == i) { add(next); next++ }
                add(items[i])
            }
        }
        val indexOf = HashMap<NativeItem, Int>(items.size * 2).apply { items.forEachIndexed { i, x -> put(x, i) } }
        // The best match leads, across both columns, in the "All" list (when there are enough results to scan).
        val hero = header != null && items.size >= 8
        items(order.size, key = { k -> order[k].let { o -> if (o is Int) "ad_$o" else (o as NativeItem).let { it.href + it.img } } },
            contentType = { k -> if (order[k] is Int) "ad" else if (hero && order[k] === items.firstOrNull()) "hero" else "result" },
            span = { k -> if (hero && order[k] === items.firstOrNull()) androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine else androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.SingleLane }) { k ->
            val o = order[k]
            if (o is Int) {
                val ad = Ads.nativeFor(o)
                if (ad != null) androidx.compose.ui.viewinterop.AndroidView(
                    factory = { c -> Ads.tileView(c, ad, adInk, adMuted, adChip) }, modifier = Modifier.fillMaxWidth(),
                )
                return@items
            }
            val i = indexOf[o as NativeItem] ?: 0
            val it = items[i]
            // The first tiles fade and rise in one after another, once (not again when scrolled back to).
            val key = it.href + it.img
            val fresh = i < 8 && key !in appeared
            val a = remember { Animatable(if (fresh) 0f else 1f) }
            LaunchedEffect(Unit) {
                if (fresh) { appeared += key; delay(i * 45L); a.animateTo(1f, tween(280)) }
            }
            // animateItem: when the order changes once (likeness check done), tiles glide to their new places.
            val isHero = hero && i == 0
            // The result you just came back from glows once, so you see where you were.
            val visited = it.href in Visited.hrefs
            val back = remember(key) { Animatable(0f) }
            LaunchedEffect(Visited.last, Visited.returns) {
                if (Visited.last == it.href && Visited.returns > 0) { back.snapTo(1f); delay(250); back.animateTo(0f, tween(1400)) }
            }
            Column(Modifier.animateItem().graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 18.dp.toPx() }
                .clip(RoundedCornerShape(14.dp)).tapOrPreview(it, open)) {
                Box {
                    // The lead tile shows the whole picture (fitted, not cropped) in a fixed 240 dp frame (a tall picture overflowed
                    // its frame and covered the site name when its shape was used).
                    Thumb(it, ua, onFail, if (isHero) Modifier.fillMaxWidth().height(240.dp) else Modifier.fillMaxWidth(), natural = !isHero, fit = isHero, priceTag = true, corner = if (isHero) 20 else 16)
                    if (back.value > 0.01f) Box(Modifier.matchParentSize().border(3.dp, Ui.Accent.copy(alpha = back.value), RoundedCornerShape(if (isHero) 20.dp else 16.dp)))
                    // Already opened: a small check in the corner.
                    if (visited) Box(
                        Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).clip(CircleShape).background(Color(0xCC1A1A1A)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.Check, str(R.string.visited), tint = Color.White, modifier = Modifier.size(13.dp)) }
                    // An exact copy lights up once with a soft glowing outline ("found it!"), then keeps a faint one.
                    if (it.img in LocalCopies.current) {
                        val glow = remember(key) { Animatable(0f) }
                        LaunchedEffect(key) {
                            if (key !in glowed) { glowed += key; glow.animateTo(1f, tween(380)); glow.animateTo(0.35f, tween(900)) } else glow.snapTo(0.35f)
                        }
                        Box(Modifier.matchParentSize().border((1.5f + 1.5f * glow.value).dp, Color.White.copy(alpha = 0.25f + 0.6f * glow.value), RoundedCornerShape(16.dp)))
                    }
                    if (it in LocalPicked.current) Box(
                        Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.35f)).border(2.dp, Color.White, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        Box(Modifier.padding(8.dp).size(26.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                            Icon(LineIcons.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        }
                    }
                    badge(it)?.let { b ->
                        Text(
                            b, color = Color.White, fontSize = TextSize.Caption, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            modifier = Modifier.align(Alignment.TopStart).padding(7.dp).clip(CircleShape).background(Color(0xCC1A1A1A)).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                // Like Lens: the site (icon + name) first, then the page's title under it.
                Column(Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp)) { SiteLine(it); Spacer(Modifier.height(4.dp)); PageTitle(it, ua) }
            }
        }
    }
}

/** Pictures that are exact copies of your photo (they glow once in the grid). */
internal val LocalCopies = staticCompositionLocalOf<Set<String>> { emptySet() }
/** Copies that already glowed (once per app run). */
private val glowed = HashSet<String>()

/** Long-press on a result: who to tell (set by NativeResultsView). */
private val LocalItemPreview = staticCompositionLocalOf<(NativeItem) -> Unit> { {} }

/** Tap opens the result; long-press shows the quick preview. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.tapOrPreview(item: NativeItem, open: (NativeItem) -> Unit): Modifier {
    val haptics = rememberHaptics()
    val pv = LocalItemPreview.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Where the tile sits on screen: the website grows out of it (and shrinks back into it).
    val at = remember { arrayOfNulls<androidx.compose.ui.geometry.Rect>(1) }
    // As soon as the finger lands (before the tap ends), open the connection to the result's site.
    return this.onGloballyPositioned { at[0] = it.boundsInWindow() }.springPress(0.97f).pointerInput(item.href) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            Warmup.preconnectUrl(ctx, item.href)
        }
    }.combinedClickable(
        onClickLabel = str(R.string.open_x, item.site), onClick = { haptics.tap(); OpenFrom.set(at[0], item.img); Visited.mark(item.href); open(item) },
        onLongClickLabel = str(R.string.preview), onLongClick = { haptics.longPress(); Tips.done("preview"); pv(item) },
    )
}

/** Quick preview: the big picture, title, site and price, with Open · Copy link · Share. */
@Composable
private fun ItemPreview(it: NativeItem, ua: String, onDismiss: () -> Unit, open: (NativeItem) -> Unit, onSelect: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val grow = remember { Animatable(0.9f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 600f)) }
        Column(
            Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }.padding(horizontal = 20.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)).background(DialogBg).padding(12.dp),
        ) {
            Thumb(it, ua, {}, Modifier.fillMaxWidth().height(300.dp), fit = true, corner = 20)
            Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp)) {
                Title(it, lines = 3, size = 17); Spacer(Modifier.height(4.dp)); SiteLine(it, withPrice = true)
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClaudeButton(str(R.string.copy_link), { haptics.tap(); copyLink(ctx, it.href); onDismiss() }, Modifier.weight(1f), true, null, false)
                ClaudeButton(str(R.string.share), { haptics.tap(); shareLink(ctx, it.href); onDismiss() }, Modifier.weight(1f), true, null, false)
            }
            if (onSelect != null) ClaudeButton(str(R.string.select_several), { haptics.tap(); onSelect(); onDismiss() }, Modifier.fillMaxWidth().padding(top = 8.dp), true, LineIcons.Check, false)
            ClaudeButton(str(R.string.open), { haptics.tap(); onDismiss(); OpenFrom.set(null, it.img); open(it) }, Modifier.fillMaxWidth().padding(top = 8.dp), true, null, true)
        }
    }
}


/**
 * The "All" list, "calm grid": a name for the photo (serif), Google's short overview, filter chips (All,
 * Exact copies, Shops), then every engine's results in one grid, each page once; a badge shows which engines
 * found it. When the results were compared with your photo, [merged] comes sorted by likeness and "All" shows
 * the first [closeCount] (close matches) with a switch to show every result. The header scrolls with the grid.
 */
@Composable
fun MergedResultsView(
    merged: List<Merged>, stillReading: Boolean, ua: String, close: Set<String>? = null, comparing: Boolean = false,
    title: String? = null, overview: String? = null, copies: Set<String> = emptySet(), engineCount: Int = 3,
    // Still putting the results in order (or Google's name and overview are still coming): keep the skeleton up
    // so nothing jumps when they land.
    ordering: Boolean = false, headerPending: Boolean = false,
    // Back to the photo to circle what you meant ("Not this?" under the name, and when nothing was found).
    onNotThis: (() -> Unit)? = null,
    onOpenItem: (NativeItem) -> Unit,
) {
    val shownCopies = remember { intArrayOf(0) }
    val cs = MaterialTheme.colorScheme
    val failed = remember(merged) { mutableStateMapOf<String, Boolean>() }
    // Every result shows at once (best matches first); "Close matches only" narrows it.
    var everything by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf(0) } // 0 all · 1 exact copies · 2 shops
    val byFilter = when (filter) {
        1 -> merged.filter { it.item.img in copies }
        2 -> Prices.cheapestFirst(merged.filter { it.item.price.isNotBlank() }) { it.item.price }
        else -> merged
    }
    // Several results picked (long-press → Select several): taps add or remove, a bar offers Copy and Share.
    val picked = remember(merged) { mutableStateListOf<NativeItem>() }
    var selecting by remember(merged) { mutableStateOf(false) }
    fun toggle(item: NativeItem) { if (item in picked) picked.remove(item) else picked.add(item); if (picked.isEmpty()) selecting = false }
    val openOrPick: (NativeItem) -> Unit = { item -> if (selecting) toggle(item) else onOpenItem(item) }
    val hasMore = close != null && merged.count { it.item.img in close } < merged.size
    val limited = filter == 0 && hasMore && !everything
    val shown = if (ordering) emptyList() else byFilter.filter { (!limited || it.item.img in close!!) && failed[it.item.img] != true }
    val byItem = remember(merged) { merged.associateBy({ it.item }, { it.engines }) }
    var preview by remember { mutableStateOf<NativeItem?>(null) }
    preview?.let { p -> ItemPreview(p, ua, { preview = null }, onOpenItem, onSelect = { selecting = true; if (p !in picked) picked.add(p) }) }
    val haptics = rememberHaptics()
    val header: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (headerPending && title.isNullOrBlank()) {
                // The size of the title and overview to come, so the grid doesn't get pushed down when they arrive.
                Shimmer(Modifier.fillMaxWidth(0.72f).height(28.dp), RoundedCornerShape(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Shimmer(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(6.dp))
                    Shimmer(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(6.dp))
                    Shimmer(Modifier.fillMaxWidth(0.6f).height(14.dp), RoundedCornerShape(6.dp))
                }
            }
            if (!title.isNullOrBlank()) Column {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        title, color = cs.onSurface, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        fontSize = 28.sp, lineHeight = 33.sp, fontWeight = FontWeight.Medium, maxLines = 2,
                    )
                }
                // Google's guess can be wrong: one tap back to the photo to circle what you meant.
                if (onNotThis != null) Text(
                    str(R.string.not_this), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, fontWeight = FontWeight.Medium,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                    modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = str(R.string.circle_what_to_search)) { haptics.tap(); onNotThis() }.padding(vertical = 6.dp, horizontal = 2.dp),
                )
            }
            if (!overview.isNullOrBlank()) {
                // Two lines, so results start high; the link opens the rest in place.
                var full by remember(overview) { mutableStateOf(false) }
                var longer by remember(overview) { mutableStateOf(false) }
                // A small chevron at the end opens or closes the rest (no separate link line taking room).
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).then(if (longer || full) Modifier.clickable(onClickLabel = if (full) str(R.string.show_less) else str(R.string.read_google_overview)) { haptics.tick(); full = !full } else Modifier),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        overview, color = cs.onSurfaceVariant, fontSize = TextSize.Body, lineHeight = 22.sp,
                        maxLines = if (full) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { if (!full) longer = it.hasVisualOverflow }, modifier = Modifier.weight(1f),
                    )
                    if (longer || full) {
                        val turn by androidx.compose.animation.core.animateFloatAsState(if (full) 180f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 500f), label = "chev")
                        Icon(LineIcons.ChevronDown, null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, bottom = 2.dp).size(18.dp).graphicsLayer { rotationZ = turn })
                    }
                }
            }
            // Chips only when there is something to pick besides "All".
            val nCopies = merged.count { it.item.img in copies }; val nShops = merged.count { it.item.price.isNotBlank() }
            if (nCopies > 0 || nShops > 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(str(R.string.all_engines), str(R.string.exact_copies), str(R.string.shops)).forEachIndexed { i, label ->
                    val n = when (i) { 1 -> nCopies; 2 -> nShops; else -> 1 }
                    // The copies count shows once comparing is done, so it doesn't climb (7, 12, 18…) while you read.
                    // While comparing again (new results came in), keep the last count instead of hiding it (3 → blank → 6).
                    val lastCopies = shownCopies[0]
                    if (i == 1 && !comparing) shownCopies[0] = n
                    val shownN = if (i == 1 && comparing) lastCopies else n
                    if (i == 0 || n > 0 || (i == 1 && shownN > 0)) AppChip(selected = filter == i, onClick = { haptics.tick(); filter = i }, label = if (i == 0 || shownN == 0) label else "$label  $shownN")
                }
            }
            // The count line only while it says something useful (reading, comparing, close matches, cheapest first):
            // once the results are in, the tiles speak for themselves and start higher.
            // The count climbs to each new total (2 → 14 → 59) instead of jumping.
            val countShown by androidx.compose.animation.core.animateIntAsState(shown.size, androidx.compose.animation.core.tween(600), label = "count")
            val countUseful = ordering || (shown.isEmpty() && stillReading) || limited || comparing || (filter == 2 && shown.size > 1) || (filter == 0 && hasMore)
            if (countUseful) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        ordering -> str(R.string.comparing_with_your_photo)
                        shown.isEmpty() && stillReading -> str(R.string.reading_all_engines)
                        limited -> str(R.string.x_close_matches, shown.size)
                        else -> plural(R.plurals.merged_results, countShown) + if (filter == 2 && shown.size > 1) " · " + str(R.string.cheapest_first) else ""
                    } + if (comparing && shown.isNotEmpty() && !ordering) " · " + str(R.string.comparing_with_your_photo) else "",
                    color = cs.onSurface, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                )
                if (filter == 0 && hasMore && !ordering) androidx.compose.material3.TextButton(onClick = { everything = !everything }) {
                    Text(if (everything) str(R.string.close_matches_only) else str(R.string.show_all_x, merged.size), fontSize = TextSize.Subhead)
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        // A success tap on the phone when exact copies are first found.
        val hadCopies = remember(merged.isEmpty()) { mutableStateOf(copies.isNotEmpty()) }
        // "Found it!": a small double tap on the phone when exact copies are first found.
        LaunchedEffect(copies.isNotEmpty()) { if (copies.isNotEmpty() && !hadCopies.value) { hadCopies.value = true; haptics.success(); kotlinx.coroutines.delay(140); haptics.tick() } }
        CompositionLocalProvider(LocalItemPreview provides { preview = it }, LocalPicked provides picked.toSet(), LocalCopies provides copies) {
            if (shown.isNotEmpty()) Masonry(shown.map { it.item }, ua, openOrPick, { failed[it.img] = true }, { item ->
                byItem[item]?.takeIf { it.size > 1 }?.joinToString(" · ")
            }, header = header)
            else Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                header()
                if (stillReading || ordering) ReadingSkeleton()
                // Nothing found anywhere: what usually helps, and a button that does it.
                else if (merged.isEmpty()) {
                    EmptyState(str(R.string.nothing_found_title), str(R.string.nothing_found_tip), LineIcons.Search, fill = false)
                    if (onNotThis != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ClaudeButton(str(R.string.circle_main_object), { haptics.tap(); onNotThis() }, Modifier, true, LineIcons.Crop, true)
                    }
                }
            }
        }
        if (selecting) {
            val ctx = LocalContext.current
            val links = picked.joinToString("\n") { it.href }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 10.dp, end = 10.dp, bottom = 86.dp)
                    .clip(CircleShape).background(Cards.bg).border(1.dp, Cards.edge, CircleShape).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(str(R.string.x_selected, picked.size), color = cs.onSurface, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 12.dp))
                ClaudeButton(str(R.string.copy_link), { haptics.tap(); copyLink(ctx, links); picked.clear(); selecting = false }, Modifier, true, null, false)
                ClaudeButton(str(R.string.share), { haptics.tap(); shareLink(ctx, links); picked.clear(); selecting = false }, Modifier, true, null, true)
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = str(R.string.cancel)) { picked.clear(); selecting = false }, contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Close, str(R.string.cancel), tint = cs.onSurface, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** The results picked in selection mode, so their tiles show a check. */
private val LocalPicked = compositionLocalOf<Set<NativeItem>> { emptySet() }


/** While an engine's results are being read: the grid's shape, shimmering, instead of an empty screen. */
@Composable
private fun ReadingSkeleton() {
    val heights = listOf(150, 210, 190, 140, 170, 220)
    Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (col in 0..1) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            heights.filterIndexed { i, _ -> i % 2 == col }.forEach { h ->
                Shimmer(Modifier.fillMaxWidth().height(h.dp), RoundedCornerShape(14.dp))
                Shimmer(Modifier.fillMaxWidth(0.7f).height(10.dp), RoundedCornerShape(5.dp))
            }
        }
    }
}

/**
 * Results you opened, kept per search (also after closing Trace and reopening the search from Recent): they get
 * a small check, and the last one glows once when you come back.
 */
object Visited {
    val hrefs = androidx.compose.runtime.mutableStateListOf<String>()
    var last by mutableStateOf<String?>(null)
    /** Bumped each time you come back from a site, so the glow plays again. */
    var returns by mutableStateOf(0)
    private var key: String? = null
    private var prefs: android.content.SharedPreferences? = null

    /** The search on screen: loads what you opened in it before (nothing for a new search). */
    fun open(ctx: android.content.Context, searchId: String?) {
        val k = searchId?.let { "v_$it" }
        if (k == key) return
        key = k; last = null
        val sp = ctx.getSharedPreferences("visited", android.content.Context.MODE_PRIVATE).also { prefs = it }
        hrefs.clear()
        if (k != null) hrefs.addAll(sp.getStringSet(k, emptySet()).orEmpty())
    }
    fun mark(href: String) {
        if (href !in hrefs) hrefs += href
        last = href
        val k = key ?: return
        prefs?.edit()?.putStringSet(k, hrefs.takeLast(200).toSet())?.apply()
    }
    fun cameBack() { returns++ }
}

/**
 * A site's own name when its page gives one ("UltraPC" for ultrapc.ma, from "Meta Quest 3 … | UltraPC"),
 * else its address. Only a title part that matches the address is taken, so a page's headline never shows as a name.
 */
internal fun prettySite(it: NativeItem): String {
    val site = it.site
    val root = site.lowercase().removePrefix("www.").removePrefix("m.").substringBefore('.').filter { c -> c.isLetterOrDigit() }
    if (root.length < 3) return site
    val parts = it.title.split(" | ", " - ", " – ", " — ", " · ", " :: ").map { p -> p.trim() }.filter { p -> p.length in 2..24 }
    val name = (parts.drop(1).reversed() + parts.take(1)).firstOrNull { p ->
        val n = p.lowercase().filter { c -> c.isLetterOrDigit() }
        n == root || (n.length >= 4 && (n.startsWith(root) || root.startsWith(n)))
    }
    return name ?: site
}

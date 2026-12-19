package com.lahcen.trace
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import kotlinx.coroutines.launch

/** The native results layouts to compare (Settings → Searching → Results layout). */
object NativeLayouts {
    const val MASONRY = 0; const val BEST = 1; const val BY_SITE = 2; const val COMPARE = 3; const val ONE = 4; const val SUMMARY = 5
    val names = listOf("Masonry", "Best match first", "By site", "Compare list", "One at a time", "Smart summary")
}

/** What the price text is worth as a number (for sorting and "lowest"), or null. */
private fun priceValue(p: String): Double? =
    Regex("""\d[\d\s.,]*""").find(p)?.value?.replace(Regex("""[\s,]"""), "")?.let { v ->
        // "1.299" style thousands → 1299; "79.99" stays 79.99
        if (Regex("""\.\d{3}$""").containsMatchIn(v)) v.replace(".", "") else v
    }?.toDoubleOrNull()

private val VIDEO_SITES = listOf("youtube.com", "youtu.be", "tiktok.com", "vimeo.com", "dailymotion.com", "instagram.com", "facebook.com")
private fun NativeItem.isVideo() = VIDEO_SITES.any { site.endsWith(it) }

/**
 * Trace's own results for one engine: a header ("24 results from Google" · Open full page), the engine's
 * sections as chips, then the results in the layout picked in Settings.
 */
@Composable
fun NativeResultsView(
    engine: Engine, list: List<NativeItem>?, ua: String, onOpenFull: () -> Unit, onOpenItem: (NativeItem) -> Unit,
    sections: List<String> = emptyList(), section: Int = 0, onSection: (Int) -> Unit = {},
    guess: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val line = if (cs.surface.luminance() < 0.5f) Color(0xFF393939) else cs.outlineVariant
    // Results whose picture can't be loaded are left out, so there are no empty grey tiles.
    val failed = remember(list) { mutableStateMapOf<String, Boolean>() }
    val shown = list?.filter { failed[it.img] != true }
    val onFail: (NativeItem) -> Unit = { failed[it.img] = true }
    Column(Modifier.fillMaxSize().background(cs.surface)) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    shown == null -> "Reading ${engine.title} results…"
                    shown.isEmpty() -> "Couldn't read ${engine.title} here"
                    else -> "${shown.size} result${if (shown.size == 1) "" else "s"} from ${engine.title}"
                },
                color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.height(36.dp).clip(CircleShape).border(1.dp, line, CircleShape)
                    .clickable(onClickLabel = "Open full page") { haptics.tap(); onOpenFull() }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Open full page", color = cs.onSurface, fontSize = 14.sp) }
        }
        if (sections.isNotEmpty()) Row(
            Modifier.padding(top = 10.dp, bottom = 4.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sections.forEachIndexed { i, label ->
                AppChip(selected = section == i, onClick = { if (section != i) { haptics.tick(); onSection(i) } }, label = label)
            }
        }
        // First-time tip, then the results. Long-press any result for a quick preview.
        if (!shown.isNullOrEmpty()) Tip("preview", "Long-press a result to preview it", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        var preview by remember { mutableStateOf<NativeItem?>(null) }
        preview?.let { p -> ItemPreview(p, ua, { preview = null }, onOpenItem) }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.runtime.CompositionLocalProvider(LocalItemPreview provides { preview = it }) {
            if (!shown.isNullOrEmpty()) when (Palette.nativeLayout) {
                NativeLayouts.BEST -> BestFirst(shown, ua, onOpenItem, onFail)
                NativeLayouts.BY_SITE -> BySite(shown, ua, onOpenItem, onFail)
                NativeLayouts.COMPARE -> CompareList(shown, ua, onOpenItem, onFail)
                NativeLayouts.ONE -> OneAtATime(shown, ua, onOpenItem, onFail)
                NativeLayouts.SUMMARY -> SmartSummary(shown, ua, guess, onOpenItem, onFail)
                else -> Masonry(shown, ua, onOpenItem, onFail)
            }
            }
        }
    }
}

/** A result's picture; [natural] lets the box take the picture's own shape (masonry). */
@Composable
private fun Thumb(it: NativeItem, ua: String, onFail: (NativeItem) -> Unit, modifier: Modifier, natural: Boolean = false, fit: Boolean = false, priceTag: Boolean = false, corner: Int = 14) {
    val cs = MaterialTheme.colorScheme
    val bmp by produceState<ImageBitmap?>(null, it.img) { value = loadThumb(it.img, ua); if (value == null) onFail(it) }
    val ratio = bmp?.let { b -> (b.width.toFloat() / b.height).coerceIn(0.62f, 1.6f) } ?: 1f
    Box(
        (if (natural) modifier.aspectRatio(ratio) else modifier).clip(RoundedCornerShape(corner.dp)).background(cs.surfaceContainerHigh),
    ) {
        bmp?.let { b -> Image(b, it.title, contentScale = if (fit) ContentScale.Fit else ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (priceTag && it.price.isNotBlank()) PriceTag(it.price, Modifier.align(Alignment.BottomStart).padding(7.dp))
    }
}

@Composable
private fun PriceTag(p: String, modifier: Modifier) = Text(
    p, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
    modifier = modifier.clip(CircleShape).background(Color(0xCC1A1A1A)).padding(horizontal = 9.dp, vertical = 3.dp),
)

/** The site's little coloured letter, so sites are easy to tell apart. */
@Composable
private fun SiteDot(site: String) {
    val hue = (site.hashCode().toLong() and 0xFFFF).toFloat() / 0xFFFF * 360f
    Box(
        Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).background(Color.hsv(hue, 0.55f, 0.78f)),
        contentAlignment = Alignment.Center,
    ) { Text(site.firstOrNull()?.uppercase() ?: "•", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SiteLine(it: NativeItem, withPrice: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (it.site.isNotBlank()) { SiteDot(it.site); Spacer(Modifier.width(6.dp)) }
        Text(it.site.ifBlank { "Image" }, color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (withPrice && it.price.isNotBlank()) Text(" · ${it.price}", color = cs.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun Title(it: NativeItem, lines: Int = 2, size: Int = 14) {
    if (it.title.isNotBlank()) Text(
        it.title, color = MaterialTheme.colorScheme.onSurface, fontSize = size.sp, fontWeight = FontWeight.Medium,
        maxLines = lines, overflow = TextOverflow.Ellipsis,
    )
}

/** Small outlined action (Open · Copy link · Share). */
@Composable
private fun MiniAction(text: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Box(
        Modifier.height(32.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
            .clickable(onClickLabel = text) { haptics.tap(); onClick() }.padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = cs.onSurface, fontSize = 13.sp) }
}

private fun copyLink(ctx: android.content.Context, url: String) {
    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Link", url))
    Toast.makeText(ctx, "Link copied", Toast.LENGTH_SHORT).show()
}

// ---- 1 · Masonry ----
@Composable
private fun Masonry(items: List<NativeItem>, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit) {
    val haptics = rememberHaptics()
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalItemSpacing = 14.dp,
    ) {
        items(items.size, key = { items[it].href + items[it].img }) { i ->
            val it = items[i]
            Column(Modifier.clip(RoundedCornerShape(14.dp)).tapOrPreview(it, open)) {
                Thumb(it, ua, onFail, Modifier.fillMaxWidth(), natural = true, priceTag = true)
                Column(Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp)) { Title(it); Spacer(Modifier.height(3.dp)); SiteLine(it) }
            }
        }
    }
}

// ---- 2 · Best match first ----
@Composable
private fun BestFirst(items: List<NativeItem>, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val top = items.first()
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "top") {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(ClaudeRow).tapOrPreview(top, open)) {
                Box {
                    Thumb(top, ua, onFail, Modifier.fillMaxWidth().aspectRatio(4f / 3f), corner = 0)
                    Text("Best match", color = Color(0xFF8AB4F8), fontSize = 12.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp).clip(CircleShape).background(Color(0xE61F3550)).padding(horizontal = 10.dp, vertical = 4.dp))
                }
                Column(Modifier.padding(14.dp)) {
                    Title(top, size = 16); Spacer(Modifier.height(4.dp)); SiteLine(top, withPrice = true)
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniAction("Open") { open(top) }
                        MiniAction("Copy link") { copyLink(ctx, top.href) }
                        MiniAction("Share") { shareLink(ctx, top.href) }
                    }
                }
            }
        }
        if (items.size > 1) item(key = "more") { Text("More like this", color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp)) }
        items(items.drop(1), key = { it.href + it.img }) { it -> ResultRow(it, ua, open, onFail) }
    }
}

@Composable
private fun ResultRow(it: NativeItem, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit, actions: Boolean = false) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).tapOrPreview(it, open).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(it, ua, onFail, Modifier.size(64.dp), corner = 12)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Title(it, lines = 2, size = 14); Spacer(Modifier.height(3.dp)); SiteLine(it)
            if (actions) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniAction("Open") { open(it) }
                MiniAction("Copy") { copyLink(ctx, it.href) }
            }
        }
        if (it.price.isNotBlank()) Text(it.price, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

// ---- 3 · By site ----
@Composable
private fun BySite(items: List<NativeItem>, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val groups = remember(items) { items.groupBy { it.site.ifBlank { "Other pictures" } }.toList().sortedByDescending { it.second.size } }
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(groups, key = { it.first }) { (site, list) ->
            val first = list.first()
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ClaudeRow).padding(12.dp)) {
                Row(Modifier.fillMaxWidth().clickable { haptics.tap(); open(first) }, verticalAlignment = Alignment.CenterVertically) {
                    if (first.site.isNotBlank()) { SiteDot(site); Spacer(Modifier.width(8.dp)) }
                    Text(site, color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    list.firstOrNull { it.price.isNotBlank() }?.let { Text(it.price, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
                Text(
                    "${list.size} picture${if (list.size == 1) "" else "s"}" + (first.title.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(list, key = { it.href + it.img }) { it ->
                        Box(Modifier.tapOrPreview(it, open)) { Thumb(it, ua, onFail, Modifier.size(78.dp), corner = 12) }
                    }
                }
            }
        }
    }
}

// ---- 4 · Compare list ----
@Composable
private fun CompareList(items: List<NativeItem>, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit) {
    val haptics = rememberHaptics()
    var sort by remember { mutableIntStateOf(0) } // 0 as found, 1 price low→high
    val list = remember(items, sort) {
        if (sort == 1) items.sortedWith(compareBy(nullsLast()) { priceValue(it.price) }) else items
    }
    Column {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppChip(selected = sort == 0, onClick = { haptics.tick(); sort = 0 }, label = "As found")
            AppChip(selected = sort == 1, onClick = { haptics.tick(); sort = 1 }, label = "Price ↑")
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp)) {
            items(list, key = { it.href + it.img }) { it ->
                ResultRow(it, ua, open, onFail, actions = true)
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))
            }
        }
    }
}

// ---- 5 · One at a time ----
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OneAtATime(items: List<NativeItem>, ua: String, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { items.size }
    val strip = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(pager.currentPage) { haptics.tick(); strip.animateScrollToItem((pager.currentPage - 2).coerceAtLeast(0)) }
    Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 12.dp) { p ->
            val it = items[p]
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().tapOrPreview(it, open)) {
                    Thumb(it, ua, onFail, Modifier.fillMaxSize(), fit = true, corner = 20)
                    Text("${p + 1} / ${items.size}", color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(Color(0x991A1A1A)).padding(horizontal = 9.dp, vertical = 3.dp))
                }
                Column(Modifier.padding(top = 10.dp)) { Title(it, lines = 2, size = 16); Spacer(Modifier.height(4.dp)); SiteLine(it, withPrice = true) }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClaudeButton("‹", { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } }, Modifier.width(64.dp), pager.currentPage > 0, null, false)
            ClaudeButton("Open page", { haptics.tap(); open(items[pager.currentPage]) }, Modifier.weight(1f), true, null, true)
            ClaudeButton("›", { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(items.lastIndex)) } }, Modifier.width(64.dp), pager.currentPage < items.lastIndex, null, false)
        }
        LazyRow(state = strip, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(items, key = { _, it -> it.href + it.img }) { i, it ->
                val on = i == pager.currentPage
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
                        .border(if (on) 2.dp else 0.dp, if (on) cs.onSurface else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { scope.launch { pager.animateScrollToPage(i) } },
                ) { Thumb(it, ua, onFail, Modifier.fillMaxSize(), corner = 10) }
            }
        }
    }
}

// ---- 6 · Smart summary ----
@Composable
private fun SmartSummary(items: List<NativeItem>, ua: String, guess: String?, open: (NativeItem) -> Unit, onFail: (NativeItem) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val violet = Color(0xFFC9C0FF)
    val priced = items.filter { it.price.isNotBlank() }
    val lowest = priced.minByOrNull { priceValue(it.price) ?: Double.MAX_VALUE }
    val shops = priced.map { it.site }.filter { it.isNotBlank() }.distinct().size
    val videos = items.count { it.isVideo() }
    var kind by remember { mutableIntStateOf(0) }
    val kinds = listOf("All", "Shops", "Videos", "Pages")
    val list = when (kind) {
        1 -> priced
        2 -> items.filter { it.isVideo() }
        3 -> items.filter { it.site.isNotBlank() && !it.isVideo() && it.price.isBlank() }
        else -> items
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF1E1A2E)).padding(14.dp)) {
                Text("Looks like", color = violet.copy(alpha = 0.8f), fontSize = 12.sp)
                Text(guess?.takeIf { it.isNotBlank() } ?: items.first().title.ifBlank { "Your photo" }, color = Color(0xFFEDEDED), fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    @Composable fun Fact(t: String, onClick: (() -> Unit)? = null) = Text(
                        t, color = violet, fontSize = 13.sp,
                        modifier = Modifier.clip(CircleShape).background(Color(0xFF2C2550))
                            .then(if (onClick != null) Modifier.clickable { haptics.tap(); onClick() } else Modifier)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                    lowest?.let { l -> Fact("Lowest ${l.price}") { open(l) } }
                    if (shops > 0) Fact("$shops shop${if (shops == 1) "" else "s"}") { kind = 1 }
                    if (videos > 0) Fact("$videos video${if (videos == 1) "" else "s"}") { kind = 2 }
                    Fact("${items.size} results")
                }
            }
        }
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.forEachIndexed { i, k -> AppChip(selected = kind == i, onClick = { haptics.tick(); kind = i }, label = k) }
            }
        }
        if (list.isEmpty()) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
            EmptyState("Nothing here", "Try All, or another section.", LineIcons.Search, fill = false)
        }
        items(list, key = { it.href + it.img }) { it ->
            Column(Modifier.clip(RoundedCornerShape(12.dp)).tapOrPreview(it, open)) {
                Thumb(it, ua, onFail, Modifier.fillMaxWidth().aspectRatio(1f), priceTag = true, corner = 12)
                Text(it.site.ifBlank { it.title }.removeSuffix(".com"), color = cs.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
            }
        }
    }
}

/** Long-press on a result: who to tell (set by NativeResultsView). */
private val LocalItemPreview = androidx.compose.runtime.staticCompositionLocalOf<(NativeItem) -> Unit> { {} }

/** Tap opens the result; long-press shows the quick preview. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.tapOrPreview(item: NativeItem, open: (NativeItem) -> Unit): Modifier {
    val haptics = rememberHaptics()
    val pv = LocalItemPreview.current
    return this.combinedClickable(
        onClickLabel = "Open ${item.site}", onClick = { haptics.tap(); open(item) },
        onLongClickLabel = "Preview", onLongClick = { haptics.longPress(); Tips.done("preview"); pv(item) },
    )
}

/** Quick preview: the big picture, title, site and price, with Open · Copy link · Share. */
@Composable
private fun ItemPreview(it: NativeItem, ua: String, onDismiss: () -> Unit, open: (NativeItem) -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val grow = remember { androidx.compose.animation.core.Animatable(0.9f) }
        androidx.compose.runtime.LaunchedEffect(Unit) { grow.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 600f)) }
        Column(
            Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }.padding(horizontal = 20.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)).background(DialogBg).padding(12.dp),
        ) {
            Thumb(it, ua, {}, Modifier.fillMaxWidth().height(300.dp), fit = true, corner = 20)
            Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp)) {
                Title(it, lines = 3, size = 17); Spacer(Modifier.height(4.dp)); SiteLine(it, withPrice = true)
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClaudeButton("Copy link", { haptics.tap(); copyLink(ctx, it.href); onDismiss() }, Modifier.weight(1f), true, null, false)
                ClaudeButton("Share", { haptics.tap(); shareLink(ctx, it.href); onDismiss() }, Modifier.weight(1f), true, null, false)
            }
            ClaudeButton("Open", { haptics.tap(); onDismiss(); open(it) }, Modifier.fillMaxWidth().padding(top = 8.dp), true, null, true)
        }
    }
}

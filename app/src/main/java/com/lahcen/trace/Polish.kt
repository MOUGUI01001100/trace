package com.lahcen.trace

import android.graphics.Bitmap
import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Trace's colour roles. Each kind of thing keeps its colour everywhere:
 * photos periwinkle, camera peach, screenshots mint, video lilac, links sand.
 * Pastel on dark; deeper versions on light so text stays readable.
 */
object TC {
    private fun role(name: String, dark: Long, light: Long): Color =
        Remote.config.colors[name + if (Palette.dark) "Dark" else "Light"] ?: Color(if (Palette.dark) dark else light)
    val Peri: Color get() = role("peri", 0xFF9DB8FF, 0xFF3A5FD9)
    val Peach: Color get() = role("peach", 0xFFFFB38A, 0xFFB4541F)
    val Mint: Color get() = role("mint", 0xFF8EE3C8, 0xFF13805F)
    val Lilac: Color get() = role("lilac", 0xFFC9B3FF, 0xFF6A4BC4)
    val Sand: Color get() = role("sand", 0xFFE8D3A2, 0xFF85661A)
    val Red: Color get() = role("red", 0xFFE5484D, 0xFFD13438)
    /** Cycle used for collections and labels. */
    val cycle: List<Color> get() = listOf(Peach, Mint, Lilac, Sand, Peri)
}

/** A corner radius scaled by the remote "roundness" setting. */
fun rr(dp: Int): androidx.compose.ui.unit.Dp = (dp * Remote.config.roundness).dp

/** A label that can be changed over the air (texts in config/remote.json). */
fun tx(key: String, fallback: String): String = Remote.config.text(key, fallback)

/** A part of the screen that can be switched off over the air (features in config/remote.json). */
fun on(key: String): Boolean = Remote.config.feature(key, true)

/** The signature gradient (periwinkle into lilac), used for the main button of each screen. */
val TraceGradient: Brush get() = Brush.linearGradient(listOf(TC.Peri, TC.Lilac))

/** A soft light sweeping across (on the main button), like a gentle "ready" hint. */
@Composable
fun Modifier.shimmer(): Modifier {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "x")
    return this.drawWithContent {
        drawContent()
        val w = size.width
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0f)),
                start = Offset(w * x - w * 0.3f, 0f), end = Offset(w * x + w * 0.3f, size.height),
            ),
        )
    }
}

/** Slowly breathing colour glow, drawn behind content. */
@Composable
fun Modifier.glow(color: Color, cx: Float, cy: Float, radius: Float): Modifier {
    val t = rememberInfiniteTransition(label = "glow")
    val a by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(3500), RepeatMode.Reverse), label = "a")
    val d by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(7000), RepeatMode.Reverse), label = "d")
    return this.drawBehind {
        val c = Offset(size.width * cx + d * 18.dp.toPx(), size.height * cy - d * 10.dp.toPx())
        val r = radius * (1f + d * 0.06f)
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.45f * a), Color.Transparent), center = c, radius = r), radius = r, center = c)
    }
}

/** The average colour of a picture (for the glow behind it on the results page). */
fun averageColor(bitmap: Bitmap): Color = runCatching {
    val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
    val px = Bitmap.createScaledBitmap(soft, 1, 1, true).getPixel(0, 0)
    Color(px).copy(alpha = 1f)
}.getOrDefault(Color(0xFFFFB38A))

/** A small preview of a copied image (from the clipboard). */
@Composable
fun rememberUriThumb(uri: Uri?): ImageBitmap? {
    val ctx = LocalContext.current
    var img by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        img = withContext(Dispatchers.IO) {
            runCatching { ctx.contentResolver.loadThumbnail(uri, android.util.Size(480, 480), null).asImageBitmap() }.getOrNull()
        }
    }
    return img
}

/** Colour of a past search by kind: links sand, photos periwinkle. */
fun kindColor(item: HistoryItem): Color = if (item.link != null) TC.Sand else TC.Peri
fun kindLabel(item: HistoryItem): String = if (item.link != null) "Link" else "Photo"

/**
 * History (concept "History 2"): filter chips, searches grouped by day in rounded cards,
 * swipe a row left to delete it, hold it for Search again / Share / Delete.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TraceHistoryList(
    modifier: Modifier,
    onOpen: (HistoryItem) -> Unit,
    onDelete: (HistoryItem) -> Unit,
    onShare: (HistoryItem) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var filter by remember { mutableIntStateOf(0) }
    val all = Store.history.filter { filter == 0 || (filter == 1 && it.link == null) || (filter == 2 && it.link != null) }
    val groups = listOf(
        "Today" to all.filter { DateUtils.isToday(it.time) },
        "Yesterday" to all.filter { DateUtils.isToday(it.time + DateUtils.DAY_IN_MILLIS) },
    ).let { g -> g + ("Earlier" to all.filter { a -> g.none { a in it.second } }) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        item {
            LazyRow(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chips = listOf(tx("filterAll", "All") to cs.onSurface, tx("filterPhotos", "Photos") to TC.Peri, tx("filterLinks", "Links") to TC.Sand)
                items(chips.size) { i ->
                    val (label, c) = chips[i]
                    val on = filter == i
                    Box(
                        Modifier.height(36.dp).clip(CircleShape).background(if (on) c else c.copy(alpha = 0.14f))
                            .clickable(onClickLabel = label) { haptics.tick(); filter = i }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = if (on) cs.surface else c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        groups.forEach { (title, list) ->
            if (list.isNotEmpty()) {
                item(key = "h_$title") {
                    Text(title, color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 8.dp))
                }
                items(list, key = { it.id }) { item ->
                    val first = item == list.first()
                    val last = item == list.last()
                    val shape = RoundedCornerShape(
                        topStart = if (first) rr(24) else rr(6), topEnd = if (first) rr(24) else rr(6),
                        bottomStart = if (last) rr(24) else rr(6), bottomEnd = if (last) rr(24) else rr(6),
                    )
                    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                        if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(item); true } else false
                    })
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.padding(bottom = 2.dp).animateItem()) {
                        SwipeToDismissBox(
                            state = state, enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(Modifier.fillMaxSize().clip(shape).background(TC.Red).padding(end = 22.dp), contentAlignment = Alignment.CenterEnd) {
                                    Icon(Icons.Default.Delete, "Delete", tint = Color.White)
                                }
                            },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().clip(shape).background(cs.surfaceContainer)
                                    .combinedClickable(
                                        onClick = { haptics.tap(); onOpen(item) },
                                        onLongClick = { haptics.longPress(); menu = true }, onLongClickLabel = "More options",
                                    ).padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HistoryThumb(item, Modifier.size(52.dp), RoundedCornerShape(rr(16)))
                                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                    Text(itemTitle(item), color = cs.onSurface, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(kindColor(item)))
                                        Text(kindLabel(item), color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                                    }
                                }
                                Text(
                                    if (DateUtils.isToday(item.time)) DateUtils.formatDateTime(LocalContext.current, item.time, DateUtils.FORMAT_SHOW_TIME)
                                    else DateUtils.formatDateTime(LocalContext.current, item.time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH),
                                    color = cs.onSurfaceVariant, fontSize = 13.sp,
                                )
                            }
                        }
                        AppMenu(menu, { menu = false }, listOf(
                            MenuEntry("Search again") { onOpen(item) },
                            MenuEntry("Share") { onShare(item) },
                            MenuEntry("Delete", destructive = true) { onDelete(item) },
                        ), Modifier.align(Alignment.TopEnd))
                    }
                }
            }
        }
        item {
            Text(
                tx("historyHint", "Swipe a search left to delete it"), color = cs.onSurfaceVariant, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

package com.lahcen.trace

import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.ExperimentalMaterial3Api
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/** Remove something with a "Deleted – Undo" bar instead of deleting it at once. */
private fun CoroutineScope.undoable(
    snackbar: SnackbarHostState,
    message: String,
    onUndo: () -> Unit,
    onGone: () -> Unit,
) = launch {
    snackbar.currentSnackbarData?.dismiss()
    val r = snackbar.showSnackbar(message, actionLabel = "Undo", withDismissAction = false, duration = SnackbarDuration.Short)
    if (r == SnackbarResult.ActionPerformed) onUndo() else onGone()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(onBack: () -> Unit, onOpen: (HistoryItem) -> Unit) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }

    fun delete(item: HistoryItem) {
        val taken = Store.takeHistory(item.id) ?: return
        haptics.tap()
        scope.undoable(snackbar, "Search deleted", onUndo = { Store.putBackHistory(taken.first, taken.second) }) {
            Store.dropFile(taken.second.photoPath)
        }
    }

    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            ScreenBar("History", onBack) {
                if (Store.history.isNotEmpty()) {
                    TextButton(onClick = {
                        haptics.tap()
                        if (confirmClear) { Store.clearHistory(); confirmClear = false } else confirmClear = true
                    }) { Text(if (confirmClear) "Tap again to clear" else "Clear all", color = if (confirmClear) Accent else Muted) }
                }
            }
        },
    ) { pad ->
        if (Store.history.isEmpty()) {
            Empty("No searches yet", "Photos and links you search will show up here.", TraceIcons.History, Modifier.padding(pad))
            return@Scaffold
        }
        if (Fam == Family.IOS) {
            GlassHistoryList(Modifier.padding(pad), onOpen, ::delete) { shareHistory(ctx, it) }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            itemsIndexed(Store.history, key = { _, it -> it.id }) { index, item ->
                var menu by remember { mutableStateOf(false) }
                Box(Modifier.animateItem().listItemFrame(index, Store.history.size)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { haptics.tap(); onOpen(item) },
                                onLongClick = { haptics.longPress(); menu = true },
                                onLongClickLabel = "More options",
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Thumb(item.photoPath, TraceIcons.Link.takeIf { item.link != null } ?: TraceIcons.Gallery)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                itemTitle(item),
                                color = Ink, fontSize = listTitleSize, fontFamily = listTitleFont, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(ago(item.time), color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = { haptics.tap(); menu = true }) {
                            Icon(Icons.Default.MoreVert, "More options", tint = Muted)
                        }
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                        DropdownMenuItem(text = { Text("Search again") }, onClick = { menu = false; onOpen(item) })
                        DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; shareHistory(ctx, item) })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; delete(item) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun delete(fav: Favorite) {
        val taken = Store.takeFavorite(fav.id) ?: return
        haptics.tap()
        scope.undoable(snackbar, "Removed from favorites", onUndo = { Store.putBackFavorite(taken.first, taken.second) }) {
            taken.second.thumbPath?.let { File(it).delete() }
        }
    }

    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { ScreenBar("Favorites", onBack) },
    ) { pad ->
        if (Store.favorites.isEmpty()) {
            Empty("Nothing saved yet", "Tap the star on a results page to keep it here.", TraceIcons.Bookmark, Modifier.padding(pad))
            return@Scaffold
        }
        val groups = Store.favorites.groupBy { it.collection }
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            for ((collection, favs) in groups) {
                item(key = "h_$collection") {
                    Text(
                        if (Fam == Family.TERMINAL) "## " + collection.lowercase() else collection,
                        color = Accent, fontSize = if (Fam == Family.SCRAPBOOK || Fam == Family.EDITORIAL) 20.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold, fontFamily = if (Fam == Family.SCRAPBOOK || Fam == Family.EDITORIAL) HeadFont else LabelFont,
                        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                itemsIndexed(favs, key = { _, it -> it.id }) { index, fav ->
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.animateItem().listItemFrame(index, favs.size)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { haptics.tap(); openInBrowser(ctx, fav.url) },
                                    onLongClick = { haptics.longPress(); menu = true },
                                    onLongClickLabel = "More options",
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Thumb(fav.thumbPath, TraceIcons.Bookmark)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(fav.title, color = Ink, fontSize = listTitleSize, fontFamily = listTitleFont, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${fav.engine} · ${ago(fav.time)}", color = Muted, fontSize = 12.sp)
                            }
                            IconButton(onClick = { haptics.tap(); menu = true }) {
                                Icon(Icons.Default.MoreVert, "More options", tint = Muted)
                            }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                            DropdownMenuItem(text = { Text("Open") }, onClick = { menu = false; openInBrowser(ctx, fav.url) })
                            DropdownMenuItem(text = { Text("Share link") }, onClick = { menu = false; shareLink(ctx, fav.url) })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; delete(fav) })
                        }
                    }
                }
            }
        }
    }
}

internal fun shareHistory(ctx: Context, item: HistoryItem) {
    val link = item.link
    if (link != null) { shareLink(ctx, link); return }
    val path = item.photoPath ?: return
    val uri = runCatching { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(path)) }.getOrNull() ?: return
    val send = Intent(Intent.ACTION_SEND).setType("image/jpeg")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun Thumb(path: String?, fallback: ImageVector) {
    var img by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) { if (path != null) img = decodeThumb(path) }
    val frame = if (Fam == Family.SCRAPBOOK) {
        Modifier.rotate(-3f).background(androidx.compose.ui.graphics.Color(0xFFEFE7DA)).padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 10.dp)
    } else Modifier
    Box(
        frame.size(56.dp).clip(if (Fam == Family.SCRAPBOOK) RectangleShape else smallShape(12)).background(CardSolid),
        contentAlignment = Alignment.Center,
    ) {
        val i = img
        if (i != null) {
            Image(i, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(fallback, null, tint = Muted)
        }
    }
}

/** How each family frames a list row: iOS grouped card, Harmony separate cards, Terminal boxes… */
private fun Modifier.listItemFrame(index: Int, count: Int): Modifier {
    val first = index == 0
    val last = index == count - 1
    if (Pixel) {
        // Material 3 Expressive segmented list: big outer corners, small inner ones, 2dp gaps.
        return this.padding(horizontal = 16.dp, vertical = 1.dp).clip(segmentShape(index, count))
            .background(Palette.pixelScheme?.surfaceContainer ?: Card)
    }
    return when (Fam) {
        Family.IOS -> {
            val r = 22.dp
            this.padding(horizontal = 16.dp).clip(
                RoundedCornerShape(
                    topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
                    bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
                ),
            ).background(Card)
        }
        Family.HARMONY -> this.padding(horizontal = 16.dp, vertical = 5.dp).clip(CardShape).background(Card)
        Family.TERMINAL -> this.padding(horizontal = 16.dp, vertical = 4.dp).border(1.dp, Line, RectangleShape)
        Family.RADAR -> this.padding(horizontal = 16.dp, vertical = 5.dp).border(1.dp, Line, RoundedCornerShape(16.dp))
        Family.EDITORIAL -> {
            val line = Line
            this.padding(horizontal = 12.dp).drawBehind {
                drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
        }
        Family.SCRAPBOOK -> this.padding(horizontal = 16.dp, vertical = 6.dp).dashedBorder(Line, 14.dp)
        Family.GOOGLE -> this
    }
}

private val listTitleFont get() = when (Fam) {
    Family.EDITORIAL, Family.SCRAPBOOK -> HeadFont
    Family.TERMINAL -> LabelFont
    else -> null
}

private val listTitleSize get() = if (Fam == Family.EDITORIAL || Fam == Family.SCRAPBOOK) 19.sp else 15.sp

/** Friendly empty state with a small illustration drawn in the theme's colours. */
@Composable
private fun Empty(title: String, body: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val accent = Accent
    val card = Card
    val line = Line
    Column(
        modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(150.dp)) {
                val w = size.width
                drawRoundRect(card, Offset(w * 0.18f, w * 0.08f), Size(w * 0.64f, w * 0.5f), CornerRadius(26f))
                drawRoundRect(line, Offset(w * 0.18f, w * 0.08f), Size(w * 0.64f, w * 0.5f), CornerRadius(26f), style = Stroke(3f))
                drawRoundRect(card, Offset(w * 0.08f, w * 0.3f), Size(w * 0.84f, w * 0.6f), CornerRadius(30f))
                drawRoundRect(line, Offset(w * 0.08f, w * 0.3f), Size(w * 0.84f, w * 0.6f), CornerRadius(30f), style = Stroke(3f))
                drawCircle(accent.copy(alpha = 0.14f), w * 0.17f, Offset(w * 0.5f, w * 0.6f))
            }
            Icon(icon, null, tint = Accent, modifier = Modifier.padding(top = 26.dp).size(30.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

private fun ago(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** Glass (iOS 26) history: search field, Today / Yesterday / Earlier groups, swipe left to delete. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun GlassHistoryList(modifier: Modifier, onOpen: (HistoryItem) -> Unit, onDelete: (HistoryItem) -> Unit, onShare: (HistoryItem) -> Unit) {
    val haptics = rememberHaptics()
    var q by remember { mutableStateOf("") }
    val items = Store.history.filter { q.isBlank() || itemTitle(it).contains(q, ignoreCase = true) }
    val day = 24 * 60 * 60 * 1000L
    val groups = items.groupBy {
        when {
            android.text.format.DateUtils.isToday(it.time) -> "TODAY"
            android.text.format.DateUtils.isToday(it.time + day) -> "YESTERDAY"
            else -> "EARLIER"
        }
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item(key = "search") {
            androidx.compose.foundation.text.BasicTextField(
                value = q, onValueChange = { q = it }, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 17.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Accent),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                decorationBox = { field ->
                    Row(
                        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(20.dp)).background(Muted.copy(alpha = 0.22f)).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (q.isEmpty()) Text("Search history", color = Muted, fontSize = 17.sp)
                            field()
                        }
                    }
                },
            )
        }
        if (items.isEmpty()) item(key = "none") { Text("No matches", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(24.dp)) }
        listOf("TODAY", "YESTERDAY", "EARLIER").forEach { g ->
            val list = groups[g] ?: emptyList()
            if (list.isNotEmpty()) {
                item(key = "h_$g") {
                    Text(g, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp,
                        modifier = Modifier.padding(start = 32.dp, top = 18.dp, bottom = 8.dp))
                }
                itemsIndexed(list, key = { _, it -> it.id }) { index, item ->
                    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                        if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(item); true } else false
                    })
                    val first = index == 0
                    val last = index == list.lastIndex
                    val r = 26.dp
                    val shape = RoundedCornerShape(if (first) r else 0.dp, if (first) r else 0.dp, if (last) r else 0.dp, if (last) r else 0.dp)
                    Box(Modifier.animateItem().padding(horizontal = 16.dp).clip(shape)) {
                        SwipeToDismissBox(
                            state = state,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFFFF453A)).padding(end = 24.dp), contentAlignment = Alignment.CenterEnd) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Delete, null, tint = androidx.compose.ui.graphics.Color.White)
                                        Text("Delete", color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().background(if (Palette.dark) androidx.compose.ui.graphics.Color(0xFF1C1C1E) else androidx.compose.ui.graphics.Color.White)
                                    .combinedClickable(
                                        onClick = { haptics.tap(); onOpen(item) },
                                        onLongClick = { haptics.longPress(); onShare(item) },
                                        onLongClickLabel = "Share",
                                    ).padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HistoryThumb(item, Modifier.size(52.dp), RoundedCornerShape(12.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(itemTitle(item), color = Ink, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(timeAgo(item.time), color = Muted, fontSize = 14.sp)
                                }
                            }
                        }
                        if (!last) Box(Modifier.align(Alignment.BottomEnd).padding(start = 82.dp).fillMaxWidth().height(0.5.dp).background(Line))
                    }
                }
            }
        }
    }
}

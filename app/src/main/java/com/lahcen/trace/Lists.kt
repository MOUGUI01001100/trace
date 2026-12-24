package com.lahcen.trace

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.ui.graphics.drawscope.rotate

import androidx.compose.material3.MaterialTheme

import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.clickable

import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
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

/** How long the Undo pill stays (its countdown shows the seconds left). */
const val UNDO_MS = 5_000L

/** Remove something with a "Deleted – Undo" bar instead of deleting it at once. */
internal fun CoroutineScope.undoable(
    snackbar: SnackbarHostState,
    message: String,
    onUndo: () -> Unit,
    onGone: () -> Unit,
) = launch {
    snackbar.currentSnackbarData?.dismiss()
    // Shown for exactly UNDO_MS, so the countdown in the pill matches when it goes.
    val timer = launch { kotlinx.coroutines.delay(UNDO_MS); snackbar.currentSnackbarData?.dismiss() }
    val r = snackbar.showSnackbar(message, actionLabel = str(R.string.undo), withDismissAction = false, duration = SnackbarDuration.Indefinite)
    timer.cancel()
    if (r == SnackbarResult.ActionPerformed) onUndo() else onGone()
}

/** One Undo pill for screens without their own (home's Recent, the drawer). Shown by the app over every screen. */
object UndoBar {
    val host = SnackbarHostState()
    val scope = kotlinx.coroutines.MainScope()
}

/** Delete a past search with the Undo pill (home and drawer), like on the History screen. */
internal fun deleteHistoryWithUndo(item: HistoryItem) {
    val taken = Store.takeHistory(item.id) ?: return
    UndoBar.scope.undoable(UndoBar.host, str(R.string.search_deleted), onUndo = { Store.putBackHistory(taken.first, taken.second) }) {
        Store.dropFile(taken.second.photoPath)
    }
}

/** Set by the app: search a past entry again, optionally on one engine only. */

/** Claude-style menu for a past search (long-press or ⋯): Search again · Search on… · Share · Delete. */
@Composable
fun HistoryMenu(item: HistoryItem, expanded: Boolean, onDismiss: () -> Unit, onDelete: (HistoryItem) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var pickEngine by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    val nav = LocalAppNav.current
    ClaudeMenu(expanded, onDismiss, listOf(
        MenuEntry(str(R.string.search_again), LineIcons.Refresh) { nav.openHistory(item, null) },
        MenuEntry(str(R.string.search_on), LineIcons.Search) { pickEngine = true },
        MenuEntry(str(R.string.share), LineIcons.Share) { shareHistory(ctx, item) },
        MenuEntry(str(R.string.rename), LineIcons.Edit) { renaming = true },
        MenuEntry(str(R.string.delete), LineIcons.Trash, destructive = true) { onDelete(item) },
    ))
    // Rename: your own name for this search (kept even when Google later finds one).
    if (renaming) {
        var name by remember { mutableStateOf(itemTitle(item)) }
        ClaudeDialog(
            onDismiss = { renaming = false }, title = str(R.string.rename), confirm = str(R.string.rename),
            onConfirm = { Store.renameByYou(item.id, name); renaming = false },
            dismiss = str(R.string.cancel), onDismissClick = { renaming = false }, message = null, destructive = false, confirmEnabled = name.isNotBlank(),
            content = {
                ClaudeField(name, { name = it }, str(R.string.name), Modifier, null,
                    androidx.compose.foundation.text.KeyboardOptions.Default, androidx.compose.foundation.text.KeyboardActions.Default, null)
            },
        )
    }
    ClaudeMenu(pickEngine, { pickEngine = false }, prefs.visibleEngines().map { e ->
        MenuEntry(e.title) { nav.openHistory(item, e) }
    })
}

/** Groups for lists by day, as in Claude's chat list. */
internal fun dayGroup(t: Long): String {
    val day = 24 * 60 * 60 * 1000L
    return when {
        DateUtils.isToday(t) -> str(R.string.today)
        DateUtils.isToday(t + day) -> str(R.string.yesterday)
        System.currentTimeMillis() - t < 7 * day -> str(R.string.this_week)
        else -> str(R.string.earlier)
    }
}

/** Small grey group label (13 sp), the same everywhere. */
@Composable
internal fun ListLabel(text: String, top: androidx.compose.ui.unit.Dp = 20.dp) =
    Text(text, color = Muted, fontSize = TextSize.Footnote, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 24.dp, top = top, bottom = 6.dp))

/** One Claude-style list row: rounded thumbnail, title, grey sub line; tap, long-press for the menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ListRow(title: String, sub: String, onClick: () -> Unit, onLongClick: () -> Unit, thumb: @Composable () -> Unit, menu: @Composable () -> Unit) {
    val haptics = rememberHaptics()
    Box(Modifier.padding(horizontal = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = { haptics.tap(); onClick() },
                    onLongClick = { haptics.longPress(); onLongClick() },
                    onLongClickLabel = str(R.string.more_options),
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            thumb()
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = TextSize.Callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, color = Muted, fontSize = TextSize.Footnote, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.align(Alignment.TopEnd)) { menu() }
    }
}

/** Claude-style search field at the top of a list. */
@Composable
internal fun ListSearch(q: String, onChange: (String) -> Unit, hint: String) {
    androidx.compose.foundation.text.BasicTextField(
        value = q, onValueChange = onChange, singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = TextSize.Callout),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Ink),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
                    .background(Tok.raised)
                    .border(1.dp, Tok.raisedLine, RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(LineIcons.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text(hint, color = Muted, fontSize = TextSize.Callout)
                    field()
                }
            }
        },
    )
}

@Composable
fun HistoryScreen(onBack: () -> Unit, onOpen: (HistoryItem) -> Unit) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var confirmClear by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }

    fun delete(item: HistoryItem) {
        val taken = Store.takeHistory(item.id) ?: return
        haptics.tap()
        scope.undoable(snackbar, str(R.string.search_deleted), onUndo = { Store.putBackHistory(taken.first, taken.second) }) {
            Store.dropFile(taken.second.photoPath)
        }
    }

    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) { AppSnackbar(it) } },
        topBar = {
            ScreenBar(str(R.string.history), onBack) {
                if (Store.history.isNotEmpty()) AppTextButton(onClick = { haptics.tap(); confirmClear = true }) { Text(str(R.string.clear_all), color = Muted) }
            }
        },
    ) { pad ->
        if (Store.history.isEmpty()) {
            EmptyState(str(R.string.no_searches_yet), str(R.string.photos_and_links_you_search_will), LineIcons.History, Modifier.padding(pad))
            return@Scaffold
        }
        val items = Store.history.filter { q.isBlank() || itemTitle(it).contains(q, ignoreCase = true) }
        val groups = items.groupBy { dayGroup(it.time) }
        // Ads: one row-style ad after every 9 searches (at most 3), never while you search your history.
        val withAds = Flags.ads && Flags.adsNative && Flags.adsHistory && !Ads.adFree(ctx) && q.isBlank() && items.size >= 9
        LaunchedEffect(withAds) { if (withAds) Ads.fillNatives() }
        val cs = MaterialTheme.colorScheme
        val adInk = cs.onSurface.toArgb(); val adMuted = cs.onSurfaceVariant.toArgb(); val adChip = ClaudeFill.toArgb()
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            var shown = 0
            item(key = "search") { ListSearch(q, { q = it }, str(R.string.search_history)) }
            item(key = "tip") { Tip("historyMenu", str(R.string.swipe_a_search_left_to_delete), Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
            if (items.isEmpty()) item(key = "none") { Text(str(R.string.no_matches), color = Muted, fontSize = TextSize.Body, modifier = Modifier.padding(24.dp)) }
            listOf(str(R.string.today), str(R.string.yesterday), str(R.string.this_week), str(R.string.earlier)).forEach { g ->
                val list = groups[g].orEmpty()
                if (list.isEmpty()) return@forEach
                item(key = "h_$g") { ListLabel(g) }
                // Split the group where an ad goes, so the ad sits between rows like one more row.
                val chunks = mutableListOf<Pair<List<HistoryItem>, Int?>>()
                var rest = list
                while (rest.isNotEmpty()) {
                    val room = 9 - (shown % 9)
                    val take = rest.take(room); rest = rest.drop(take.size); shown += take.size
                    val adSlot = if (withAds && take.size == room && shown / 9 <= 3 && shown < items.size) shown / 9 - 1 else null
                    chunks += take to adSlot
                }
                chunks.forEach { (part, adSlot) ->
                items(part, key = { it.id }) { item ->
                    var menu by remember { mutableStateOf(false) }
                    SwipeToDelete(Modifier.animateItem(), onDelete = { delete(item) }) {
                        ListRow(
                            itemTitle(item), timeAgo(item.time), { onOpen(item) }, { Tips.done("historyMenu"); menu = true },
                            thumb = { HistoryThumb(item, Modifier.size(44.dp), RoundedCornerShape(10.dp)) },
                            menu = { HistoryMenu(item, menu, { menu = false }, ::delete) },
                        )
                    }
                }
                if (adSlot != null) item(key = "ad_$adSlot") {
                    val ad = Ads.nativeFor(adSlot)
                    if (ad != null) androidx.compose.ui.viewinterop.AndroidView(
                        factory = { c -> Ads.rowView(c, ad, adInk, adMuted, adChip) }, modifier = Modifier.fillMaxWidth(),
                    )
                }
                }
            }
        }
    }
    if (confirmClear) ClaudeDialog(
        onDismiss = { confirmClear = false }, title = str(R.string.clear_all_history), confirm = str(R.string.clear), onConfirm = { Store.clearHistory(); confirmClear = false },
        dismiss = str(R.string.cancel), onDismissClick = { confirmClear = false }, message = str(R.string.every_past_search_on_this_phone),
        destructive = true, confirmEnabled = true, content = null,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesScreen(onBack: () -> Unit) {
    val nav = LocalAppNav.current
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun delete(fav: Favorite) {
        val taken = Store.takeFavorite(fav.id) ?: return
        haptics.tap()
        scope.undoable(snackbar, str(R.string.removed_from_saved_pages), onUndo = { Store.putBackFavorite(taken.first, taken.second) }) {
            taken.second.thumbPath?.let { File(it).delete() }
        }
    }

    var moving by remember { mutableStateOf<Favorite?>(null) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var askNew by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = Bg,
        snackbarHost = { SnackbarHost(snackbar) { AppSnackbar(it) } },
        topBar = { ScreenBar(str(R.string.saved_pages), onBack) },
    ) { pad ->
        if (Store.favorites.isEmpty()) {
            EmptyState(str(R.string.nothing_saved_yet), str(R.string.tap_the_bookmark_on_a_results), LineIcons.Bookmark, Modifier.padding(pad))
            return@Scaffold
        }
        val groups = Store.favorites.groupBy { it.collection }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            for ((collection, favs) in groups) {
                // Collection header: cover picture (its newest page), name, count; tap the name to rename.
                item(key = "h_$collection") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 6.dp).clip(RoundedCornerShape(14.dp))
                            .combinedClickable(onClick = {}, onLongClick = { haptics.longPress(); renaming = collection }, onLongClickLabel = str(R.string.rename_collection))
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Thumb(favs.firstOrNull { it.thumbPath != null }?.thumbPath, LineIcons.Bookmark)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(collection, color = Ink, fontSize = TextSize.Headline, fontWeight = FontWeight.Medium)
                            Text(plural(R.plurals.pages_count, favs.size), color = Muted, fontSize = TextSize.Caption)
                        }
                        RoundIconButton(LineIcons.Share, str(R.string.share_collection), {
                            haptics.tap(); scope.launch { shareCollection(ctx, collection, favs) }
                        })
                    }
                }
                items(favs, key = { it.id }) { fav ->
                    var menu by remember { mutableStateOf(false) }
                    SwipeToDelete(Modifier.animateItem(), onDelete = { delete(fav) }) {
                        ListRow(
                            fav.title, "${fav.engine} · ${timeAgo(fav.time)}", { openFavorite(ctx, fav, nav) }, { menu = true },
                            thumb = { Thumb(fav.thumbPath, LineIcons.Bookmark) },
                            menu = {
                                ClaudeMenu(menu, { menu = false }, listOf(
                                    MenuEntry(str(R.string.open), LineIcons.Link) { openFavorite(ctx, fav, nav) },
                                    MenuEntry(str(R.string.move_to), LineIcons.Bookmark) { moving = fav },
                                    MenuEntry(str(R.string.open_in_browser), LineIcons.Lens) { openInBrowser(ctx, fav.url) },
                                    MenuEntry(str(R.string.share_link), LineIcons.Share) { shareLink(ctx, fav.url) },
                                    MenuEntry(str(R.string.delete), LineIcons.Trash, destructive = true) { delete(fav) },
                                ))
                            },
                        )
                    }
                }
            }
        }
    }
    // Move to another collection: pick one, or make a new one.
    moving?.takeIf { !askNew }?.let { fav ->
        val others = Store.collections().filter { it != fav.collection }
        ClaudeDialog(
            onDismiss = { moving = null }, title = str(R.string.move_to_2), confirm = str(R.string.new_collection), onConfirm = { newName = ""; askNew = true },
            dismiss = str(R.string.cancel), onDismissClick = { moving = null }, message = null, destructive = false, confirmEnabled = true,
            content = {
                Column {
                    if (others.isEmpty()) Text(str(R.string.no_other_collections_yet), color = Muted, fontSize = TextSize.Body)
                    others.forEach { c ->
                        Text(c, color = Ink, fontSize = TextSize.Headline, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .clickable { haptics.tap(); Store.moveFavorite(fav.id, c); moving = null }.padding(horizontal = 8.dp, vertical = 12.dp))
                    }
                }
            },
        )
    }
    if (askNew) ClaudeDialog(
        onDismiss = { askNew = false }, title = str(R.string.new_collection), confirm = str(R.string.create),
        onConfirm = { moving?.let { Store.moveFavorite(it.id, newName) }; askNew = false; moving = null },
        dismiss = str(R.string.cancel), onDismissClick = { askNew = false }, message = null, destructive = false, confirmEnabled = newName.isNotBlank(),
        content = {
            ClaudeField(newName, { newName = it }, str(R.string.e_g_gifts), Modifier, null,
                androidx.compose.foundation.text.KeyboardOptions.Default, androidx.compose.foundation.text.KeyboardActions.Default, null)
        },
    )
    renaming?.let { old ->
        LaunchedEffect(old) { newName = old }
        ClaudeDialog(
            onDismiss = { renaming = null }, title = str(R.string.rename_collection), confirm = str(R.string.rename),
            onConfirm = { Store.renameCollection(old, newName); renaming = null },
            dismiss = str(R.string.cancel), onDismissClick = { renaming = null }, message = null, destructive = false, confirmEnabled = newName.isNotBlank(),
            content = {
                ClaudeField(newName, { newName = it }, str(R.string.name), Modifier, null,
                    androidx.compose.foundation.text.KeyboardOptions.Default, androidx.compose.foundation.text.KeyboardActions.Default, null)
            },
        )
    }

}

/**
 * Shares a collection: one picture (a grid of its pages' photos, with the name) plus the list of links,
 * so it reads well in any chat app, with or without Trace.
 */
internal suspend fun shareCollection(ctx: Context, name: String, favs: List<Favorite>) {
    val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val pics = favs.mapNotNull { f -> f.thumbPath?.let { p ->
                runCatching { android.graphics.BitmapFactory.decodeFile(p, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }) }.getOrNull()
            } }.take(6)
            val cols = if (pics.size <= 1) 1 else 2
            val rows = ((pics.size + cols - 1) / cols).coerceAtLeast(1)
            val cell = 540; val head = 120
            val out = android.graphics.Bitmap.createBitmap(cell * cols, head + cell * rows, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(out)
            c.drawColor(0xFF1A1A1A.toInt())
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF2F2F2.toInt(); textSize = 52f; typeface = android.graphics.Typeface.SERIF }
            c.drawText(name.take(40), 32f, 80f, paint)
            pics.forEachIndexed { i, b ->
                val x = (i % cols) * cell; val y = head + (i / cols) * cell
                val s = maxOf(cell.toFloat() / b.width, cell.toFloat() / b.height)
                val w = (cell / s).toInt(); val h = (cell / s).toInt()
                val src = android.graphics.Rect((b.width - w) / 2, (b.height - h) / 2, (b.width + w) / 2, (b.height + h) / 2)
                c.drawBitmap(b, src, android.graphics.Rect(x + 6, y + 6, x + cell - 6, y + cell - 6), null)
            }
            val f = File(ctx.filesDir, "store/share_collection.jpg")
            java.io.FileOutputStream(f).use { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }
            FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        }.getOrNull()
    }
    val text = buildString {
        appendLine(name); appendLine()
        favs.forEachIndexed { i, f -> appendLine("${i + 1}. ${f.title}"); appendLine(f.url) }
        appendLine(); append(str(R.string.found_with_trace))
    }
    val send = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, name)
    if (uri != null) send.setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    else send.setType("text/plain")
    runCatching { ctx.startActivity(Intent.createChooser(send, str(R.string.share_collection)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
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
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(CardSolid), contentAlignment = Alignment.Center) {
        val i = img
        if (i != null) Image(i, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(fallback, null, tint = Muted, modifier = Modifier.size(20.dp))
    }
}

/**
 * The one empty state used everywhere (History, Saved pages, side menu, home): a soft round icon,
 * a short title and one grey line — no coloured illustrations.
 */
@Composable
fun EmptyState(title: String, body: String, icon: ImageVector, modifier: Modifier = Modifier, fill: Boolean = true) {
    // As in Claude ("No projects yet"): a faint line icon, a short bold title, one grey line. No circles or art.
    Column(
        (if (fill) modifier.fillMaxSize() else modifier.fillMaxWidth()).padding(horizontal = 40.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Doodle(icon)
        Spacer(Modifier.height(18.dp))
        Text(title, color = Ink, fontSize = TextSize.Callout, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Muted, fontSize = TextSize.Subhead, lineHeight = 20.sp, textAlign = TextAlign.Center)
    }
}



/** Swipe a row left to delete it: a red strip with a bin slides in underneath; the screen offers Undo. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDelete(modifier: Modifier, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val haptics = rememberHaptics()
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            if (v == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) { haptics.longPress(); onDelete(); true } else false
        },
        positionalThreshold = { it * 0.4f },
    )
    androidx.compose.material3.SwipeToDismissBox(
        state, modifier = modifier, enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 2.dp).clip(RoundedCornerShape(16.dp)).background(Tok.danger).padding(end = 22.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Icon(LineIcons.Trash, str(R.string.delete), tint = androidx.compose.ui.graphics.Color.White) }
        },
    ) { Box(Modifier.background(Bg)) { content() } }
}


/**
 * The small drawing on empty and error screens, in Trace's style: a tilted photo card (a hill and a sun drawn
 * in thin lines) on a soft round backdrop, two little sparkles, and the screen's own icon in an orange badge.
 */
@Composable
fun Doodle(icon: ImageVector, modifier: Modifier = Modifier) {
    val ink = Muted.copy(alpha = 0.9f)
    val back = ClaudeFill
    val coral = Ui.Accent
    val wiggle = androidx.compose.animation.core.rememberInfiniteTransition(label = "doodle")
    val t by wiggle.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
        androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        androidx.compose.animation.core.RepeatMode.Reverse), label = "t")
    // The whole doodle floats gently up and down while the card rocks.
    Box(modifier.size(132.dp, 112.dp).graphicsLayer { translationY = -4.dp.toPx() * t }, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val w = size.width; val h = size.height; val sw = 1.6.dp.toPx()
            val line = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
            drawCircle(back, radius = h * 0.46f, center = androidx.compose.ui.geometry.Offset(w / 2, h / 2))
            // The photo card, gently rocking.
            rotate(-8f + 3f * t, pivot = androidx.compose.ui.geometry.Offset(w / 2, h / 2)) {
                val cw = w * 0.42f; val ch = h * 0.5f; val l = w / 2 - cw / 2; val tp = h / 2 - ch / 2
                drawRoundRect(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.geometry.Offset(l, tp), androidx.compose.ui.geometry.Size(cw, ch))
                drawRoundRect(ink, androidx.compose.ui.geometry.Offset(l, tp), androidx.compose.ui.geometry.Size(cw, ch), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = line)
                val hill = androidx.compose.ui.graphics.Path().apply {
                    moveTo(l + cw * 0.1f, tp + ch * 0.82f); lineTo(l + cw * 0.4f, tp + ch * 0.5f); lineTo(l + cw * 0.58f, tp + ch * 0.68f)
                    lineTo(l + cw * 0.72f, tp + ch * 0.56f); lineTo(l + cw * 0.9f, tp + ch * 0.82f)
                }
                drawPath(hill, ink, style = line)
                drawCircle(ink, radius = cw * 0.08f, center = androidx.compose.ui.geometry.Offset(l + cw * 0.72f, tp + ch * 0.27f), style = line)
            }
            // Sparkles.
            fun spark(x: Float, y: Float, r: Float) {
                drawLine(ink, androidx.compose.ui.geometry.Offset(x - r, y), androidx.compose.ui.geometry.Offset(x + r, y), sw, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(ink, androidx.compose.ui.geometry.Offset(x, y - r), androidx.compose.ui.geometry.Offset(x, y + r), sw, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            spark(w * 0.2f, h * 0.24f, 5.dp.toPx() * (0.8f + 0.3f * t))
            spark(w * 0.82f, h * 0.2f, 3.5.dp.toPx() * (1.1f - 0.3f * t))
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 10.dp).size(34.dp).clip(CircleShape).background(coral),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp)) }
    }
}

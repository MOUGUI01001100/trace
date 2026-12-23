@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lahcen.trace

import androidx.compose.ui.draw.drawWithContent

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.combinedClickable

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Calendar
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import kotlinx.coroutines.withContext

/*
 * Trace's one look, inspired by the Claude Android app: warm greys, serif headings, a ☰ drawer,
 * and a dock at the bottom made for pictures (Photos, Camera, more ways, paste a link).
 * Built from plain Material 3 parts so it feels at home on Android.
 */

/** B3: the ☰ drawer: New search, History, saved collections, recent searches, Settings. */
@Composable
internal fun ComposerDrawer(s: HomeState, act: HomeActions, ui: HomeUi, close: () -> Unit) {
    // The search on screen now (its row is marked in the list).
    val currentId = s.query?.let { Store.idOf(it) }
    val nav = LocalAppNav.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    // Search, like Claude's sidebar: type in the bar at the bottom and the list above filters as you go.
    var q by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun stopSearch() { q = ""; searching = false; keyboard?.hide() }
    val ctx = LocalContext.current
    val needle = q.trim().lowercase()
    fun hit(vararg texts: String?) = needle.isEmpty() || texts.any { it?.lowercase()?.contains(needle) == true }
    var savedOpen by rememberSaveable { mutableStateOf(true) }
    // Claude's sidebar: 16 dp corners on the right and a thin light edge line along the panel.
    val sheetShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    val dark = Palette.dark
    val edgeLine = if (dark) Color(0xFF343434) else Color(0xFFDAD7CF)
    val chipBg = if (dark) Color(0xFF353535) else Color(0xFFE6E3DB)
    val chipEdge = if (dark) Color(0xFF464646) else Color(0xFFD2CFC6)
    val fieldBg = if (dark) Color(0xFF2F2F2F) else Color(0xFFECEAE4)
    val fieldEdge = if (dark) Color(0xFF424242) else Color(0xFFD6D3CB)
    ModalDrawerSheet(
        drawerContainerColor = cs.surface, drawerShape = sheetShape,
        // Only the right side gets the line (with its two rounded corners), like Claude's: not the left/top/bottom.
        modifier = Modifier.drawWithContent {
            drawContent()
            val w = 1.dp.toPx(); val r = 16.dp.toPx(); val x = size.width - w / 2; val h = size.height
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(x - r, w / 2)
                arcTo(androidx.compose.ui.geometry.Rect(x - 2 * r, w / 2, x, w / 2 + 2 * r), -90f, 90f, false)
                lineTo(x, h - r)
                arcTo(androidx.compose.ui.geometry.Rect(x - 2 * r, h - 2 * r - w / 2, x, h - w / 2), 0f, 90f, false)
            }
            drawPath(p, edgeLine, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
        },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            val favs = Store.favorites.filter { hit(it.title, it.collection, it.url) }
            val recents = Store.history.filter { hit(itemTitle(it), it.link) }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                item {
                    Text(str(R.string.trace), color = cs.onSurface, fontFamily = ComposerSerif, fontWeight = FontWeight.Normal, fontSize = 26.sp, modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 10.dp))
                }
                if (needle.isEmpty() && !searching) {
                    // Library first, then the whole history by day. (Ways to search live under + on home.)
                    item { DrawerHeader(str(R.string.library)) }
                    item {
                        DrawerRow(str(R.string.history), { haptics.tap(); close(); act.history() }, lead = { DrawerIcon(LineIcons.History) })
                    }
                    item {
                        DrawerRow(str(R.string.saved_pages), { haptics.tap(); close(); act.favorites() }, lead = { DrawerIcon(LineIcons.Bookmark) })
                    }
                    val day = 24L * 60 * 60 * 1000
                    val startToday = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
                    val groups = Store.history.take(60).groupBy { h ->
                        when {
                            h.time >= startToday -> str(R.string.today)
                            h.time >= startToday - day -> str(R.string.yesterday)
                            h.time >= startToday - 6 * day -> str(R.string.this_week)
                            else -> str(R.string.earlier)
                        }
                    }
                    listOf(str(R.string.today), str(R.string.yesterday), str(R.string.this_week), str(R.string.earlier)).forEach { g ->
                        val list = groups[g] ?: return@forEach
                        item(key = "g_$g") { DrawerHeader(g) }
                        items(list, key = { "h_" + it.id }) { item ->
                            Box(Modifier.animateItem()) { DrawerRow(itemTitle(item), { haptics.tap(); close(); act.openHistory(item) }, lead = { HistoryThumb(item, Modifier.size(28.dp), RoundedCornerShape(8.dp)) }, history = item,
                                current = currentId == item.id) }
                        }
                    }
                    if (Store.history.size > 60) item {
                        Text(
                            str(R.string.show_all), color = cs.onSurfaceVariant, fontSize = TextSize.Body,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { haptics.tap(); close(); act.history() }.padding(horizontal = 10.dp, vertical = 14.dp),
                        )
                    }
                } else {
                    // Searching your searches: saved pages and past searches that match.
                    if (favs.isNotEmpty()) {
                        item { DrawerHeader(str(R.string.saved_pages)) }
                        items(favs.take(20), key = { "f_" + it.id }) { fav ->
                            Box(Modifier.animateItem()) { DrawerRow(fav.title, { haptics.tap(); close(); openFavorite(ctx, fav, nav) }, lead = { DrawerIcon(LineIcons.Bookmark) }) }
                        }
                    }
                    if (recents.isNotEmpty()) item { DrawerHeader(str(R.string.searches)) }
                    items(recents.take(50), key = { it.id }) { item ->
                        Box(Modifier.animateItem()) { DrawerRow(itemTitle(item), { haptics.tap(); stopSearch(); close(); act.openHistory(item) }, lead = { HistoryThumb(item, Modifier.size(32.dp), RoundedCornerShape(9.dp)) }, history = item) }
                    }
                    if (needle.isNotEmpty() && recents.isEmpty() && favs.isEmpty()) item {
                        Text(str(R.string.no_matches_for_x, q.trim()), color = cs.onSurfaceVariant, fontSize = TextSize.Body, modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp))
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
            // Bottom row exactly like Claude's sidebar: a round settings button and a separate search field,
            // each with its own thin outline, 40 dp tall, 16 dp from the edges. While searching, the field takes the row.
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!searching) Box(
                    Modifier.padding(end = 8.dp).size(40.dp).clip(CircleShape).background(chipBg).border(1.dp, chipEdge, CircleShape)
                        .clickable(onClickLabel = str(R.string.settings)) { close(); act.settings() },
                    contentAlignment = Alignment.Center,
                ) { Icon(LineIcons.Settings, str(R.string.settings), tint = cs.onSurface, modifier = Modifier.size(21.dp)) }
                Row(
                    Modifier.weight(1f).height(40.dp).clip(CircleShape).background(fieldBg).border(1.dp, fieldEdge, CircleShape)
                        .clickable(enabled = !searching, onClickLabel = str(R.string.search_your_searches)) { haptics.tap(); searching = true }
                        .padding(start = 20.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (searching) {
                        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                        BasicTextField(
                            value = q, onValueChange = { q = it }, singleLine = true,
                            textStyle = TextStyle(color = cs.onSurface, fontSize = TextSize.Headline), cursorBrush = SolidColor(FocusBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                            modifier = Modifier.weight(1f).focusRequester(focus),
                            decorationBox = { f -> Box { if (q.isEmpty()) Text(str(R.string.search_history), color = cs.onSurfaceVariant, fontSize = TextSize.Callout); f() } },
                        )
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).clickable(onClickLabel = str(R.string.close_search)) { haptics.tap(); stopSearch() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(LineIcons.Close, str(R.string.close_search), tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                    } else Text(str(R.string.search), color = cs.onSurfaceVariant, fontSize = TextSize.Headline)
                }

            }
        }
    }
}

@Composable
internal fun DrawerHeader(text: String, trail: (@Composable () -> Unit)? = null) {
    // Claude: "Pinned", "Recents" — 15 sp grey, with air above.
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.Body, modifier = Modifier.weight(1f))
        trail?.invoke()
    }
}

/** A sidebar row: 48dp (56 with a second line), 21dp line icon, 16sp text. */
@Composable
internal fun DrawerRow(text: String, onClick: () -> Unit, lead: (@Composable () -> Unit)?, sub: String? = null, history: HistoryItem? = null, trail: (@Composable () -> Unit)? = null, current: Boolean = false) {
    val haptics = rememberHaptics()
    var menu by remember { mutableStateOf(false) }
    // Claude marks the open chat (and the one being long-pressed) with a grey rounded box.
    val mark = if (Palette.dark) androidx.compose.ui.graphics.Color(0xFF3A3A3A) else androidx.compose.ui.graphics.Color(0xFFE2DFD7)
    Box {
    Row(
        Modifier.fillMaxWidth().height(if (sub != null) 58.dp else 48.dp).clip(RoundedCornerShape(14.dp))
            .then(if (current || menu) Modifier.background(mark) else Modifier)
            .combinedClickable(
                onClickLabel = text, onClick = onClick,
                onLongClick = if (history != null) ({ haptics.longPress(); menu = true }) else null,
            ).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) { lead(); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = TextSize.Headline, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.Caption, maxLines = 1)
        }
        trail?.invoke()
    }
    if (history != null) Box(Modifier.align(Alignment.TopEnd)) { HistoryMenu(history, menu, { menu = false }, ::deleteHistoryWithUndo) }
    }
}

/** Delete a past search from a menu outside the History screen. */
@Composable
internal fun DrawerIcon(icon: ImageVector) = Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))

/** "2:14 PM" today, "Dec 17" before. (DateUtils needs a real Context here: null crashes.) */
internal fun shortTime(ctx: android.content.Context, t: Long): String =
    if (DateUtils.isToday(t)) DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_TIME)
    else DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

/**
 * Incognito (concept 2): the round ghost button stretches sideways into "Incognito · not saved" with a
 * springy grow, and shrinks back when tapped again. Nothing else on the screen moves, and no toast.
 */
@Composable
internal fun IncognitoPill() {
    // Claude's incognito button: a round grey ghost; when on it fills (white, dark ghost). No colour, no stretch.
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val on = Store.incognito
    val bg by androidx.compose.animation.animateColorAsState(if (on) cs.onSurface else ClaudeFill, tween(220), label = "ghostBg")
    val ink by androidx.compose.animation.animateColorAsState(if (on) cs.surface else cs.onSurface, tween(220), label = "ghostInk")
    Box(
        Modifier.padding(end = 8.dp).springPress(0.9f).size(40.dp).clip(CircleShape).background(bg)
            .clickable(onClickLabel = if (on) str(R.string.turn_off_incognito_searches_go_to) else str(R.string.turn_on_incognito_searches_won_t)) { haptics.tick(); Prefs(ctx).incognito = !on },
        contentAlignment = Alignment.Center,
    ) { Icon(LineIcons.Incognito, str(R.string.incognito), tint = ink, modifier = Modifier.size(21.dp)) }
}

/** Asks once for photo access, so new screenshots can open by themselves. Hidden once allowed or closed. */
@Composable
internal fun ScreenshotAccessCard() {
    val ctx = LocalContext.current
    fun ok(p: String) = ctx.checkSelfPermission(p) == android.content.pm.PackageManager.PERMISSION_GRANTED
    // Full access sees new screenshots; "Select photos" (partial access) only sees the photos picked back then.
    fun full() = ok(android.Manifest.permission.READ_MEDIA_IMAGES)
    fun partial() = !full() && ok(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    var hasFull by remember { mutableStateOf(full()) }
    var hasPartial by remember { mutableStateOf(partial()) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        hasFull = full(); hasPartial = partial()
    }
    // Coming back from Android's settings: check again.
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) { hasFull = full(); hasPartial = partial() } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    remember { Tips.init(ctx); 0 }
    if (hasFull || Tips.seen(if (hasPartial) "shotPartial" else "shotAccess")) return
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ClaudeRow).padding(16.dp)) {
        Text(
            if (hasPartial) str(R.string.new_screenshots_can_t_show_here) else str(R.string.open_screenshots_by_themselves),
            color = MaterialTheme.colorScheme.onSurface, fontSize = TextSize.Callout, fontWeight = FontWeight.Medium,
        )
        Text(
            if (hasPartial) str(R.string.trace_can_only_see_the_photos)
            else str(R.string.take_a_screenshot_open_trace_and),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.Footnote, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClaudeButton(str(R.string.not_now), { Tips.done(if (hasPartial) "shotPartial" else "shotAccess") }, Modifier.weight(1f), true, null, false)
            ClaudeButton(if (hasPartial) str(R.string.open_settings) else str(R.string.allow), {
                if (hasPartial) runCatching {
                    ctx.startActivity(
                        android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                else ask.launch(arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
            }, Modifier.weight(1f), true, null, true)
        }
    }
}

/** "+ New photo" on the photo: opens the Choose a photo sheet (your latest photos and every other way in). */
object NewPhoto { var asked by androidx.compose.runtime.mutableStateOf(false) }

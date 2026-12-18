package com.lahcen.trace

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
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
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

/*
 * Trace's one look, inspired by the Claude Android app: warm greys, serif headings, a ☰ drawer,
 * and a dock at the bottom made for pictures (Photos, Camera, more ways, paste a link).
 * Built from plain Material 3 parts so it feels at home on Android.
 */

val AppStyle.composer: Boolean get() = true

/** Headings (the phone's own serif). */
val ComposerSerif: FontFamily = FontFamily.Serif

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

/** Colour of each engine's little letter badge (pastel on dark, deeper on light). */
fun engineTint(e: Engine): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    if (Palette.dark) when (e) { Engine.GOOGLE -> 0xFFA8C7FA; Engine.BING -> 0xFF9FE3D8; Engine.YANDEX -> 0xFFFFC9A8; else -> 0xFFD9C8FF }
    else when (e) { Engine.GOOGLE -> 0xFF2E5FC7; Engine.BING -> 0xFF13805F; Engine.YANDEX -> 0xFFB4541F; else -> 0xFF6A4BC4 },
)

/** What each engine is best at (shown on the results overview). */
fun engineBlurb(e: Engine): String = when (e) {
    Engine.GOOGLE -> "Best for products and shops"
    Engine.BING -> "Visually similar pictures"
    Engine.YANDEX -> "Faces, places and look-alikes"
    else -> "Pages that use this picture"
}

@Composable
fun EngineBadge(e: Engine, size: androidx.compose.ui.unit.Dp = 22.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(engineTint(e)), contentAlignment = Alignment.Center) {
        Text(e.title.take(1), color = if (Palette.dark) androidx.compose.ui.graphics.Color(0xFF111111) else androidx.compose.ui.graphics.Color.White, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeComposer(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf(false) }
    val active = s.query != null || s.busy

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = { ComposerDrawer(act) { scope.launch { drawer.close() } } },
    ) {
        Column(Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { haptics.tap(); scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Menu", tint = cs.onSurface) }
                Text(
                    if (s.photo != null) tx("photoTitle", "Circle what to search") else tx("homeTitle", "Trace"), color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { haptics.tap(); act.clear() }, enabled = s.query != null) {
                    Icon(Icons.Default.Edit, "New search", tint = if (s.query != null) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.4f))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (active) ComposerStage(s, act) else ComposerStart(s, act)
            }
            if (active) ComposerReadyDock(s, act) else ComposerDock(act, ui, onMore = { haptics.tap(); sheet = true })
        }
    }
    if (sheet) ComposerMoreSheet(s, act, ui) { sheet = false }
}

/** B1: greeting, the copied-image card, and a strip of recent searches. */
@Composable
private fun ComposerStart(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().then(if (on("glow")) Modifier.glow(TC.Lilac, 0.95f, 0.06f, 520f).glow(TC.Peach, 0.0f, 0.22f, 380f) else Modifier)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    ) {
        Text(
            Remote.config.text("composerGreeting", greeting()), color = cs.onSurface, fontFamily = ComposerSerif,
            fontSize = 36.sp, lineHeight = 44.sp, modifier = Modifier.padding(start = 4.dp, top = 28.dp).semantics { heading() },
        )
        Text(
            Remote.config.text("composerSubtitle", "Find where any picture comes from."), color = cs.onSurfaceVariant,
            fontSize = 16.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 22.dp),
        )
        HomeNotices(s, act, showClip = false)
        val clip = s.clip
        if (clip != null && on("clipCard")) {
            val thumb = rememberUriThumb((clip as? ClipOffer.Image)?.uri)
            val col = TC.Peri
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(rr(24)))
                    .background(Brush.linearGradient(listOf(col.copy(alpha = 0.18f), col.copy(alpha = 0.05f))))
                    .border(1.dp, col.copy(alpha = 0.3f), RoundedCornerShape(rr(24))).padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    if (thumb != null) Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(rr(16))))
                    else Box(Modifier.size(52.dp).clip(RoundedCornerShape(rr(16))).background(col.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Icon(if (clip is ClipOffer.Image) LineIcons.Photo else LineIcons.Link, null, tint = col, modifier = Modifier.size(24.dp))
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(20.dp).clip(CircleShape).background(col),
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (clip is ClipOffer.Image) LineIcons.Photo else LineIcons.Link, null, tint = cs.onPrimary, modifier = Modifier.size(11.dp)) }
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(if (clip is ClipOffer.Image) "You copied an image" else "You copied an image link", color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (clip is ClipOffer.Link) clip.url else "Just now", color = cs.onSurfaceVariant,
                        fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier.height(40.dp).clip(RoundedCornerShape(rr(14))).background(col)
                        .clickable(onClickLabel = "Search the copied image") { haptics.success(); act.clipSearch() }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Search", color = cs.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                IconButton(onClick = { haptics.tap(); act.clipDismiss() }) { Icon(Icons.Default.Close, "Dismiss", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            }
        }
        val recent = if (on("recentStrip")) Store.history.take(12) else emptyList()
        if (on("recentStrip")) Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tx("recentTitle", "Recent"), color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (recent.isNotEmpty()) Text(tx("seeAll", "See all"), color = cs.primary, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(rr(8))).clickable { haptics.tap(); act.history() }.padding(4.dp))
        }
        if (!on("recentStrip")) Unit else if (recent.isEmpty()) {
            Text(tx("recentEmpty", "Your searches will show up here."), color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
        } else LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(recent, key = { it.id }) { item ->
                Column(Modifier.width(78.dp).clip(RoundedCornerShape(rr(18))).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }) {
                    HistoryThumb(item, Modifier.size(78.dp), RoundedCornerShape(rr(18)))
                    Text(itemTitle(item), color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** B5: the photo (circle a part, tap a dot), with Crop / Copy text / Whole photo underneath. */
@Composable
private fun ComposerStage(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
        HomeNotices(s, act, showClip = false)
        Box {
            PhotoPanel(s, act, shape = RoundedCornerShape(rr(28)), minHeight = 360.dp, background = cs.surfaceContainer)
            if (!s.busy) Box(
                Modifier.align(Alignment.TopEnd).padding(12.dp).size(36.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f))
                    .clickable(onClickLabel = "Remove") { haptics.tap(); act.clear() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Close, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp)) }
            if (s.photo != null && !s.busy) Row(
                Modifier.align(Alignment.BottomStart).padding(12.dp).height(34.dp).clip(CircleShape)
                    .background(if (s.highlight != null) TC.Peri else androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (s.highlight != null) tx("circledChip", "Circled part") else tx("circleHint", "Draw around anything to search just that"),
                    color = if (s.highlight != null) cs.onPrimary else androidx.compose.ui.graphics.Color.White, fontSize = 13.sp,
                    fontWeight = if (s.highlight != null) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
        if (s.photo != null && !s.busy && on("photoTools")) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposerTool(TraceIcons.Crop, tx("toolCrop", "Crop"), Modifier.weight(1f), TC.Peach) { haptics.tap(); act.crop() }
            ComposerTool(TraceIcons.Text, tx("toolText", "Copy text"), Modifier.weight(1f), TC.Mint) { haptics.tap(); act.ocr() }
            ComposerTool(LineIcons.Photo, tx("toolWhole", "Whole photo"), Modifier.weight(1f), TC.Sand, enabled = s.highlight != null) { haptics.tap(); act.clearHighlight() }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ComposerTool(icon: ImageVector, label: String, modifier: Modifier, color: androidx.compose.ui.graphics.Color, enabled: Boolean = true, onClick: () -> Unit) {
    val c = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(rr(16))).background(c.copy(alpha = 0.13f))
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
        Text(label, color = c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
    }
}

private val DockShape get() = RoundedCornerShape(rr(30))

@Composable
private fun Modifier.dock(): Modifier {
    val cs = MaterialTheme.colorScheme
    return this.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp).fillMaxWidth()
        .shadow(14.dp, DockShape).clip(DockShape).background(cs.surfaceContainerHigh)
        .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), DockShape)
}

/** The dock before a search: Photos (main), Camera, more ways, and a field to paste an image link. */
@Composable
private fun ComposerDock(act: HomeActions, ui: HomeUi, onMore: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var link by rememberSaveable { mutableStateOf("") }
    val order = Remote.config.dock.ifEmpty { listOf("camera", "photos", "more") }
    val main = Remote.config.dockMain?.takeIf { it in order } ?: "photos"
    Column(Modifier.dock().padding(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            order.forEach { key ->
                val (icon, label, color) = when (key) {
                    "camera" -> Triple(LineIcons.Camera, tx("dockCamera", "Camera"), TC.Peach)
                    "photos" -> Triple(LineIcons.Photo, tx("dockPhotos", "Photos"), TC.Peri)
                    else -> Triple(null, tx("dockMore", ""), TC.Mint)
                }
                val action: () -> Unit = when (key) {
                    "camera" -> { { haptics.tap(); act.camera() } }
                    "photos" -> { { haptics.success(); act.gallery() } }
                    else -> onMore
                }
                val isMain = key == main
                val small = key == "more" && !isMain && label.isBlank()
                Row(
                    (if (small) Modifier.size(58.dp) else Modifier.weight(if (isMain) 1.25f else 1f).height(58.dp))
                        .clip(RoundedCornerShape(rr(20)))
                        .then(if (isMain) Modifier.background(TraceGradient).then(if (on("shimmer")) Modifier.shimmer() else Modifier) else Modifier.background(color.copy(alpha = 0.16f)))
                        .clickable(onClickLabel = if (key == "more") "More ways to search" else label, onClick = action),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    val c = if (isMain) cs.onPrimary else color
                    if (icon != null) Icon(icon, null, tint = c, modifier = Modifier.size(22.dp))
                    else Icon(Icons.Default.Add, "More ways to search", tint = c, modifier = Modifier.size(26.dp))
                    if (!small && (icon != null || label.isNotBlank())) Text(
                        label.ifBlank { tx("dockMoreLabel", "More") }, color = c, fontSize = 16.sp,
                        fontWeight = if (isMain) FontWeight.Bold else FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp), maxLines = 1,
                    )
                }
            }
        }
        if (on("linkField")) Row(
            Modifier.padding(top = 8.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(rr(14))).background(cs.surfaceContainer).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Link, null, tint = TC.Sand, modifier = Modifier.size(17.dp))
            BasicTextField(
                value = link, onValueChange = { link = it }, singleLine = true,
                textStyle = TextStyle(color = cs.onSurface, fontSize = 15.sp), cursorBrush = SolidColor(cs.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) { haptics.success(); act.link(link.trim()); link = "" } }),
                modifier = Modifier.weight(1f).padding(start = 10.dp),
                decorationBox = { f -> Box { if (link.isEmpty()) Text(tx("linkHint", "Paste an image link"), color = cs.onSurfaceVariant, fontSize = 15.sp); f() } },
            )
            if (link.isNotBlank()) Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(rr(12))).background(cs.primary).clickable(onClickLabel = "Search this link") { haptics.success(); act.link(link.trim()); link = "" },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Search, null, tint = cs.onPrimary, modifier = Modifier.size(20.dp)) }
        }
    }
}

/** The dock once a photo or link is chosen: which engines will run, and one big Search button. */
@Composable
private fun ComposerReadyDock(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val ctx = LocalContext.current
    val engines = remember { Prefs(ctx).visibleEngines() }
    Column(Modifier.dock().padding(12.dp)) {
        if (on("engineToggles")) Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(rr(16))).clickable(onClickLabel = "Choose engines") { haptics.tap(); act.settings() },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            engines.take(4).forEach { e ->
                val c = engineTint(e)
                Row(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(rr(15))).background(c.copy(alpha = 0.14f))
                        .border(1.5.dp, c.copy(alpha = 0.5f), RoundedCornerShape(rr(15))).padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Default.Check, null, tint = c, modifier = Modifier.size(15.dp))
                    Text(e.title, color = c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(
            Modifier.padding(top = if (on("engineToggles")) 10.dp else 0.dp).fillMaxWidth().height(58.dp).clip(RoundedCornerShape(rr(20)))
                .then(if (s.ready) Modifier.background(TraceGradient).then(if (on("shimmer")) Modifier.shimmer() else Modifier) else Modifier.background(cs.surfaceContainerHighest))
                .clickable(enabled = s.ready, onClickLabel = "Search") { haptics.success(); act.search() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            val c = if (s.ready) cs.onPrimary else cs.onSurfaceVariant
            Icon(Icons.Default.Search, null, tint = c, modifier = Modifier.size(20.dp))
            Text(
                if (s.busy) tx("preparing", "Getting the photo ready…") else if (engines.size == 1) tx("searchOne", "Search {engine}").replace("{engine}", engines[0].title) else tx("searchMany", "Search {n} engines").replace("{n}", "${engines.size}"),
                color = c, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

/** B3: the ☰ drawer: New search, History, saved collections, recent searches, Settings. */
@Composable
private fun ComposerDrawer(act: HomeActions, close: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    ModalDrawerSheet(drawerContainerColor = cs.surfaceContainerLow, drawerShape = RoundedCornerShape(topEnd = rr(28), bottomEnd = rr(28))) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Trace", color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 28.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { haptics.tap(); close(); act.settings() }) { Icon(Icons.Default.Settings, "Settings", tint = cs.onSurfaceVariant) }
                }
                Row(
                    Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(rr(20))).background(TraceGradient)
                        .clickable(onClickLabel = "New search") { haptics.tap(); close(); act.clear() }.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Add, null, tint = cs.onPrimary)
                    Text(tx("newSearch", "New search"), color = cs.onPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
                }
                Row(
                    Modifier.padding(top = 6.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(rr(18)))
                        .clickable(onClickLabel = "History") { haptics.tap(); close(); act.history() }.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LineIcons.History, null, tint = cs.onSurface)
                    Text(tx("history", "History"), color = cs.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    if (Store.history.isNotEmpty()) Box(Modifier.clip(CircleShape).background(cs.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 3.dp)) {
                        Text("${Store.history.size}", color = cs.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                val favs = Store.favorites
                Text(tx("savedCollections", "Saved collections"), color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 10.dp))
                if (favs.isEmpty()) Text(
                    tx("savedEmpty", "Tap the bookmark on a results page to save it here."), color = cs.onSurfaceVariant, fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                ) else favs.groupBy { it.collection }.entries.chunked(2).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { i, (name, list) ->
                            val c = TC.cycle[(r * 2 + i) % TC.cycle.size]
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(rr(20))).background(c.copy(alpha = 0.12f))
                                    .border(1.dp, c.copy(alpha = 0.25f), RoundedCornerShape(rr(20)))
                                    .clickable(onClickLabel = name) { haptics.tap(); close(); act.favorites() }.padding(10.dp),
                            ) {
                                FavoriteThumb(list.first(), Modifier.fillMaxWidth().height(70.dp), RoundedCornerShape(rr(14)))
                                Row(Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp)) {
                                    Text(name, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${list.size}", color = c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (Store.history.isNotEmpty()) Text("Recent", color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 4.dp))
            }
            items(Store.history.take(20), key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(rr(16))).clickable(onClickLabel = "Search again") { haptics.tap(); close(); act.openHistory(item) }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HistoryThumb(item, Modifier.size(32.dp), RoundedCornerShape(rr(9)))
                    Text(itemTitle(item), color = cs.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(shortTime(ctx, item.time), color = cs.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/** "2:14 PM" today, "Dec 17" before. (DateUtils needs a real Context here: null crashes.) */
private fun shortTime(ctx: android.content.Context, t: Long): String =
    if (DateUtils.isToday(t)) DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_TIME)
    else DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

/** B4: "Search with": copied image (if any), screenshot, video frame, several photos, image link. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposerMoreSheet(s: HomeState, act: HomeActions, ui: HomeUi, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    fun go(a: () -> Unit) { haptics.tap(); onDismiss(); a() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = cs.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 24.dp)) {
            val clip = s.clip
            val thumb = rememberUriThumb((clip as? ClipOffer.Image)?.uri)
            if (clip != null) {
                Box(
                    Modifier.padding(horizontal = 6.dp).padding(bottom = 12.dp).fillMaxWidth().height(if (thumb != null) 176.dp else 96.dp)
                        .clip(RoundedCornerShape(rr(26))).background(TC.Peri.copy(alpha = 0.14f))
                        .clickable(onClickLabel = "Search the copied image") { go(act.clipSearch) },
                ) {
                    if (thumb != null) {
                        Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.75f)))))
                    }
                    Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text(tx("onClipboard", "On your clipboard").uppercase(), color = TC.Peri, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                            Text(
                                if (clip is ClipOffer.Image) "Copied image" else "Copied image link",
                                color = if (thumb != null) androidx.compose.ui.graphics.Color.White else cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(Modifier.height(42.dp).clip(CircleShape).background(TC.Peri).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                            Text("Search", color = cs.onPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else Text(tx("searchWith", "Search with"), color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 24.sp, modifier = Modifier.padding(start = 14.dp, bottom = 10.dp))
            SourceRow(LineIcons.Screenshot, tx("srcShot", "Screenshot"), tx("srcShotSub", "Opens your newest screenshots"), TC.Mint) { go(act.screenshot) }
            SourceRow(LineIcons.Video, tx("srcVideo", "Frame from a video"), tx("srcVideoSub", "Pick the exact moment"), TC.Lilac) { go(act.video) }
            SourceRow(LineIcons.Several, tx("srcBatch", "Several photos"), tx("srcBatchSub", "Search them one by one"), TC.Peach) { go(act.batch) }
            SourceRow(LineIcons.Link, tx("srcLink", "Image link"), tx("srcLinkSub", "Paste the address of a picture"), TC.Sand) { go(ui.askLink) }
        }
    }
}

@Composable
private fun SourceRow(icon: ImageVector, title: String, sub: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(rr(18)))
            .clickable(onClickLabel = title, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(rr(15))).background(color.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = cs.onSurface, fontSize = 16.sp)
            Text(sub, color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
    }
}

/**
 * B6: the first thing after searching: your photo and what it looks like (tap a word to search it),
 * one card per engine with what it is best at and its loading state, and Save / Share / Translate.
 */
@Composable
fun ComposerOverview(
    query: Query,
    engines: List<Engine>,
    progress: Map<Engine, Int>,
    ready: List<Engine>,
    onClose: () -> Unit,
    onOpen: (Int) -> Unit,
    onLabel: (String) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onTranslate: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val photo = query as? Query.Photo
    var labels by remember(query) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(query) { if (photo != null) labels = runCatching { labelImage(photo.bitmap) }.getOrDefault(emptyList()).take(4) }
    val tone = remember(query) { photo?.let { averageColor(it.bitmap) } ?: TC.Sand }
    val accent = remember(tone, Palette.dark) { if (Palette.dark) androidx.compose.ui.graphics.lerp(tone, androidx.compose.ui.graphics.Color.White, 0.45f) else androidx.compose.ui.graphics.lerp(tone, androidx.compose.ui.graphics.Color.Black, 0.35f) }
    Column(Modifier.fillMaxSize().background(cs.surface).glow(tone, 0.12f, 0.12f, 560f).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tap(); onClose() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back", tint = cs.onSurface) }
            Text(tx("resultsTitle", "Results"), color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (photo != null) Image(
                    photo.preview, "Your photo", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(96.dp).shadow(18.dp, RoundedCornerShape(rr(30)), ambientColor = tone, spotColor = tone).clip(RoundedCornerShape(rr(30))),
                )
                else Box(Modifier.size(88.dp).clip(RoundedCornerShape(rr(20))).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Link, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(30.dp))
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    val first = labels.firstOrNull()
                    Text(
                        (if (first != null) tx("looksLike", "Looks like") else if (photo != null) tx("yourPhoto", "Your photo") else tx("imageLink", "Image link")).uppercase(),
                        color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp,
                    )
                    Text(
                        first?.let { "${article(it).replaceFirstChar { c -> c.uppercase() }} ${it.lowercase()}" } ?: (query as? Query.Link)?.url ?: "Searching…",
                        color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 28.sp, lineHeight = 34.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (labels.isNotEmpty()) Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    val c = TC.cycle[i % TC.cycle.size]
                    Box(
                        Modifier.height(36.dp).clip(CircleShape).background(c.copy(alpha = 0.16f))
                            .clickable(onClickLabel = "Search the word $l") { haptics.tap(); onLabel(l) }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(l, color = c, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            Spacer(Modifier.height(18.dp))
            engines.forEachIndexed { i, e ->
                val p = progress[e] ?: 0
                val isReady = e in ready
                val c = engineTint(e)
                Box(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(rr(24))).background(cs.surfaceContainer)
                        .clickable(onClickLabel = "Open ${e.title}") { haptics.tap(); onOpen(i) },
                ) {
                    Box(Modifier.align(Alignment.CenterStart).padding(vertical = 14.dp).width(4.dp).height(if (isReady) 46.dp else 40.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(c))
                    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            EngineBadge(e)
                            Text(e.title, color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                            Text(
                                if (isReady) "Ready" else if (p in 1..99) "Loading $p%" else "Starting…",
                                color = if (isReady) c else cs.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            )
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp).size(20.dp))
                        }
                        if (isReady) Text(engineBlurb(e), color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 34.dp, top = 6.dp))
                        else Box(Modifier.padding(start = 34.dp, top = 12.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(cs.surfaceContainerHighest)) {
                            Box(Modifier.fillMaxWidth((p.coerceIn(4, 100)) / 100f).height(6.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(c, TC.Peri))).shimmer())
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple(LineIcons.Bookmark, tx("actSave", "Save"), onSave), Triple(TraceIcons.Link, tx("actShare", "Share"), onShare), Triple(TraceIcons.Translate, tx("actTranslate", "Translate"), onTranslate)).forEachIndexed { i, (icon, label, a) ->
                val c = listOf(TC.Peri, TC.Mint, TC.Peach)[i]
                Row(
                    Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(rr(20))).background(c.copy(alpha = 0.14f)).clickable(onClickLabel = label) { haptics.tap(); a() },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, null, tint = c, modifier = Modifier.size(19.dp))
                    Text(label, color = c, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
                }
            }
        }
    }
}

private fun article(word: String): String = if (word.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o', 'u')) "an" else "a"

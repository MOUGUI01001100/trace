@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lahcen.trace
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import android.widget.Toast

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

/** Colour of each engine's little letter badge. */
fun engineTint(e: Engine): androidx.compose.ui.graphics.Color = when (e) {
    Engine.GOOGLE -> androidx.compose.ui.graphics.Color(0xFFA8C7FA)
    Engine.BING -> androidx.compose.ui.graphics.Color(0xFF9FE3D8)
    Engine.YANDEX -> androidx.compose.ui.graphics.Color(0xFFFFC9A8)
    else -> androidx.compose.ui.graphics.Color(0xFFD9C8FF)
}

@Composable
fun EngineBadge(e: Engine, size: androidx.compose.ui.unit.Dp = 22.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(engineTint(e)), contentAlignment = Alignment.Center) {
        Text(e.title.take(1), color = androidx.compose.ui.graphics.Color(0xFF111111), fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HomeComposer(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf(false) }
    // What the "+" menu offers, shared by every style. Each one closes the menu first.
    val plusEntries = run {
        val clip = s.clip
        fun go(a: () -> Unit): () -> Unit = { sheet = false; a() }
        listOfNotNull(
            clip?.let { MenuEntry(if (it is ClipOffer.Image) "Copied image" else "Copied image link", LineIcons.Photo, onClick = go(act.clipSearch)) },
            MenuEntry("Screenshot", LineIcons.Screenshot, onClick = go(act.screenshot)),
            MenuEntry("Frame from a video", LineIcons.Video, onClick = go(act.video)),
            MenuEntry("Image link", LineIcons.Link, onClick = go(ui.askLink)),
        )
    }
    val active = s.query != null || s.busy

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = { ComposerDrawer(s, act, ui) { scope.launch { drawer.close() } } },
    ) {
        Column(Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                // Claude's top bar: round grey menu button, the title beside it, round buttons on the right.
                RoundIconButton(LineIcons.Menu, "Menu", { scope.launch { drawer.open() } }, Modifier.padding(start = 8.dp))
                // The title fades out while the incognito pill is stretched across the bar.
                val titleAlpha by androidx.compose.animation.core.animateFloatAsState(if (Store.incognito) 0f else 1f, tween(220), label = "title")
                Text(
                    if (s.photo != null) "Circle what to search" else "Trace", color = cs.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 14.dp).graphicsLayer { alpha = titleAlpha },
                )
                if (Remote.config.feature("newSearchButton", false) && s.query != null) {
                    RoundIconButton(LineIcons.Plus, "New search", { act.clear() }, Modifier.padding(end = 8.dp))
                }
                IncognitoPill()
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (active) ComposerStage(s, act) else ComposerStart(s, act)
            }
            // Concept 1 "smooth grow": the bottom stays put while the area grows or shrinks upward;
            // the old content fades out first, the new one fades in once the size has settled.
            val mode = when { active -> 2; Finder.open -> 1; else -> 0 }
            if (mode == 0 && s.query == null) Tip("plus", "Tap + to search a screenshot, a video frame or an image link", Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp))
            androidx.compose.animation.AnimatedContent(
                mode, contentAlignment = Alignment.BottomCenter, label = "dock",
                transitionSpec = {
                    androidx.compose.animation.ContentTransform(
                        androidx.compose.animation.fadeIn(tween(220, delayMillis = 170)),
                        androidx.compose.animation.fadeOut(tween(110)),
                        sizeTransform = androidx.compose.animation.SizeTransform(clip = true) { _, _ -> spring(dampingRatio = 0.9f, stiffness = 380f) },
                    )
                },
            ) { m ->
                if (m == 2) ComposerReadyDock(s, act)
                else if (m == 1) ComposerViewfinder(act)
                // One home bar for everyone (the picker in Settings was removed).
                else TraceDock(
                    onCamera = { haptics.tap(); Finder.camera(act) }, onPhotos = { haptics.success(); act.gallery() },
                    onMore = { haptics.tap(); Tips.done("plus"); sheet = !sheet },
                    open = sheet,
                    unfold = plusEntries.takeIf { Palette.plusStyle == PlusStyles.UNFOLD },
                    tiles = plusEntries.takeIf { Palette.plusStyle == PlusStyles.SWAP },
                )
            }
        }
    }
    // The "+" menu, in the style picked in Settings → Appearance (Unfold and Swap live inside the bar above).
    if (sheet) when (Palette.plusStyle) {
        PlusStyles.SHEET -> ComposerMoreSheet(s, act, ui) { sheet = false }
        PlusStyles.GROW -> ClaudePlusMenu(true, { sheet = false }, listOf(plusEntries.take(plusEntries.size - 1), plusEntries.takeLast(1)), fromEnd = true, lift = 84.dp)
        PlusStyles.PILLS -> PlusPills(plusEntries) { sheet = false }
        PlusStyles.FLOAT -> PlusFloatingRows(plusEntries) { sheet = false }
        else -> Unit
    }
    androidx.activity.compose.BackHandler(enabled = sheet) { sheet = false }
}

/** The ways to open the "+" menu, to try side by side (Settings → Appearance → "+ menu"). */
object PlusStyles {
    const val SHEET = 0; const val GROW = 1; const val UNFOLD = 2; const val PILLS = 3; const val SWAP = 4; const val FLOAT = 5
    val names = listOf("Springy sheet", "Grows from +", "Bar unfolds", "Pill stack", "Swap in the bar", "Floating rows")
}

/** Pill stack: the options shoot up from + as pills, one above the other. */
@Composable
private fun PlusPills(entries: List<MenuEntry>, onDismiss: () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.ui.window.Popup(
        alignment = Alignment.BottomEnd, offset = with(d) { androidx.compose.ui.unit.IntOffset(-16.dp.roundToPx(), -96.dp.roundToPx()) },
        onDismissRequest = onDismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            entries.reversed().forEachIndexed { i, e -> PillOut(entries.size - 1 - i) { PlusPill(e, onDismiss) } }
        }
    }
}

@Composable
private fun PillOut(index: Int, content: @Composable () -> Unit) {
    val p = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(index * 50L)
        p.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 420f))
    }
    Box(Modifier.graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f); val k = 0.4f + 0.6f * p.value
        scaleX = k; scaleY = k; translationY = (1f - p.value) * (60 + index * 50).dp.toPx()
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)
    }) { content() }
}

@Composable
private fun PlusPill(e: MenuEntry, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(
        Modifier.height(48.dp).clip(CircleShape).background(if (Palette.dark) Color(0xFF2B2B2B) else DialogBg)
            .border(1.dp, if (Palette.dark) Color(0xFF363636) else cs.outlineVariant, CircleShape)
            .clickable(onClickLabel = e.text) { haptics.tap(); onDismiss(); e.onClick() }.padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (e.icon != null) Icon(e.icon, null, tint = cs.onSurface, modifier = Modifier.size(19.dp))
        Text(e.text, color = cs.onSurface, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
    }
}

/** Floating rows: the screen dims and big rounded rows bounce up one by one above the bar. */
@Composable
private fun PlusFloatingRows(entries: List<MenuEntry>, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val dim = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { dim.animateTo(1f, tween(220)) }
    androidx.compose.ui.window.Popup(alignment = Alignment.Center, onDismissRequest = onDismiss, properties = androidx.compose.ui.window.PopupProperties(focusable = true)) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * dim.value))
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onDismiss() },
        ) {
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                entries.forEachIndexed { i, e ->
                    PillOut(i) {
                        Row(
                            Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(22.dp))
                                .background(if (Palette.dark) Color(0xFF2B2B2B) else DialogBg)
                                .border(1.dp, if (Palette.dark) Color(0xFF363636) else cs.outlineVariant, RoundedCornerShape(22.dp))
                                .clickable(onClickLabel = e.text) { haptics.tap(); onDismiss(); e.onClick() }.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (e.icon != null) Icon(e.icon, null, tint = cs.onSurface, modifier = Modifier.size(21.dp))
                            Text(e.text, color = cs.onSurface, fontSize = 17.sp, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Concept 3: the camera opens inside the bottom bar instead of full screen (features.inlineCamera = false for the old way). */
object Finder {
    var open by mutableStateOf(false)
    fun camera(act: HomeActions) { if (Remote.config.feature("inlineCamera", true)) open = true else act.camera() }
}

@Composable
private fun ComposerViewfinder(act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val shooter = remember { mutableStateOf<(() -> Unit)?>(null) }
    var busy by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler { Finder.open = false }
    Column(Modifier.dock().padding(8.dp)) {
        Box(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(24.dp)).background(androidx.compose.ui.graphics.Color.Black)) {
            CameraScreen(
                onCancel = { Finder.open = false },
                onCaptured = { Finder.open = false; act.captured(it) },
            ) { shoot, b ->
                androidx.compose.runtime.SideEffect { shooter.value = shoot; busy = b }
            }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = "Close camera") { haptics.tap(); Finder.open = false },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Close, null, tint = cs.onSurface, modifier = Modifier.size(22.dp)) }
            Row(
                Modifier.weight(1f).height(52.dp).clip(CircleShape).background(if (busy) cs.surfaceContainerHighest else cs.onSurface)
                    .clickable(enabled = !busy, onClickLabel = "Take photo") { haptics.success(); shooter.value?.invoke() },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(LineIcons.Camera, null, tint = cs.surface, modifier = Modifier.size(20.dp))
                Text(tx("takePhoto", "Take photo"), color = cs.surface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            }
            Box(
                Modifier.size(52.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = "Photos") { haptics.tap(); Finder.open = false; act.gallery() },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Photo, null, tint = cs.onSurface, modifier = Modifier.size(22.dp)) }
        }
    }
}

/** B1: greeting, the copied-image card, and a strip of recent searches. */
@Composable
private fun ComposerStart(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        ScreenshotAccessCard()
        Text(
            Remote.config.text("composerGreeting", greeting()), color = cs.onSurface, fontFamily = ComposerSerif,
            fontSize = 34.sp, lineHeight = 42.sp, modifier = Modifier.padding(start = 4.dp, top = 28.dp).semantics { heading() },
        )
        Spacer(Modifier.height(18.dp))
        HomeNotices(s, act, showClip = false)
        val clip = s.clip
        if (clip != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainer)
                    .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(22.dp)).padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The picture itself (screenshot or copied image), small; a link icon for links.
                val ctx2 = LocalContext.current
                val thumb by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, clip) {
                    value = (clip as? ClipOffer.Image)?.let { c ->
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { ctx2.contentResolver.loadThumbnail(c.uri, android.util.Size(160, 160), null).asImageBitmap() }.getOrNull()
                        }
                    }
                }
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(ClaudeFill), contentAlignment = Alignment.Center) {
                    val t = thumb
                    if (t != null) androidx.compose.foundation.Image(t, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(if (clip is ClipOffer.Image) LineIcons.Photo else LineIcons.Link, null, tint = cs.onSurface, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        when { clip is ClipOffer.Image && clip.screenshot -> "You took a screenshot"; clip is ClipOffer.Image -> "You copied an image"; else -> "You copied an image link" },
                        color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (clip is ClipOffer.Link) clip.url else "Just now · tap Search to find it", color = cs.onSurfaceVariant,
                        fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier.height(40.dp).clip(CircleShape).background(cs.onSurface)
                        .clickable(onClickLabel = "Search it") { haptics.success(); act.clipSearch() }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Search", color = cs.surface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                IconButton(onClick = { haptics.tap(); act.clipDismiss() }) { Icon(LineIcons.Close, "Dismiss", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            }
        }
        // Concept 6: saved collections as chips, then recent searches as a list (like Claude's sidebar).
        val ctx = LocalContext.current
        val line = if (cs.surface.luminance() < 0.5f) androidx.compose.ui.graphics.Color(0xFF393939) else cs.outlineVariant
        val collections = Store.collections()
        if (collections.isNotEmpty()) {
            Text("Saved", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                collections.forEach { c ->
                    Row(
                        Modifier.height(36.dp).clip(CircleShape).border(1.dp, line, CircleShape)
                            .clickable(onClickLabel = "Open $c") { haptics.tap(); act.favorites() }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(LineIcons.Bookmark, null, tint = cs.onSurface, modifier = Modifier.size(15.dp))
                        Text(c, color = cs.onSurface, fontSize = 14.sp, maxLines = 1, modifier = Modifier.padding(start = 7.dp))
                    }
                }
            }
        }
        val recent = Store.history.take(6)
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (Store.history.size > recent.size) Text("See all", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { haptics.tap(); act.history() }.padding(4.dp))
        }
        if (recent.isEmpty()) {
            EmptyState("No searches yet", "Choose a photo or take one — your searches will show up here.", LineIcons.History, fill = false)
        } else recent.forEach { item ->
            var menu by remember { mutableStateOf(false) }
            Box {
            Box(Modifier.align(Alignment.TopEnd)) { HistoryMenu(item, menu, { menu = false }, ::deleteHistoryQuietly) }
            Row(
                Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClickLabel = "Search again", onClick = { haptics.tap(); act.openHistory(item) },
                        onLongClick = { haptics.longPress(); menu = true },
                    ).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryThumb(item, Modifier.size(44.dp), RoundedCornerShape(12.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(itemTitle(item), color = cs.onSurface, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(shortTime(ctx, item.time), color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                }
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
            PhotoPanel(s, act, shape = RoundedCornerShape(28.dp), minHeight = 360.dp, background = cs.surfaceContainer)
            // Soft shadows at the top and bottom of the photo, so the ✕ and the hint stay readable on bright pictures.
            if (s.photo != null) {
                Box(
                    Modifier.matchParentSize().clip(RoundedCornerShape(28.dp)).drawBehind {
                        val h = size.height
                        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.38f), (72.dp.toPx() / h).coerceAtMost(0.4f) to androidx.compose.ui.graphics.Color.Transparent,
                        ))
                        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(
                            (1f - (80.dp.toPx() / h).coerceAtMost(0.4f)) to androidx.compose.ui.graphics.Color.Transparent, 1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.42f),
                        ))
                    },
                )
            }
            // The photo panel has its own ✕ (top right), so no second one here.
            if (s.photo != null && !s.busy) Row(
                Modifier.align(Alignment.BottomStart).padding(12.dp).height(32.dp).clip(CircleShape)
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (s.highlight != null) tx("circledChip", "Circled part · tap it to undo")
                    else if (s.found.isNotEmpty()) tx("dotHint", "Tap a dot, or circle anything")
                    else tx("circleHint", "Draw around anything to search just that"),
                    color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp,
                )
            }
        }
        if (s.photo != null && !s.busy) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposerTool(LineIcons.Photo, "Crop", Modifier.weight(1f)) { haptics.tap(); act.crop() }
            ComposerTool(TraceIcons.Text, "Copy text", Modifier.weight(1f)) { haptics.tap(); act.ocr() }
            ComposerTool(LineIcons.Several, "Whole photo", Modifier.weight(1f), enabled = s.highlight != null) { haptics.tap(); act.clearHighlight() }
        }
        if (s.photo != null && Batch.photos.isNotEmpty()) PhotoStrip(
            Batch.photos.map { it.preview }, Batch.index, onPick = { Batch.select(it) },
            modifier = Modifier.padding(top = 14.dp), marked = Batch.marks.keys + listOfNotNull(Batch.index.takeIf { s.highlight != null }),
            onRemove = { Batch.remove(it) }, onAdd = { Batch.add() },
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ComposerTool(icon: ImageVector, label: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.height(46.dp).clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainer)
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val c = if (enabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.5f)
        Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
        Text(label, color = c, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
    }
}

private val DockShape = RoundedCornerShape(28.dp)

@Composable
private fun Modifier.dock(): Modifier {
    val cs = MaterialTheme.colorScheme
    return this.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp).fillMaxWidth()
        .shadow(14.dp, DockShape).clip(DockShape).background(cs.surfaceContainerHigh)
        .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), DockShape)
}

/** The dock once a photo or link is chosen: which engines will run, and one big Search button. */
@Composable
private fun ComposerReadyDock(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val ctx = LocalContext.current
    val all = remember { Prefs(ctx).visibleEngines() }
    // Tap an engine to leave it out of this search (at least one stays on). Settings sets the defaults.
    var off by remember(s.query) { mutableStateOf(emptySet<Engine>()) }
    val engines = all.filter { it !in off }
    var picker by remember { mutableStateOf(false) }
    // Concept 2: an engine stack ("G B Y S · 3 of 4 ⌄") that opens the engine picker, and a white Search pill.
    Row(Modifier.dock().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box {
            Row(
                Modifier.height(56.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = "Choose engines") { haptics.tick(); picker = true }
                    .padding(start = 12.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Overlapping round badges, each 21dp to the right of the one before; left ones sit on top.
                Box(Modifier.width((30 + 21 * (all.size - 1)).dp).height(30.dp)) {
                    all.forEachIndexed { i, e ->
                        val on = e !in off
                        Box(
                            Modifier.offset(x = (21 * i).dp).zIndex((all.size - i).toFloat())
                                .size(30.dp).clip(CircleShape).background(cs.surfaceContainerHigh).padding(2.dp).clip(CircleShape)
                                .background(if (on) engineTint(e) else cs.surfaceContainerHigh)
                                .then(if (on) Modifier else Modifier.border(1.dp, cs.outline, CircleShape)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(e.title.take(1), color = if (on) androidx.compose.ui.graphics.Color(0xFF111111) else cs.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("${engines.size} of ${all.size}", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
                Icon(LineIcons.ChevronDown, null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(14.dp))
            }
            if (picker) {
                val d = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.ui.window.Popup(
                    alignment = Alignment.BottomStart,
                    offset = with(d) { androidx.compose.ui.unit.IntOffset(2.dp.roundToPx(), -69.dp.roundToPx()) },
                    onDismissRequest = { picker = false },
                    properties = androidx.compose.ui.window.PopupProperties(focusable = true),
                ) {
                    // Matches Claude's "+" menu: 220dp card, 28dp corners, #303030 with a #393939 hairline,
                    // 48dp rows, 20dp icon then 17sp label, no title, no shadow.
                    val dark = cs.surface.luminance() < 0.5f
                    val cardBg = if (dark) androidx.compose.ui.graphics.Color(0xFF303030) else androidx.compose.ui.graphics.Color(0xFFF4F3EE)
                    val cardLine = if (dark) androidx.compose.ui.graphics.Color(0xFF393939) else cs.outlineVariant
                    Column(
                        Modifier.width(220.dp).clip(RoundedCornerShape(28.dp))
                            .background(cardBg).border(1.dp, cardLine, RoundedCornerShape(28.dp)).padding(vertical = 8.dp),
                    ) {
                        all.forEach { e ->
                            val on = e !in off
                            Row(
                                Modifier.fillMaxWidth().height(48.dp)
                                    .clickable(onClickLabel = if (on) "Leave out ${e.title}" else "Use ${e.title}") {
                                        if (on && engines.size == 1) return@clickable // keep at least one
                                        haptics.tick(); off = if (on) off + e else off - e
                                    }
                                    .padding(start = 20.dp, end = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EngineBadge(e, 20.dp)
                                Text(e.title, color = if (on) cs.onSurface else cs.onSurfaceVariant, fontSize = 17.sp, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                if (on) Icon(LineIcons.Check, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.weight(1f).height(56.dp).clip(CircleShape)
                .background(if (s.ready) cs.onSurface else cs.surfaceContainerHighest)
                .clickable(enabled = s.ready, onClickLabel = "Search") {
                    haptics.success(); SearchSession.engines = engines.takeIf { off.isNotEmpty() }; act.search()
                },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            val c = if (s.ready) cs.surface else cs.onSurfaceVariant
            if (s.busy) Text("Getting ready…", color = c, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            else {
                Icon(LineIcons.Search, null, tint = c, modifier = Modifier.size(20.dp))
                Text(if (s.highlight != null) tx("searchPart", "Search circled part") else tx("searchShort", "Search"), color = c, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp), maxLines = 1)
            }
        }
    }
}

/** Engines chosen on the home screen for the next search only (null = the usual ones from Settings). */
object SearchSession {
    var engines: List<Engine>? = null
    // With several photos the chosen engines stay for every photo in the set; otherwise they're used once.
    fun take(): List<Engine>? = engines.also { if (!Batch.active) engines = null }
}

/** B3: the ☰ drawer: New search, History, saved collections, recent searches, Settings. */
@Composable
private fun ComposerDrawer(s: HomeState, act: HomeActions, ui: HomeUi, close: () -> Unit) {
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
    val sheetShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    ModalDrawerSheet(
        drawerContainerColor = cs.surface, drawerShape = sheetShape,
        modifier = Modifier,
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            val favs = Store.favorites.filter { hit(it.title, it.collection, it.url) }
            val recents = Store.history.filter { hit(itemTitle(it), it.link) }
            LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                item {
                    Text("Trace", color = cs.onSurface, fontFamily = ComposerSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 10.dp))
                }
                if (needle.isEmpty() && !searching) {
                    // Library first, then the whole history by day. (Ways to search live under + on home.)
                    item { DrawerHeader("Library") }
                    item {
                        DrawerRow("History", { haptics.tap(); close(); act.history() }, lead = { DrawerIcon(LineIcons.History) }) {
                            if (Store.history.isNotEmpty()) Text("${Store.history.size}", color = cs.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                    item {
                        DrawerRow("Saved pages", { haptics.tap(); close(); act.favorites() }, lead = { DrawerIcon(LineIcons.Bookmark) }) {
                            if (Store.favorites.isNotEmpty()) Text("${Store.favorites.size}", color = cs.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                    val day = 24L * 60 * 60 * 1000
                    val startToday = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
                    val groups = Store.history.take(60).groupBy { h ->
                        when {
                            h.time >= startToday -> "Today"
                            h.time >= startToday - day -> "Yesterday"
                            h.time >= startToday - 6 * day -> "This week"
                            else -> "Earlier"
                        }
                    }
                    listOf("Today", "Yesterday", "This week", "Earlier").forEach { g ->
                        val list = groups[g] ?: return@forEach
                        item(key = "g_$g") { DrawerHeader(g) }
                        items(list, key = { "h_" + it.id }) { item ->
                            DrawerRow(itemTitle(item), { haptics.tap(); close(); act.openHistory(item) }, lead = { HistoryThumb(item, Modifier.size(28.dp), RoundedCornerShape(8.dp)) }, history = item)
                        }
                    }
                    if (Store.history.size > 60) item {
                        Text(
                            "Show all", color = cs.onSurfaceVariant, fontSize = 15.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { haptics.tap(); close(); act.history() }.padding(horizontal = 10.dp, vertical = 14.dp),
                        )
                    }
                } else {
                    // Searching your searches: saved pages and past searches that match.
                    if (favs.isNotEmpty()) {
                        item { DrawerHeader("Saved pages") }
                        items(favs.take(20), key = { "f_" + it.id }) { fav ->
                            DrawerRow(fav.title, { haptics.tap(); close(); openFavorite(ctx, fav) }, lead = { DrawerIcon(LineIcons.Bookmark) })
                        }
                    }
                    if (recents.isNotEmpty()) item { DrawerHeader("Searches") }
                    items(recents.take(50), key = { it.id }) { item ->
                        DrawerRow(itemTitle(item), { haptics.tap(); stopSearch(); close(); act.openHistory(item) }, lead = { HistoryThumb(item, Modifier.size(32.dp), RoundedCornerShape(9.dp)) }, history = item)
                    }
                    if (needle.isNotEmpty() && recents.isEmpty() && favs.isEmpty()) item {
                        Text("No matches for \u201c${q.trim()}\u201d", color = cs.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp))
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
            // Bottom bar, like Claude's sidebar: settings · search · new. While searching, the field takes the row.
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!searching) RoundIconButton(LineIcons.Settings, "Settings", { close(); act.settings() }, Modifier.padding(end = 8.dp), size = 48.dp)
                Row(
                    Modifier.weight(1f).height(48.dp).clip(CircleShape).background(ClaudeFill)
                        .clickable(enabled = !searching, onClickLabel = "Search your searches") { haptics.tap(); searching = true }
                        .padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (searching) {
                        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                        BasicTextField(
                            value = q, onValueChange = { q = it }, singleLine = true,
                            textStyle = TextStyle(color = cs.onSurface, fontSize = 17.sp), cursorBrush = SolidColor(FocusBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                            modifier = Modifier.weight(1f).focusRequester(focus),
                            decorationBox = { f -> Box { if (q.isEmpty()) Text("Search history", color = cs.onSurfaceVariant, fontSize = 16.sp); f() } },
                        )
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = "Close search") { haptics.tap(); stopSearch() },
                            contentAlignment = Alignment.Center,
                        ) { Icon(LineIcons.Close, "Close search", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                    } else Text("Search", color = cs.onSurfaceVariant, fontSize = 17.sp)
                }
                // Claude's white compose button = start a new search.
                if (!searching) Box(
                    Modifier.padding(start = 8.dp).size(48.dp).clip(CircleShape).background(cs.onSurface)
                        .clickable(onClickLabel = "New search") { haptics.tap(); close(); act.clear() },
                    contentAlignment = Alignment.Center,
                ) { Icon(LineIcons.Plus, "New search", tint = cs.surface, modifier = Modifier.size(22.dp)) }

            }
        }
    }
}

@Composable
private fun DrawerHeader(text: String, trail: (@Composable () -> Unit)? = null) {
    // Claude: "Pinned", "Recents" — 15 sp grey, with air above.
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.weight(1f))
        trail?.invoke()
    }
}

/** A sidebar row: 48dp (56 with a second line), 21dp line icon, 16sp text. */
@Composable
private fun DrawerRow(text: String, onClick: () -> Unit, lead: (@Composable () -> Unit)?, sub: String? = null, history: HistoryItem? = null, trail: (@Composable () -> Unit)? = null) {
    val haptics = rememberHaptics()
    var menu by remember { mutableStateOf(false) }
    Box {
    Row(
        Modifier.fillMaxWidth().height(if (sub != null) 58.dp else 48.dp).clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClickLabel = text, onClick = onClick,
                onLongClick = if (history != null) ({ haptics.longPress(); menu = true }) else null,
            ).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) { lead(); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(text, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
        }
        trail?.invoke()
    }
    if (history != null) Box(Modifier.align(Alignment.TopEnd)) { HistoryMenu(history, menu, { menu = false }, ::deleteHistoryQuietly) }
    }
}

/** Delete a past search from a menu outside the History screen. */
internal fun deleteHistoryQuietly(item: HistoryItem) { Store.takeHistory(item.id)?.let { Store.dropFile(it.second.photoPath) } }

@Composable
private fun DrawerIcon(icon: ImageVector) = Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))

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
            Text("Search with", color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp, bottom = 10.dp))
            val clip = s.clip
            if (clip != null) SourceRow(if (clip is ClipOffer.Image) LineIcons.Photo else LineIcons.Link,
                if (clip is ClipOffer.Image) "Copied image" else "Copied image link", "On your clipboard now", highlight = true) { go(act.clipSearch) }
            StaggerIn(0) { SourceRow(LineIcons.Screenshot, "Screenshot", "Opens your newest screenshots") { go(act.screenshot) } }
            StaggerIn(1) { SourceRow(LineIcons.Video, "Frame from a video", "Pick the exact moment") { go(act.video) } }
            StaggerIn(2) { SourceRow(LineIcons.Link, "Image link", "Paste the address of a picture") { go(ui.askLink) } }
        }
    }
}

@Composable
private fun SourceRow(icon: ImageVector, title: String, sub: String, highlight: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(18.dp))
            .background(if (highlight) cs.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClickLabel = title, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (highlight) cs.primary.copy(alpha = 0.2f) else cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (highlight) cs.primary else cs.onSurface, modifier = Modifier.size(21.dp)) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, color = cs.onSurface, fontSize = 16.sp)
            Text(sub, color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
        Icon(LineIcons.ChevronRight, null, tint = cs.onSurfaceVariant)
    }
}

/**
 * Incognito (concept 2): the round ghost button stretches sideways into "Incognito · not saved" with a
 * springy grow, and shrinks back when tapped again. Nothing else on the screen moves, and no toast.
 */
@Composable
private fun IncognitoPill() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val on = Store.incognito
    val violet = Color(0xFFC9C0FF)
    val width by androidx.compose.animation.core.animateDpAsState(
        if (on) 230.dp else 40.dp, spring(dampingRatio = 0.72f, stiffness = 420f), label = "pillWidth",
    )
    val bg by androidx.compose.animation.animateColorAsState(if (on) Color(0xFF2C2550) else ClaudeFill, tween(260), label = "pillBg")
    val n = Store.incognitoCount
    Box(
        Modifier.padding(end = 8.dp).height(40.dp).width(width).clip(CircleShape).background(bg)
            .clickable(onClickLabel = if (on) "Turn off incognito, searches go to history again" else "Turn on incognito, searches won't be kept in history") { haptics.tick(); Prefs(ctx).incognito = !on },
        contentAlignment = Alignment.CenterEnd,
    ) {
        androidx.compose.animation.AnimatedVisibility(
            on, modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp, end = 40.dp),
            enter = androidx.compose.animation.fadeIn(tween(200, delayMillis = 140)), exit = androidx.compose.animation.fadeOut(tween(120)),
        ) {
            Text(
                // Says what it does: searches made now are not added to History (wording can be changed OTA).
                tx("incognitoPill", "History off · incognito"),
                color = violet, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
            )
        }
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(LineIcons.Incognito, null, tint = if (on) violet else cs.onSurface, modifier = Modifier.size(21.dp))
        }
    }
}

/** Asks once for photo access, so new screenshots can open by themselves. Hidden once allowed or closed. */
@Composable
private fun ScreenshotAccessCard() {
    val ctx = LocalContext.current
    fun granted() = listOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        .any { ctx.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
    var has by remember { mutableStateOf(granted()) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { has = granted() }
    if (has || Tips.seen("shotAccess")) return
    remember { Tips.init(ctx); 0 }
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ClaudeRow).padding(16.dp)) {
        Text("Open screenshots by themselves", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(
            "Take a screenshot, open Trace, and it's ready to circle. Trace only looks at your newest screenshot, on your phone.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ClaudeButton("Not now", { Tips.done("shotAccess") }, Modifier.weight(1f), true, null, false)
            ClaudeButton("Allow", {
                ask.launch(arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
            }, Modifier.weight(1f), true, null, true)
        }
    }
}

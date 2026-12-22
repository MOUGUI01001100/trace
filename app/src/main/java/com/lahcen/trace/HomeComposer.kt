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

val AppStyle.composer: Boolean get() = true

/** Headings (the phone's own serif). */
val ComposerSerif: FontFamily = FontFamily.Serif

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> str(R.string.good_morning)
    in 12..17 -> str(R.string.good_afternoon)
    else -> str(R.string.good_evening)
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
    // The engine's real icon on a small white tile (the same icons as the bottom bar).
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(androidx.compose.ui.graphics.Color.White), contentAlignment = Alignment.Center) {
        SiteDot(UrlParams.host(e.origin) ?: e.title, (size.value * 0.78f).toInt())
    }
}

@Composable
fun HomeComposer(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val scope0 = rememberCoroutineScope()
    // Always starts closed (not restored from last time), and closes when you leave the app, like Claude.
    val drawer = remember { androidx.compose.material3.DrawerState(DrawerValue.Closed) }
    val life = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(life) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) scope0.launch { drawer.snapTo(DrawerValue.Closed) } }
        life.lifecycle.addObserver(obs); onDispose { life.lifecycle.removeObserver(obs) }
    }
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf(false) }
    // What the "+" menu offers, shared by every style. Each one closes the menu first.
    val plusEntries = run {
        val clip = s.clip
        fun go(a: () -> Unit): () -> Unit = { sheet = false; a() }
        listOfNotNull(
            clip?.let { MenuEntry(if (it is ClipOffer.Image) str(R.string.copied_image) else str(R.string.copied_image_link), LineIcons.Photo, onClick = go(act.clipSearch)) },
            MenuEntry(str(R.string.screenshot), LineIcons.Screenshot, onClick = go(act.screenshot)),
            MenuEntry(str(R.string.several_photos), LineIcons.Several, onClick = go(act.batch)),
            MenuEntry(str(R.string.frame_from_a_video), LineIcons.Video, onClick = go(act.video)),
            MenuEntry(str(R.string.image_link), LineIcons.Link, onClick = go(ui.askLink)),
        )
    }
    val active = s.query != null || s.busy

    // Claude's layout: the top bar on a darker frame, the page in a rounded card under it. Like Claude, the side
    // menu slides in OVER the page (the page doesn't move): the page shrinks a little in place, rounds its corners
    // and dims behind it; a tap on the part still showing closes the menu.
    val frame = if (Palette.dark) androidx.compose.ui.graphics.Color(0xFF0B0B0B) else androidx.compose.ui.graphics.Color(0xFFE8E5DE)
    val card = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    androidx.compose.material3.ModalNavigationDrawer(
        drawerState = drawer,
        scrimColor = androidx.compose.ui.graphics.Color.Transparent,
        drawerContent = { ComposerDrawer(s, act, ui) { scope.launch { closeMenu(drawer) } } },
    ) {
      // Claude's push: as the menu opens, the page shrinks a little, rounds all its corners and dims, as if it
      // stepped back behind the menu.
      val d = androidx.compose.ui.platform.LocalDensity.current
      val menuW = with(d) { 360.dp.toPx() }
      val open by remember { androidx.compose.runtime.derivedStateOf { ((drawer.currentOffset + menuW) / menuW).let { if (it.isNaN()) 0f else it.coerceIn(0f, 1f) } } }
      Box(Modifier.fillMaxSize().graphicsLayer {
          val k = 1f - 0.07f * open
          scaleX = k; scaleY = k
          shape = RoundedCornerShape((28f * open).dp); clip = open > 0f
      }) {
        Column(Modifier.fillMaxSize().background(frame).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                // Claude's top bar: round grey menu button, the title beside it, round buttons on the right.
                RoundIconButton(LineIcons.Menu, str(R.string.menu), { scope.launch { openMenu(drawer) } }, Modifier.padding(start = 8.dp))
                Text(
                    str(R.string.trace), color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 14.dp),
                )
                // No ads for 24 h: beside incognito.
                NoAdsButton()
                IncognitoPill()
            }
            Column(Modifier.weight(1f).fillMaxWidth().clip(card).background(cs.surface).navigationBarsPadding().imePadding()) {
              // While the "+" menu is open, a tap anywhere above the bar closes it (not only the × button).
              Box(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.fillMaxSize()) {
                    if (active) ComposerStage(s, act) else ComposerStart(s, act)
                }
                if (sheet) Box(
                    Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { sheet = false } }
                        .semantics { contentDescription = str(R.string.close) },
                )
              }
                // Concept 1 "smooth grow": the bottom stays put while the area grows or shrinks upward;
                // the old content fades out first, the new one fades in once the size has settled.
                val mode = when { active -> 2; Finder.open -> 1; else -> 0 }
                if (mode == 0 && s.query == null) Tip("plus", str(R.string.tap_to_search_a_screenshot_a), Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp))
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
                        unfold = plusEntries, // "+" opens the options inside the bar (Bar unfolds)
                    )
                }
            }
        }
        if (open > 0f) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f * open)))
        if (drawer.targetValue == DrawerValue.Open) Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { scope.launch { closeMenu(drawer) } } }
                .semantics { contentDescription = str(R.string.close) },
        )
      }
    }
    androidx.activity.compose.BackHandler(enabled = drawer.targetValue == DrawerValue.Open) { scope.launch { closeMenu(drawer) } }
    androidx.activity.compose.BackHandler(enabled = sheet) { sheet = false }
}

// Claude's menu timing: quick and decelerating (about a quarter of a second), not a slow even slide.
private val MenuOpen = androidx.compose.animation.core.tween<Float>(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
private val MenuClose = androidx.compose.animation.core.tween<Float>(220, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.1f, 1f))
@Suppress("DEPRECATION")
private suspend fun openMenu(d: androidx.compose.material3.DrawerState) = d.animateTo(DrawerValue.Open, MenuOpen)
@Suppress("DEPRECATION")
private suspend fun closeMenu(d: androidx.compose.material3.DrawerState) = d.animateTo(DrawerValue.Closed, MenuClose)

/** Concept 3: the camera opens inside the bottom bar instead of full screen (features.inlineCamera = false for the old way). */
object Finder {
    var open by mutableStateOf(false)
    fun camera(act: HomeActions) { if (Flags.inlineCamera) open = true else act.camera() }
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
                SideEffect { shooter.value = shoot; busy = b }
            }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = str(R.string.close_camera)) { haptics.tap(); Finder.open = false },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Close, str(R.string.close_camera), tint = cs.onSurface, modifier = Modifier.size(22.dp)) }
            Row(
                Modifier.weight(1f).height(52.dp).clip(CircleShape).background(if (busy) cs.surfaceContainerHighest else cs.onSurface)
                    .clickable(enabled = !busy, onClickLabel = str(R.string.take_photo)) { haptics.success(); shooter.value?.invoke() },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                Icon(LineIcons.Camera, null, tint = cs.surface, modifier = Modifier.size(20.dp))
                Text(tx("takePhoto", str(R.string.take_photo)), color = cs.surface, fontSize = TextSize.Callout, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            }
            Box(
                Modifier.size(52.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = str(R.string.photos)) { haptics.tap(); Finder.open = false; act.gallery() },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Photo, str(R.string.photos), tint = cs.onSurface, modifier = Modifier.size(22.dp)) }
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
        // After an update with new features: what's new, once (in the page, so it scrolls with it at large text).
        WhatsNewCard(Modifier.padding(top = 12.dp))
        if (Store.incognito) {
            // Like Claude's incognito chat: the ghost, "Incognito" and what it means, centred.
            Column(Modifier.fillMaxWidth().padding(top = 36.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(LineIcons.Incognito, null, tint = cs.onSurface, modifier = Modifier.size(30.dp))
                Text(str(R.string.incognito), color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
                Text(str(R.string.incognito_private_desc), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp))
            }
        } else Text(
            tx("composerGreeting", greeting()), color = cs.onSurface, fontFamily = ComposerSerif,
            fontSize = TextSize.Display, lineHeight = 42.sp, modifier = Modifier.padding(start = 4.dp, top = 28.dp).semantics { heading() },
        )
        Spacer(Modifier.height(18.dp))
        HomeNotices(s, act, showClip = false)
        // Your latest photos: one tap searches (no picker, no Done, no edit screen).
        val ctxS = LocalContext.current
        if (s.query == null && remember(Store.incognito) { showLatestStrip(ctxS) }) {
            Text(str(R.string.your_latest_photos), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
            PhotoStrip(act.photoSearch, act.photoEdit, Modifier.padding(bottom = 14.dp))
        }
        val clip = s.clip
        if (clip != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(22.dp)).background(cs.surfaceContainer)
                    .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(22.dp)).padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The picture itself (screenshot or copied image), small; a link icon for links.
                val ctx2 = LocalContext.current
                val thumb by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, clip) {
                    val c = clip as? ClipOffer.Image
                    val loaded = if (c == null) null else withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { ctx2.contentResolver.loadThumbnail(c.uri, android.util.Size(160, 160), null).asImageBitmap() }.getOrNull()
                    }
                    value = loaded
                }
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(ClaudeFill), contentAlignment = Alignment.Center) {
                    val t = thumb
                    if (t != null) androidx.compose.foundation.Image(t, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(if (clip is ClipOffer.Image) LineIcons.Photo else LineIcons.Link, null, tint = cs.onSurface, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        when { clip is ClipOffer.Image && clip.screenshot -> str(R.string.you_took_a_screenshot); clip is ClipOffer.Image -> str(R.string.you_copied_an_image); else -> str(R.string.you_copied_an_image_link) },
                        color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (clip is ClipOffer.Link) clip.url else str(R.string.just_now_tap_search_to_find), color = cs.onSurfaceVariant,
                        fontSize = TextSize.Footnote, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier.height(40.dp).clip(CircleShape).background(cs.onSurface)
                        .clickable(onClickLabel = str(R.string.search_it)) { haptics.success(); act.clipSearch() }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(str(R.string.search), color = cs.surface, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold) }
                IconButton(onClick = { haptics.tap(); act.clipDismiss() }) { Icon(LineIcons.Close, str(R.string.dismiss), tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
            }
        }
        // Concept 6: saved collections as chips, then recent searches as a list (like Claude's sidebar).
        val ctx = LocalContext.current
        val line = Tok.line
        val collections = Store.collections()
        if (collections.isNotEmpty()) {
            Text(str(R.string.saved), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                collections.forEach { c ->
                    Row(
                        Modifier.minimumInteractiveComponentSize().height(36.dp).clip(CircleShape).border(1.dp, line, CircleShape)
                            .clickable(onClickLabel = str(R.string.open_x, c)) { haptics.tap(); act.favorites() }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(LineIcons.Bookmark, null, tint = cs.onSurface, modifier = Modifier.size(15.dp))
                        Text(c, color = cs.onSurface, fontSize = TextSize.Subhead, maxLines = 1, modifier = Modifier.padding(start = 7.dp))
                    }
                }
            }
        }
        val recent = Store.history.take(6)
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(str(R.string.recent), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.weight(1f))
            if (Store.history.size > recent.size) Text(str(R.string.see_all), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { haptics.tap(); act.history() }.padding(4.dp))
        }
        if (recent.isEmpty()) {
            EmptyState(str(R.string.no_searches_yet), str(R.string.choose_a_photo_or_take_one), LineIcons.History, fill = false)
        } else FastLongPress { recent.forEach { item ->
            var menu by remember { mutableStateOf(false) }
            Box {
            Box(Modifier.align(Alignment.TopEnd)) { HistoryMenu(item, menu, { menu = false }, ::deleteHistoryWithUndo) }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClickLabel = str(R.string.search_again), onClick = { haptics.tap(); act.openHistory(item) },
                        onLongClick = { haptics.longPress(); menu = true },
                    ).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryThumb(item, Modifier.size(44.dp), RoundedCornerShape(12.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(itemTitle(item), color = cs.onSurface, fontSize = TextSize.Callout, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(shortTime(ctx, item.time), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, maxLines = 1)
                }
            }
            }
        }
        Spacer(Modifier.height(16.dp))
    } }
}

/** B5: the photo (circle a part, tap a dot), with Crop / Copy text / Whole photo underneath. */
@Composable
private fun ComposerStage(s: HomeState, act: HomeActions) {
    val nav = LocalAppNav.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
        HomeNotices(s, act, showClip = false)
        // The frame is the photo's own shape (no dark side bars), centred.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box {
            PhotoPanel(s, act, shape = RoundedCornerShape(20.dp), minHeight = 360.dp, background = cs.surfaceContainer, fitPhoto = true)
            // Soft shadows at the top and bottom of the photo, so the ✕ and the hint stay readable on bright pictures.
            if (s.photo != null) {
                Box(
                    Modifier.matchParentSize().clip(RoundedCornerShape(20.dp)).drawBehind {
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
                    if (s.highlight != null) tx("circledChip", str(R.string.circled_part_tap_it_to_undo))
                    else tx("circleHint", str(R.string.draw_around_anything_to_search_just)),
                    color = androidx.compose.ui.graphics.Color.White, fontSize = TextSize.Footnote,
                )
            }
        }
        }
        if (s.photo != null && !s.busy) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposerTool(LineIcons.Photo, str(R.string.crop), Modifier.weight(1f)) { haptics.tap(); act.crop() }
            ComposerTool(TraceIcons.Text, str(R.string.copy_text), Modifier.weight(1f)) { haptics.tap(); act.ocr() }
            // Selected (white) while the whole photo is what will be searched; tap it to drop a circled part.
            ComposerTool(LineIcons.Several, str(R.string.whole_photo), Modifier.weight(1f), selected = s.highlight == null) { haptics.tap(); act.clearHighlight() }
        }
        // The no-ads offer (after a full-screen ad): in the free space under the tools, covering nothing.
        if (s.photo != null && !s.busy) {
            androidx.compose.runtime.DisposableEffect(Unit) { RewardSlot.inline = true; onDispose { RewardSlot.inline = false } }
            RewardOffer(Modifier.padding(top = 28.dp), inline = true)
        }
        if (s.photo != null && Batch.photos.isNotEmpty()) PhotoStrip(
            Batch.photos.map { it.preview }, Batch.index, onPick = { nav.batchSelect(it) },
            modifier = Modifier.padding(top = 14.dp), marked = Batch.marks.keys + listOfNotNull(Batch.index.takeIf { s.highlight != null }),
            onRemove = { nav.batchRemove(it) }, onAdd = { nav.batchAdd() },
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ComposerTool(icon: ImageVector, label: String, modifier: Modifier, selected: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    // Claude-style pill: round ends, soft fill, no outline; the chosen one is white like Claude's main button.
    Row(
        modifier.springPress().height(44.dp).clip(CircleShape).background(if (selected) cs.onSurface else Cards.button)
            .clickable(enabled = !selected, onClickLabel = label, onClick = onClick)
            .semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val c = if (selected) cs.surface else cs.onSurface
        Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
        Text(label, color = c, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 8.dp), maxLines = 1)
    }
}

private val DockShape = RoundedCornerShape(31.dp)

@Composable
private fun Modifier.dock(): Modifier {
    val cs = MaterialTheme.colorScheme
    // Same floating card as the results and website bars.
    return this.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 12.dp).fillMaxWidth()
        .shadow(14.dp, DockShape, ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
        .clip(DockShape).background(Cards.bg)
        .border(1.dp, Cards.edge, DockShape)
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
    Row(Modifier.dock().padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            Row(
                Modifier.heightIn(min = 50.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = str(R.string.choose_engines)) { haptics.tick(); picker = true }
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
                                .background(if (on) androidx.compose.ui.graphics.Color.White else cs.surfaceContainerHigh)
                                .then(if (on) Modifier else Modifier.border(1.dp, cs.outline, CircleShape)),
                            contentAlignment = Alignment.Center,
                        ) {
                            // The engine's real icon (left out of this search: faded).
                            Box(Modifier.graphicsLayer { alpha = if (on) 1f else 0.35f }) { SiteDot(UrlParams.host(e.origin) ?: e.title, 18) }
                        }
                    }
                }
                Text(plural(R.plurals.x_engines, engines.size), color = cs.onSurface, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 10.dp))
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
                    val cardBg = Tok.popup
                    val cardLine = Tok.popupLine
                    Column(
                        Modifier.width(220.dp).clip(RoundedCornerShape(28.dp))
                            .background(cardBg).border(1.dp, cardLine, RoundedCornerShape(28.dp)).padding(vertical = 8.dp),
                    ) {
                        all.forEach { e ->
                            val on = e !in off
                            Row(
                                Modifier.fillMaxWidth().height(48.dp)
                                    .clickable(onClickLabel = if (on) str(R.string.leave_out_x, e.title) else str(R.string.use_x, e.title)) {
                                        if (on && engines.size == 1) return@clickable // keep at least one
                                        haptics.tick(); off = if (on) off + e else off - e
                                    }
                                    .padding(start = 20.dp, end = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EngineBadge(e, 20.dp)
                                Text(e.title, color = if (on) cs.onSurface else cs.onSurfaceVariant, fontSize = TextSize.Headline, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                if (on) Icon(LineIcons.Check, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.weight(1f).heightIn(min = 50.dp).clip(CircleShape)
                .background(if (s.ready) cs.onSurface else Cards.button)
                .clickable(enabled = s.ready, onClickLabel = str(R.string.search)) {
                    haptics.success(); SearchSession.engines = engines.takeIf { off.isNotEmpty() }; act.search()
                },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            val c = if (s.ready) cs.surface else cs.onSurfaceVariant
            if (s.busy) Text(str(R.string.getting_ready), color = c, fontSize = TextSize.Callout, fontWeight = FontWeight.SemiBold, maxLines = 1)
            else {
                Icon(LineIcons.Search, null, tint = c, modifier = Modifier.size(20.dp))
                Text(if (s.highlight != null) tx("searchPart", str(R.string.search_circled_part)) else str(R.string.search_whole_photo), color = c, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp), maxLines = 1)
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
                            DrawerRow(itemTitle(item), { haptics.tap(); close(); act.openHistory(item) }, lead = { HistoryThumb(item, Modifier.size(28.dp), RoundedCornerShape(8.dp)) }, history = item,
                                current = currentId == item.id)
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
                            DrawerRow(fav.title, { haptics.tap(); close(); openFavorite(ctx, fav, nav) }, lead = { DrawerIcon(LineIcons.Bookmark) })
                        }
                    }
                    if (recents.isNotEmpty()) item { DrawerHeader(str(R.string.searches)) }
                    items(recents.take(50), key = { it.id }) { item ->
                        DrawerRow(itemTitle(item), { haptics.tap(); stopSearch(); close(); act.openHistory(item) }, lead = { HistoryThumb(item, Modifier.size(32.dp), RoundedCornerShape(9.dp)) }, history = item)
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
private fun DrawerHeader(text: String, trail: (@Composable () -> Unit)? = null) {
    // Claude: "Pinned", "Recents" — 15 sp grey, with air above.
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.Body, modifier = Modifier.weight(1f))
        trail?.invoke()
    }
}

/** A sidebar row: 48dp (56 with a second line), 21dp line icon, 16sp text. */
@Composable
private fun DrawerRow(text: String, onClick: () -> Unit, lead: (@Composable () -> Unit)?, sub: String? = null, history: HistoryItem? = null, trail: (@Composable () -> Unit)? = null, current: Boolean = false) {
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
private fun DrawerIcon(icon: ImageVector) = Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))

/** "2:14 PM" today, "Dec 17" before. (DateUtils needs a real Context here: null crashes.) */
private fun shortTime(ctx: android.content.Context, t: Long): String =
    if (DateUtils.isToday(t)) DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_TIME)
    else DateUtils.formatDateTime(ctx, t, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH)

/**
 * Incognito (concept 2): the round ghost button stretches sideways into "Incognito · not saved" with a
 * springy grow, and shrinks back when tapped again. Nothing else on the screen moves, and no toast.
 */
@Composable
private fun IncognitoPill() {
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
private fun ScreenshotAccessCard() {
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

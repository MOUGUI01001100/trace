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

internal fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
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
    // "Choose a photo" opens one sheet with your latest photos and every other way in (no "+" on home any more).
    var choose by remember { mutableStateOf(false) }
    if (NewPhoto.asked) { NewPhoto.asked = false; choose = true }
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
                if (mode == 0 && s.query == null) Tip("chooseMore", str(R.string.tap_to_search_a_screenshot_a), Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp))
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
                        onCamera = { haptics.tap(); Finder.camera(act) }, onPhotos = { haptics.tap(); Tips.done("plus"); choose = true },
                        onMore = null,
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
    if (choose) {
        fun go(a: () -> Unit): () -> Unit = { choose = false; a() }
        NewSearchSheet(
            onDismiss = { choose = false },
            onPhoto = { uri -> choose = false; act.photoSearch(uri) },
            onEditPhoto = { uri -> choose = false; act.photoEdit(uri) },
            onCamera = null,
            onGallery = go(act.gallery),
            onVideo = go(act.video),
            onLink = go(ui.askLink),
            onSeveral = go(act.batch),
            title = null,
        )
    }
}

// Claude's menu timing: quick and decelerating (about a quarter of a second), not a slow even slide.
internal val MenuOpen = androidx.compose.animation.core.tween<Float>(280, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f))
internal val MenuClose = androidx.compose.animation.core.tween<Float>(220, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.1f, 1f))
@Suppress("DEPRECATION")
internal suspend fun openMenu(d: androidx.compose.material3.DrawerState) = d.animateTo(DrawerValue.Open, MenuOpen)
@Suppress("DEPRECATION")
internal suspend fun closeMenu(d: androidx.compose.material3.DrawerState) = d.animateTo(DrawerValue.Closed, MenuClose)

/** Concept 3: the camera opens inside the bottom bar instead of full screen (features.inlineCamera = false for the old way). */
object Finder {
    var open by mutableStateOf(false)
    fun camera(act: HomeActions) { if (Flags.inlineCamera) open = true else act.camera() }
}

@Composable
internal fun ComposerViewfinder(act: HomeActions) {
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
internal fun ComposerStart(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    // animateContentSize: a card appearing or leaving moves the rest smoothly instead of making it jump.
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).animateContentSize(spring(dampingRatio = 0.9f, stiffness = 420f)).padding(horizontal = 16.dp)) {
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
        // The greeting first, then at most ONE card under it (what's new › update › copied image › photo access),
        // each sliding in and out, so a new person doesn't meet five things at once.
        val ctxN = LocalContext.current
        val rcN = Remote.config
        val updateUp = rcN.updateUrl != null && rcN.latestBuild > remember { installedBuild(ctxN) }
        WhatsNewCard(Modifier.padding(bottom = 12.dp))
        HomeNotices(s, act, showClip = false, modifier = Modifier.padding(bottom = 6.dp))
        // Photo access is asked for after the first search (when it means something), not before anything.
        androidx.compose.animation.AnimatedVisibility(
            Store.history.isNotEmpty() && s.clip == null && !updateUp && FirstUse.cardUp == null,
            enter = androidx.compose.animation.fadeIn(tween(240)) + androidx.compose.animation.expandVertically(spring(dampingRatio = 0.9f, stiffness = 420f)),
            exit = androidx.compose.animation.fadeOut(tween(160)) + androidx.compose.animation.shrinkVertically(tween(220)),
        ) { Column { ScreenshotAccessCard() } }
        // Your latest photos: one tap searches (no picker, no Done, no edit screen).
        // Home stays short: the greeting, one smart spot (a screenshot you just took or an image you copied) and Recent.
        // Your latest photos and every other way in are under Choose a photo.
        val clip = s.clip
        // The smart spot's quiet fallback: with no screenshot or copied image to offer, a small row of your latest
        // photos (tap = search), so home is never just empty space.
        val ctxS = LocalContext.current
        if (clip == null && s.query == null && remember(Store.incognito) { showLatestStrip(ctxS) }) {
            Text(str(R.string.your_latest_photos), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
            PhotoStrip(act.photoSearch, act.photoEdit, Modifier.padding(bottom = 6.dp), width = 64.dp, height = 84.dp)
        }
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
                Modifier.fillMaxWidth().heightIn(min = Ui.BarHeight).clip(RoundedCornerShape(14.dp))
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
internal fun ComposerStage(s: HomeState, act: HomeActions) {
    val nav = LocalAppNav.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    // No notices here: with a photo on screen, the photo and Search come first (the update pill stays on home).
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
        // Landscape: the photo on the left, the tools on the right (instead of the photo filling the height and
        // pushing the tools off screen).
        val land = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
        if (land) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1.4f)) {
        // The frame is the photo's own shape (no dark side bars), centred.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box {
            PhotoPanel(s, act, shape = RoundedCornerShape(20.dp), minHeight = if (land) 240.dp else 360.dp, background = cs.surfaceContainer, fitPhoto = true)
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
            // The hint shows for a few seconds, then fades so it doesn't sit on the photo (the circled-part chip stays).
            var hint by remember(s.photo) { mutableStateOf(true) }
            LaunchedEffect(s.photo) { kotlinx.coroutines.delay(4500); hint = false }
            val hintA by androidx.compose.animation.core.animateFloatAsState(if (hint || s.highlight != null) 1f else 0f, tween(400), label = "hint")
            if (s.photo != null && !s.busy && hintA > 0.01f) Row(
                Modifier.align(Alignment.BottomStart).padding(12.dp).graphicsLayer { alpha = hintA }.height(32.dp).clip(CircleShape)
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
            }
            Column(Modifier.weight(1f)) {
        if (s.photo != null && !s.busy) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposerTool(LineIcons.Photo, str(R.string.crop), Modifier.fillMaxWidth()) { haptics.tap(); act.crop() }
            ComposerTool(TraceIcons.Text, str(R.string.copy_text), Modifier.fillMaxWidth()) { haptics.tap(); act.ocr() }
            // Selected (white) while the whole photo is what will be searched; tap it to drop a circled part.
            ComposerTool(LineIcons.Several, str(R.string.whole_photo), Modifier.fillMaxWidth(), selected = s.highlight == null) { haptics.tap(); act.clearHighlight() }
        }

            }
        } else {
        // The frame is the photo's own shape (no dark side bars), centred.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box {
            PhotoPanel(s, act, shape = RoundedCornerShape(20.dp), minHeight = if (land) 240.dp else 360.dp, background = cs.surfaceContainer, fitPhoto = true)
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
            // The hint shows for a few seconds, then fades so it doesn't sit on the photo (the circled-part chip stays).
            var hint by remember(s.photo) { mutableStateOf(true) }
            LaunchedEffect(s.photo) { kotlinx.coroutines.delay(4500); hint = false }
            val hintA by androidx.compose.animation.core.animateFloatAsState(if (hint || s.highlight != null) 1f else 0f, tween(400), label = "hint")
            if (s.photo != null && !s.busy && hintA > 0.01f) Row(
                Modifier.align(Alignment.BottomStart).padding(12.dp).graphicsLayer { alpha = hintA }.height(32.dp).clip(CircleShape)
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

        }
        // Your latest photos in the free space under the tools: tap one to switch to it (no going back home).
        val ctxL = LocalContext.current
        if (!land && s.photo != null && !s.busy && Batch.photos.isEmpty() && remember(Store.incognito) { showLatestStrip(ctxL) }) {
            Text(str(R.string.your_latest_photos), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp))
            PhotoStrip(act.photoEdit, act.photoEdit, width = 56.dp, height = 74.dp)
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

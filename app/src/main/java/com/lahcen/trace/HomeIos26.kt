@file:OptIn(ExperimentalMaterial3Api::class)

package com.lahcen.trace

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateContentSize
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// iOS 26 · Liquid Glass — styles 35–40 (I1–I6).

private val IosBlue: Color get() = Accent
private val SheetBg: Color get() = if (Palette.dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
private val GroupBg: Color get() = if (Palette.dark) Color(0xFF2C2C2E) else Color.White

/** The content that floating glass blurs (set by each iOS 26 home). */
private val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
/** True inside [Floating]: glass there really blurs what scrolls behind it. */
private val LocalGlassBlur = staticCompositionLocalOf { false }

/** Mark the content that floating glass blurs. */
@Composable
private fun Modifier.glassSource(): Modifier {
    val st = LocalHazeState.current
    return if (st != null) this.haze(st) else this
}

/** Glass placed in here (tab bars, toolbars, top bars) blurs the content behind it for real. */
@Composable
private fun Floating(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlassBlur provides true, content = content)
}

/**
 * Liquid Glass. Floating glass: a real blur of what is behind (Haze, RenderEffect), a light tint,
 * a bright hairline edge and a soft shadow. Glass inside the content itself is translucent instead.
 */
@Composable
fun Modifier.liquidGlass(shape: Shape, tinted: Boolean = false, shadow: Boolean = true): Modifier {
    val dark = Palette.dark
    val st = LocalHazeState.current
    val blur = LocalGlassBlur.current && st != null
    val fill = when {
        tinted -> Accent.copy(alpha = if (blur) 0.62f else 0.78f)
        dark -> Color.White.copy(alpha = if (blur) 0.16f else 0.14f)
        else -> Color.White.copy(alpha = if (blur) 0.55f else 0.78f)
    }
    val edge = if (tinted) Color.White.copy(alpha = 0.35f) else if (dark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.06f)
    var m = if (shadow) this.shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.4f)) else this
    m = m.clip(shape)
    m = if (blur && st != null) {
        val base = Bg
        m.hazeChild(st) {
            backgroundColor = base
            tints = listOf(HazeTint(fill))
            blurRadius = 34.dp
            noiseFactor = 0.05f
        }
    } else m.background(fill)
    // Specular edge: brighter on top, fading down, like light catching real glass.
    // iOS 27: brighter highlight on top, a darker edge underneath for depth.
    val rim = if (dark && !tinted) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.55f)))
    else Brush.verticalGradient(listOf(edge, edge))
    return m.border(1.dp, rim, shape)
}

/** A round glass icon button. */
@Composable
fun GlassCircle(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = 44.dp, tinted: Boolean = false) {
    val haptics = rememberHaptics()
    Box(
        Modifier.size(size).liquidGlass(CircleShape, tinted).clickable(onClickLabel = label) { haptics.tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (tinted) Color.White else Ink, modifier = Modifier.size(size * 0.46f)) }
}

/** A glass capsule button with an icon and text. */
@Composable
fun GlassCapsule(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, tinted: Boolean = false, height: Dp = 54.dp, enabled: Boolean = true) {
    val haptics = rememberHaptics()
    Row(
        modifier.heightIn(min = height).liquidGlass(CircleShape, tinted && enabled)
            .clickable(enabled = enabled, onClickLabel = text) { haptics.tap(); onClick() }.padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (tinted && enabled) Color.White else if (enabled) Ink else Muted
        if (icon != null) { Icon(icon, null, tint = c, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, color = c, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = HeadFont)
    }
}

@Composable
private fun LargeTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, modifier = modifier.semantics { heading() })
}

/** Every iOS 26 home: its own layout, or the full-screen circle-and-search view once something is picked. */
@Composable
private fun IosHome(s: HomeState, act: HomeActions, content: @Composable BoxScope.() -> Unit) {
    val haze = remember { HazeState() }
    CompositionLocalProvider(LocalHazeState provides haze) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            if (s.query != null || s.busy) IosStage(s, act) else content()
        }
    }
}

/** I3 look: the photo fills the screen; Crop / Copy text in one glass pill; one tinted Search button. */
@Composable
private fun IosStage(s: HomeState, act: HomeActions) {
    Box(Modifier.fillMaxSize()) {
        PhotoPanel(s, act, Modifier.fillMaxSize().glassSource().background(Color.Black).statusBarsPadding(), shape = RoundedCornerShape(0.dp), minHeight = 300.dp, background = Color.Black)
        Floating {
        if (s.photo != null && !s.busy) {
            Row(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(10.dp).liquidGlass(CircleShape).padding(horizontal = 4.dp)) {
                IosBarIcon(TraceIcons.Crop, "Crop", act.crop)
                IosBarIcon(TraceIcons.Text, "Copy text", act.ocr)
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.photo != null && !s.busy) {
                Text(
                    if (s.highlight != null) "Circle again to change your selection" else Remote.config.text("circleHint", "Circle anything to search it"),
                    color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, modifier = Modifier.padding(bottom = 14.dp),
                )
            }
            GlassCapsule(searchLabel(s), Icons.Default.Search, act.search, Modifier.fillMaxWidth(), tinted = true, height = 58.dp, enabled = s.ready)
        }
        }
    }
}

@Composable
private fun IosBarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = label) { haptics.tap(); onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = Ink, modifier = Modifier.size(20.dp))
    }
}

/** A grouped row as in iOS Settings: coloured rounded icon, title, detail, chevron. */
@Composable
private fun IosRow(icon: ImageVector, iconBg: Color, title: String, detail: String, onClick: () -> Unit, divider: Boolean) {
    val haptics = rememberHaptics()
    Box(Modifier.fillMaxWidth().clickable(onClickLabel = title) { haptics.tap(); onClick() }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(iconBg), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = 17.sp)
                Text(detail, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted.copy(alpha = 0.6f))
        }
        if (divider) Box(Modifier.align(Alignment.BottomEnd).padding(start = 62.dp).fillMaxWidth().height(0.5.dp).background(Line))
    }
}

/** The search sources as two grouped lists. */
@Composable
private fun IosSourceGroups(act: HomeActions, ui: HomeUi, onPicked: () -> Unit = {}) {
    val go = { f: () -> Unit -> { onPicked(); f() } }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(GroupBg)) {
        IosRow(TraceIcons.Camera, Color(0xFFFF9F0A), "Camera", "Point at anything", go(act.camera), true)
        IosRow(TraceIcons.Gallery, Color(0xFF0A84FF), "Photos", "Pick one, then circle it", go(act.gallery), true)
        IosRow(TraceIcons.Screenshot, Color(0xFFBF5AF2), "Latest Screenshot", "Opens ready to crop", go(act.screenshot), true)
        IosRow(TraceIcons.Video, Color(0xFFFF375F), "Video Frame", "Scrub to a moment", go(act.video), true)
        IosRow(TraceIcons.Batch, Color(0xFF64D2FF), "Several Photos", "Up to 10 at once", go(act.batch), false)
    }
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(GroupBg)) {
        IosRow(TraceIcons.Link, Color(0xFF30D158), "Paste Link", "Search an image from the web", go(ui.askLink), false)
    }
}

/** "New Search" sheet (I4), opened from the + / search buttons. */
@Composable
private fun IosSheet(onDismiss: () -> Unit, act: HomeActions, ui: HomeUi) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetBg,
        shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 28.dp).navigationBarsPadding()) {
            Text("New Search", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 18.dp))
            IosSourceGroups(act, ui, onDismiss)
        }
    }
}

/**
 * Floating glass tab bar (iOS 26). Scrolling down shrinks it to just the current tab, and the
 * accessory (last search) slides in beside it; scrolling up expands it again with the accessory above.
 */
@Composable
private fun BoxScope.IosTabBar(
    active: Int, act: HomeActions, first: Pair<ImageVector, String>, onNew: () -> Unit,
    minimized: Boolean = false, accessory: (@Composable (Modifier) -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    Floating {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = accessory != null && !minimized,
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(expandFrom = Alignment.Bottom),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) { accessory?.invoke(Modifier.fillMaxWidth()) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val tabs = listOf(first, TraceIcons.History to "History", TraceIcons.Bookmark to "Saved")
                Row(
                    Modifier.then(if (minimized) Modifier.width(62.dp) else Modifier.weight(1f)).animateContentSize(
                        androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f),
                    ).height(62.dp).liquidGlass(CircleShape).padding(4.dp),
                ) {
                    tabs.forEachIndexed { i, (icon, label) ->
                        if (!minimized || i == active) {
                        val on = i == active
                        Column(
                            Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(if (on && !minimized) Ink.copy(alpha = 0.18f) else Color.Transparent)
                                .clickable(onClickLabel = label) { haptics.tap(); when (i) { 1 -> act.history(); 2 -> act.favorites() } },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(icon, null, tint = if (on) IosBlue else Ink, modifier = Modifier.size(22.dp))
                            if (!minimized) Text(label, color = if (on) IosBlue else Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        }
                    }
                }
                if (minimized && accessory != null) accessory(Modifier.weight(1f))
                else if (minimized) Spacer(Modifier.weight(1f))
                GlassCircle(TraceIcons.Lens, "Search", onNew, 62.dp)
            }
        }
    }
}

/** The tab bar accessory: your last search, like Music's mini player. */
@Composable
private fun LastSearchAccessory(item: HistoryItem, act: HomeActions, modifier: Modifier) {
    val haptics = rememberHaptics()
    Row(
        modifier.height(54.dp).liquidGlass(CircleShape).clickable(onClickLabel = "Open last search") { haptics.tap(); act.openHistory(item) }
            .padding(start = 7.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HistoryThumb(item, Modifier.size(40.dp), CircleShape)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(itemTitle(item), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Last search · ${timeAgo(item.time)}", color = Muted, fontSize = 12.sp, maxLines = 1)
        }
        Icon(TraceIcons.Lens, null, tint = Ink, modifier = Modifier.size(18.dp))
    }
}

/**
 * G1 · Glass home, content first: a full-bleed colour scene runs under the status bar, your recent
 * photos fill a grid that scrolls under the glass; glass is only on the top button, tab bar and search.
 * The big title collapses into a small centred one with a soft fade at the top edge.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeIosTabs(s: HomeState, act: HomeActions, ui: HomeUi) {
    var searchOpen by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<HistoryItem?>(null) }
    val haptics = rememberHaptics()
    val scroll = rememberScrollState()
    var minimized by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(scroll) {
        var last = 0
        androidx.compose.runtime.snapshotFlow { scroll.value }.collect { v ->
            if (v > last + 6 && v > 240) minimized = true else if (v < last - 6 || v < 120) minimized = false
            last = v
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val heroPx = with(density) { 300.dp.toPx() }
    val collapse = (scroll.value / heroPx).coerceIn(0f, 1f)
    val blur by androidx.compose.animation.core.animateDpAsState(if (menuFor != null) 18.dp else 0.dp, label = "menuBlur")
    IosHome(s, act) {
        Box(Modifier.fillMaxSize().blur(blur)) {
            Column(Modifier.fillMaxSize().glassSource().verticalScroll(scroll)) {
                // Full-bleed hero: colour scene under the status bar, title and one prominent button.
                Box(Modifier.fillMaxWidth().height(420.dp)) {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0B2A6F), Color(0xFF3B1F8F), Color(0xFF8E1F5C)))))
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val a = androidx.compose.ui.geometry.Offset(size.width * 0.9f, size.height * 0.25f)
                        val b = androidx.compose.ui.geometry.Offset(size.width * 0.1f, size.height * 0.85f)
                        drawCircle(Brush.radialGradient(listOf(Color(0xCC0A84FF), Color.Transparent), center = a, radius = size.width * 0.6f), size.width * 0.6f, a)
                        drawCircle(Brush.radialGradient(listOf(Color(0xAAFF375F), Color.Transparent), center = b, radius = size.width * 0.55f), size.width * 0.55f, b)
                    }
                    // Melt into the page below.
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Bg))))
                    Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 20.dp, bottom = 26.dp).graphicsLayer { alpha = (1f - collapse * 1.6f).coerceIn(0f, 1f) }) {
                        Text(Remote.config.text("homeTitle", "Trace"), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont,
                            modifier = Modifier.semantics { heading() })
                        Text("Where is this picture from?", color = Color.White.copy(alpha = 0.85f), fontSize = 19.sp, fontFamily = HeadFont,
                            modifier = Modifier.padding(top = 2.dp, bottom = 18.dp))
                        val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Row(
                            Modifier.pressSpring(press).height(54.dp).clip(CircleShape).background(Color.White)
                                .clickable(interactionSource = press, indication = null, onClickLabel = "Choose Photo") { haptics.success(); act.gallery() }
                                .padding(horizontal = 26.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(TraceIcons.Gallery, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Choose Photo", color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HomeNotices(s, act)
                    val recent = Store.history.take(20)
                    if (recent.isEmpty()) PxTip("Your searches will fill this page. Tip: share any picture to Trace from another app to search it right away.")
                    else {
                        IosHeader("Recent", act.history)
                        recent.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { item ->
                                    Column(
                                        Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).combinedClickable(
                                            onClickLabel = "Search again", onLongClickLabel = "More options",
                                            onLongClick = { haptics.longPress(); menuFor = item },
                                        ) { haptics.tap(); act.openHistory(item) },
                                    ) {
                                        HistoryThumb(item, Modifier.fillMaxWidth().aspectRatio(0.8f), RoundedCornerShape(24.dp))
                                        Text(itemTitle(item), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                                        Text(timeAgo(item.time), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    val collections = Store.favorites.groupBy { it.collection }.entries.take(6)
                    if (collections.isNotEmpty()) {
                        IosHeader("Collections", act.favorites)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            collections.forEach { (name, favs) ->
                                Column(
                                    Modifier.width(112.dp).clip(RoundedCornerShape(22.dp)).background(GroupBg)
                                        .clickable(onClickLabel = name) { haptics.tap(); act.favorites() }.padding(10.dp),
                                ) {
                                    // Concentric corners: 22 outer − 10 padding = 12 inner.
                                    FavoriteThumb(favs.first(), Modifier.fillMaxWidth().height(76.dp), RoundedCornerShape(12.dp))
                                    Text(name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                                    Text(if (favs.size == 1) "1 item" else "${favs.size} items", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(170.dp))
                }
            }
            // Scroll edge: content fades out under the top bar once the hero has scrolled away.
            Box(
                Modifier.fillMaxWidth().height(130.dp).graphicsLayer { alpha = collapse }
                    .background(Brush.verticalGradient(0f to Bg, 0.55f to Bg.copy(alpha = 0.85f), 1f to Bg.copy(alpha = 0f))),
            )
            Floating {
                Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        Remote.config.text("homeTitle", "Trace"), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Center).graphicsLayer { alpha = ((collapse - 0.6f) * 2.5f).coerceIn(0f, 1f) },
                    )
                    Box(Modifier.align(Alignment.CenterEnd)) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
                }
            }
            val last = Store.history.firstOrNull()
            if (!searchOpen) IosTabBar(
                0, act, Pair(Icons.Default.Home, "Home"), { searchOpen = true }, minimized = minimized,
                accessory = if (last != null) { m -> LastSearchAccessory(last, act, m) } else null,
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = searchOpen,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 400f), initialScale = 0.94f),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(160), targetScale = 0.96f),
        ) { GlassSearchTab(s, act, ui) { searchOpen = false } }
        menuFor?.let { item -> GlassMenu(item, act, onDismiss = { menuFor = null }) }
    }
}

@Composable
private fun IosHeader(title: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(Modifier.padding(start = 4.dp, top = 10.dp).clip(CircleShape).clickable(onClickLabel = "See all $title") { haptics.tap(); onClick() },
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
}

/** G2 · Search tab: clipboard suggestion, colour tiles for every source, search field at the bottom. */
@Composable
private fun GlassSearchTab(s: HomeState, act: HomeActions, ui: HomeUi, onClose: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onClose)
    val haptics = rememberHaptics()
    val go = { f: () -> Unit -> { onClose(); f() } }
    // Its own blur source, so the home behind it doesn't interfere.
    CompositionLocalProvider(LocalHazeState provides remember { HazeState() }) {
    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LargeTitle("Search", Modifier.padding(start = 4.dp, bottom = 6.dp))
            if (s.clip != null) {
                IosCaption("FROM YOUR CLIPBOARD")
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(GroupBg).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF30D158)), contentAlignment = Alignment.Center) {
                        Icon(TraceIcons.Link, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Copied image", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Ready to search", color = Muted, fontSize = 13.sp)
                    }
                    GlassCapsule("Search", null, go(act.clipSearch), tinted = true, height = 36.dp)
                }
                Spacer(Modifier.height(10.dp))
            }
            IosCaption("START WITH")
            val tiles = listOf(
                Triple(TraceIcons.Gallery, Color(0xFF0A84FF), Source(TraceIcons.Gallery, "Photos", "Choose a picture", act.gallery)),
                Triple(TraceIcons.Camera, Color(0xFFFF9F0A), Source(TraceIcons.Camera, "Camera", "Point at anything", act.camera)),
                Triple(TraceIcons.Screenshot, Color(0xFFBF5AF2), Source(TraceIcons.Screenshot, "Screenshot", "Your latest one", act.screenshot)),
                Triple(TraceIcons.Video, Color(0xFFFF375F), Source(TraceIcons.Video, "Video Frame", "Pick a moment", act.video)),
                Triple(TraceIcons.Batch, Color(0xFF64D2FF), Source(TraceIcons.Batch, "Several Photos", "Up to 10 at once", act.batch)),
                Triple(TraceIcons.Link, Color(0xFF30D158), Source(TraceIcons.Link, "Image Link", "Paste a URL", ui.askLink)),
            )
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (icon, color, src) ->
                        Column(
                            Modifier.weight(1f).height(108.dp).clip(RoundedCornerShape(24.dp)).background(GroupBg)
                                .clickable(onClickLabel = src.title) { haptics.tap(); onClose(); src.onClick() }.padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(color), contentAlignment = Alignment.Center) {
                                Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                            Column {
                                Text(src.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(src.subtitle, color = Muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            IosCaption("TIP")
            Text("Share any picture to Trace from Photos, your browser or WhatsApp to search it instantly.",
                color = Muted, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 4.dp))
        }
        Floating {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).height(54.dp).liquidGlass(CircleShape).clickable(onClickLabel = "Paste an image link") { haptics.tap(); onClose(); ui.askLink() }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Paste an image link", color = Muted, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Icon(TraceIcons.Lens, null, tint = Ink, modifier = Modifier.size(20.dp))
                }
                GlassCircle(Icons.Default.Close, "Close search", onClose, 54.dp)
            }
        }
    }
    }
}

@Composable
private fun IosCaption(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
}

/** G3 · Long-press menu: big preview of the search, then Search Again / Share / Delete. */
@Composable
private fun GlassMenu(item: HistoryItem, act: HomeActions, onDismiss: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val haptics = rememberHaptics()
    var shown by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { shown = true }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f))
            .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { onDismiss() },
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = shown, modifier = Modifier.align(Alignment.Center),
            enter = androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f), initialScale = 0.85f) +
                androidx.compose.animation.fadeIn(),
        ) {
            Column(Modifier.padding(horizontal = 40.dp)) {
                Column(Modifier.fillMaxWidth().shadow(24.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(SheetBg)) {
                    HistoryThumb(item, Modifier.fillMaxWidth().height(300.dp), RoundedCornerShape(0.dp))
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(itemTitle(item), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("Searched ${timeAgo(item.time)}", color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.width(250.dp).clip(RoundedCornerShape(22.dp)).background(if (Palette.dark) Color(0xF2323236) else Color(0xF2F2F2F7))) {
                    MenuRow("Search Again", TraceIcons.Lens, Ink) { onDismiss(); act.openHistory(item) }
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(Line))
                    MenuRow("Share", TraceIcons.Link, Ink) { onDismiss(); shareHistory(ctx, item) }
                    Box(Modifier.fillMaxWidth().height(6.dp).background(Color.Black.copy(alpha = 0.18f)))
                    MenuRow("Delete", Icons.Default.Close, Color(0xFFFF453A)) { haptics.tap(); onDismiss(); Store.removeHistory(item.id) }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(title: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(46.dp).clickable(onClickLabel = title, onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = color, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Icon(icon, null, tint = color, modifier = Modifier.size(19.dp))
    }
}

// ───────────── Glass · iOS 27 homes (styles 11–16) ─────────────

/** A layered glass app-style icon: colour base, a soft glass disc, a shine on top, the symbol. */
@Composable
private fun LayeredIcon(icon: ImageVector, c1: Color, c2: Color, size: Dp = 58.dp) {
    Box(
        Modifier.size(size).shadow(8.dp, RoundedCornerShape(size * 0.27f)).clip(RoundedCornerShape(size * 0.27f))
            .background(Brush.linearGradient(listOf(c1, c2))),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size * 0.62f).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)).border(0.5.dp, Color.White.copy(alpha = 0.45f), CircleShape))
        Box(Modifier.align(Alignment.TopCenter).padding(top = size * 0.08f).fillMaxWidth(0.76f).height(size * 0.4f).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent))))
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.42f))
    }
}

private class GSource(val icon: ImageVector, val c1: Color, val c2: Color, val label: String, val onClick: () -> Unit)

private fun gSources(act: HomeActions, ui: HomeUi) = listOf(
    GSource(TraceIcons.Gallery, Color(0xFF4FA3FF), Color(0xFF0A6CF0), "Photos", act.gallery),
    GSource(TraceIcons.Camera, Color(0xFFFFB340), Color(0xFFF2780C), "Camera", act.camera),
    GSource(TraceIcons.Screenshot, Color(0xFFC77DFF), Color(0xFF8E3BE0), "Screenshot", act.screenshot),
    GSource(TraceIcons.Link, Color(0xFF4BE08A), Color(0xFF16A34A), "Link", ui.askLink),
)

@Composable
private fun IconShelf(act: HomeActions, ui: HomeUi, size: Dp = 58.dp, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        gSources(act, ui).forEach { g ->
            Column(
                Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = g.label) { haptics.tap(); g.onClick() }.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LayeredIcon(g.icon, g.c1, g.c2, size)
                Text(g.label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** iOS 27: a uniform frosted bar appears at the top once content scrolls under it. */
@Composable
private fun UniformTopBar(title: String, visible: Float = 1f, left: @Composable () -> Unit = {}, right: @Composable () -> Unit) {
    Floating {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = visible }.liquidGlass(RoundedCornerShape(0.dp), shadow = false))
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Box(Modifier.align(Alignment.CenterStart)) { left() }
                Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center).graphicsLayer { alpha = visible })
                Box(Modifier.align(Alignment.CenterEnd)) { right() }
            }
        }
    }
}

/** Shared frame for the Glass 27 homes: search tab, long-press menu and the stage. */
@Composable
private fun G27Home(s: HomeState, act: HomeActions, ui: HomeUi, content: @Composable BoxScope.(openSearch: () -> Unit) -> Unit) {
    var searchOpen by remember { mutableStateOf(false) }
    IosHome(s, act) {
        content { searchOpen = true }
        androidx.compose.animation.AnimatedVisibility(
            visible = searchOpen,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 400f), initialScale = 0.94f),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(160), targetScale = 0.96f),
        ) { GlassSearchTab(s, act, ui) { searchOpen = false } }
    }
}

/** H1 · Photo wall: your searches fill the screen; one floating glass card asks "Where is it from?". */
@Composable
fun HomeGWall(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    G27Home(s, act, ui) { openSearch ->
        val pics = Store.history.filter { it.photoPath != null }
        val scroll = rememberScrollState()
        if (pics.isEmpty()) {
            Box(Modifier.fillMaxSize().glassSource().background(Brush.linearGradient(listOf(Color(0xFF0B2A6F), Color(0xFF3B1F8F), Color(0xFF8E1F5C)))))
        } else {
            // Three staggered columns, repeated so the wall is always full.
            val wall = List(36) { pics[it % pics.size] }
            Row(Modifier.fillMaxSize().glassSource().verticalScroll(scroll).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 3).forEach { col ->
                    Column(Modifier.weight(1f).padding(top = if (col == 1) 0.dp else 40.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        wall.filterIndexed { i, _ -> i % 3 == col }.forEachIndexed { i, item ->
                            HistoryThumb(item, Modifier.fillMaxWidth().height(listOf(188.dp, 150.dp, 212.dp)[(i + col) % 3])
                                .clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(10.dp))
                        }
                    }
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.78f)), radius = 1400f)))
        }
        UniformTopBar(Remote.config.text("homeTitle", "Trace")) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
        Floating {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 28.dp).fillMaxWidth().liquidGlass(RoundedCornerShape(38.dp)).padding(start = 22.dp, end = 22.dp, top = 26.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LayeredIcon(TraceIcons.Lens, Color(0xFF3B82F6), Color(0xFF7C3AED), 64.dp)
                Text("Where is it from?", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, modifier = Modifier.padding(top = 14.dp))
                Text("Pick a photo, circle anything, and Trace searches Google Lens, Bing and Yandex.", color = Muted, fontSize = 15.sp, lineHeight = 21.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
                WhiteButton("Choose Photo", TraceIcons.Gallery, act.gallery, Modifier.fillMaxWidth())
                Text("More ways to search", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp).clip(CircleShape).clickable { haptics.tap(); openSearch() }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        }
        IosTabBar(0, act, Pair(Icons.Default.Home, "Home"), openSearch)
    }
}

/** The one prominent action: a solid white pill that springs when pressed. */
@Composable
private fun WhiteButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 54.dp) {
    val haptics = rememberHaptics()
    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier.pressSpring(press).height(height).clip(CircleShape).background(Color.White)
            .clickable(interactionSource = press, indication = null, onClickLabel = text) { haptics.success(); onClick() }.padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.Black, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun dateLine(): String = java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.getDefault()).format(java.util.Date()).uppercase()

/** H2 · Featured: date, a swipeable "Your last find" hero, layered source icons, recent row. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeGFeatured(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    G27Home(s, act, ui) { openSearch ->
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp)) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(dateLine(), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    LargeTitle(Remote.config.text("homeTitle", "Trace"))
                }
                GlassCircle(Icons.Default.Settings, "Settings", act.settings)
            }
            HomeNotices(s, act, Modifier.padding(top = 12.dp))
            val featured = Store.history.filter { it.photoPath != null }.take(4)
            Spacer(Modifier.height(14.dp))
            if (featured.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(34.dp)).background(Brush.linearGradient(listOf(Color(0xFF0B2A6F), Color(0xFF3B1F8F), Color(0xFF8E1F5C))))) {
                    Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                        Text("YOUR FIRST FIND", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Text("Will appear here", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
                        WhiteButton("Choose Photo", TraceIcons.Gallery, act.gallery)
                    }
                }
            } else {
                val pager = androidx.compose.foundation.pager.rememberPagerState { featured.size }
                androidx.compose.foundation.pager.HorizontalPager(pager, pageSpacing = 10.dp) { page ->
                    val item = featured[page]
                    Box(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(34.dp)).clickable(onClickLabel = "Open") { haptics.tap(); act.openHistory(item) }) {
                        HistoryThumb(item, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66000000), 0.32f to Color.Transparent, 0.58f to Color.Transparent, 1f to Color(0x8C000000))))
                        Column(Modifier.padding(start = 20.dp, top = 18.dp)) {
                            Text(if (page == 0) "YOUR LAST FIND" else "EARLIER FIND", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            Text(itemTitle(item), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 2.dp))
                        }
                        run {
                            Row(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp).liquidGlass(RoundedCornerShape(26.dp), shadow = false)
                                    .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Searched ${timeAgo(item.time)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Google Lens · Bing · Yandex", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                                }
                                GlassCapsule("Open", null, { act.openHistory(item) }, tinted = true, height = 40.dp)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                    repeat(featured.size) { i ->
                        val on = pager.currentPage == i
                        Box(Modifier.padding(horizontal = 3.dp).width(if (on) 18.dp else 6.dp).height(6.dp).clip(CircleShape).background(if (on) Ink else Ink.copy(alpha = 0.3f)))
                    }
                }
            }
            IconShelf(act, ui, modifier = Modifier.padding(top = 8.dp))
            val recent = Store.history.drop(featured.size).take(8)
            if (recent.isNotEmpty()) {
                IosHeader("Recent", act.history)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    recent.forEach { item ->
                        Column(Modifier.width(118.dp).clip(RoundedCornerShape(22.dp)).clickable { haptics.tap(); act.openHistory(item) }) {
                            HistoryThumb(item, Modifier.size(118.dp), RoundedCornerShape(22.dp))
                            Text(itemTitle(item), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                            Text(timeAgo(item.time), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
            }
        }
        IosTabBar(0, act, Pair(Icons.Default.Home, "Home"), openSearch)
    }
}

/** H3 · Camera first: the live camera with its object dots is the home screen. */
@Composable
fun HomeGCamera(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    var mode by remember { mutableIntStateOf(1) }
    G27Home(s, act, ui) { _ ->
        CameraScreen(onCancel = {}, onCaptured = act.captured) { shoot, busy ->
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x80000000), 0.2f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color(0xA6000000))))
            run {
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircle(Icons.Default.Settings, "Settings", act.settings)
                    Row(Modifier.height(40.dp).liquidGlass(CircleShape).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(TraceIcons.Lens, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Trace", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    GlassCircle(TraceIcons.History, "History", act.history)
                }
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Tap a dot to search it", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.liquidGlass(RoundedCornerShape(18.dp), shadow = false).padding(horizontal = 14.dp, vertical = 9.dp))
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.liquidGlass(CircleShape, shadow = false).padding(3.dp)) {
                        listOf("Video frame", "Photo", "Copy text").forEachIndexed { i, l ->
                            Box(
                                Modifier.height(32.dp).clip(CircleShape).background(if (mode == i) Color.White.copy(alpha = 0.92f) else Color.Transparent)
                                    .clickable(onClickLabel = l) {
                                        haptics.tick()
                                        when (i) { 0 -> act.video(); 2 -> act.gallery(); else -> mode = 1 }
                                    }.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(l, color = if (mode == i) Color.Black else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        val last = Store.history.firstOrNull { it.photoPath != null }
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                            .clickable(onClickLabel = "Choose Photo") { haptics.tap(); act.gallery() }) {
                            if (last != null) HistoryThumb(last, Modifier.fillMaxSize(), RoundedCornerShape(14.dp))
                            else Icon(TraceIcons.Gallery, null, tint = Color.White, modifier = Modifier.align(Alignment.Center))
                        }
                        Box(
                            Modifier.size(80.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape).padding(8.dp).clip(CircleShape)
                                .background(if (busy) Color.Gray else Color.White).clickable(onClickLabel = "Search the whole view") { shoot() },
                        )
                        GlassCircle(TraceIcons.Link, "Paste link", ui.askLink, 52.dp)
                    }
                }
            }
        }
    }
}

/** H4 · Today: date, last-find widget, real counts, and a glass shelf of sources. */
@Composable
fun HomeGToday(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    G27Home(s, act, ui) { openSearch ->
        if (Palette.dark) Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1B2F5C), Color.Black), radius = 1500f, center = androidx.compose.ui.geometry.Offset(120f, 0f))))
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
            Text(dateLine(), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            LargeTitle("Today", Modifier.padding(start = 4.dp, bottom = 14.dp))
            HomeNotices(s, act, Modifier.padding(bottom = 12.dp))
            val last = Store.history.firstOrNull()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(342.dp).clip(RoundedCornerShape(30.dp)).background(GroupBg)
                    .clickable(enabled = last != null) { last?.let { haptics.tap(); act.openHistory(it) } }) {
                    if (last != null) HistoryThumb(last, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                    run {
                        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).liquidGlass(RoundedCornerShape(20.dp), shadow = false).padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Text("LAST FIND", color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            Text(last?.let { itemTitle(it) } ?: "Nothing yet", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(last?.let { timeAgo(it.time) } ?: "Your last search shows here", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    G27Stat(Icons.Default.Star, Color(0xFFFFD60A), Color(0xFFFF9F0A), "${todayCount()}", if (todayCount() == 1) "search today" else "searches today", act.history)
                    G27Stat(TraceIcons.Bookmark, Color(0xFFFF8A65), Color(0xFFFF375F), "${Store.favorites.size}", "saved results", act.favorites)
                }
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().liquidGlass(RoundedCornerShape(30.dp), shadow = false).padding(horizontal = 12.dp, vertical = 14.dp)) {
                IconShelf(act, ui, 54.dp)
            }
        }
        IosTabBar(0, act, Pair(Icons.Default.Home, "Home"), openSearch)
    }
}

@Composable
private fun G27Stat(icon: ImageVector, c1: Color, c2: Color, value: String, label: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxWidth().height(165.dp).liquidGlass(RoundedCornerShape(30.dp), shadow = false).clickable(onClickLabel = label) { haptics.tap(); onClick() }.padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        LayeredIcon(icon, c1, c2, 44.dp)
        Column {
            Text(value, color = Ink, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 40.sp)
            Text(label, color = Muted, fontSize = 13.sp)
        }
    }
}

/** H5 · Search first: a big question, real suggestions (copied link, latest screenshot), recent chips, search field at the bottom. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun HomeGSearch(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    G27Home(s, act, ui) { _ ->
        val last = Store.history.firstOrNull { it.photoPath != null }
        if (last != null) HistoryThumb(last, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.25f; scaleY = 1.25f; alpha = 0.6f }.blur(30.dp), RoundedCornerShape(0.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.75f)))))
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                GlassCircle(TraceIcons.Bookmark, "Saved", act.favorites)
                GlassCircle(Icons.Default.Settings, "Settings", act.settings)
            }
            Text("What do you\nwant to trace?", color = Ink, fontSize = 40.sp, lineHeight = 43.sp, fontWeight = FontWeight.ExtraBold, fontFamily = HeadFont,
                modifier = Modifier.padding(start = 4.dp, top = 28.dp).semantics { heading() })
            HomeNotices(s, act, Modifier.padding(top = 12.dp))
            IosCaption("SUGGESTIONS")
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().liquidGlass(RoundedCornerShape(28.dp), shadow = false).padding(6.dp)) {
                if (s.clip != null) {
                    SuggestionRow(null, Color(0xFF30D158), TraceIcons.Link, "Copied image link", "Ready to search", tinted = true, onClick = act.clipSearch)
                    Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.14f)))
                }
                SuggestionRow(null, Color(0xFFBF5AF2), TraceIcons.Screenshot, "Latest screenshot", "Opens ready to crop", tinted = s.clip == null, onClick = act.screenshot)
                Box(Modifier.padding(start = 74.dp).fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.14f)))
                SuggestionRow(null, Color(0xFFFF9F0A), TraceIcons.Camera, "Camera", "Point at anything", tinted = false, onClick = act.camera)
            }
            val recent = Store.history.take(8)
            if (recent.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IosCaption("RECENT")
                    Spacer(Modifier.weight(1f))
                    Text("See all", color = Accent, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp).clip(CircleShape).clickable { haptics.tap(); act.history() }.padding(8.dp))
                }
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { item ->
                        Row(
                            Modifier.height(36.dp).clip(CircleShape).background(Color(0x4D767680)).clickable { haptics.tap(); act.openHistory(item) }.padding(start = 5.dp, end = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HistoryThumb(item, Modifier.size(26.dp), CircleShape)
                            Spacer(Modifier.width(8.dp))
                            Text(itemTitle(item), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        Floating {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).height(58.dp).liquidGlass(CircleShape).clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(start = 18.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Paste link or choose photo", color = Muted, fontSize = 17.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClickLabel = "Choose Photo") { haptics.tap(); act.gallery() }, contentAlignment = Alignment.Center) {
                        Icon(TraceIcons.Gallery, null, tint = Ink, modifier = Modifier.size(21.dp))
                    }
                }
                GlassCircle(TraceIcons.Camera, "Camera", act.camera, 58.dp, tinted = true)
            }
        }
    }
}

@Composable
private fun SuggestionRow(item: HistoryItem?, color: Color, icon: ImageVector, title: String, sub: String, tinted: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = title) { haptics.tap(); onClick() }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = Muted, fontSize = 13.sp)
        }
        Text("Search", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.liquidGlass(CircleShape, tinted = tinted, shadow = false).padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

/** H6 · Collections: saved results as photo stacks, with Collections / All and the last-search bar. */
@Composable
fun HomeGSaved(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(0) }
    G27Home(s, act, ui) { openSearch ->
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(scroll).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 200.dp)) {
            LargeTitle("Saved", Modifier.padding(start = 4.dp, bottom = 14.dp))
            HomeNotices(s, act, Modifier.padding(bottom = 12.dp))
            val favs = Store.favorites
            if (favs.isEmpty()) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(GroupBg).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    LayeredIcon(TraceIcons.Bookmark, Color(0xFFFF8A65), Color(0xFFFF375F), 56.dp)
                    Text("Nothing saved yet", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                    Text("Save a result page while searching and it lands in a collection here.", color = Muted, fontSize = 14.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                    WhiteButton("Choose Photo", TraceIcons.Gallery, act.gallery)
                }
            } else if (tab == 0) {
                favs.groupBy { it.collection }.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                        row.forEach { (name, list) ->
                            Box(Modifier.weight(1f).height(222.dp).clickable(onClickLabel = name) { haptics.tap(); act.favorites() }) {
                                list.getOrNull(2)?.let { FavoriteThumb(it, Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(180.dp).graphicsLayer { alpha = 0.4f }, RoundedCornerShape(26.dp)) }
                                list.getOrNull(1)?.let { FavoriteThumb(it, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp).fillMaxWidth().height(186.dp).graphicsLayer { alpha = 0.7f }, RoundedCornerShape(26.dp)) }
                                Box(Modifier.padding(top = 18.dp).fillMaxWidth().height(204.dp).shadow(12.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp))) {
                                    FavoriteThumb(list.first(), Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).liquidGlass(RoundedCornerShape(16.dp), shadow = false).padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${list.size} saved", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else {
                favs.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        row.forEach { f -> FavoriteThumb(f, Modifier.weight(1f).aspectRatio(1f).clickable { haptics.tap(); act.favorites() }, RoundedCornerShape(10.dp)) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        UniformTopBar("", visible = (scroll.value / 200f).coerceIn(0f, 1f), left = {
            Row(Modifier.liquidGlass(CircleShape).padding(3.dp)) {
                listOf("Collections", "All").forEachIndexed { i, l ->
                    Box(
                        Modifier.height(38.dp).clip(CircleShape).background(if (tab == i) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable(onClickLabel = l) { haptics.tick(); tab = i }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(l, color = if (tab == i) Ink else Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
        val last = Store.history.firstOrNull()
        IosTabBar(0, act, Pair(Icons.Default.Home, "Home"), openSearch,
            accessory = if (last != null) { m -> LastSearchAccessory(last, act, m) } else null)
    }
}

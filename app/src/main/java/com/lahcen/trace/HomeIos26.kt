@file:OptIn(ExperimentalMaterial3Api::class)

package com.lahcen.trace

import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
    val look = Palette.glassLook
    val fill = when {
        tinted -> Accent.copy(alpha = if (blur) 0.62f else 0.78f)
        look == 2 && dark -> Color(0xFF2C2C30).copy(alpha = 0.94f)
        look == 2 -> Color.White.copy(alpha = 0.95f)
        dark -> Color.White.copy(alpha = if (look == 0) 0.07f else if (blur) 0.16f else 0.14f)
        else -> Color.White.copy(alpha = if (look == 0) 0.35f else if (blur) 0.55f else 0.78f)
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
    ) { Icon(icon, label, tint = if (tinted) TintText else Ink, modifier = Modifier.size(size * 0.46f)) }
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
        val c = if (tinted && enabled) TintText else if (enabled) Ink else Muted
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
private fun IosHome(s: HomeState, act: HomeActions, ui: HomeUi? = null, content: @Composable BoxScope.() -> Unit) {
    val haze = remember { HazeState() }
    val plus = remember { PlusController() }
    CompositionLocalProvider(
        LocalHazeState provides haze, LocalPlus provides (if (ui != null) plus else null),
        LocalPlusActs provides (if (ui != null) act to ui else null),
    ) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            if (s.query != null || s.busy) IosStage(s, act) else {
                content()
                if (ui != null) PlusOverlay(plus, s, act, ui)
            }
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
        dragHandle = { Box(Modifier.padding(top = 6.dp, bottom = 10.dp).size(36.dp, 5.dp).clip(CircleShape).background(Muted.copy(alpha = 0.45f))) },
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
                val plusCtl = LocalPlus.current
                val morph = plusCtl != null && plusCtl.open && Palette.plusMenu == 10
                val tabs = listOf(first, TraceIcons.History to "History", TraceIcons.Bookmark to "Saved")
                Row(
                    Modifier.then(if (minimized) Modifier.width(62.dp) else Modifier.weight(1f)).animateContentSize(
                        androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f),
                    ).height(62.dp).liquidGlass(CircleShape).padding(4.dp),
                ) {
                    if (morph) MorphSources(plusCtl!!) else tabs.forEachIndexed { i, (icon, label) ->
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
                if (LocalPlus.current != null) PlusButton(LocalPlus.current!!) else GlassCircle(TraceIcons.Lens, "Search", onNew, 62.dp)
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
    IosHome(s, act, ui) {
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
    IosHome(s, act, ui) {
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


// ───────────── The "+" menu: 12 designs, press & slide, glass look ─────────────

/** Names shown in Settings → Glass → "+ menu", in order (index = Palette.plusMenu). */
val PlusMenus = listOf(
    "Classic" to "The standard iOS list",
    "Smart suggestions" to "Copied link and latest screenshot first",
    "Icon palette" to "Four colour icons on top",
    "From the top" to "Drops down from the top of the screen",
    "Sections" to "Search with, and search again",
    "Tiles" to "Big tiles for easy tapping",
    "Preview and actions" to "Screenshot first, then what to do",
    "Choose engines" to "Tick which engines to search",
    "Press and slide" to "One press: slide and let go",
    "Inset sheet" to "A floating sheet with big buttons",
    "Tab bar morph" to "The tab bar turns into the sources",
    "Tinted" to "Solid glass, larger text",
)

/** State of the open menu, plus the rows' positions for press & slide. */
class PlusController {
    var open by mutableStateOf(false)
    /** Text beside the + (the wide "New Search" button), or null for the round button. */
    var label by mutableStateOf<String?>(null)
    /** The + is Trace's one tinted button (periwinkle glass). */
    var tinted by mutableStateOf(false)
    /** Where the + button sits (root coordinates, px), so the ✕ and the menu line up with it. */
    var anchor by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
    var hover by mutableStateOf(-1)
    var finger by mutableStateOf<androidx.compose.ui.geometry.Offset?>(null)
    val rows = androidx.compose.runtime.mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>()
    val actions = HashMap<Int, () -> Unit>()
    fun close() { open = false; hover = -1; finger = null }
    fun rowAt(p: androidx.compose.ui.geometry.Offset): Int = rows.entries.firstOrNull { it.value.contains(p) }?.key ?: -1
}

private val LocalPlus = staticCompositionLocalOf<PlusController?> { null }

/** The round + button: tap to open or close; hold and slide to pick (press & slide). */
@Composable
private fun PlusButton(c: PlusController, size: Dp = 62.dp, label: String? = null, tinted: Boolean = label != null) {
    androidx.compose.runtime.SideEffect { c.label = label; c.tinted = tinted }
    val haptics = rememberHaptics()
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val rot by androidx.compose.animation.core.animateFloatAsState(if (c.open) 45f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 500f), label = "plus")
    Box(
        Modifier.height(size).then(if (label == null) Modifier.width(size) else Modifier)
            .onGloballyPositioned { origin = it.positionInRoot(); c.anchor = it.boundsInRoot() }
            .pointerInput(Palette.pressSlide) {
                if (!Palette.pressSlide) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { o -> haptics.longPress(); c.open = true; c.finger = origin + o },
                    onDrag = { change, amount ->
                        change.consume()
                        val f = (c.finger ?: origin) + amount
                        c.finger = f
                        val row = c.rowAt(f)
                        if (row != c.hover) { c.hover = row; if (row >= 0) haptics.tick() }
                    },
                    onDragEnd = { val a = c.actions[c.hover]; c.close(); if (a != null) { haptics.success(); a() } },
                    onDragCancel = { c.hover = -1; c.finger = null },
                )
            }
            .liquidGlass(CircleShape, tinted = tinted)
            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = if (c.open) "Close menu" else "New search") { haptics.tap(); if (c.open) c.close() else c.open = true }
            .semantics { stateDescription = if (c.open) "Menu open" else "Menu closed" },
        contentAlignment = Alignment.Center,
    ) {
        // While the menu is open, the copy drawn above the dim shows the icon, so there is only ever one.
        Row(Modifier.graphicsLayer { alpha = if (c.open) 0f else 1f }.padding(horizontal = if (label != null) 26.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
            val fg = if (tinted) TintText else Ink
            Icon(Icons.Default.Add, null, tint = fg, modifier = Modifier.size(if (label != null) 24.dp else 28.dp).rotate(rot))
            if (label != null) { Spacer(Modifier.width(8.dp)); Text(label, color = fg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** The same button drawn above the dim while the menu is open: the + turns into × once, smoothly. */
@Composable
private fun OpenPlusButton(c: PlusController, size: Dp, width: Dp = size) {
    val haptics = rememberHaptics()
    val turn = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { turn.animateTo(45f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 500f)) }
    Box(
        Modifier.width(width).height(size)
            .liquidGlass(CircleShape, tinted = c.tinted)
            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = "Close menu") { haptics.tap(); c.close() },
        contentAlignment = Alignment.Center,
    ) {
        val label = c.label
        Row(verticalAlignment = Alignment.CenterVertically) {
            val fg = if (c.tinted) TintText else Ink
            Icon(Icons.Default.Add, null, tint = fg, modifier = Modifier.size(if (label != null) 24.dp else 28.dp).rotate(turn.value))
            if (label != null) { Spacer(Modifier.width(8.dp)); Text("Close", color = fg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** N5: the tab bar's tabs become the four sources while the menu is open. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.MorphSources(c: PlusController) {
    val act = LocalPlusActs.current ?: return
    val haptics = rememberHaptics()
    gSources(act.first, act.second).forEach { g ->
        Column(
            Modifier.weight(1f).fillMaxSize().clip(CircleShape).clickable(onClickLabel = g.label) { haptics.tap(); c.close(); g.onClick() },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Icon(g.icon, null, tint = g.c1, modifier = Modifier.size(22.dp))
            Text(g.label, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private val LocalPlusActs = staticCompositionLocalOf<Pair<HomeActions, HomeUi>?> { null }

/** One menu row. Registers its position so press & slide can find it. */
@Composable
private fun PRow(
    c: PlusController, idx: Int, title: String, icon: ImageVector?, onClick: () -> Unit,
    top: Int = 1, big: Boolean = false, leading: (@Composable () -> Unit)? = null, trailing: String? = null, check: Boolean? = null,
    keepOpen: Boolean = false,
) {
    val haptics = rememberHaptics()
    val run = { c.close(); haptics.tap(); onClick() }
    if (check == null && !keepOpen) c.actions[idx] = { onClick() }
    Column {
        if (top == 1) Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.13f)))
        if (top == 2) Box(Modifier.fillMaxWidth().height(7.dp).background(Color.Black.copy(alpha = 0.28f)))
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (big) 54.dp else 46.dp)
                .onGloballyPositioned { c.rows[idx] = it.boundsInRoot() }
                .background(if (c.hover == idx) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                .clickable(onClickLabel = title) { if (check != null || keepOpen) { haptics.tick(); onClick() } else run() }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (check != null) { Icon(Icons.Default.Check, null, tint = if (check) Accent else Color.Transparent, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(10.dp)) }
            if (leading != null) { leading(); Spacer(Modifier.width(10.dp)) }
            Text(title, color = Ink, fontSize = if (big) 18.sp else 16.sp, fontWeight = if (c.hover == idx) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
            if (trailing != null) Text(trailing, color = Muted, fontSize = 12.sp)
            if (icon != null) Icon(icon, null, tint = Ink, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun PHeader(text: String) {
    Text(text, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp, modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp))
}

/** Dim, the chosen menu design and a ✕ above the dim. */
@Composable
private fun BoxScope.PlusOverlay(c: PlusController, s: HomeState, act: HomeActions, ui: HomeUi) {
    val v = Palette.plusMenu
    androidx.activity.compose.BackHandler(enabled = c.open) { c.close() }
    androidx.compose.runtime.LaunchedEffect(c.open) { if (!c.open) { c.rows.clear(); c.actions.clear() } }
    var rootSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    Box(Modifier.matchParentSize().onGloballyPositioned { rootSize = it.size })
    if (v != 10) {
        androidx.compose.animation.AnimatedVisibility(c.open, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
            ) { c.close() })
        }
        val fromTop = v == 3
        val sheet = v == 9
        val align = if (fromTop) Alignment.TopEnd else if (sheet) Alignment.BottomCenter else Alignment.BottomEnd
        Floating {
            androidx.compose.animation.AnimatedVisibility(
                visible = c.open,
                modifier = Modifier.align(align)
                    .then(if (fromTop) Modifier.statusBarsPadding().padding(top = 60.dp, end = 16.dp) else Modifier)
                    .then(if (sheet) Modifier.navigationBarsPadding().padding(8.dp) else if (!fromTop) plusMenuPadding(c, rootSize) else Modifier),
                enter = androidx.compose.animation.scaleIn(
                    androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 520f), initialScale = 0.4f,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (sheet) 0.5f else 1f, if (fromTop) 0f else 1f),
                ) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(120)),
                exit = androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(140), targetScale = 0.6f,
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (sheet) 0.5f else 1f, if (fromTop) 0f else 1f)) +
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)),
            ) { PlusMenuBody(c, v, s, act, ui) }
        }
        val a = c.anchor
        if (c.open && !sheet && a != null) {
            val d = androidx.compose.ui.platform.LocalDensity.current
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(a.left.toInt(), a.top.toInt()) }) {
                OpenPlusButton(c, with(d) { a.height.toDp() }, with(d) { a.width.toDp() })
            }
        }
    }
}

@Composable
private fun PlusMenuBody(c: PlusController, v: Int, s: HomeState, act: HomeActions, ui: HomeUi) {
    val shape = RoundedCornerShape(22.dp)
    val tintedMenu = v == 11 || Palette.glassLook == 2
    val box = Modifier.shadow(24.dp, shape).clip(shape)
        .then(if (tintedMenu) Modifier.background(if (Palette.dark) Color(0xFF2E2E33) else Color.White) else Modifier.liquidGlass(shape, shadow = false))
    val big = tintedMenu
    var i = 0
    fun n() = i++
    when (v) {
        // M2 · Smart suggestions
        1 -> Column(box.width(286.dp)) {
            if (s.clip != null) PRow(c, n(), "Copied image link", null, act.clipSearch, top = 0, leading = { SourceSquare(LineIcons.Link, Color(0xFF30D158)) })
            PRow(c, n(), "Latest screenshot", null, act.screenshot, top = if (s.clip != null) 1 else 0, leading = { SourceSquare(LineIcons.Screenshot, Color(0xFFBF5AF2)) }, trailing = "Crop & search")
            PRow(c, n(), "Photos", LineIcons.Photo, act.gallery, top = 2)
            PRow(c, n(), "Camera", LineIcons.Camera, act.camera)
            PRow(c, n(), "Video frame", LineIcons.Video, act.video)
        }
        // M3 · Icon palette
        2 -> Column(box.width(296.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                gSources(act, ui).forEach { g ->
                    val idx = n()
                    c.actions[idx] = g.onClick
                    Column(
                        Modifier.onGloballyPositioned { c.rows[idx] = it.boundsInRoot() }.clip(RoundedCornerShape(14.dp))
                            .background(if (c.hover == idx) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable(onClickLabel = g.label) { c.close(); g.onClick() }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LayeredIcon(g.icon, g.c1, g.c2, 48.dp)
                        Text(g.label, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            PRow(c, n(), "Video frame", LineIcons.Video, act.video, top = 2)
            PRow(c, n(), "Several photos", LineIcons.Several, act.batch)
            PRow(c, n(), "Search history", LineIcons.History, act.history)
        }
        // M5 · Sections
        4 -> Column(box.width(262.dp)) {
            PHeader("SEARCH WITH")
            PRow(c, n(), "Photos", LineIcons.Photo, act.gallery, top = 0)
            PRow(c, n(), "Camera", LineIcons.Camera, act.camera)
            PRow(c, n(), "Latest screenshot", LineIcons.Screenshot, act.screenshot)
            PRow(c, n(), "Paste link", LineIcons.Link, ui.askLink)
            val recent = Store.history.take(2)
            if (recent.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().height(7.dp).background(Color.Black.copy(alpha = 0.28f)))
                PHeader("SEARCH AGAIN")
                recent.forEachIndexed { k, item ->
                    PRow(c, n(), itemTitle(item), null, { act.openHistory(item) }, top = if (k == 0) 0 else 1,
                        leading = { HistoryThumb(item, Modifier.size(26.dp), CircleShape) }, trailing = timeAgo(item.time))
                }
            }
        }
        // M6 · Tiles
        5 -> Column(box.width(286.dp)) {
            val tiles = listOf(
                Triple(LineIcons.Photo, Color(0xFF0A84FF), "Photos" to act.gallery), Triple(LineIcons.Camera, Color(0xFFFF9F0A), "Camera" to act.camera),
                Triple(LineIcons.Screenshot, Color(0xFFBF5AF2), "Screenshot" to act.screenshot), Triple(LineIcons.Link, Color(0xFF30D158), "Paste link" to ui.askLink),
            )
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (icon, color, la) ->
                            val idx = n()
                            c.actions[idx] = la.second
                            Column(
                                Modifier.weight(1f).height(76.dp).onGloballyPositioned { c.rows[idx] = it.boundsInRoot() }.clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = if (c.hover == idx) 0.22f else 0.08f))
                                    .clickable(onClickLabel = la.first) { c.close(); la.second() }.padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SourceSquare(icon, color, 30.dp)
                                Text(la.first, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            PRow(c, n(), "Video frame", LineIcons.Video, act.video, top = 2)
            PRow(c, n(), "Several photos", LineIcons.Several, act.batch)
        }
        // N1 · Preview and actions
        6 -> Column(Modifier.width(292.dp)) {
            var more by remember { mutableStateOf(false) }
            Box(
                Modifier.fillMaxWidth().height(150.dp).shadow(24.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF8E3BE0), Color(0xFF3B1F8F)))),
            ) {
                Icon(LineIcons.Screenshot, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.align(Alignment.Center).size(56.dp))
                Text("YOUR LATEST SCREENSHOT", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(12.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.3f)).padding(horizontal = 10.dp, vertical = 5.dp))
            }
            Spacer(Modifier.height(10.dp))
            Column(box.fillMaxWidth()) {
                PRow(c, n(), "Search whole screenshot", TraceIcons.Lens, act.gallery, top = 0)
                PRow(c, n(), "Crop first", TraceIcons.Crop, act.screenshot)
                if (s.clip != null) PRow(c, n(), "Copied image link", LineIcons.Link, act.clipSearch)
                if (!more) PRow(c, n(), "Other sources", Icons.AutoMirrored.Filled.KeyboardArrowRight, { more = true }, top = 2, keepOpen = true)
                else {
                    PRow(c, n(), "Camera", LineIcons.Camera, act.camera, top = 2)
                    PRow(c, n(), "Paste link", LineIcons.Link, ui.askLink)
                    PRow(c, n(), "Video frame", LineIcons.Video, act.video)
                }
            }
        }
        // N2 · Choose engines
        7 -> Column(box.width(270.dp)) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val prefs = remember { Prefs(ctx) }
            var hidden by remember { mutableStateOf(prefs.hidden) }
            var expanded by remember { mutableStateOf(true) }
            val on = Engine.entries.count { it !in hidden }
            PRow(c, n(), "Search with", null, { expanded = !expanded }, top = 0, trailing = if (on == Engine.entries.size) "All ${on}" else "$on of ${Engine.entries.size}", keepOpen = true)
            if (expanded) Engine.entries.forEach { e ->
                PRow(c, n(), e.title, null, {
                    val next = if (e in hidden) hidden - e else hidden + e
                    if (Engine.entries.any { it !in next }) { hidden = next; prefs.hidden = next }
                }, check = e !in hidden)
            }
            PRow(c, n(), "Photos", LineIcons.Photo, act.gallery, top = 2)
            PRow(c, n(), "Camera", LineIcons.Camera, act.camera)
            PRow(c, n(), "Latest screenshot", LineIcons.Screenshot, act.screenshot)
            PRow(c, n(), "Paste link", LineIcons.Link, ui.askLink)
        }
        // N4 · Inset sheet
        9 -> Column(
            Modifier.fillMaxWidth().shadow(24.dp, RoundedCornerShape(44.dp)).clip(RoundedCornerShape(44.dp))
                .then(if (tintedMenu) Modifier.background(if (Palette.dark) Color(0xFF2E2E33) else Color.White) else Modifier.liquidGlass(RoundedCornerShape(44.dp), shadow = false))
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(5.dp).clip(CircleShape).background(Ink.copy(alpha = 0.3f)))
            Row(Modifier.padding(top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("New search", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                GlassCircle(Icons.Default.Close, "Close", { c.close() }, 34.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 18.dp)) {
                SheetCard(c, n(), LineIcons.Screenshot, Color(0xFFBF5AF2), "Screenshot", "Crop & search", act.screenshot, Modifier.weight(1f))
                if (s.clip != null) SheetCard(c, n(), LineIcons.Link, Color(0xFF30D158), "Copied link", "Ready", act.clipSearch, Modifier.weight(1f))
                else SheetCard(c, n(), LineIcons.Link, Color(0xFF30D158), "Paste link", "From the web", ui.askLink, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth()) {
                listOf(
                    Triple(LineIcons.Photo, Color(0xFF0A84FF), "Photos" to act.gallery), Triple(LineIcons.Camera, Color(0xFFFF9F0A), "Camera" to act.camera),
                    Triple(LineIcons.Video, Color(0xFFFF375F), "Video" to act.video), Triple(LineIcons.Several, Color(0xFF64D2FF), "Several" to act.batch),
                ).forEach { (icon, color, la) ->
                    val idx = n()
                    c.actions[idx] = la.second
                    Column(
                        Modifier.weight(1f).onGloballyPositioned { c.rows[idx] = it.boundsInRoot() }.clip(RoundedCornerShape(16.dp))
                            .background(if (c.hover == idx) Color.White.copy(alpha = 0.15f) else Color.Transparent)
                            .clickable(onClickLabel = la.first) { c.close(); la.second() }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(58.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                        Text(la.first, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        // M1 Classic, M4 From the top, N3 Press and slide, N6 Tinted (and any other)
        else -> Column(box.width(if (big) 262.dp else 240.dp)) {
            PRow(c, n(), "Photos", LineIcons.Photo, act.gallery, top = 0, big = big)
            PRow(c, n(), "Camera", LineIcons.Camera, act.camera, big = big)
            PRow(c, n(), "Latest screenshot", LineIcons.Screenshot, act.screenshot, big = big)
            PRow(c, n(), "Paste link", LineIcons.Link, ui.askLink, big = big)
            PRow(c, n(), "Video frame", LineIcons.Video, act.video, top = 2, big = big)
            PRow(c, n(), "Several photos", LineIcons.Several, act.batch, big = big)
            if (v == 8) Text("Tip: hold +, slide here and let go", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 10.dp))
        }
    }
}

@Composable
private fun SourceSquare(icon: ImageVector, color: Color, size: Dp = 32.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(color), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
private fun SheetCard(c: PlusController, idx: Int, icon: ImageVector, color: Color, title: String, sub: String, onClick: () -> Unit, modifier: Modifier) {
    c.actions[idx] = onClick
    Row(
        modifier.onGloballyPositioned { c.rows[idx] = it.boundsInRoot() }.clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = if (c.hover == idx) 0.2f else 0.08f))
            .clickable(onClickLabel = title) { c.close(); onClick() }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SourceSquare(icon, color, 44.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(sub, color = Muted, fontSize = 12.sp, maxLines = 1)
        }
    }
}

// ───────────── Glass clean (styles 17–22): built like Apple's own apps ─────────────
// Black background, #1C1C1E groups, one blue accent, white text, glass only on floating controls.

private val CGroup: Color get() = if (Palette.dark) Color(0xFF1C1C1E) else Color.White
private val CSep: Color get() = if (Palette.dark) Color(0xA6545458) else Color(0x4A3C3C43)

@Composable
private fun CH2(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, letterSpacing = (-0.3).sp, modifier = modifier.semantics { heading() })
}

/** Soft fade so content slides under the floating bars at the bottom. */
@Composable
private fun BoxScope.CBottomFade() {
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(170.dp).background(Brush.verticalGradient(listOf(Bg.copy(alpha = 0f), Bg.copy(alpha = 0.88f)))))
}

/** A Settings-style row: blue line icon or a thumbnail, title, subtitle, chevron. */
@Composable
private fun CRow(title: String, subtitle: String? = null, icon: ImageVector? = null, item: HistoryItem? = null, first: Boolean = false, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(Modifier.fillMaxWidth().clickable(onClickLabel = title) { haptics.tap(); onClick() }) {
        if (!first) Box(Modifier.padding(start = if (item != null) 80.dp else 56.dp).fillMaxWidth().height(0.5.dp).background(CSep))
        Row(Modifier.fillMaxWidth().heightIn(min = if (item != null) 64.dp else 52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item != null) HistoryThumb(item, Modifier.size(48.dp), RoundedCornerShape(10.dp))
            else if (icon != null) Icon(icon, null, tint = Accent, modifier = Modifier.size(23.dp))
            Spacer(Modifier.width(if (item != null) 16.dp else 17.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(title, color = Ink, fontSize = 17.sp, letterSpacing = (-0.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, color = Muted, fontSize = 15.sp, maxLines = 1)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CGroupBox(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(CGroup)) { content() }
}

private fun clockTime(t: Long): String = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(java.util.Date(t))
private fun kind(item: HistoryItem) = if (item.link != null) "Link" else "Photo"

@Composable
private fun CEmpty(text: String, act: HomeActions) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(TraceIcons.Lens, null, tint = Muted, modifier = Modifier.size(40.dp))
        Text(text, color = Muted, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 12.dp, bottom = 20.dp))
        WhiteButton("Choose Photo", LineIcons.Photo, act.gallery)
    }
}

/** 1 · Library: like Apple Photos — your searches edge to edge under a big title. */
@Composable
fun HomeCLibrary(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    IosHome(s, act, ui) {
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(top = 8.dp, bottom = 120.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp)) {
                LargeTitle("Library")
                Text("${Store.history.size} searches · ${todayCount()} today", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp))
            }
            HomeNotices(s, act, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            val items = Store.history.take(60)
            if (items.isEmpty()) CEmpty("Your searches will fill this library.", act)
            Box {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            row.forEach { item ->
                                HistoryThumb(item, Modifier.weight(1f).aspectRatio(1f).clickable(onClickLabel = itemTitle(item)) { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(3.dp))
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                if (todayCount() > 0) Text("Today", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(12.dp).liquidGlass(CircleShape, shadow = false).padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        CBottomFade()
        IosTabBar(0, act, Pair(LineIcons.Photo, "Library"), {})
    }
}

/** 2 · Visual search: one calm question, one white button, three quiet ways, a recent strip. */
@Composable
fun HomeCVisual(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    IosHome(s, act, ui) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Remote.config.text("homeTitle", "Trace"), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                GlassCircle(Icons.Default.Settings, "Settings", act.settings)
            }
            HomeNotices(s, act, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(124.dp).clip(CircleShape).background(CGroup.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(104.dp).clip(CircleShape).background(CGroup), contentAlignment = Alignment.Center) {
                        Icon(TraceIcons.Lens, null, tint = Ink, modifier = Modifier.size(46.dp))
                    }
                }
                Text("Search any image", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, letterSpacing = (-0.5).sp, modifier = Modifier.padding(top = 24.dp))
                Text("Pick a photo, circle what you want, and see where it appears online.", color = Muted, fontSize = 17.sp, lineHeight = 23.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
                WhiteButton("Choose Photo", LineIcons.Photo, act.gallery, height = 52.dp)
                Row(Modifier.padding(top = 30.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(Triple(LineIcons.Camera, "Camera", act.camera), Triple(LineIcons.Screenshot, "Screenshot", act.screenshot), Triple(LineIcons.Link, "Paste link", ui.askLink)).forEach { (icon, label, go) ->
                        Column(Modifier.width(88.dp).clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = label) { haptics.tap(); go() }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(CGroup), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Ink, modifier = Modifier.size(23.dp)) }
                            Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            val recent = Store.history.take(5)
            if (recent.isNotEmpty()) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("See All", color = Accent, fontSize = 17.sp, modifier = Modifier.clip(CircleShape).clickable { haptics.tap(); act.history() }.padding(6.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        recent.forEach { item -> HistoryThumb(item, Modifier.weight(1f).aspectRatio(1f).clickable(onClickLabel = itemTitle(item)) { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(14.dp)) }
                        repeat(5 - recent.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** 3 · Today card: like the App Store's Today — one story card, then a plain list of ways to search. */
@Composable
fun HomeCToday(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    IosHome(s, act, ui) {
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 130.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(dateLine(), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    LargeTitle("Today")
                }
                Box(Modifier.padding(bottom = 4.dp).size(38.dp).clip(CircleShape).background(if (Palette.dark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)).clickable(onClickLabel = "Settings") { haptics.tap(); act.settings() },
                    contentAlignment = Alignment.Center) { Icon(Icons.Default.Person, null, tint = Muted, modifier = Modifier.size(20.dp)) }
            }
            HomeNotices(s, act, Modifier.padding(top = 12.dp))
            val last = Store.history.firstOrNull()
            val engines = Prefs(androidx.compose.ui.platform.LocalContext.current).visibleEngines().map { it.title }
            Box(
                Modifier.padding(top = 16.dp).fillMaxWidth().height(400.dp).clip(RoundedCornerShape(26.dp)).background(CGroup)
                    .clickable(onClickLabel = if (last != null) "Open last search" else "Choose Photo") { haptics.tap(); if (last != null) act.openHistory(last) else act.gallery() },
            ) {
                if (last != null) {
                    HistoryThumb(last, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xC7000000))))
                    Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                        Text("LAST SEARCH · ${timeAgo(last.time).uppercase()}", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(itemTitle(last), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, letterSpacing = (-0.5).sp, modifier = Modifier.padding(top = 4.dp))
                        Text(if (engines.size > 1) engines.dropLast(1).joinToString(", ") + " and " + engines.last() else engines.joinToString(),
                            color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                } else {
                    Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(TraceIcons.Lens, null, tint = Muted, modifier = Modifier.size(48.dp))
                        Text("Your first search will appear here", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
                    }
                }
            }
            CH2("Search", Modifier.padding(top = 26.dp, bottom = 10.dp))
            CGroupBox {
                CRow("Choose Photo", icon = LineIcons.Photo, first = true, onClick = act.gallery)
                CRow("Take Photo", icon = LineIcons.Camera, onClick = act.camera)
                CRow("Latest Screenshot", icon = LineIcons.Screenshot, onClick = act.screenshot)
                CRow("Paste Link", icon = LineIcons.Link, onClick = ui.askLink)
            }
        }
        CBottomFade()
        IosTabBar(0, act, Pair(Icons.Default.Star, "Today"), {})
    }
}

/** Photo searches shaped like a phone screen (tall) are shown as "Screenshot". Cached per file. */
private object ShotCache {
    private val map = HashMap<String, Boolean>()
    fun isShot(item: HistoryItem): Boolean {
        val path = item.photoPath ?: return false
        return map.getOrPut(path) {
            val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            runCatching { android.graphics.BitmapFactory.decodeFile(path, o) }
            o.outWidth > 0 && o.outHeight.toFloat() / o.outWidth > 1.8f
        }
    }
}

private fun kindOf(item: HistoryItem) = when { item.link != null -> "Link"; ShotCache.isShot(item) -> "Screenshot"; else -> "Photo" }

private fun shortWhen(t: Long, group: String): String =
    if (group == "Earlier") java.text.SimpleDateFormat(
        if (System.currentTimeMillis() - t < 6 * 24 * 60 * 60 * 1000L) "EEEE" else "d MMM", java.util.Locale.getDefault(),
    ).format(java.util.Date(t))
    else clockTime(t)

/** iOS segmented control. */
@Composable
private fun CSeg(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color(0x3D767680)).padding(2.dp)) {
        labels.forEachIndexed { i, l ->
            Box(
                Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(15.dp))
                    .background(if (selected == i) (if (Palette.dark) Color(0xFF636366) else Color.White) else Color.Transparent)
                    .clickable(onClickLabel = l) { haptics.tick(); onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(l, color = if (selected == i) Ink else Ink.copy(alpha = 0.75f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

/**
 * 4 · Searches — simple: a title and one settings button; the copied-link banner only when something is copied;
 * your searches by day (swipe left to delete, hold for more); a search field only once there are 8+ searches;
 * one "New Search" button at the bottom. The title shrinks into a frosted bar as you scroll.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeCList(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    var q by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<HistoryItem?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    val title = if (tab == 0) "Searches" else "Saved"
    val scroll = rememberScrollState()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val collapsed = scroll.value > with(density) { 70.dp.toPx() }
    val barAlpha by androidx.compose.animation.core.animateFloatAsState(if (collapsed) 1f else 0f, androidx.compose.animation.core.tween(180), label = "bar")
    val blur by androidx.compose.animation.core.animateDpAsState(if (menuFor != null) 18.dp else 0.dp, label = "menuBlur")
    IosHome(s, act, ui) {
        Box(Modifier.fillMaxSize().blur(blur)) {
            Column(Modifier.fillMaxSize().glassSource().verticalScroll(scroll).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 140.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
                LargeTitle(title, Modifier.padding(top = 4.dp, bottom = 14.dp).graphicsLayer { alpha = 1f - barAlpha })
                if (tab == 1) { CSavedList() } else {
                if (Store.history.size >= 8) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 14.dp).height(40.dp).clip(RoundedCornerShape(20.dp)).background(Color(0x3D767680)).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.foundation.text.BasicTextField(
                            value = q, onValueChange = { q = it }, singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 17.sp),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Accent), modifier = Modifier.weight(1f),
                            decorationBox = { field -> Box { if (q.isEmpty()) Text("Search history", color = Muted, fontSize = 17.sp); field() } },
                        )
                        if (q.isNotEmpty()) Icon(Icons.Default.Close, "Clear", tint = Muted, modifier = Modifier.size(18.dp).clip(CircleShape).clickable { q = "" })
                    }
                }
                HomeNotices(s, act, Modifier.padding(bottom = 12.dp), showClip = false)
                val clip = s.clip
                if (clip != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(26.dp)).background(CGroup).padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                            Icon(if (clip is ClipOffer.Image) LineIcons.Photo else LineIcons.Link, null, tint = Accent, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (clip is ClipOffer.Image) "Image copied" else "Image link copied", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (clip is ClipOffer.Link) clip.url.removePrefix("https://").removePrefix("http://") else "Ready to search",
                                color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("Search", color = TintText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).background(Accent).clickable { haptics.success(); act.clipSearch() }.padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
                val items = Store.history.filter { q.isBlank() || itemTitle(it).contains(q, true) }.take(80)
                if (items.isEmpty()) {
                    if (q.isNotBlank()) Text("No searches match “$q”.", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(16.dp))
                    else CEmpty("Search any picture: a photo, a screenshot or a link.", act)
                }
                val day = 24 * 60 * 60 * 1000L
                val groups = items.groupBy { if (DateUtils.isToday(it.time)) "Today" else if (DateUtils.isToday(it.time + day)) "Yesterday" else "Earlier" }
                listOf("Today", "Yesterday", "Earlier").forEach { g ->
                    groups[g]?.let { list ->
                        Text(g, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))
                        CGroupBox {
                            list.forEachIndexed { i, item ->
                                androidx.compose.runtime.key(item.id) {
                                    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                                        if (v == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) { haptics.success(); Store.removeHistory(item.id); true } else false
                                    })
                                    androidx.compose.material3.SwipeToDismissBox(
                                        state = state, enableDismissFromStartToEnd = false,
                                        backgroundContent = {
                                            Box(Modifier.fillMaxSize().background(Color(0xFFFF453A)).padding(end = 24.dp), contentAlignment = Alignment.CenterEnd) {
                                                Text("Delete", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        },
                                    ) {
                                        Box(Modifier.background(CGroup)) {
                                            RefinedRow(item, kindOf(item), shortWhen(item.time, g), first = i == 0, onLongClick = { haptics.longPress(); menuFor = item }) {
                                                haptics.tap(); act.openHistory(item)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
            if (barAlpha > 0f) Floating {
                Box(Modifier.fillMaxWidth().graphicsLayer { alpha = barAlpha }.liquidGlass(RoundedCornerShape(0.dp), shadow = false).statusBarsPadding().padding(horizontal = 20.dp, vertical = 6.dp).height(44.dp)) {
                    Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
                    Box(Modifier.align(Alignment.CenterEnd)) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
                }
            }
            CBottomFade()
            Floating {
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CTabs(tab, Modifier.weight(1f)) { if (it != tab) { haptics.tick(); tab = it; q = "" } }
                    Spacer(Modifier.width(12.dp))
                    if (LocalPlus.current != null) PlusButton(LocalPlus.current!!, 62.dp, tinted = true)
                }
            }
        }
        menuFor?.let { item -> GlassMenu(item, act, onDismiss = { menuFor = null }) }
    }
}

/** 5b: the glass tab bar, Searches and Saved; the selected tab sits in a lighter capsule, tinted. */
@Composable
private fun CTabs(tab: Int, modifier: Modifier, onTab: (Int) -> Unit) {
    Row(modifier.height(62.dp).liquidGlass(CircleShape).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(LineIcons.History to "Searches", LineIcons.Bookmark to "Saved").forEachIndexed { i, (icon, label) ->
            val on = i == tab
            Column(
                Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(if (on) Ink.copy(alpha = 0.1f) else Color.Transparent)
                    .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null, onClickLabel = label) { onTab(i) }
                    .semantics { selected = on },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = if (on) Accent else Ink, modifier = Modifier.size(22.dp))
                Text(label, color = if (on) Accent else Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** 5b Saved tab: saved result pages by collection; tap to open, hold for Share / Delete. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CSavedList() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val haptics = rememberHaptics()
    val favs = Store.favorites
    if (favs.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(top = 60.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(LineIcons.Bookmark, null, tint = Muted, modifier = Modifier.size(44.dp))
            Text("Nothing saved yet", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Text("Tap the bookmark on a results page to keep it here.", color = Muted, fontSize = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        }
        return
    }
    favs.groupBy { it.collection }.forEach { (name, list) ->
        Text(name, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))
        CGroupBox {
            list.forEachIndexed { i, fav ->
                androidx.compose.runtime.key(fav.id) {
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxWidth().combinedClickable(
                        onClickLabel = fav.title, onLongClickLabel = "More options",
                        onLongClick = { haptics.longPress(); menu = true },
                    ) { haptics.tap(); openInBrowser(ctx, fav.url) }) {
                        if (i != 0) Box(Modifier.padding(start = 80.dp).fillMaxWidth().height(0.5.dp).background(CSep))
                        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            FavoriteThumb(fav, Modifier.size(48.dp), RoundedCornerShape(10.dp))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(fav.title, color = Ink, fontSize = 17.sp, letterSpacing = (-0.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(fav.engine, color = Muted, fontSize = 15.sp, maxLines = 1)
                            }
                            Text(shortWhen(fav.time, if (DateUtils.isToday(fav.time)) "Today" else "Earlier"), color = Muted, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                        AppMenu(menu, { menu = false }, listOf(
                            MenuEntry("Open", LineIcons.Link) { openInBrowser(ctx, fav.url) },
                            MenuEntry("Share Link", Icons.Default.Share) { shareLink(ctx, fav.url) },
                            MenuEntry("Delete", Icons.Default.Delete, destructive = true) {
                                Store.takeFavorite(fav.id)?.second?.thumbPath?.let { java.io.File(it).delete() }
                            },
                        ))
                    }
                }
            }
        }
    }
}

/** A row: thumbnail, name, kind; the time on the right (Mail / Messages style). Hold for more. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RefinedRow(item: HistoryItem, kind: String, time: String, first: Boolean, onLongClick: () -> Unit, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().combinedClickable(onClickLabel = itemTitle(item), onLongClickLabel = "More options", onLongClick = onLongClick, onClick = onClick)) {
        if (!first) Box(Modifier.padding(start = 80.dp).fillMaxWidth().height(0.5.dp).background(CSep))
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            HistoryThumb(item, Modifier.size(48.dp), RoundedCornerShape(10.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(itemTitle(item), color = Ink, fontSize = 17.sp, letterSpacing = (-0.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(kind, color = Muted, fontSize = 15.sp, maxLines = 1)
            }
            Text(time, color = Muted, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

/** 5 · Journal: calm cards with nested corners, one big white + at the bottom. */
@Composable
fun HomeCJournal(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    IosHome(s, act, ui) {
        val plus = LocalPlus.current
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 140.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                GlassCircle(TraceIcons.Bookmark, "Saved", act.favorites)
                GlassCircle(Icons.Default.Settings, "Settings", act.settings)
            }
            LargeTitle(Remote.config.text("homeTitle", "Trace"), Modifier.padding(top = 4.dp, bottom = 16.dp))
            HomeNotices(s, act, Modifier.padding(bottom = 12.dp))
            val items = Store.history.take(30)
            if (items.isEmpty()) CEmpty("Every picture you search gets its own card here.", act)
            items.forEach { item ->
                // Concentric corners: 28 outer − 10 padding = 18 inner.
                Column(
                    Modifier.padding(bottom = 14.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(CGroup)
                        .clickable(onClickLabel = itemTitle(item)) { haptics.tap(); act.openHistory(item) }.padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 16.dp),
                ) {
                    HistoryThumb(item, Modifier.fillMaxWidth().height(210.dp), RoundedCornerShape(18.dp))
                    Text(itemTitle(item), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, top = 12.dp))
                    Text("${timeAgo(item.time)} · ${kind(item).lowercase()}", color = Muted, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
                }
            }
        }
        CBottomFade()
        val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Box(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 22.dp).pressSpring(press).size(72.dp)
                .shadow(16.dp, CircleShape).clip(CircleShape).background(if (Palette.dark) Color.White.copy(alpha = 0.94f) else Color.Black)
                .clickable(interactionSource = press, indication = null, onClickLabel = "New search") { haptics.success(); if (plus != null) plus.open = true else act.gallery() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Add, null, tint = if (Palette.dark) Color.Black else Color.White, modifier = Modifier.size(32.dp)) }
    }
}

/** 6 · Search tab: four clear tiles and recent; the tab bar has become a circle beside the search field. */
@Composable
fun HomeCTab(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    IosHome(s, act, ui) {
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 130.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
            LargeTitle("Search", Modifier.padding(top = 4.dp, bottom = 18.dp))
            HomeNotices(s, act, Modifier.padding(bottom = 12.dp))
            listOf(
                listOf(Triple(LineIcons.Photo, "Photos" to "Choose a picture", act.gallery), Triple(LineIcons.Camera, "Camera" to "Point at anything", act.camera)),
                listOf(Triple(LineIcons.Screenshot, "Screenshot" to "Your latest one", act.screenshot), Triple(LineIcons.Video, "Video" to "Pick a frame", act.video)),
            ).forEach { row ->
                Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (icon, text, go) ->
                        Column(
                            Modifier.weight(1f).height(116.dp).clip(RoundedCornerShape(22.dp)).background(CGroup)
                                .clickable(onClickLabel = text.first) { haptics.tap(); go() }.padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(icon, null, tint = Accent, modifier = Modifier.size(26.dp))
                            Column {
                                Text(text.first, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                Text(text.second, color = Muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            val recent = Store.history.take(4)
            if (recent.isNotEmpty()) {
                Row(Modifier.padding(top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CH2("Recent", Modifier.weight(1f))
                    Text("See All", color = Accent, fontSize = 17.sp, modifier = Modifier.clip(CircleShape).clickable { haptics.tap(); act.history() }.padding(6.dp))
                }
                CGroupBox { recent.forEachIndexed { i, item -> CRow(itemTitle(item), timeAgo(item.time), item = item, first = i == 0) { act.openHistory(item) } } }
            }
        }
        CBottomFade()
        Floating {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircle(LineIcons.History, "History", act.history, 54.dp)
                Row(
                    Modifier.weight(1f).height(54.dp).liquidGlass(CircleShape).border(1.5.dp, Accent.copy(alpha = 0.6f), CircleShape)
                        .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(LineIcons.Link, null, tint = Muted, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Paste an image link", color = Muted, fontSize = 17.sp, maxLines = 1)
                }
            }
        }
    }
}


/** Puts the menu's right edge on the + button's right edge, 12dp above it. */
@Composable
private fun plusMenuPadding(c: PlusController, root: androidx.compose.ui.unit.IntSize): Modifier {
    val a = c.anchor ?: return Modifier.navigationBarsPadding().padding(end = 16.dp, bottom = 92.dp)
    val d = androidx.compose.ui.platform.LocalDensity.current
    return with(d) { Modifier.padding(end = (root.width - a.right).coerceAtLeast(0f).toDp(), bottom = (root.height - a.top).coerceAtLeast(0f).toDp() + 12.dp) }
}


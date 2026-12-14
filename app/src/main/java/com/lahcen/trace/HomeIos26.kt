@file:OptIn(ExperimentalMaterial3Api::class)

package com.lahcen.trace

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
            blurRadius = 26.dp
            noiseFactor = 0.05f
        }
    } else m.background(fill)
    // Specular edge: brighter on top, fading down, like light catching real glass.
    val rim = if (dark && !tinted) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.06f)))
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

/** Floating glass tab bar with a separate round button on the right (iOS 26). */
@Composable
private fun BoxScope.IosTabBar(active: Int, act: HomeActions, first: Pair<ImageVector, String>, onNew: () -> Unit, newIcon: ImageVector = TraceIcons.Lens) {
    val haptics = rememberHaptics()
    Floating {
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).height(62.dp).liquidGlass(CircleShape).padding(4.dp)) {
            val tabs = listOf(first, TraceIcons.History to "History", TraceIcons.Bookmark to "Saved")
            tabs.forEachIndexed { i, (icon, label) ->
                val on = i == active
                Column(
                    Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(if (on) Ink.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable(onClickLabel = label) { haptics.tap(); when (i) { 1 -> act.history(); 2 -> act.favorites() } },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, null, tint = if (on) IosBlue else Ink, modifier = Modifier.size(22.dp))
                    Text(label, color = if (on) IosBlue else Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        GlassCircle(newIcon, "New search", onNew, 62.dp)
    }
    }
}

/** G1 · Glass home: photo hero, named recent cards (long-press for a menu), collections, glass tab bar + search tab. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HomeIosTabs(s: HomeState, act: HomeActions, ui: HomeUi) {
    var sheet by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<HistoryItem?>(null) }
    val haptics = rememberHaptics()
    val blur by androidx.compose.animation.core.animateDpAsState(if (menuFor != null) 18.dp else 0.dp, label = "menuBlur")
    IosHome(s, act) {
        Box(Modifier.fillMaxSize().blur(blur)) {
            Column(
                Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Settings, "Settings", act.settings) }
                LargeTitle(Remote.config.text("homeTitle", "Trace"), Modifier.padding(start = 4.dp))
                HomeNotices(s, act)
                // Hero: a clean colour scene (never a busy screenshot), big glass lens, one glass button.
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Box(
                    Modifier.fillMaxWidth().pressSpring(press).height(260.dp).clip(RoundedCornerShape(34.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF0B2A6F), Color(0xFF3B1F8F), Color(0xFF8E1F5C))))
                        .clickable(interactionSource = press, indication = null, onClickLabel = "Choose Photo") { haptics.success(); act.gallery() },
                ) {
                    // Soft light blobs behind the glass.
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Brush.radialGradient(listOf(Color(0xCC0A84FF), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * 0.85f, size.height * 0.2f), radius = size.width * 0.5f),
                            radius = size.width * 0.5f, center = androidx.compose.ui.geometry.Offset(size.width * 0.85f, size.height * 0.2f))
                        drawCircle(Brush.radialGradient(listOf(Color(0xAAFF375F), Color.Transparent), center = androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.95f), radius = size.width * 0.45f),
                            radius = size.width * 0.45f, center = androidx.compose.ui.geometry.Offset(size.width * 0.15f, size.height * 0.95f))
                    }
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 22.dp).size(96.dp).liquidGlass(CircleShape, shadow = false),
                        contentAlignment = Alignment.Center,
                    ) { Icon(TraceIcons.Lens, null, tint = Color.White, modifier = Modifier.size(44.dp)) }
                    Column(Modifier.padding(start = 22.dp, top = 24.dp)) {
                        Text("REVERSE IMAGE SEARCH", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
                        Text("Where is this\npicture from?", color = Color.White, fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp).height(52.dp).liquidGlass(CircleShape, shadow = false),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(TraceIcons.Gallery, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choose Photo", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                val recent = Store.history.take(10)
                if (recent.isNotEmpty()) {
                    IosHeader("Recent", act.history)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        recent.forEach { item ->
                            Column(
                                Modifier.width(164.dp).clip(RoundedCornerShape(24.dp)).combinedClickable(
                                    onClickLabel = "Search again", onLongClickLabel = "More options",
                                    onLongClick = { haptics.longPress(); menuFor = item },
                                ) { haptics.tap(); act.openHistory(item) },
                            ) {
                                HistoryThumb(item, Modifier.fillMaxWidth().height(218.dp), RoundedCornerShape(24.dp))
                                Text(itemTitle(item), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                                Text(timeAgo(item.time), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                            }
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
                                FavoriteThumb(favs.first(), Modifier.fillMaxWidth().height(76.dp), RoundedCornerShape(14.dp))
                                Text(name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                                Text(if (favs.size == 1) "1 item" else "${favs.size} items", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
                if (recent.size < 3) PxTip()
            }
            if (!searchOpen) IosTabBar(0, act, Pair(Icons.Default.Home, "Home"), { searchOpen = true })
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = searchOpen,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                androidx.compose.animation.scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 400f), initialScale = 0.94f),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) +
                androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(160), targetScale = 0.96f),
        ) { GlassSearchTab(s, act, ui) { searchOpen = false } }
        menuFor?.let { item -> GlassMenu(item, act, onDismiss = { menuFor = null }) }
        if (sheet) IosSheet({ sheet = false }, act, ui)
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

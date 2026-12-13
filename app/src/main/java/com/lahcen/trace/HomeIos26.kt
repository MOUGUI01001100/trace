@file:OptIn(ExperimentalMaterial3Api::class)

package com.lahcen.trace

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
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
        dark -> Color.White.copy(alpha = if (blur) 0.08f else 0.13f)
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
    return m.border(1.dp, edge, shape)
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
                    Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(if (on) Ink.copy(alpha = 0.10f) else Color.Transparent)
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

/** I1 · Floating tab bar: big title, a photo card with "Choose a photo", recent grid, glass tab bar. */
@Composable
fun HomeIosTabs(s: HomeState, act: HomeActions, ui: HomeUi) {
    var sheet by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    IosHome(s, act) {
        Column(
            Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Person, "Settings", act.settings) }
            LargeTitle(Remote.config.text("homeTitle", "Trace"), Modifier.padding(start = 4.dp))
            HomeNotices(s, act)
            Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(34.dp)).background(Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF7C3AED), Color(0xFFDB2777))))) {
                Store.history.firstOrNull()?.let { HistoryThumb(it, Modifier.fillMaxSize(), RoundedCornerShape(34.dp)) }
                Text("Where does this\npicture come from?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont,
                    modifier = Modifier.padding(18.dp))
                GlassCapsule("Choose a photo", TraceIcons.Gallery, act.gallery, Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp), height = 52.dp)
            }
            val recent = Store.history.drop(1).take(10)
            if (recent.isNotEmpty()) {
                Row(Modifier.clickable { haptics.tap(); act.history() }.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
                }
                RecentGrid(act, columns = 2, limit = 10, shape = RoundedCornerShape(26.dp))
            }
        }
        IosTabBar(0, act, Pair(TraceIcons.Lens, "Home"), { sheet = true })
        if (sheet) IosSheet({ sheet = false }, act, ui)
    }
}

/** I2 · Library: your searches edge to edge; Recent / Saved switch and one + at the bottom. */
@Composable
fun HomeIosLibrary(s: HomeState, act: HomeActions, ui: HomeUi) {
    var sheet by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val haptics = rememberHaptics()
    IosHome(s, act) {
        val cells: List<Any> = if (tab == 0) Store.history.take(60) else Store.favorites.take(60)
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
            Spacer(Modifier.statusBarsPadding().height(120.dp))
            if (cells.isEmpty()) {
                PxEmptyIos(if (tab == 0) "Tap + to search your first picture" else "Results you save show up here")
            }
            cells.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(bottom = 2.dp)) {
                    row.forEach { c ->
                        val m = Modifier.weight(1f).aspectRatio(0.78f)
                        when (c) {
                            is HistoryItem -> HistoryThumb(c, m.clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(c) }, RoundedCornerShape(0.dp))
                            is Favorite -> FavoriteThumb(c, m.clickable(onClickLabel = "Open saved") { haptics.tap(); act.favorites() }, RoundedCornerShape(0.dp))
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        // Title over a fade
        Box(Modifier.fillMaxWidth().height(190.dp).background(Brush.verticalGradient(listOf(Bg.copy(alpha = 0.92f), Bg.copy(alpha = 0f)))))
        Floating {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                LargeTitle("Library")
                val today = Store.history.count { DateUtils.isToday(it.time) }
                Text("${Store.history.size} searches · $today today", color = Muted, fontSize = 15.sp)
            }
            GlassCircle(Icons.Default.Person, "Settings", act.settings)
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).height(54.dp).liquidGlass(CircleShape).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Recent", "Saved").forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(if (tab == i) Ink.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable(onClickLabel = l) { haptics.tick(); tab = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(l, color = if (tab == i) Ink else Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            GlassCircle(Icons.Default.Add, "New search", { sheet = true }, 54.dp, tinted = true)
        }
        }
        if (sheet) IosSheet({ sheet = false }, act, ui)
    }
}

@Composable
private fun PxEmptyIos(text: String) {
    Box(Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 120.dp).clip(RoundedCornerShape(26.dp)).background(GroupBg), contentAlignment = Alignment.Center) {
        Text(text, color = Muted, fontSize = 15.sp)
    }
}

/** I3 · Circle & search: home is a big glass-framed invitation; picking goes straight to the full-screen circle view. */
@Composable
fun HomeIosCircle(s: HomeState, act: HomeActions, ui: HomeUi) {
    IosHome(s, act) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1A3A), Bg, Bg))))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LargeTitle("Trace", Modifier.weight(1f).padding(start = 4.dp))
                Row(Modifier.liquidGlass(CircleShape).padding(horizontal = 4.dp)) {
                    IosBarIcon(TraceIcons.History, "History", act.history)
                    IosBarIcon(TraceIcons.Bookmark, "Saved", act.favorites)
                    IosBarIcon(Icons.Default.Person, "Settings", act.settings)
                }
            }
            HomeNotices(s, act)
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(40.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF5AC8FA), Color(0xFFBF5AF2), Color(0xFFFF375F), Color(0xFFFF9F0A))))
                    .padding(3.dp).clip(RoundedCornerShape(37.dp)).background(Bg),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(TraceIcons.Lens, null, tint = Ink, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(18.dp))
                    Text("Circle anything", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont)
                    Text("Pick a photo, draw around what you want, and Trace finds where it comes from.",
                        color = Muted, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                }
            }
            GlassCapsule("Choose a photo", TraceIcons.Gallery, act.gallery, Modifier.fillMaxWidth(), tinted = true, height = 58.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCapsule("Camera", TraceIcons.Camera, act.camera, Modifier.weight(1f), height = 48.dp)
                GlassCapsule("Link", TraceIcons.Link, ui.askLink, Modifier.weight(1f), height = 48.dp)
            }
        }
    }
}

/** I4 · Glass sheet: your last find on top, the "New Search" list always open below. */
@Composable
fun HomeIosSheet(s: HomeState, act: HomeActions, ui: HomeUi) {
    IosHome(s, act) {
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState())) {
            Column(Modifier.statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LargeTitle("Trace", Modifier.weight(1f).padding(start = 4.dp))
                    GlassCircle(TraceIcons.History, "History", act.history)
                    Spacer(Modifier.width(10.dp))
                    GlassCircle(Icons.Default.Person, "Settings", act.settings)
                }
                HomeNotices(s, act)
                val last = Store.history.firstOrNull()
                if (last != null) HistoryThumb(last, Modifier.fillMaxWidth().height(200.dp).clickable { act.openHistory(last) }, RoundedCornerShape(30.dp))
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp).navigationBarsPadding().padding(bottom = 8.dp)
                    .liquidGlass(RoundedCornerShape(44.dp)).background(SheetBg.copy(alpha = 0.55f)).padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(5.dp).clip(CircleShape).background(Muted.copy(alpha = 0.5f)))
                Text("New Search", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 16.dp))
                IosSourceGroups(act, ui)
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(GroupBg)) {
                    IosRow(TraceIcons.Bookmark, Color(0xFFFF9F0A), "Saved", "${Store.favorites.size} results", act.favorites, false)
                }
            }
        }
    }
}

/** I5 · Today: date, widgets with real numbers, Control Center style buttons, glass tab bar. */
@Composable
fun HomeIosToday(s: HomeState, act: HomeActions, ui: HomeUi) {
    var sheet by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    IosHome(s, act) {
        if (Palette.dark) Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1A2A4A), Color.Black), radius = 1400f, center = androidx.compose.ui.geometry.Offset(150f, 0f))))
        Column(
            Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { GlassCircle(Icons.Default.Person, "Settings", act.settings) }
            Column(Modifier.padding(start = 4.dp)) {
                Text(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date()).uppercase(), color = Muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                LargeTitle("Today")
            }
            HomeNotices(s, act)
            val last = Store.history.firstOrNull()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).height(324.dp).clip(RoundedCornerShape(30.dp)).background(GroupBg)
                    .clickable(enabled = last != null) { last?.let { haptics.tap(); act.openHistory(it) } }) {
                    if (last != null) HistoryThumb(last, Modifier.fillMaxSize(), RoundedCornerShape(30.dp))
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).liquidGlass(RoundedCornerShape(22.dp), shadow = false).padding(12.dp)) {
                        Text("LAST FIND", color = if (last != null) Color.White.copy(alpha = 0.75f) else Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(last?.let { itemTitle(it) } ?: "Nothing yet", color = if (last != null) Color.White else Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(last?.let { timeAgo(it.time) } ?: "Your last search shows here", color = if (last != null) Color.White.copy(alpha = 0.75f) else Muted, fontSize = 13.sp)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IosStat(Icons.Default.Star, Color(0xFFFFD60A), "${todayCount()}", "searches today", act.history)
                    IosStat(TraceIcons.Bookmark, Color(0xFFFF9F0A), "${Store.favorites.size}", "saved results", act.favorites)
                }
            }
            Text("Start a search", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IosControl(TraceIcons.Camera, "Camera", act.camera)
                IosControl(TraceIcons.Gallery, "Photos", act.gallery)
                IosControl(TraceIcons.Screenshot, "Screenshot", act.screenshot)
                IosControl(TraceIcons.Link, "Link", ui.askLink)
            }
        }
        IosTabBar(0, act, Pair(Icons.Default.Star, "Today"), { sheet = true })
        if (sheet) IosSheet({ sheet = false }, act, ui)
    }
}

@Composable
private fun IosStat(icon: ImageVector, tint: Color, value: String, label: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxWidth().height(156.dp).liquidGlass(RoundedCornerShape(30.dp), shadow = false).clickable(onClickLabel = label) { haptics.tap(); onClick() }.padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Column {
            Text(value, color = Ink, fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, lineHeight = 40.sp)
            Text(label, color = Muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun IosControl(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassCircle(icon, label, onClick, 68.dp)
        Spacer(Modifier.height(7.dp))
        Text(label, color = Muted, fontSize = 12.sp)
    }
}

/** I6 · Results grid: past searches as cards, a glass filter on top, one glass toolbar at the bottom. */
@Composable
fun HomeIosGrid(s: HomeState, act: HomeActions, ui: HomeUi) {
    var sheet by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val haptics = rememberHaptics()
    IosHome(s, act) {
        val items = Store.history.filter { when (tab) { 1 -> it.photoPath != null; 2 -> it.link != null; else -> true } }.take(30)
        Column(Modifier.fillMaxSize().glassSource().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 120.dp)) {
            Spacer(Modifier.statusBarsPadding().height(118.dp))
            HomeNotices(s, act, Modifier.padding(bottom = 12.dp))
            if (items.isEmpty()) PxEmptyIos("Your searches show up here as cards")
            items.chunked(2).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                    row.forEachIndexed { c, item ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }) {
                            HistoryThumb(item, Modifier.fillMaxWidth().height(if ((r + c) % 2 == 0) 190.dp else 150.dp), RoundedCornerShape(22.dp))
                            Text(itemTitle(item), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                            Text(timeAgo(item.time), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(200.dp).background(Brush.verticalGradient(0.55f to Bg, 1f to Bg.copy(alpha = 0f))))
        Floating {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LargeTitle("Searches", Modifier.weight(1f).padding(start = 4.dp))
                GlassCircle(Icons.Default.Person, "Settings", act.settings)
            }
            Row(Modifier.fillMaxWidth().height(40.dp).liquidGlass(CircleShape, shadow = false).padding(3.dp)) {
                listOf("All", "Photos", "Links").forEachIndexed { i, l ->
                    Box(
                        Modifier.weight(1f).fillMaxSize().clip(CircleShape).background(if (tab == i) Ink.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable(onClickLabel = l) { haptics.tick(); tab = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(l, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircle(TraceIcons.Bookmark, "Saved", act.favorites, 54.dp)
            GlassCapsule("New search", TraceIcons.Lens, { sheet = true }, Modifier.weight(1f), tinted = true)
            GlassCircle(TraceIcons.History, "All history", act.history, 54.dp)
        }
        }
        if (sheet) IosSheet({ sheet = false }, act, ui)
    }
}

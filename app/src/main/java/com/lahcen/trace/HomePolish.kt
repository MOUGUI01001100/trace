package com.lahcen.trace

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

// Polish set — styles 5–10 (A1–A6): refined versions of "One big button", all with Home / History / Saved.

/** Common frame: scrolling content above the Material 3 navigation bar, plus the source sheet. */
@Composable
private fun PolishFrame(
    s: HomeState, act: HomeActions, ui: HomeUi,
    overlay: @Composable (openSheet: () -> Unit) -> Unit = {},
    content: @Composable ColumnScope.(openSheet: () -> Unit) -> Unit,
) {
    var sheet by remember { mutableStateOf(false) }
    val open = { sheet = true }
    PxHome(s, act) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) { content(open) }
                overlay(open)
            }
            CleanNavBar(0, act)
        }
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** Recent searches with names, or nothing before the first search. */
@Composable
private fun NamedRecent(act: HomeActions, count: Int = 3, right: String? = null) {
    val recent = Store.history.take(count)
    if (recent.isEmpty()) return
    PxSection("Recent", right)
    PxRecentList(act, items = recent)
}

private fun todayLine(): String {
    val t = todayCount()
    return if (t == 0) "Nothing searched yet today" else if (t == 1) "1 search today" else "$t searches today"
}

/** A1 · Hero + quick row: "Pick a photo" hero, then Camera | Screenshot | Link as one connected group. */
@Composable
fun HomePlHero(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PolishFrame(s, act, ui) { open ->
        PxTop(Remote.config.text("homeTitle", "Trace"), act, saved = false)
        HomeNotices(s, act)
        Row(
            Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(40.dp)).background(cs.primaryContainer)
                .clickable(onClickLabel = "Pick a photo") { haptics.success(); act.gallery() }.padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(88.dp).clip(morphShape(0.35f)).background(cs.primary), contentAlignment = Alignment.Center) {
                Icon(TraceIcons.Gallery, null, tint = cs.onPrimary, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.width(20.dp))
            Column {
                Text("Pick a photo", color = cs.onPrimaryContainer, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Then circle what to search", color = cs.onPrimaryContainer.copy(alpha = 0.85f), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        ButtonGroup(listOf("Camera", "Screenshot", "Link"), null,
            { haptics.tap(); when (it) { 0 -> act.camera(); 1 -> act.screenshot(); else -> ui.askLink() } },
            icons = listOf(TraceIcons.Camera, TraceIcons.Screenshot, TraceIcons.Link))
        NamedRecent(act)
    }
}

/** A2 · Search bar first: logo, one big search pill (camera inside), round shortcuts, recent carousel. */
@Composable
fun HomePlSearch(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PolishFrame(s, act, ui) { open ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SpringIcon(Icons.Default.Settings, "Settings", { haptics.tap(); act.settings() }, cs.onSecondaryContainer, cs.secondaryContainer)
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(color = cs.primary)) { append("T") }
                append("race")
            }, color = cs.onSurface, fontSize = 46.sp, fontWeight = FontWeight.Bold)
            Text("Find where any image comes from", color = cs.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
        HomeNotices(s, act)
        Row(
            Modifier.fillMaxWidth().height(64.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                .clickable(onClickLabel = "Search with an image") { haptics.tap(); open() }.padding(start = 22.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(TraceIcons.Lens, null, tint = cs.primary)
            Spacer(Modifier.width(14.dp))
            Text("Search with an image", color = cs.onSurfaceVariant, fontSize = 17.sp, modifier = Modifier.weight(1f))
            SpringIcon(TraceIcons.Camera, "Camera", { haptics.tap(); act.camera() }, cs.onPrimaryContainer, cs.primaryContainer, 44.dp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Shortcut(TraceIcons.Gallery, "Photos", act.gallery)
            Shortcut(TraceIcons.Screenshot, "Screenshot", act.screenshot)
            Shortcut(TraceIcons.Link, "Link", ui.askLink)
            Shortcut(TraceIcons.Video, "Video", act.video)
        }
        val recent = Store.history.take(8)
        if (recent.isNotEmpty()) {
            PxSection("Recent")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEachIndexed { i, item ->
                    val w = when (i) { 0 -> 200.dp; 1 -> 100.dp; else -> 56.dp }
                    Box(Modifier.width(w).height(200.dp).clip(RoundedCornerShape(if (i < 2) 28.dp else 22.dp))
                        .clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }) {
                        HistoryThumb(item, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
                        if (i == 0) {
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color(0xA6000000))))
                            Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                                Text(itemTitle(item), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(timeAgo(item.time), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Shortcut(icon: ImageVector, label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(cs.secondaryContainer)
                .clickable(onClickLabel = label) { haptics.tap(); onClick() },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = cs.onSecondaryContainer, modifier = Modifier.size(26.dp)) }
        Text(label, color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** A3 · Split button: greeting, a collage of your searches, "Pick a photo" with a ▾ for every other way. */
@Composable
fun HomePlSplit(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PolishFrame(s, act, ui) { open ->
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greet = when (hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; else -> "Good evening" }
        PxTop("What are we tracing?", act, subtitle = greet, saved = false, size = 28)
        HomeNotices(s, act)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(cs.surfaceContainerLow).padding(20.dp)) {
            val pics = Store.history.filter { it.photoPath != null }.take(3)
            Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CollageCell(pics.getOrNull(0), act, Modifier.weight(1.4f).fillMaxHeight(), RoundedCornerShape(28.dp, 10.dp, 10.dp, 28.dp), cs.primaryContainer)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CollageCell(pics.getOrNull(1), act, Modifier.weight(1f).fillMaxWidth(), RoundedCornerShape(10.dp, 28.dp, 10.dp, 10.dp), cs.tertiaryContainer)
                    CollageCell(pics.getOrNull(2), act, Modifier.weight(1f).fillMaxWidth(), RoundedCornerShape(10.dp, 10.dp, 28.dp, 10.dp), cs.secondaryContainer)
                }
            }
            Text("Circle anything in a photo and see where it appears online.", color = cs.onSurfaceVariant, fontSize = 15.sp, lineHeight = 21.sp,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp, 6.dp, 6.dp, 28.dp)).background(cs.primary)
                        .clickable(onClickLabel = "Pick a photo") { haptics.success(); act.gallery() },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(TraceIcons.Gallery, null, tint = cs.onPrimary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Pick a photo", color = cs.onPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(6.dp, 28.dp, 28.dp, 6.dp)).background(cs.primary)
                        .clickable(onClickLabel = "More ways to search") { haptics.tap(); open() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.KeyboardArrowDown, null, tint = cs.onPrimary) }
            }
        }
        NamedRecent(act, 2, todayLine())
    }
}

@Composable
private fun CollageCell(item: HistoryItem?, act: HomeActions, modifier: Modifier, shape: RoundedCornerShape, empty: Color) {
    val haptics = rememberHaptics()
    if (item != null) HistoryThumb(item, modifier.clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, shape)
    else Box(modifier.clip(shape).background(empty))
}

/** A4 · Floating toolbar: a big "Circle to search" card, recent row, and a floating toolbar for the other sources. */
@Composable
fun HomePlToolbar(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PolishFrame(s, act, ui, overlay = {
        Box(Modifier.fillMaxSize()) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).shadow(10.dp, CircleShape)
                    .height(64.dp).clip(CircleShape).background(cs.surfaceContainerHighest).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    HomeAction("Camera", TraceIcons.Camera, act.camera), HomeAction("Screenshot", TraceIcons.Screenshot, act.screenshot),
                    HomeAction("Link", TraceIcons.Link, ui.askLink), HomeAction("Video frame", TraceIcons.Video, act.video),
                    HomeAction("Several photos", TraceIcons.Batch, act.batch),
                ).forEach { a -> SpringIcon(a.icon, a.label, { haptics.tap(); a.onClick() }, cs.onSurface, Color.Transparent) }
            }
        }
    }) { _ ->
        PxTop(Remote.config.text("homeTitle", "Trace"), act, saved = false)
        HomeNotices(s, act)
        val last = Store.history.firstOrNull { it.photoPath != null }
        Box(
            Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(40.dp))
                .background(Brush.linearGradient(listOf(cs.primaryContainer, cs.tertiaryContainer)))
                .clickable(onClickLabel = "Circle to search") { haptics.success(); act.gallery() },
        ) {
            if (last != null) HistoryThumb(last, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color(0xD90A0E1E))))
            Icon(TraceIcons.Lens, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.align(Alignment.Center).size(64.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(22.dp)) {
                Text("Circle to search", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Pick a photo and draw around anything", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        val recent = Store.history.take(3)
        if (recent.isNotEmpty()) {
            PxSection("Recent")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { item ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }) {
                        HistoryThumb(item, Modifier.fillMaxWidth().height(104.dp), RoundedCornerShape(24.dp))
                        Text(itemTitle(item), color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp))
                    }
                }
                repeat(3 - recent.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A5 · Expressive tiles: Photos, Camera, Screenshot in three shapes and colours, a link bar, then recent. */
@Composable
fun HomePlTiles(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PolishFrame(s, act, ui) { _ ->
        PxTop(Remote.config.text("homeTitle", "Trace"), act, saved = false)
        HomeNotices(s, act)
        Row(Modifier.fillMaxWidth().height(268.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShapeTile(TraceIcons.Gallery, "Photos", "Pick & circle", cs.primaryContainer, cs.onPrimaryContainer,
                RoundedCornerShape(40.dp, 40.dp, 12.dp, 40.dp), act.gallery, Modifier.weight(1.25f).fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShapeTile(TraceIcons.Camera, "Camera", "Point at it", cs.tertiaryContainer, cs.onTertiaryContainer,
                    RoundedCornerShape(40.dp, 40.dp, 40.dp, 12.dp), act.camera, Modifier.weight(1f).fillMaxWidth())
                ShapeTile(TraceIcons.Screenshot, "Screenshot", "Latest one", cs.secondaryContainer, cs.onSecondaryContainer,
                    RoundedCornerShape(12.dp, 40.dp, 40.dp, 40.dp), act.screenshot, Modifier.weight(1f).fillMaxWidth())
            }
        }
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(TraceIcons.Link, null, tint = cs.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text("Paste an image link", color = cs.onSurfaceVariant, fontSize = 15.sp)
        }
        NamedRecent(act, 2, todayLine())
    }
}

@Composable
private fun ShapeTile(icon: ImageVector, title: String, sub: String, bg: Color, fg: Color, shape: RoundedCornerShape, onClick: () -> Unit, modifier: Modifier) {
    val haptics = rememberHaptics()
    Column(
        modifier.clip(shape).background(bg).clickable(onClickLabel = title) { haptics.tap(); onClick() }.padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(28.dp))
        Column {
            Text(title, color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = fg.copy(alpha = 0.8f), fontSize = 13.sp)
        }
    }
}

/** A6 · List + big FAB: big title with today's numbers, filter chips, a dated list, one large "Search image" button. */
@Composable
fun HomePlList(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var filter by remember { mutableIntStateOf(0) }
    PolishFrame(s, act, ui, overlay = { open ->
        Box(Modifier.fillMaxSize()) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(16.dp).shadow(10.dp, RoundedCornerShape(24.dp)).height(80.dp)
                    .clip(RoundedCornerShape(24.dp)).background(cs.primaryContainer)
                    .clickable(onClickLabel = "Search image") { haptics.success(); open() }.padding(start = 24.dp, end = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(TraceIcons.Lens, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Text("Search image", color = cs.onPrimaryContainer, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }) { _ ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SpringIcon(Icons.Default.Settings, "Settings", { haptics.tap(); act.settings() }, cs.onSurface, Color.Transparent)
        }
        Column(Modifier.padding(start = 8.dp, top = 12.dp)) {
            Text(Remote.config.text("homeTitle", "Trace"), color = cs.onSurface, fontSize = 46.sp, fontWeight = FontWeight.Bold, lineHeight = 48.sp)
            Text("${todayLine()} · ${Store.favorites.size} saved", color = cs.onSurfaceVariant, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
        }
        HomeNotices(s, act)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Photos", "Links").forEachIndexed { i, l ->
                val on = filter == i
                Box(
                    Modifier.height(36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) cs.secondaryContainer else Color.Transparent)
                        .then(if (on) Modifier else Modifier.border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp)))
                        .clickable(onClickLabel = l) { haptics.tick(); filter = i }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(l, color = if (on) cs.onSecondaryContainer else cs.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        val items = Store.history.filter { when (filter) { 1 -> it.photoPath != null; 2 -> it.link != null; else -> true } }.take(30)
        if (items.isEmpty()) PxEmpty("Tap Search image to start")
        val day = 24 * 60 * 60 * 1000L
        val groups = items.groupBy {
            when {
                DateUtils.isToday(it.time) -> "Today"
                DateUtils.isToday(it.time + day) -> "Yesterday"
                else -> "Earlier"
            }
        }
        listOf("Today", "Yesterday", "Earlier").forEach { g ->
            groups[g]?.let { list ->
                Text(g, color = cs.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
                PxRecentList(act, items = list)
            }
        }
    }
}

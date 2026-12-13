package com.lahcen.trace

import android.text.format.DateUtils
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

// Material You — styles 23–28 (M1–M6).

/** A history photo with its title and time over a soft dark gradient. */
@Composable
private fun LabeledThumb(item: HistoryItem, act: HomeActions, modifier: Modifier, radius: Int = 28) {
    val haptics = rememberHaptics()
    Box(modifier.clip(RoundedCornerShape(radius.dp)).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }) {
        HistoryThumb(item, Modifier.fillMaxSize(), RoundedCornerShape(radius.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color(0xB3000000))))
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(itemTitle(item), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(timeAgo(item.time), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
        }
    }
}

/** M1 · Discover feed: your last find up top, earlier ones as a feed, one "New search" button. */
@Composable
fun HomeMyDiscover(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var sheet by remember { mutableStateOf(false) }
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PxTop("Discover", act, subtitle = null)
            HomeNotices(s, act)
            val items = Store.history.take(9)
            val last = items.firstOrNull()
            if (last == null) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(cs.primaryContainer).padding(24.dp)) {
                    Text("Find where any picture comes from", color = cs.onPrimaryContainer, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Tap New search to start. Your finds will build up here.", color = cs.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
            } else {
                Text("YOUR LAST FIND", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 8.dp))
                LabeledThumb(last, act, Modifier.fillMaxWidth().height(260.dp), 36)
                if (items.size > 1) {
                    PxSection("Earlier", "See all", act.history)
                    items.drop(1).chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { LabeledThumb(it, act, Modifier.weight(1f).height(180.dp)) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            text = { Text("New search", fontWeight = FontWeight.SemiBold) },
            icon = { Icon(TraceIcons.Lens, null) },
            onClick = { haptics.tap(); sheet = true },
            containerColor = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
        )
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** M2 · FAB menu: a calm home with recent searches; every way to search lives in the FAB menu. */
@Composable
fun HomeMyFab(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PxTop("Trace", act)
            HomeNotices(s, act)
            val items = Store.history.take(12)
            if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 360.dp).clip(RoundedCornerShape(36.dp)).background(cs.surfaceContainerLow).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(96.dp).clip(morphShape(0.4f)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(TraceIcons.Lens, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(40.dp))
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Tap + to start a search", color = cs.onSurface, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("Camera, gallery, video, link or several photos", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                }
            } else {
                PxSection("Recent", "See all", act.history)
                RecentGrid(act, columns = 2, limit = 12, shape = RoundedCornerShape(28.dp))
            }
        }
        FabMenu(
            listOf(
                HomeAction("Camera", TraceIcons.Camera, act.camera),
                HomeAction("Gallery", TraceIcons.Gallery, act.gallery),
                HomeAction("Video frame", TraceIcons.Video, act.video),
                HomeAction("Paste link", TraceIcons.Link, ui.askLink),
                HomeAction("Several photos", TraceIcons.Batch, act.batch),
            ),
        )
    }
}

/** M3 · Tabs & list: All / Photos / Links / Saved as tabs, a clear dated list, one FAB. */
@Composable
fun HomeMyTabs(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf(false) }
    PxHome(s, act) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                PxTop("Your finds", act, subtitle = null, saved = false)
                HomeNotices(s, act, Modifier.padding(top = 12.dp))
            }
            val tabs = listOf("All", "Photos", "Links", "Saved")
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                tabs.forEachIndexed { i, t ->
                    val on = tab == i
                    Column(
                        Modifier.weight(1f).clickable(onClickLabel = t) { haptics.tick(); tab = i }.padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(t, color = if (on) cs.primary else cs.onSurfaceVariant, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.width(if (on) 40.dp else 0.dp).height(3.dp).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(cs.primary))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outlineVariant))
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (tab == 3) {
                    val favs = Store.favorites
                    if (favs.isEmpty()) PxEmpty("Results you save show up here")
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        favs.take(30).forEachIndexed { i, f ->
                            Row(
                                Modifier.fillMaxWidth().clip(segmentShape(i, favs.size.coerceAtMost(30), 24.dp, 6.dp)).background(cs.surfaceContainer)
                                    .clickable(onClickLabel = "Open saved") { haptics.tap(); act.favorites() }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FavoriteThumb(f, Modifier.size(52.dp), RoundedCornerShape(14.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(f.title, color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${f.collection} · ${f.engine}", color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                } else {
                    val items = Store.history.filter { when (tab) { 1 -> it.photoPath != null; 2 -> it.link != null; else -> true } }.take(40)
                    if (items.isEmpty()) PxEmpty()
                    val (today, earlier) = items.partition { DateUtils.isToday(it.time) }
                    if (today.isNotEmpty()) { PxSection("Today"); PxRecentList(act, items = today) }
                    if (earlier.isNotEmpty()) { PxSection("Earlier"); PxRecentList(act, items = earlier) }
                }
            }
        }
        ExtendedFloatingActionButton(
            text = { Text("Search image", fontWeight = FontWeight.SemiBold) },
            icon = { Icon(TraceIcons.Lens, null) },
            onClick = { haptics.tap(); sheet = true },
            containerColor = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
        )
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** M4 · Carousel: a big hero carousel of recent searches, then three connected start buttons. */
@Composable
fun HomeMyCarousel(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PxTop("Trace", act, history = true)
            HomeNotices(s, act)
            val items = Store.history.take(10)
            if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(36.dp)).background(cs.surfaceContainer).padding(28.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text("Your searches appear here", color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Swipe back through them and tap one to search again.", color = cs.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                }
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEachIndexed { i, item ->
                        val w = when (i) { 0 -> 260.dp; 1 -> 120.dp; else -> 64.dp }
                        if (i == 0) LabeledThumb(item, act, Modifier.width(w).height(380.dp), 36)
                        else HistoryThumb(item, Modifier.width(w).height(380.dp).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(if (i == 1) 32.dp else 24.dp))
                    }
                }
            }
            Text("Start a new search", color = cs.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
            ButtonGroup(listOf("Gallery", "Camera", "Link"), null,
                { haptics.tap(); when (it) { 0 -> act.gallery(); 1 -> act.camera(); else -> ui.askLink() } },
                icons = listOf(TraceIcons.Gallery, TraceIcons.Camera, TraceIcons.Link))
        }
    }
}

/** M5 · Your week: real numbers from your history, a 7-day chart, and two big ways to start. */
@Composable
fun HomeMyWeek(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PxTop("Your week", act, subtitle = "Trace", saved = false)
            HomeNotices(s, act)
            // Searches per day, oldest first, today last.
            val day = 24 * 60 * 60 * 1000L
            val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            val todayStart = cal.timeInMillis
            val counts = (6 downTo 0).map { back ->
                val start = todayStart - back * day
                Store.history.count { it.time >= start && it.time < start + day }
            }
            val total = counts.sum()
            val names = (6 downTo 0).map { back ->
                Calendar.getInstance().apply { timeInMillis = todayStart - back * day }
                    .getDisplayName(Calendar.DAY_OF_WEEK, Calendar.NARROW_FORMAT, java.util.Locale.getDefault()) ?: ""
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(cs.primaryContainer).padding(22.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$total", color = cs.onPrimaryContainer, fontSize = 64.sp, fontWeight = FontWeight.Bold, lineHeight = 64.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (total == 1) "search\nthis week" else "searches\nthis week", color = cs.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
                Spacer(Modifier.height(18.dp))
                val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
                Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    counts.forEachIndexed { i, c ->
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Box(
                                Modifier.fillMaxWidth().height((8 + 72 * c / max).dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (i == 6) cs.primary else cs.onPrimaryContainer.copy(alpha = 0.25f)),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(names[i], color = cs.onPrimaryContainer.copy(alpha = if (i == 6) 1f else 0.7f), fontSize = 12.sp, fontWeight = if (i == 6) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SourceTile(Source(TraceIcons.History, "Today", "${counts.last()} searches", act.history), act.history, Modifier.weight(1f), height = 104.dp)
                SourceTile(Source(TraceIcons.Bookmark, "Saved", "${Store.favorites.size} results", act.favorites), act.favorites, Modifier.weight(1f), height = 104.dp)
            }
            PxSection("Start a search")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SourceTile(Source(TraceIcons.Camera, "Camera", "Point & circle", act.camera), act.camera, Modifier.weight(1f), cs.secondaryContainer)
                SourceTile(Source(TraceIcons.Gallery, "Gallery", "Pick a photo", act.gallery), act.gallery, Modifier.weight(1f), cs.secondaryContainer)
            }
            Text("Paste a link instead", color = cs.primary, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).clickable { haptics.tap(); ui.askLink() }.padding(horizontal = 16.dp, vertical = 10.dp))
        }
    }
}

/** M6 · Minimal scanner: one ring in the middle opens the camera; that's it. */
@Composable
fun HomeMyScanner(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val tr = rememberInfiniteTransition(label = "scan")
    val spin by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "spin")
    val pulse by tr.animateFloat(0.92f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse")
    PxHome(s, act) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PxTop("Trace", act, subtitle = null, size = 22)
            HomeNotices(s, act, Modifier.padding(top = 12.dp))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(260.dp).clip(CircleShape).clickable(onClickLabel = "Scan with the camera") { haptics.success(); act.camera() },
                contentAlignment = Alignment.Center,
            ) {
                val ring = cs.onSurface
                val accent = cs.tertiaryContainer
                Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                    val r = size.minDimension / 2 * pulse
                    drawCircle(ring.copy(alpha = 0.12f), r)
                    drawCircle(ring.copy(alpha = 0.5f), r, style = Stroke(2.dp.toPx()))
                    drawArc(
                        accent, spin, 70f, false,
                        topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2),
                        style = Stroke(6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(TraceIcons.Lens, null, tint = cs.onSurface, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Tap to scan", color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("or choose a photo", color = cs.onSurfaceVariant, fontSize = 15.sp,
                modifier = Modifier.clip(CircleShape).clickable { haptics.tap(); act.gallery() }.padding(horizontal = 16.dp, vertical = 10.dp))
            Spacer(Modifier.weight(1f))
            val recent = Store.history.take(4)
            if (recent.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    recent.forEach { item ->
                        HistoryThumb(item, Modifier.size(52.dp).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(16.dp))
                    }
                    Text("All", color = cs.onSurfaceVariant, fontSize = 14.sp,
                        modifier = Modifier.clip(CircleShape).clickable { haptics.tap(); act.history() }.padding(12.dp))
                }
            }
        }
    }
}

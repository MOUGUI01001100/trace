package com.lahcen.trace

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Pixel · Material 3 Expressive — styles 17–22 (P1–P6).

/** P1 · Camera first: a viewfinder, one big shutter, and the other sources as small pills. */
@Composable
fun HomePxCamera(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PxTop("Trace", act, subtitle = null, history = true)
            HomeNotices(s, act)
            // Viewfinder (illustration only; the shutter below is the action)
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(40.dp)).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                Icon(TraceIcons.Lens, null, tint = cs.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(140.dp))
                Text("Point at anything", color = cs.onSurfaceVariant, fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    HomeAction("Gallery", TraceIcons.Gallery, act.gallery), HomeAction("Video frame", TraceIcons.Video, act.video),
                    HomeAction("Link", TraceIcons.Link, ui.askLink), HomeAction("Several", TraceIcons.Batch, act.batch),
                ).forEach { a ->
                    Row(
                        Modifier.height(44.dp).clip(CircleShape).background(cs.surfaceContainerHighest)
                            .clickable(onClickLabel = a.label) { haptics.tap(); a.onClick() }.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(a.icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(a.label, color = cs.onSurface, fontSize = 14.sp)
                    }
                }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(84.dp).clip(CircleShape).background(cs.primary)
                        .clickable(onClickLabel = "Open camera") { haptics.success(); act.camera() },
                    contentAlignment = Alignment.Center,
                ) { Icon(TraceIcons.Camera, null, tint = cs.onPrimary, modifier = Modifier.size(34.dp)) }
            }
        }
    }
}

/** P2 · Photos: filter chips over a grid of everything you searched, one "Circle to search" FAB. */
@Composable
fun HomePxPhotos(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var filter by remember { mutableIntStateOf(0) }
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.weight(1f).height(56.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                        .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(start = 20.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(TraceIcons.Link, null, tint = cs.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text("Paste an image link", color = cs.onSurfaceVariant, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    SpringIcon(TraceIcons.Camera, "Camera", { haptics.tap(); act.camera() }, cs.onSurfaceVariant, Color.Transparent, 44.dp)
                }
                SpringIcon(Icons.Default.Settings, "Settings",
                    { haptics.tap(); act.settings() }, cs.onSecondaryContainer, cs.secondaryContainer)
            }
            HomeNotices(s, act)
            val labels = listOf("All", "Photos", "Links", "Saved")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, l ->
                    FilterChip(
                        selected = filter == i, onClick = { haptics.tick(); filter = i }, label = { Text(l) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.secondaryContainer, selectedLabelColor = cs.onSecondaryContainer),
                    )
                }
            }
            if (filter == 3) {
                val favs = Store.favorites
                PxSection("Saved", if (favs.isEmpty()) null else "Open", act.favorites)
                if (favs.isEmpty()) PxEmpty("Results you save show up here")
                favs.take(12).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { f -> FavoriteThumb(f, Modifier.weight(1f).aspectRatio(1f).clickable { haptics.tap(); act.favorites() }, RoundedCornerShape(8.dp)) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else {
                val items = Store.history.filter { when (filter) { 1 -> it.photoPath != null; 2 -> it.link != null; else -> true } }
                PxSection(if (todayCount() > 0) "Today · ${todayCount()} searches" else "Your finds", if (items.isEmpty()) null else "History", act.history)
                if (items.isEmpty()) PxEmpty()
                items.take(24).chunked(3).forEachIndexed { r, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEachIndexed { c, item ->
                            val shape = when {
                                r == 0 && c == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                                r == 0 && c == 2 -> RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                                else -> RoundedCornerShape(8.dp)
                            }
                            HistoryThumb(item, Modifier.weight(1f).aspectRatio(1f).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, shape)
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            text = { Text("Circle to search", fontWeight = FontWeight.SemiBold) },
            icon = { Icon(TraceIcons.Lens, null) },
            onClick = { haptics.success(); act.gallery() },
            containerColor = cs.primaryContainer, contentColor = cs.onPrimaryContainer,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
        )
    }
}

/** P3 · Settings style: everything is a clear row in a segmented list. */
@Composable
fun HomePxSettings(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PxTop("Trace", act, subtitle = null, saved = false, size = 40)
            Text("Find where any image comes from", color = cs.onSurfaceVariant, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                    .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(14.dp))
                Text("Paste an image link", color = cs.onSurfaceVariant, fontSize = 16.sp)
            }
            HomeNotices(s, act)
            PxSection("Start a search")
            SegmentGroup {
                SegmentRow(TraceIcons.Camera, "Camera", "Point at anything", 0, 5, act.camera)
                SegmentRow(TraceIcons.Gallery, "Gallery", "Pick a photo, then circle it", 1, 5, act.gallery)
                SegmentRow(TraceIcons.Screenshot, "Screenshot", "Your latest one, ready to crop", 2, 5, act.screenshot,
                    iconColor = cs.onTertiaryContainer, iconBg = cs.tertiaryContainer)
                SegmentRow(TraceIcons.Video, "Video frame", "Scrub to a moment", 3, 5, act.video,
                    iconColor = cs.onSecondaryContainer, iconBg = cs.secondaryContainer)
                SegmentRow(TraceIcons.Batch, "Several photos", "Up to 10 at once", 4, 5, act.batch,
                    iconColor = cs.onSecondaryContainer, iconBg = cs.secondaryContainer)
            }
            PxSection("Your finds")
            SegmentGroup {
                val today = todayCount()
                SegmentRow(TraceIcons.History, "History",
                    if (today > 0) "$today searches today" else "${Store.history.size} searches", 0, 2, act.history)
                SegmentRow(TraceIcons.Bookmark, "Saved",
                    "${Store.favorites.size} saved · ${Store.favorites.map { it.collection }.distinct().size} collections", 1, 2, act.favorites,
                    iconColor = cs.onTertiaryContainer, iconBg = cs.tertiaryContainer)
            }
        }
    }
}

/** P4 · Circle to Search: the whole screen is the photo frame; camera and link sit in one bar below. */
@Composable
fun HomePxCircle(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val tr = rememberInfiniteTransition(label = "circle")
    val morph by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "m")
    PxHome(s, act) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PxTop("Trace", act, subtitle = null, history = true, size = 26)
            HomeNotices(s, act)
            Column(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(40.dp)).background(cs.surfaceContainer)
                    .clickable(onClickLabel = "Choose a photo") { haptics.tap(); act.gallery() }.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(132.dp).rotate(morph * 60f).clip(morphShape(morph)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(TraceIcons.Gallery, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(48.dp).rotate(-morph * 60f))
                }
                Spacer(Modifier.height(28.dp))
                Text("Pick a photo, then circle anything", color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("Tap here to choose", color = cs.onSurfaceVariant, fontSize = 15.sp)
            }
            ButtonGroup(listOf("Camera", "Paste link"), null, { haptics.tap(); if (it == 0) act.camera() else ui.askLink() },
                icons = listOf(TraceIcons.Camera, TraceIcons.Link))
        }
    }
}

/** P5 · Expressive: a giant question, five sources in five Material shapes, and the screenshot shortcut. */
@Composable
fun HomePxExpressive(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PxTop("TRACE", act, subtitle = null, history = true, size = 16)
            Text("What's\nthis?", color = cs.onSurface, fontSize = 68.sp, lineHeight = 66.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.padding(start = 8.dp).semantics { heading() })
            Text("Circle it. Tap it. Paste it.", color = cs.onSurfaceVariant, fontSize = 17.sp, modifier = Modifier.padding(start = 8.dp))
            HomeNotices(s, act)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Shaped(haptics, HomeAction("Camera", TraceIcons.Camera, act.camera), morphShape(0f), cs.primary, cs.onPrimary, Modifier.weight(1f).aspectRatio(1f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Shaped(haptics, HomeAction("Gallery", TraceIcons.Gallery, act.gallery), RoundedCornerShape(36.dp), cs.tertiaryContainer, cs.onTertiaryContainer,
                        Modifier.fillMaxWidth().height(96.dp))
                    Shaped(haptics, HomeAction("Video", TraceIcons.Video, act.video), CircleShape, cs.secondaryContainer, cs.onSecondaryContainer,
                        Modifier.fillMaxWidth().height(96.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Shaped(haptics, HomeAction("Link", TraceIcons.Link, ui.askLink), CircleShape, cs.surfaceContainerHighest, cs.onSurface, Modifier.weight(1f).height(80.dp))
                Shaped(haptics, HomeAction("Several", TraceIcons.Batch, act.batch), morphShape(1f), cs.primaryContainer, cs.onPrimaryContainer, Modifier.weight(1f).height(80.dp))
            }
            ExpressiveButton("Search last screenshot", act.screenshot, Modifier.fillMaxWidth(), icon = TraceIcons.Screenshot)
        }
    }
}

/** P6 · At a glance: date, greeting and today's count, then one hero card and four small tiles. */
@Composable
fun HomePxGlance(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val tr = rememberInfiniteTransition(label = "glance")
    val morph by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "m")
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val greet = when (hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; else -> "Good evening" }
            val today = todayCount()
            PxTop(greet, act, subtitle = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date()), saved = false)
            Text(if (today > 0) "You searched $today pictures today" else "Nothing searched yet today",
                color = cs.onSurfaceVariant, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
            HomeNotices(s, act)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(cs.primaryContainer)
                    .clickable(onClickLabel = "Circle to search") { haptics.success(); act.gallery() }.padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Circle to search", color = cs.onPrimaryContainer, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("Pick a photo and draw around anything", color = cs.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Box(Modifier.size(84.dp).rotate(morph * 45f).clip(morphShape(morph)).background(cs.primary), contentAlignment = Alignment.Center) {
                    Icon(TraceIcons.Lens, null, tint = cs.onPrimary, modifier = Modifier.size(36.dp).rotate(-morph * 45f))
                }
            }
            val tiles = listOf(
                Source(TraceIcons.Camera, "Open camera", "Point at anything", act.camera),
                Source(TraceIcons.Video, "Video frame", "Pick a moment", act.video),
                Source(TraceIcons.Link, "Paste link", "From the web", ui.askLink),
                Source(TraceIcons.Bookmark, "Saved", "${Store.favorites.size} results", act.favorites),
            )
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { t -> SourceTile(t, t.onClick, Modifier.weight(1f), height = 110.dp) } }
            }
            val recent = Store.history.take(8)
            if (recent.isNotEmpty()) {
                PxSection("Recent", "See all", act.history)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { item ->
                        HistoryThumb(item, Modifier.size(88.dp).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Shaped(haptics: Haptics, a: HomeAction, shape: androidx.compose.ui.graphics.Shape, bg: Color, fg: Color, modifier: Modifier) {
    Column(
        modifier.clip(shape).background(bg).clickable(onClickLabel = a.label) { haptics.tap(); a.onClick() }.padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(a.icon, null, tint = fg, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(6.dp))
        Text(a.label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

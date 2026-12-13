package com.lahcen.trace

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Clean & simple — styles 29–34 (N1–N6). One clear main action per screen, nothing repeated.

/** N1 · One big button: the whole screen leads to one card, "Search an image". */
@Composable
fun HomeClBig(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var sheet by remember { mutableStateOf(false) }
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PxTop("Trace", act)
            HomeNotices(s, act)
            Column(
                Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(48.dp)).background(cs.primaryContainer)
                    .clickable(onClickLabel = "Search an image") { haptics.success(); sheet = true },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(112.dp).clip(morphShape(0.35f)).background(cs.primary), contentAlignment = Alignment.Center) {
                    Icon(TraceIcons.Lens, null, tint = cs.onPrimary, modifier = Modifier.size(48.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text("Search an image", color = cs.onPrimaryContainer, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Photo, camera, screenshot or link", color = cs.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
            }
            val recent = Store.history.take(3)
            if (recent.isNotEmpty()) {
                PxSection("Recent", "See all", act.history)
                PxRecentList(act, items = recent)
            }
        }
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** N2 · Pick a source: the choices are always on screen, as six big labelled tiles. */
@Composable
fun HomeClSource(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PxTop("Trace", act, history = true)
                HomeNotices(s, act)
                val recent = Store.history.take(8)
                if (recent.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { item ->
                            HistoryThumb(item, Modifier.size(72.dp).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, RoundedCornerShape(22.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(cs.surfaceContainerLow)
                    .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
            ) {
                Text("Search with…", color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 8.dp).semantics { heading() })
                Text("Choose where your image comes from", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 16.dp))
                SourceGrid(act, ui)
            }
        }
    }
}

/** N3 · Search bar: one thick bar is the way in; below, a friendly headline and your recent finds. */
@Composable
fun HomeClSearchBar(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var sheet by remember { mutableStateOf(false) }
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier.weight(1f).height(64.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                        .clickable(onClickLabel = "Search with an image") { haptics.tap(); sheet = true }.padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(TraceIcons.Lens, null, tint = cs.primary)
                    Spacer(Modifier.width(14.dp))
                    Text("Search with an image", color = cs.onSurfaceVariant, fontSize = 17.sp)
                }
                SpringIcon(TraceIcons.Bookmark, "Saved", { haptics.tap(); act.favorites() }, cs.onSurfaceVariant, Color.Transparent)
                SpringIcon(Icons.Default.Settings, "Settings", { haptics.tap(); act.settings() }, cs.onSecondaryContainer, cs.secondaryContainer)
            }
            HomeNotices(s, act)
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text("Where does\nthis image\ncome from?", color = cs.onSurface, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() })
                Text("Find the source, similar pictures and pages.", color = cs.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
            }
            val recent = Store.history.take(8)
            if (recent.isNotEmpty()) {
                PxSection("Recent", "See all", act.history)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEachIndexed { i, item ->
                        val w = when (i) { 0 -> 210.dp; 1 -> 96.dp; else -> 56.dp }
                        HistoryThumb(item, Modifier.width(w).height(240.dp).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) },
                            RoundedCornerShape(if (i < 2) 28.dp else 22.dp))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainer).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(TraceIcons.Lens, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text("Tip: share any image to Trace from another app to search it right away.", color = cs.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** N4 · Nav bar + FAB: Home / History / Saved at the bottom and one large search FAB. */
@Composable
fun HomeClNav(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var sheet by remember { mutableStateOf(false) }
    PxHome(s, act) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PxTop("Trace", act, saved = false)
                HomeNotices(s, act)
                PxSection("Your searches")
                val items = Store.history.take(12)
                if (items.isEmpty()) PxEmpty("Tap the search button to start")
                items.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { item ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }) {
                                HistoryThumb(item, Modifier.fillMaxWidth().height(150.dp), RoundedCornerShape(24.dp))
                                Text(itemTitle(item), color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                                Text(timeAgo(item.time), color = cs.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            NavigationBar(containerColor = cs.surfaceContainer) {
                val colors = NavigationBarItemDefaults.colors(indicatorColor = cs.secondaryContainer, selectedIconColor = cs.onSecondaryContainer)
                NavigationBarItem(true, {}, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") }, colors = colors)
                NavigationBarItem(false, { haptics.tap(); act.history() }, icon = { Icon(TraceIcons.History, null) }, label = { Text("History") }, colors = colors)
                NavigationBarItem(false, { haptics.tap(); act.favorites() }, icon = { Icon(TraceIcons.Bookmark, null) }, label = { Text("Saved") }, colors = colors)
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 96.dp)
                .shadow(8.dp, RoundedCornerShape(24.dp)).size(80.dp).clip(RoundedCornerShape(24.dp)).background(cs.primaryContainer)
                .clickable(onClickLabel = "New search") { haptics.success(); sheet = true },
            contentAlignment = Alignment.Center,
        ) { Icon(TraceIcons.Lens, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(32.dp)) }
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** N5 · Photo grid: your recent or saved pictures fill the screen; the first square picks a new photo. */
@Composable
fun HomeClGrid(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var tab by remember { mutableIntStateOf(0) }
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PxTop("Trace", act, saved = false, history = true)
            HomeNotices(s, act)
            ButtonGroup(listOf("Recent", "Saved"), tab, { tab = it }, icons = listOf(TraceIcons.History, TraceIcons.Bookmark))
            Text(if (tab == 0) "Tap a photo to search it again" else "Tap to open your saved results", color = cs.onSurfaceVariant, fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp))
            // First square picks a new photo; then the pictures (null = the "New" square).
            val cells: List<Any?> = listOf<Any?>(null) + if (tab == 0) Store.history.take(29) else Store.favorites.take(29)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { cell ->
                            val m = Modifier.weight(1f).aspectRatio(1f)
                            when (cell) {
                                is HistoryItem -> HistoryThumb(cell, m.clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(cell) }, RoundedCornerShape(8.dp))
                                is Favorite -> FavoriteThumb(cell, m.clickable(onClickLabel = "Open saved") { haptics.tap(); act.favorites() }, RoundedCornerShape(8.dp))
                                else -> Column(
                                    m.clip(RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp)).background(cs.primaryContainer)
                                        .clickable(onClickLabel = "Pick a photo") { haptics.success(); act.gallery() },
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Default.Add, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(30.dp))
                                    Text("New", color = cs.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (cells.size == 1) PxEmpty(if (tab == 0) "Your searches will fill this grid" else "Results you save show up here")
        }
        Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp)
                .shadow(8.dp, RoundedCornerShape(18.dp)).size(56.dp).clip(RoundedCornerShape(18.dp)).background(cs.tertiaryContainer)
                .clickable(onClickLabel = "Open camera") { haptics.success(); act.camera() },
            contentAlignment = Alignment.Center,
        ) { Icon(TraceIcons.Camera, null, tint = cs.onTertiaryContainer) }
    }
}

/** N6 · Select & search: an empty photo frame and one button, "Choose a photo". */
@Composable
fun HomeClSelect(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PxTop("Circle what to search", act, subtitle = "Trace", history = true, size = 24)
            HomeNotices(s, act)
            Column(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(32.dp)).background(cs.surfaceContainerLow)
                    .dashedBorder(cs.outlineVariant, 32.dp, 2.dp).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(TraceIcons.Gallery, null, tint = cs.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(14.dp))
                Text("Your photo will appear here", color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Text("Then draw a circle around what you want to find", color = cs.onSurfaceVariant, fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(TraceIcons.Lens, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Searches Google, Bing and Yandex at once", color = cs.onSurfaceVariant, fontSize = 14.sp)
            }
            ExpressiveButton("Choose a photo", act.gallery, Modifier.fillMaxWidth(), icon = TraceIcons.Gallery)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                listOf("Camera" to act.camera, "Paste link" to ui.askLink).forEach { (label, go) ->
                    Text(label, color = cs.primary, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(CircleShape).clickable(onClickLabel = label) { haptics.tap(); go() }.padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
        }
    }
}

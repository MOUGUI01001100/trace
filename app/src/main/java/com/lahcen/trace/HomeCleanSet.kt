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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.layout.offset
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

/** N1 · One big button: one card leads to every way of searching; Home / History / Saved at the bottom. */
@Composable
fun HomeClBig(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var sheet by remember { mutableStateOf(false) }
    PxHome(s, act) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                PxTop(Remote.config.text("homeTitle", "Trace"), act, saved = false)
                HomeNotices(s, act)
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Column(
                    Modifier.fillMaxWidth().pressSpring(press).height(232.dp).clip(RoundedCornerShape(44.dp)).background(cs.primaryContainer)
                        .clickable(interactionSource = press, indication = androidx.compose.foundation.LocalIndication.current, onClickLabel = "Pick a photo") {
                            haptics.success(); act.gallery()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(96.dp).clip(morphShape(0.35f)).background(cs.primary), contentAlignment = Alignment.Center) {
                        Icon(TraceIcons.Lens, null, tint = cs.onPrimary, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Search an image", color = cs.onPrimaryContainer, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("Pick a photo, then circle anything", color = cs.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Row(
                    Modifier.align(Alignment.CenterHorizontally).offset(y = (-6).dp).clip(CircleShape)
                        .clickable(onClickLabel = "Other ways to search") { haptics.tap(); sheet = true }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Camera, screenshot, link and more", color = cs.primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = cs.primary, modifier = Modifier.size(20.dp))
                }
                val recent = Store.history.take(5)
                if (recent.isNotEmpty()) {
                    PxSection("Recent")
                    PxRecentList(act, items = recent)
                }
                if (recent.size < 4) PxTip()
                // Room for the home-screen ad banner sits naturally here, under Recent.
            }
            CleanNavBar(0, act)
        }
        if (sheet) SourceSheet({ sheet = false }, act, ui)
    }
}

/** Home / History / Saved navigation bar (Material 3). */
@Composable
fun CleanNavBar(active: Int, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    NavigationBar(containerColor = cs.surfaceContainer) {
        val colors = NavigationBarItemDefaults.colors(indicatorColor = cs.secondaryContainer, selectedIconColor = cs.onSecondaryContainer)
        NavigationBarItem(active == 0, {}, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") }, colors = colors)
        NavigationBarItem(active == 1, { haptics.tap(); act.history() }, icon = { Icon(TraceIcons.History, null) }, label = { Text("History") }, colors = colors)
        NavigationBarItem(active == 2, { haptics.tap(); act.favorites() }, icon = { Icon(TraceIcons.Bookmark, null) }, label = { Text("Saved") }, colors = colors)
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
            CleanNavBar(0, act)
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

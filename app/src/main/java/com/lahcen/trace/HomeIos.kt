package com.lahcen.trace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------- iOS 26 · Liquid Glass ----------------

/** iOS large-title header: small caption, big title, glass icon buttons on the right. */
@Composable
private fun IosHeader(caption: String, act: HomeActions) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(caption, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            TitleText(Remote.config.text("homeTitle", "Trace"), 34)
        }
        StyleIconButton(TraceIcons.Bookmark, "Favorites", act.favorites)
        Spacer(Modifier.width(8.dp))
        StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
    }
}

/** Floating glass bar: History · Search · Favorites. */
@Composable
private fun GlassDock(s: HomeState, act: HomeActions, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(horizontal = 20.dp).fillMaxWidth().height(64.dp).clip(CircleShape).background(Glass)
            .border(1.dp, Line, CircleShape).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StyleIconButton(TraceIcons.History, "History", act.history)
        Spacer(Modifier.weight(1f))
        PrimaryButton(searchLabel(s), act.search, enabled = s.ready, icon = Icons.Default.Search, modifier = Modifier.heightIn(max = 50.dp))
        Spacer(Modifier.weight(1f))
        StyleIconButton(TraceIcons.Camera, "Camera", act.camera)
    }
}

/** 1 · Glass hub: photo in a glass card, four glass tiles, recent row, floating glass dock. */
@Composable
fun HomeGlassHub(s: HomeState, act: HomeActions, ui: HomeUi) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            IosHeader(Remote.config.text("homeSubtitle", "Reverse image search"), act)
            HomeNotices(s, act)
            StyledBox(padding = PaddingValues(12.dp)) {
                PhotoPanel(s, act, shape = RoundedCornerShape(20.dp), background = Color.Black.copy(alpha = 0.25f))
                PhotoTools(s, act, Modifier.padding(top = 12.dp))
            }
            val acts = homeActions(act, ui).filter { it.label != "Several" }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                acts.forEach { ActionTile(it, Modifier.weight(1f), tint = Ink) }
            }
            RecentRow(act)
        }
        GlassDock(s, act, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp))
    }
}

/** 2 · Spotlight: one big question, a glass search field, chips, and your recent photos. */
@Composable
fun HomeSpotlight(s: HomeState, act: HomeActions, ui: HomeUi) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            StyleIconButton(TraceIcons.History, "History", act.history)
            Spacer(Modifier.width(8.dp))
            StyleIconButton(TraceIcons.Bookmark, "Favorites", act.favorites)
            Spacer(Modifier.width(8.dp))
            StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
        }
        if (s.query == null && !s.busy) {
            Box(Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(Card).border(1.dp, Line, RoundedCornerShape(26.dp)), contentAlignment = Alignment.Center) {
                Icon(TraceIcons.Lens, null, tint = Accent, modifier = Modifier.size(42.dp))
            }
            Text("What are you looking for?", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, textAlign = TextAlign.Center)
        }
        HomeNotices(s, act, Modifier.fillMaxWidth())
        LinkField(act, placeholder = "Paste a link or drop a photo", trailing = {
            IconButton(onClick = act.camera, modifier = Modifier.padding(end = 4.dp).size(40.dp).clip(CircleShape).background(Ink)) {
                Icon(TraceIcons.Camera, "Open camera", tint = Bg, modifier = Modifier.size(18.dp))
            }
        })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Gallery", act.gallery)
            SecondaryButton("Video frame", act.video)
            SecondaryButton("Several", act.batch)
        }
        if (s.query != null || s.busy) {
            PhotoPanel(s, act)
            PhotoTools(s, act, Modifier.fillMaxWidth())
            PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready, icon = Icons.Default.Search)
        }
        if (Store.history.isNotEmpty()) {
            Text("From your searches", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth())
            RecentGrid(act, Modifier.fillMaxWidth())
        }
        Text("Google Lens · Bing · Yandex · Sources", color = Muted, fontSize = 12.sp)
    }
}

/** 3 · Photo sheet: the photo fills the screen, a glass sheet holds the controls. */
@Composable
fun HomePhotoSheet(s: HomeState, act: HomeActions, ui: HomeUi) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.fillMaxSize().padding(bottom = 230.dp).statusBarsPadding(), contentAlignment = Alignment.Center) {
            PhotoPanel(
                s, act, shape = RectangleShape, minHeight = 300.dp, background = Color.Transparent,
                empty = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(TraceIcons.Gallery, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Tap to choose a photo", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text("or share one to Trace", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                    }
                },
            )
        }
        Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StyleIconButton(TraceIcons.History, "History", act.history)
            StyleIconButton(TraceIcons.Bookmark, "Favorites", act.favorites)
            Spacer(Modifier.weight(1f))
            if (s.photo != null) {
                SecondaryButton("Crop", act.crop)
                SecondaryButton("Text", act.ocr)
            } else StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(10.dp).fillMaxWidth()
                .clip(RoundedCornerShape(40.dp)).background(Glass).border(1.dp, Line, RoundedCornerShape(40.dp))
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(5.dp).clip(CircleShape).background(Line))
            HomeNotices(s, act)
            if (s.photo != null) {
                Text(if (s.highlight != null) "Search your circle" else "Circle anything in the photo", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Location & metadata removed", color = Muted, fontSize = 13.sp)
                PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready, icon = Icons.Default.Search)
            } else {
                Text(Remote.config.text("homeTitle", "Trace"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    homeActions(act, ui).take(4).forEach { ActionTile(it, Modifier.weight(1f), height = 70.dp, tint = Ink) }
                }
                RecentRow(act, size = 56.dp, title = null)
            }
        }
    }
}

/** 4 · Widget stack: home built from iOS widget tiles. */
@Composable
fun HomeWidgets(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IosHeader(java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.getDefault()).format(java.util.Date()).uppercase(), act)
            HomeNotices(s, act)
            if (s.query != null || s.busy) {
                StyledBox(padding = PaddingValues(12.dp)) {
                    PhotoPanel(s, act, shape = RoundedCornerShape(20.dp), minHeight = 200.dp, background = Color.Black.copy(alpha = 0.2f))
                    PhotoTools(s, act, Modifier.padding(top = 10.dp))
                    PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth().padding(top = 12.dp), enabled = s.ready, icon = Icons.Default.Search)
                }
            } else {
                StyledBox(Modifier.clickable { haptics.tap(); act.camera() }, padding = PaddingValues(20.dp)) {
                    Text("QUICK SEARCH", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Point, circle, find.", color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                    PrimaryButton("Open camera", act.camera, icon = TraceIcons.Camera)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActionTile(HomeAction("Photos", TraceIcons.Gallery, act.gallery), Modifier.weight(1f), height = 130.dp, subtitle = "Pick one")
                ActionTile(HomeAction("Video frame", TraceIcons.Video, act.video), Modifier.weight(1f), height = 130.dp, subtitle = "Scrub & search")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ActionTile(HomeAction("Several", TraceIcons.Batch, act.batch), Modifier.weight(1f), height = 96.dp)
                ActionTile(HomeAction("History", TraceIcons.History, act.history), Modifier.weight(1f), height = 96.dp)
            }
            if (Store.history.isNotEmpty()) StyledBox(padding = PaddingValues(16.dp)) { RecentRow(act, size = 58.dp) }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SecondaryButton("Paste link", ui.askLink, icon = TraceIcons.Link)
            StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
        }
    }
}

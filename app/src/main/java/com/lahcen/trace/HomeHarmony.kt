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

// ---------------- HarmonyOS ----------------

/** A HarmonyOS icon chip: tinted rounded square with a coloured glyph. */
@Composable
private fun HarmonyGlyph(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, size: Int = 36) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(tint.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size((size * 0.56f).dp))
    }
}

private val hBlue = Color(0xFF5B9BFF)
private val hOrange = Color(0xFFFF9F5A)
private val hGreen = Color(0xFF4FD69A)
private val hPink = Color(0xFFFF6B9D)
private val hTeal = Color(0xFF3BC9DB)
private val hViolet = Color(0xFF9775FA)

/** HarmonyOS header: bold title left, round icon buttons right. */
@Composable
private fun HarmonyHeader(act: HomeActions, caption: String? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (caption != null) Text(caption, color = Muted, fontSize = 14.sp)
            TitleText(Remote.config.text("homeTitle", "Trace"), 30)
        }
        StyleIconButton(TraceIcons.History, "History", act.history)
        Spacer(Modifier.width(8.dp))
        StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
    }
}

/** 9 · Service cards: a big visual-search card, two half cards and a recent card. */
@Composable
fun HomeServiceCards(s: HomeState, act: HomeActions, ui: HomeUi) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HarmonyHeader(act)
        LinkField(act)
        HomeNotices(s, act)
        StyledBox(padding = PaddingValues(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HarmonyGlyph(TraceIcons.Lens, hBlue)
                Spacer(Modifier.width(10.dp))
                Text("Visual search", color = Muted, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            if (s.query != null || s.busy) {
                PhotoPanel(s, act, Modifier.padding(top = 14.dp), shape = RoundedCornerShape(18.dp), background = Bg)
                PhotoTools(s, act, Modifier.padding(top = 12.dp))
                PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth().padding(top = 14.dp), enabled = s.ready)
            } else {
                Text("Recognise what you see", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont, modifier = Modifier.padding(top = 14.dp))
                Text("Point the camera or circle part of a photo.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("Camera", act.camera, Modifier.weight(1f))
                    SecondaryButton("Gallery", act.gallery, Modifier.weight(1f))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HarmonyHalfCard("Video frame", "Pick a moment", TraceIcons.Video, hOrange, act.video, Modifier.weight(1f))
            if (s.photo != null) HarmonyHalfCard("Copy text", "Read & translate", TraceIcons.Text, hGreen, act.ocr, Modifier.weight(1f))
            else HarmonyHalfCard("Several", "Up to 10 photos", TraceIcons.Batch, hGreen, act.batch, Modifier.weight(1f))
        }
        if (Store.history.isNotEmpty()) StyledBox(padding = PaddingValues(16.dp)) { RecentRow(act) }
        HarmonyHalfCard("Saved results", "Your favourite finds", TraceIcons.Bookmark, hViolet, act.favorites, Modifier.fillMaxWidth())
    }
}

@Composable
private fun HarmonyHalfCard(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit, modifier: Modifier) {
    val haptics = rememberHaptics()
    Column(
        modifier.heightIn(min = 116.dp).clip(CardShape).background(Card).clickable(onClickLabel = title) { haptics.tap(); onClick() }.padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        HarmonyGlyph(icon, tint)
        Spacer(Modifier.height(16.dp))
        Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(sub, color = Muted, fontSize = 12.sp)
    }
}

/** 10 · Capture orb: one big round "Recognise" button with actions around it. */
@Composable
fun HomeOrb(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
        }
        TitleText(Remote.config.text("homeTitle", "Trace"), 26)
        Text(if (s.photo != null) "Tap the orb to search your photo" else "Tap to recognise · or choose below", color = Muted, fontSize = 14.sp)
        HomeNotices(s, act, Modifier.fillMaxWidth())
        Box(Modifier.size(310.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().clip(CircleShape).border(1.dp, Accent.copy(alpha = 0.2f), CircleShape))
            Box(Modifier.size(240.dp).clip(CircleShape).border(1.dp, Accent.copy(alpha = 0.32f), CircleShape))
            Box(Modifier.size(174.dp).clip(CircleShape).background(Accent.copy(alpha = 0.14f)))
            val photo = s.photo
            Box(
                Modifier.size(136.dp).shadow(18.dp, CircleShape).clip(CircleShape).background(Accent)
                    .clickable(onClickLabel = if (photo != null) "Search" else "Open camera and search") {
                        haptics.success(); if (s.query != null) act.search() else act.camera()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (photo != null) {
                    Image(photo.preview, "Your photo", contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (photo != null) Icons.Default.Search else TraceIcons.Lens, null, tint = OnAccent.takeIf { photo == null } ?: Color.White, modifier = Modifier.size(38.dp))
                    Text(if (photo != null) searchLabel(s) else "Recognise", color = if (photo == null) OnAccent else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            OrbSatellite(TraceIcons.Gallery, "Gallery", act.gallery, Modifier.align(Alignment.CenterStart))
            OrbSatellite(TraceIcons.Video, "Video frame", act.video, Modifier.align(Alignment.CenterEnd))
            OrbSatellite(TraceIcons.Link, "Paste link", ui.askLink, Modifier.align(Alignment.BottomCenter))
            OrbSatellite(TraceIcons.Batch, "Several photos", act.batch, Modifier.align(Alignment.TopCenter))
        }
        if (s.photo != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Crop", act.crop, icon = TraceIcons.Crop)
                SecondaryButton("Copy text", act.ocr, icon = TraceIcons.Text)
                SecondaryButton("Clear", act.clear)
            }
        }
        RecentRow(act, Modifier.fillMaxWidth(), size = 100.dp, shape = RoundedCornerShape(22.dp))
        Row(Modifier.clip(CircleShape).background(Card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = {}, shape = CircleShape, colors = ButtonDefaults.textButtonColors(containerColor = Ink)) { Text("Search", color = Bg, fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = { haptics.tap(); act.history() }, shape = CircleShape) { Text("History", color = Muted) }
            TextButton(onClick = { haptics.tap(); act.favorites() }, shape = CircleShape) { Text("Saved", color = Muted) }
        }
    }
}

@Composable
private fun OrbSatellite(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    val haptics = rememberHaptics()
    IconButton(onClick = { haptics.tap(); onClick() }, modifier = modifier.size(56.dp).clip(CircleShape).background(Card)) {
        Icon(icon, label, tint = Ink)
    }
}

/** 11 · Split sheet: photo on top, a sheet with a segmented control and a grouped list below. */
@Composable
fun HomeSplit(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(420.dp).background(Card), contentAlignment = Alignment.Center) {
            PhotoPanel(
                s, act, Modifier.statusBarsPadding().padding(bottom = 30.dp), shape = RectangleShape, minHeight = 360.dp, background = Color.Transparent,
                empty = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        HarmonyGlyph(TraceIcons.Gallery, hBlue, 64)
                        Spacer(Modifier.height(14.dp))
                        Text(Remote.config.text("chooseTitle", "Choose a photo"), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = HeadFont)
                        Text(Remote.config.text("chooseSubtitle", "or share one to Trace from any app"), color = Muted, fontSize = 14.sp)
                    }
                },
            )
            Row(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Remote.config.text("homeTitle", "Trace"), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(Bg.copy(alpha = 0.6f)).padding(horizontal = 14.dp, vertical = 8.dp))
                Spacer(Modifier.weight(1f))
                StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
            }
        }
        Column(
            Modifier.fillMaxSize().padding(top = 390.dp).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Bg)
                .verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(Line))
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(Card).padding(3.dp)) {
                listOf("Photo" to act.gallery, "Link" to ui.askLink, "Video" to act.video).forEachIndexed { i, (l, f) ->
                    TextButton(
                        onClick = { haptics.tap(); f() }, shape = CircleShape, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(containerColor = if (i == 0) CardSolid.copy(alpha = 1f).let { if (Palette.dark) Color(0xFF3A3A3C) else Color.White } else Color.Transparent),
                    ) { Text(l, color = if (i == 0) Ink else Muted, fontSize = 14.sp, fontWeight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal) }
                }
            }
            HomeNotices(s, act)
            PrimaryButton(if (s.query != null) searchLabel(s) else "Open camera", if (s.query != null) act.search else act.camera, Modifier.fillMaxWidth(), enabled = !s.busy)
            StyledBox {
                HarmonyRow(TraceIcons.Crop, hBlue, "Adjust crop", enabled = s.photo != null, onClick = act.crop)
                HarmonyRow(TraceIcons.Text, hGreen, "Copy text in photo", enabled = s.photo != null, onClick = act.ocr)
                HarmonyRow(TraceIcons.Batch, hOrange, "Search several photos", onClick = act.batch)
                HarmonyRow(TraceIcons.History, hViolet, "History", onClick = act.history)
                HarmonyRow(TraceIcons.Bookmark, hPink, "Saved results", onClick = act.favorites, last = true)
            }
            Text("Location & metadata removed before upload", color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun HarmonyRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, label: String, enabled: Boolean = true, last: Boolean = false, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled) { haptics.tap(); onClick() }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (enabled) tint else Muted, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = if (enabled) Ink else Muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Muted)
    }
    if (!last) Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(Line))
}

/** 12 · Atomic grid: nine colourful service tiles and a suggestion card. */
@Composable
fun HomeAtomic(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val tiles = listOf(
        Triple("Camera", TraceIcons.Camera, Color(0xFF317AF7)) to act.camera,
        Triple("Gallery", TraceIcons.Gallery, Color(0xFFE8590C)) to act.gallery,
        Triple("Video", TraceIcons.Video, Color(0xFF7048E8)) to act.video,
        Triple("Link", TraceIcons.Link, Color(0xFF0CA678)) to ui.askLink,
        Triple("Several", TraceIcons.Batch, Color(0xFFD6336C)) to act.batch,
        Triple("Text", TraceIcons.Text, Color(0xFF1098AD)) to act.ocr,
        Triple("Saved", TraceIcons.Bookmark, Color(0xFF5C7CFA)) to act.favorites,
        Triple("History", TraceIcons.History, Color(0xFF868E96)) to act.history,
        Triple("Settings", Icons.Default.Settings, Color(0xFF495057)) to act.settings,
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        Column {
            Text(if (hour < 12) "Good morning" else if (hour < 18) "Good afternoon" else "Good evening", color = Muted, fontSize = 14.sp)
            TitleText(Remote.config.text("homeTitle", "Trace"), 30)
        }
        LinkField(act)
        HomeNotices(s, act)
        if (s.query != null || s.busy) {
            PhotoPanel(s, act, minHeight = 220.dp)
            PhotoTools(s, act)
            PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready)
        }
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { (t, f) ->
                    val enabled = t.first != "Text" || s.photo != null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(96.dp).clickable(enabled = enabled, onClickLabel = t.first) { haptics.tap(); f() },
                    ) {
                        Box(Modifier.size(66.dp).clip(RoundedCornerShape(22.dp)).background(if (enabled) t.third else t.third.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                            Icon(t.second, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Text(t.first, color = Ink, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        val last = Store.history.firstOrNull()
        if (last != null && s.query == null) {
            Row(
                Modifier.fillMaxWidth().clip(CardShape).background(Card).clickable { haptics.tap(); act.openHistory(last) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryThumb(last, Modifier.size(56.dp), RoundedCornerShape(16.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("SUGGESTED", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Search your last find again", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Search, null, tint = OnAccent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

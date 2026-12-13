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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.GenericShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------- Google · Material 3 Expressive ----------------

/** A wavy Material 3 Expressive shape ("cookie", "flower", "clover"). */
private fun waveShape(bumps: Int, depth: Float) = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = minOf(cx, cy) * (1f - depth)
    val steps = 120
    for (i in 0..steps) {
        val t = (2 * PI * i / steps).toFloat()
        val rr = r + r * depth * cos(bumps * t) / (1f - depth)
        val x = cx + rr * cos(t)
        val y = cy + rr * sin(t)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Google-style pill search bar that opens the link box; avatar-style settings button. */
@Composable
private fun GoogleSearchPill(ui: HomeUi, act: HomeActions, text: String = "Search with an image") {
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(Card)
            .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Accent)
        Spacer(Modifier.width(12.dp))
        Text(text, color = Muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = { haptics.tap(); act.settings() }, modifier = Modifier.size(40.dp).clip(CircleShape).background(Accent)) {
            Icon(Icons.Default.Settings, "Settings", tint = OnAccent, modifier = Modifier.size(20.dp))
        }
    }
}

/** 5 · Lens first: a big viewfinder-style photo area with a shutter, recent strip below. */
@Composable
fun HomeLens(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GoogleSearchPill(ui, act)
        HomeNotices(s, act)
        Box {
            PhotoPanel(
                s, act, minHeight = 400.dp,
                empty = {
                    Box(Modifier.fillMaxWidth().height(400.dp)) {
                        Canvas(Modifier.fillMaxSize().padding(40.dp)) {
                            val l = 26.dp.toPx(); val w = 4.dp.toPx(); val c = Color.White.copy(alpha = 0.85f)
                            drawLine(c, Offset(0f, 0f), Offset(l, 0f), w); drawLine(c, Offset(0f, 0f), Offset(0f, l), w)
                            drawLine(c, Offset(size.width, 0f), Offset(size.width - l, 0f), w); drawLine(c, Offset(size.width, 0f), Offset(size.width, l), w)
                            drawLine(c, Offset(0f, size.height), Offset(l, size.height), w); drawLine(c, Offset(0f, size.height), Offset(0f, size.height - l), w)
                            drawLine(c, Offset(size.width, size.height), Offset(size.width - l, size.height), w); drawLine(c, Offset(size.width, size.height), Offset(size.width, size.height - l), w)
                        }
                        Text("Tap the shutter to search\nwhat's in front of you", color = Muted, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center))
                    }
                },
            )
        }
        PhotoTools(s, act)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            StyleIconButton(TraceIcons.Gallery, "Choose from gallery", act.gallery, Modifier.clip(CircleShape).background(Card))
            Box(
                Modifier.size(78.dp).clip(CircleShape).border(4.dp, Ink, CircleShape).padding(7.dp).clip(CircleShape).background(if (s.busy) Muted else Ink)
                    .clickable(onClickLabel = if (s.query != null) "Search" else "Take photo and search") { haptics.tap(); if (s.query != null) act.search() else act.camera() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Search, null, tint = Bg, modifier = Modifier.size(28.dp)) }
            StyleIconButton(TraceIcons.History, "Search history", act.history, Modifier.clip(CircleShape).background(Card))
        }
        StyledBox(padding = PaddingValues(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("More ways", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                TextButton(onClick = act.favorites) { Text("Saved", color = Accent) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                SecondaryButton("Video frame", act.video, icon = TraceIcons.Video)
                SecondaryButton("Several", act.batch, icon = TraceIcons.Batch)
            }
            RecentRow(act, Modifier.padding(top = 14.dp), size = 72.dp, title = null)
        }
    }
}

/**
 * 6 · Pixel (Material 3 Expressive): wallpaper colours, an emphasized header, a search bar,
 * a hero card with a morphing shape and a connected button group, a Pixel-Settings style
 * segmented list, a carousel of recent finds and a floating toolbar with a FAB.
 */
@Composable
fun HomeMaterialYou(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val tr = androidx.compose.animation.core.rememberInfiniteTransition(label = "hero")
    val morph by tr.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2400), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "heroMorph",
    )
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Emphasized header
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Remote.config.text("homeSubtitle", "Reverse image search"), color = cs.onSurfaceVariant, fontSize = 14.sp)
                    Text(Remote.config.text("homeTitle", "Trace"), color = cs.onSurface, fontSize = 36.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() })
                }
                SpringIcon(Icons.Default.Settings, "Settings", { haptics.tap(); act.settings() }, cs.onSecondaryContainer, cs.secondaryContainer)
            }

            // Search bar
            Row(
                Modifier.fillMaxWidth().height(60.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                    .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(start = 20.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(14.dp))
                Text("Paste a link or search", color = cs.onSurfaceVariant, fontSize = 17.sp, modifier = Modifier.weight(1f))
                SpringIcon(TraceIcons.Lens, "Search with camera", { haptics.tap(); act.camera() }, cs.onPrimary, cs.primary)
            }

            HomeNotices(s, act)

            // Hero card
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(cs.primaryContainer).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (s.query != null || s.busy) {
                    if (s.busy) {
                        Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) { MorphLoader(size = 64.dp) }
                    } else {
                        PhotoPanel(s, act, shape = RoundedCornerShape(24.dp), background = cs.surfaceContainerHighest)
                    }
                    if (s.photo != null && !s.busy) {
                        Text(
                            if (s.highlight != null) "Your selection is ready" else Remote.config.text("circleHint", "Circle anything to search it"),
                            color = cs.onPrimaryContainer, fontSize = 15.sp,
                        )
                        ButtonGroup(listOf("Crop", "Copy text"), null, { if (it == 0) act.crop() else act.ocr() }, icons = listOf(TraceIcons.Crop, TraceIcons.Text))
                    }
                    ExpressiveButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready, icon = Icons.Default.Search)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Circle to search", color = cs.onPrimaryContainer, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("Pick a photo, then draw around anything in it.", color = cs.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 15.sp,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.size(92.dp).rotate(morph * 45f).clip(morphShape(morph)).background(cs.primary), contentAlignment = Alignment.Center) {
                            Icon(TraceIcons.Lens, null, tint = cs.onPrimary, modifier = Modifier.size(40.dp).rotate(-morph * 45f))
                        }
                    }
                    ButtonGroup(
                        listOf("Gallery", "Camera"), 0, { haptics.tap(); if (it == 0) act.gallery() else act.camera() },
                        icons = listOf(TraceIcons.Gallery, TraceIcons.Camera),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = cs.onPrimaryContainer.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Location & metadata removed before upload", color = cs.onPrimaryContainer.copy(alpha = 0.7f), fontSize = 12.sp)
                }
            }

            // More ways (Pixel-Settings style segmented list)
            Text("More ways to search", color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, top = 4.dp))
            SegmentGroup {
                SegmentRow(TraceIcons.Video, "Video frame", "Scrub to a moment and search it", 0, 3, act.video)
                SegmentRow(TraceIcons.Batch, "Several photos", "Up to 10, one after another", 1, 3, act.batch,
                    iconColor = cs.onTertiaryContainer, iconBg = cs.tertiaryContainer)
                SegmentRow(TraceIcons.Link, "Paste a link", "Search an image from the web", 2, 3, ui.askLink,
                    iconColor = cs.onSecondaryContainer, iconBg = cs.secondaryContainer)
            }

            // Recent carousel: the first item is the large "hero" item, the rest shrink
            val recent = Store.history.take(8)
            if (recent.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent", color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { haptics.tap(); act.history() }) { Text("See all", color = cs.primary) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEachIndexed { i, item ->
                        HistoryThumb(
                            item,
                            Modifier.size(width = if (i == 0) 200.dp else if (i == 1) 120.dp else 64.dp, height = 180.dp)
                                .clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) },
                            RoundedCornerShape(28.dp),
                        )
                    }
                }
            }
        }

        FloatingToolbar(
            items = listOf(
                Triple(TraceIcons.History, "History", act.history),
                Triple(TraceIcons.Bookmark, "Saved", act.favorites),
                Triple(TraceIcons.Gallery, "Gallery", act.gallery),
            ),
            fabIcon = TraceIcons.Camera, fabLabel = "Camera", onFab = act.camera,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
        )
    }
}

/** 7 · Expressive shapes: huge headline and actions in wavy Material shapes. */
@Composable
fun HomeExpressive(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val shapes = listOf(waveShape(9, 0.08f), RoundedCornerShape(36.dp), waveShape(6, 0.12f), waveShape(4, 0.16f))
    val tones = listOf(Color(0xFFFFB4A9), Color(0xFFA8C7FA), Color(0xFFC2E7BE), Color(0xFFF9D8A5))
    val inks = listOf(Color(0xFF690005), Color(0xFF062E6F), Color(0xFF0A3912), Color(0xFF3E2D00))
    val acts = listOf(
        HomeAction("Camera", TraceIcons.Camera, act.camera), HomeAction("Gallery", TraceIcons.Gallery, act.gallery),
        HomeAction("Video frame", TraceIcons.Video, act.video), HomeAction("Paste link", TraceIcons.Link, ui.askLink),
    )
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Remote.config.text("homeTitle", "Trace"), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(Card).padding(horizontal = 12.dp, vertical = 7.dp))
                Spacer(Modifier.weight(1f))
                StyleIconButton(TraceIcons.History, "History", act.history, Modifier.clip(CircleShape).background(Card))
                Spacer(Modifier.width(8.dp))
                StyleIconButton(Icons.Default.Settings, "Settings", act.settings, Modifier.clip(CircleShape).background(Card))
            }
            Text("Find\nanything.", color = Ink, fontSize = 56.sp, lineHeight = 58.sp, fontWeight = FontWeight.ExtraBold)
            Text("Circle it, tap it, or paste it.", color = Muted, fontSize = 16.sp)
            HomeNotices(s, act)
            if (s.query != null || s.busy) {
                PhotoPanel(s, act)
                PhotoTools(s, act)
            } else {
                acts.chunked(2).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEachIndexed { c, a ->
                            val i = r * 2 + c
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable(onClickLabel = a.label) { haptics.tap(); a.onClick() },
                            ) {
                                Box(Modifier.size(136.dp).clip(shapes[i]).background(tones[i]), contentAlignment = Alignment.Center) {
                                    Icon(a.icon, null, tint = inks[i], modifier = Modifier.size(40.dp))
                                }
                                Text(a.label, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                            }
                        }
                    }
                }
            }
        }
        PrimaryButton(
            if (s.query != null) searchLabel(s) else "Search several photos",
            if (s.query != null) act.search else act.batch,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp).fillMaxWidth(),
            enabled = !s.busy, icon = Icons.Default.Search,
        )
    }
}

/** 8 · Bottom nav: like the Google app — colourful logo, search pill, cards, recent list, nav bar. */
@Composable
fun HomeBottomNav(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val logo = listOf(Color(0xFF8AB4F8), Color(0xFFF28B82), Color(0xFFFDD663), Color(0xFF8AB4F8), Color(0xFF81C995))
    val title = Remote.config.text("homeTitle", "Trace")
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                buildAnnotatedString { title.forEachIndexed { i, ch -> withStyle(SpanStyle(color = logo[i % logo.size])) { append(ch) } } },
                fontSize = 28.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            GoogleSearchPill(ui, act, "Paste a link")
            HomeNotices(s, act)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTile(HomeAction("Gallery", TraceIcons.Gallery, act.gallery), Modifier.weight(1f), height = 92.dp, tint = logo[0])
                ActionTile(HomeAction("Camera", TraceIcons.Camera, act.camera), Modifier.weight(1f), height = 92.dp, tint = logo[1])
                ActionTile(HomeAction("Video", TraceIcons.Video, act.video), Modifier.weight(1f), height = 92.dp, tint = logo[2])
            }
            if (s.query != null || s.busy) {
                PhotoPanel(s, act, minHeight = 220.dp)
                PhotoTools(s, act)
                PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready, icon = Icons.Default.Search)
            }
            val recent = Store.history.take(4)
            if (recent.isNotEmpty()) {
                Text("Recent", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                recent.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { haptics.tap(); act.openHistory(item) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HistoryThumb(item, Modifier.size(52.dp), RoundedCornerShape(12.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.link ?: "Photo search", color = Ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(android.text.format.DateUtils.getRelativeTimeSpanString(item.time).toString(), color = Muted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        NavigationBar(containerColor = Card) {
            val colors = NavigationBarItemDefaults.colors(
                selectedIconColor = OnAccent, indicatorColor = Accent, unselectedIconColor = Muted,
                selectedTextColor = Ink, unselectedTextColor = Muted,
            )
            NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") }, colors = colors)
            NavigationBarItem(selected = false, onClick = { haptics.tap(); act.history() }, icon = { Icon(TraceIcons.History, null) }, label = { Text("History") }, colors = colors)
            NavigationBarItem(selected = false, onClick = { haptics.tap(); act.favorites() }, icon = { Icon(TraceIcons.Bookmark, null) }, label = { Text("Saved") }, colors = colors)
            NavigationBarItem(selected = false, onClick = { haptics.tap(); act.settings() }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") }, colors = colors)
        }
    }
}

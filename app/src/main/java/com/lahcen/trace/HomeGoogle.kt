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

/** 6 · Material You: tonal hero card, chips, recent grid and an extended camera FAB. */
@Composable
fun HomeMaterialYou(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TitleText(Remote.config.text("homeTitle", "Trace"), 28, Modifier.weight(1f))
                IconButton(onClick = act.history) { Icon(TraceIcons.History, "History", tint = Muted) }
                IconButton(onClick = act.favorites) { Icon(TraceIcons.Bookmark, "Favorites", tint = Muted) }
                IconButton(onClick = act.settings) { Icon(Icons.Default.Settings, "Settings", tint = Muted) }
            }
            LinkField(act)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("Gallery" to act.gallery, "Video" to act.video, "Several" to act.batch).forEach { (l, f) ->
                    TextButton(
                        onClick = { haptics.tap(); f() }, shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Line), contentPadding = PaddingValues(horizontal = 14.dp),
                    ) { Text(l, color = Muted, fontSize = 14.sp) }
                }
            }
            HomeNotices(s, act)
            if (s.query != null || s.busy) {
                PhotoPanel(s, act)
                PhotoTools(s, act)
                PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready, icon = Icons.Default.Search)
            } else {
                Row(
                    Modifier.fillMaxWidth().clip(CardShape).background(Accent.copy(alpha = 0.22f)).padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Circle to search", color = Ink, fontSize = 22.sp)
                        Text("Pick a photo, then draw around anything in it.", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
                        PrimaryButton("Choose photo", act.gallery)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(84.dp).clip(RoundedCornerShape(22.dp)).background(Accent.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                        Icon(TraceIcons.Lens, null, tint = Ink, modifier = Modifier.size(40.dp))
                    }
                }
            }
            if (Store.history.isNotEmpty()) {
                Text("Recent searches", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                RecentGrid(act)
            }
        }
        Button(
            onClick = { haptics.tap(); act.camera() },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).height(64.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
            contentPadding = PaddingValues(horizontal = 22.dp),
        ) {
            Icon(TraceIcons.Camera, null)
            Spacer(Modifier.width(10.dp))
            Text("Camera", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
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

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

// ---------------- Surprise styles ----------------

/** 13 · Terminal: mono type, lime on black, numbered commands, a prompt at the bottom. */
@Composable
fun HomeTerminal(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val commands = listOf(
        "camera" to act.camera, "gallery --pick" to act.gallery, "video --frame" to act.video, "gallery --several" to act.batch,
        "history" to act.history, "saved" to act.favorites, "settings" to act.settings,
    )
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Text("trace", color = Muted, fontFamily = LabelFont, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text("online ●", color = Accent, fontFamily = LabelFont, fontSize = 12.sp)
            }
            Column {
                TitleText(Remote.config.text("homeTitle", "Trace"), 44)
                Text("// " + Remote.config.text("homeSubtitle", "reverse image search").lowercase(), color = Muted, fontFamily = LabelFont, fontSize = 13.sp)
            }
            HomeNotices(s, act)
            Column(Modifier.border(1.dp, if (s.query != null) Accent else Line, RectangleShape)) {
                Text(
                    if (s.photo != null) "input.jpg · ${s.photo!!.preview.width}×${s.photo!!.preview.height} · exif stripped" else "no input · tap to pick",
                    color = Muted, fontFamily = LabelFont, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                PhotoPanel(s, act, shape = RectangleShape, minHeight = 190.dp, empty = {
                    Text("> _", color = Accent, fontFamily = LabelFont, fontSize = 28.sp)
                })
            }
            PhotoTools(s, act)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                commands.forEachIndexed { i, (cmd, f) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 50.dp).border(1.dp, Line, RectangleShape).background(Card)
                            .clickable(onClickLabel = cmd) { haptics.tap(); f() }.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("[${i + 1}]", color = Accent, fontFamily = LabelFont, fontSize = 15.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(cmd, color = Ink, fontFamily = LabelFont, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text("⏎", color = Muted, fontFamily = LabelFont)
                    }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 20.dp).fillMaxWidth()
                .heightIn(min = 56.dp).background(Accent).clickable { haptics.tap(); if (s.query != null) act.search() else ui.askLink() }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(">", color = OnAccent, fontFamily = LabelFont, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.width(10.dp))
            Text(if (s.query != null) "search ${if (s.highlight != null) "--selection" else "--all"}" else "paste url", color = OnAccent, fontFamily = LabelFont, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("RUN", color = OnAccent, fontFamily = LabelFont, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

/** 14 · Editorial: big serif question with a hand-drawn circle, numbered serif menu. */
@Composable
fun HomeEditorial(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val items = listOf(
        "Take a photo" to act.camera, "Choose from gallery" to act.gallery, "A frame from a video" to act.video,
        "Several photos" to act.batch, "Paste a link" to ui.askLink,
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(Remote.config.text("homeTitle", "Trace").uppercase(), color = Muted, fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = act.settings) { Text("Settings", color = Muted, fontSize = 12.sp, letterSpacing = 1.sp) }
        }
        val accent = Accent
        Box(Modifier.padding(top = 18.dp)) {
            Column {
                Text("What is", color = Ink, fontFamily = HeadFont, fontSize = 64.sp, lineHeight = 64.sp)
                Box {
                    Text("that?", color = Ink, fontFamily = HeadFont, fontStyle = FontStyle.Italic, fontSize = 64.sp, lineHeight = 66.sp)
                    Canvas(Modifier.matchParentSize().padding(horizontal = 0.dp)) {
                        val p = Path().apply {
                            moveTo(size.width * 0.1f, size.height * 0.62f)
                            cubicTo(size.width * 0.05f, size.height * 0.1f, size.width * 0.75f, -size.height * 0.05f, size.width * 1.05f, size.height * 0.25f)
                            cubicTo(size.width * 1.3f, size.height * 0.5f, size.width * 1.0f, size.height * 1.05f, size.width * 0.5f, size.height * 1.02f)
                            cubicTo(size.width * 0.1f, size.height * 1.0f, -size.width * 0.12f, size.height * 0.8f, size.width * 0.15f, size.height * 0.4f)
                        }
                        drawPath(p, accent, style = Stroke(width = 3.dp.toPx()))
                    }
                }
            }
        }
        Text(
            "Circle anything in a photo and Trace finds where it comes from, what it is, and where else it lives online.",
            color = Muted, fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 18.dp, bottom = 18.dp),
        )
        HomeNotices(s, act, Modifier.padding(bottom = 16.dp))
        if (s.query != null || s.busy) {
            PhotoPanel(s, act, shape = RectangleShape)
            PhotoTools(s, act, Modifier.padding(top = 12.dp))
            PrimaryButton(searchLabel(s), act.search, Modifier.fillMaxWidth().padding(top = 16.dp), enabled = s.ready)
            Spacer(Modifier.height(18.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        items.forEachIndexed { i, (label, f) ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = label) { haptics.tap(); f() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, color = Ink, fontFamily = HeadFont, fontSize = 23.sp, modifier = Modifier.weight(1f))
                Text("0${i + 1}", color = Accent, fontSize = 14.sp)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = act.history, contentPadding = PaddingValues(0.dp)) {
                Text("Recent searches", color = Ink, fontSize = 14.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
            }
            Spacer(Modifier.width(18.dp))
            TextButton(onClick = act.favorites, contentPadding = PaddingValues(0.dp)) {
                Text("Saved", color = Ink, fontSize = 14.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
            }
            Spacer(Modifier.weight(1f))
            Text("Lens · Bing · Yandex", color = Muted, fontSize = 12.sp)
        }
    }
}

/** 15 · Radar: a scanner with rings and a sweep; your photo sits in the middle once chosen. */
@Composable
fun HomeRadar(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val accent = Accent
    val line = Line
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TitleText(Remote.config.text("homeTitle", "Trace"), 30)
                    Text(
                        when { s.busy -> "LOADING…"; s.photo != null -> "LOCKED · ${s.found.size} OBJECTS"; else -> "STANDING BY" },
                        color = Accent, fontFamily = LabelFont, fontSize = 12.sp,
                    )
                }
                StyleIconButton(TraceIcons.History, "History", act.history)
                Spacer(Modifier.width(8.dp))
                StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
            }
            HomeNotices(s, act)
            if (s.query != null || s.busy) {
                PhotoPanel(s, act)
                PhotoTools(s, act)
            } else {
                Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2, size.height / 2)
                        val r = size.minDimension / 2
                        listOf(1f, 0.72f, 0.45f).forEach { drawCircle(line, r * it, c, style = Stroke(1.dp.toPx())) }
                        drawLine(line, Offset(c.x, 0f), Offset(c.x, size.height), 1.dp.toPx())
                        drawLine(line, Offset(0f, c.y), Offset(size.width, c.y), 1.dp.toPx())
                        drawArc(accent.copy(alpha = 0.14f), -90f, 50f, true, topLeft = Offset(c.x - r, c.y - r), size = androidx.compose.ui.geometry.Size(r * 2, r * 2))
                        drawLine(accent, c, Offset(c.x + r * 0.64f, c.y - r * 0.77f), 2.dp.toPx())
                        drawCircle(accent, 6.dp.toPx(), Offset(c.x + r * 0.45f, c.y - r * 0.45f))
                        drawCircle(Color(0xFFF6C177), 5.dp.toPx(), Offset(c.x - r * 0.5f, c.y + r * 0.35f))
                    }
                    Box(
                        Modifier.size(104.dp).clip(CircleShape).border(1.dp, Accent, CircleShape).background(Card)
                            .clickable(onClickLabel = "Scan with camera") { haptics.success(); act.camera() },
                        contentAlignment = Alignment.Center,
                    ) { Text("SCAN", color = Ink, fontFamily = LabelFont, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                }
            }
            RecentRow(act, size = 64.dp)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 22.dp, vertical = 16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Gallery", act.gallery, Modifier.weight(1f))
                SecondaryButton("Video", act.video, Modifier.weight(1f))
                SecondaryButton("Link", ui.askLink, Modifier.weight(1f))
            }
            PrimaryButton(
                if (s.query != null) (if (s.highlight != null) "Search selection" else "Search ${if (s.found.isNotEmpty()) "${s.found.size} objects" else "image"}") else "Search several photos",
                if (s.query != null) act.search else act.batch, Modifier.fillMaxWidth(), enabled = !s.busy,
            )
        }
    }
}

/** 16 · Scrapbook: tilted polaroids of your finds, handwritten notes, dashed paper buttons. */
@Composable
fun HomeScrapbook(s: HomeState, act: HomeActions, ui: HomeUi) {
    val haptics = rememberHaptics()
    val notes = listOf("whose is it?", "where from?", "this one!", "find it", "who made this")
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TitleText(Remote.config.text("homeTitle", "Trace"), 46)
                    Text("Your little detective for pictures", color = Muted, fontSize = 14.sp)
                }
                StyleIconButton(TraceIcons.Bookmark, "Favorites", act.favorites)
                StyleIconButton(Icons.Default.Settings, "Settings", act.settings)
            }
            HomeNotices(s, act)
            if (s.query != null || s.busy) {
                Column(
                    Modifier.rotate(-1.5f).shadow(14.dp).background(Color(0xFFEFE7DA)).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                ) {
                    PhotoPanel(s, act, shape = RectangleShape, background = Color(0xFF2A2420))
                    Text(if (s.highlight != null) "this bit!" else "circle it!", color = Color(0xFF3B2F25), fontFamily = HeadFont, fontSize = 22.sp, modifier = Modifier.padding(top = 6.dp))
                }
                PhotoTools(s, act)
            } else {
                val recent = Store.history.filter { it.photoPath != null }.take(3)
                Box(Modifier.fillMaxWidth().height(300.dp)) {
                    val slots = listOf(Triple(0.dp, 20.dp, -9f), Triple(140.dp, 10.dp, 7f), Triple(66.dp, 86.dp, -2f))
                    slots.forEachIndexed { i, (x, y, rot) ->
                        val item = recent.getOrNull(i)
                        Column(
                            Modifier.offset(x, y).rotate(rot).shadow(12.dp).background(Color(0xFFEFE7DA))
                                .clickable(onClickLabel = if (item != null) "Search again" else "Add a photo") { haptics.tap(); if (item != null) act.openHistory(item) else act.gallery() }
                                .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
                        ) {
                            if (item != null) HistoryThumb(item, Modifier.size(width = 150.dp, height = 140.dp), RectangleShape)
                            else Box(Modifier.size(width = 150.dp, height = 140.dp).background(Color(0xFF3A322B)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Search, null, tint = Color(0xFF8C7B6B))
                            }
                            Text(notes[i], color = Color(0xFF3B2F25), fontFamily = HeadFont, fontSize = 19.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Box(Modifier.offset(150.dp, 76.dp).rotate(-6f).size(width = 64.dp, height = 20.dp).background(Accent.copy(alpha = 0.55f)))
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PrimaryButton(
                if (s.query != null) searchLabel(s) else "Add a photo to the board",
                if (s.query != null) act.search else act.gallery, Modifier.fillMaxWidth(), enabled = !s.busy,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Camera", act.camera, Modifier.weight(1f))
                SecondaryButton("Video", act.video, Modifier.weight(1f))
                SecondaryButton("History", act.history, Modifier.weight(1f))
            }
        }
    }
}

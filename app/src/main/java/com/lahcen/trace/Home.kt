package com.lahcen.trace

import android.graphics.RectF
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Something on the clipboard that Trace can search. */
sealed interface ClipOffer {
    class Image(val uri: Uri) : ClipOffer
    class Link(val url: String) : ClipOffer
}

/** Everything the home screen can ask the app to do. */
class HomeActions(
    val gallery: () -> Unit,
    val camera: () -> Unit,
    val video: () -> Unit,
    val batch: () -> Unit,
    val link: (String) -> Unit,
    val clear: () -> Unit,
    val search: () -> Unit,
    val crop: () -> Unit,
    val ocr: () -> Unit,
    val searchObject: (RectF) -> Unit,
    val clipSearch: () -> Unit,
    val clipDismiss: () -> Unit,
    val history: () -> Unit,
    val favorites: () -> Unit,
    val settings: () -> Unit,
)

@Composable
fun HomeScreen(query: Query?, busy: Boolean, found: List<Found>, clip: ClipOffer?, act: HomeActions) {
    var link by rememberSaveable { mutableStateOf("") }
    val haptics = rememberHaptics()
    val scroll = rememberScrollState()
    val cardShape = RoundedCornerShape(28.dp)

    Box(Modifier.fillMaxSize().background(Bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, top = 84.dp, bottom = 24.dp),
        ) {
            AnimatedVisibility(visible = clip != null, enter = fadeIn(), exit = fadeOut()) {
                Column {
                    ClipBanner(clip, onSearch = { haptics.tap(); act.clipSearch() }, onDismiss = act.clipDismiss)
                    Spacer(Modifier.height(14.dp))
                }
            }

            // Photo card
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp)
                    .clip(cardShape)
                    .background(Card)
                    .border(1.dp, Line, cardShape)
                    .clickable(enabled = query == null && !busy, onClickLabel = "Choose a photo") {
                        haptics.tap(); act.gallery()
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    busy -> Shimmer(Modifier.fillMaxWidth().height(260.dp), cardShape)
                    query is Query.Photo -> PhotoWithDots(query, found) { box -> haptics.success(); act.searchObject(box) }
                    query is Query.Link -> Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(TraceIcons.Link, null, tint = Accent)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            query.url, color = Ink, fontSize = 14.sp,
                            maxLines = 4, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        )
                    }
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(60.dp).clip(CircleShape).background(Accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Add, null, tint = Accent) }
                        Spacer(Modifier.height(14.dp))
                        Text("Choose a photo", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text("or share one to Trace from any app", color = Muted, fontSize = 13.sp)
                    }
                }
                if (query != null && !busy) {
                    IconButton(
                        onClick = { haptics.tap(); act.clear() },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0x99000000)),
                    ) { Icon(Icons.Default.Close, "Remove photo", tint = Color.White) }
                }
            }

            if (query is Query.Photo && !busy) {
                Spacer(Modifier.height(10.dp))
                if (found.isNotEmpty()) {
                    Text(
                        "Tap a dot to search just that object",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallAction("Crop", TraceIcons.Crop) { haptics.tap(); act.crop() }
                    SmallAction("Copy text", TraceIcons.Text) { haptics.tap(); act.ocr() }
                }
                Row(Modifier.padding(top = 10.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, null, tint = Accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Location & metadata removed before upload", color = Muted, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftButton("Gallery", TraceIcons.Gallery, Modifier.weight(1f)) { haptics.tap(); act.gallery() }
                SoftButton("Camera", TraceIcons.Camera, Modifier.weight(1f)) { haptics.tap(); act.camera() }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SoftButton("Video frame", TraceIcons.Video, Modifier.weight(1f)) { haptics.tap(); act.video() }
                SoftButton("Several", TraceIcons.Batch, Modifier.weight(1f)) { haptics.tap(); act.batch() }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                leadingIcon = { Icon(TraceIcons.Link, null, tint = Muted) },
                placeholder = { Text("Paste an image link", color = Muted) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) act.link(link) }),
                trailingIcon = {
                    IconButton(onClick = { if (link.isNotBlank()) { haptics.tap(); act.link(link) } }) {
                        Icon(Icons.Default.Search, "Search this link", tint = if (link.isBlank()) Muted else Accent)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent.copy(alpha = 0.6f),
                    unfocusedBorderColor = Line,
                    focusedContainerColor = Card,
                    unfocusedContainerColor = Card,
                    cursorColor = Accent,
                    focusedTextColor = Ink,
                    unfocusedTextColor = Ink,
                ),
            )

            Spacer(Modifier.height(20.dp))
            val ready = query != null && !busy
            val pop by animateFloatAsState(if (ready) 1f else 0.97f, spring(dampingRatio = 0.6f), label = "searchPop")
            Button(
                onClick = { haptics.tap(); act.search() },
                enabled = ready,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).scale(pop),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent, contentColor = OnAccent,
                    disabledContainerColor = Card, disabledContentColor = Muted,
                ),
            ) {
                Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Search", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "Google Lens · Bing · Yandex · Sources",
                color = Muted, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }

        // Glass header that the page scrolls underneath.
        Column(Modifier.fillMaxWidth().background(Glass).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Trace", color = Ink, fontSize = 30.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text("Reverse image search", color = Muted, fontSize = 13.sp)
                }
                IconButton(onClick = { haptics.tap(); act.favorites() }) { Icon(TraceIcons.Bookmark, "Favorites", tint = Muted) }
                IconButton(onClick = { haptics.tap(); act.history() }) { Icon(TraceIcons.History, "History", tint = Muted) }
                IconButton(onClick = { haptics.tap(); act.settings() }) { Icon(Icons.Default.Settings, "Settings", tint = Muted) }
            }
            if (scroll.value > 0) Spacer(Modifier.fillMaxWidth().height(1.dp).background(Line))
        }
    }
}

/** The chosen photo, with a dot on each object found on the phone. Tap a dot to search that object. */
@Composable
private fun PhotoWithDots(photo: Query.Photo, found: List<Found>, onPick: (RectF) -> Unit) {
    val ratio = photo.preview.width.toFloat() / photo.preview.height.coerceAtLeast(1)
    val dot = with(LocalDensity.current) { 10.dp.toPx() }
    val hit = with(LocalDensity.current) { 34.dp.toPx() }
    val accent = Accent
    Box(Modifier.heightIn(max = 420.dp).aspectRatio(ratio)) {
        Image(
            bitmap = photo.preview,
            contentDescription = "Selected photo",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        if (found.isNotEmpty()) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(found) {
                        detectTapGestures { p ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val best = found.minByOrNull { (Offset(it.box.centerX() * w, it.box.centerY() * h) - p).getDistance() }
                            if (best != null && (Offset(best.box.centerX() * w, best.box.centerY() * h) - p).getDistance() < hit) {
                                onPick(best.box)
                            }
                        }
                    }
                    .semantics { contentDescription = "${found.size} objects found. Tap a dot to search one." },
            ) {
                found.forEach { f ->
                    val c = Offset(f.box.centerX() * size.width, f.box.centerY() * size.height)
                    drawCircle(Color.Black.copy(alpha = 0.25f), radius = dot * 1.9f, center = c)
                    drawCircle(Color.White, radius = dot, center = c)
                    drawCircle(accent, radius = dot * 1.6f, center = c, style = Stroke(width = 2.dp.toPx()))
                }
            }
        }
    }
}

@Composable
private fun ClipBanner(clip: ClipOffer?, onSearch: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Card)
            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (clip is ClipOffer.Image) TraceIcons.Gallery else TraceIcons.Link, null, tint = Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (clip is ClipOffer.Image) "Copied image" else "Copied image link",
                color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            )
            if (clip is ClipOffer.Link) {
                Text(clip.url, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        TextButton(onClick = onSearch) { Text("Search", color = Accent) }
        IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Dismiss", tint = Muted) }
    }
}

@Composable
private fun SmallAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Line),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Card, contentColor = Ink),
    ) {
        Icon(icon, null, modifier = Modifier.size(16.dp), tint = Accent)
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 13.sp)
    }
}

@Composable
private fun SoftButton(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Card, contentColor = Ink),
    ) {
        Icon(icon, null, modifier = Modifier.size(20.dp), tint = Accent)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 15.sp, maxLines = 1)
    }
}

@file:OptIn(ExperimentalMaterial3Api::class)

package com.lahcen.trace

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Shared pieces for the 18 Pixel / Material You / Clean home layouts (styles 17–34).

/** A photo or link is picked (or loading): every Pixel home then shows the same circle-and-search stage. */
fun pxActive(s: HomeState): Boolean = s.query != null || s.busy

fun timeAgo(t: Long): String =
    DateUtils.getRelativeTimeSpanString(t, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

fun itemTitle(item: HistoryItem): String = item.label?.takeIf { it != "-" } ?:
    item.link?.let { runCatching { Uri.parse(it).host?.removePrefix("www.") }.getOrNull() ?: "Image link" } ?: "Photo"

fun todayCount(): Int = Store.history.count { DateUtils.isToday(it.time) }

/** One way to start a search, with a short explanation. */
class Source(val icon: ImageVector, val title: String, val subtitle: String, val onClick: () -> Unit)

fun sources(act: HomeActions, ui: HomeUi): List<Source> = listOf(
    Source(TraceIcons.Gallery, "Photos", "From your gallery", act.gallery),
    Source(TraceIcons.Camera, "Camera", "Take a picture", act.camera),
    Source(TraceIcons.Screenshot, "Screenshot", "Your latest one", act.screenshot),
    Source(TraceIcons.Link, "Image link", "Paste a URL", ui.askLink),
    Source(TraceIcons.Video, "Video frame", "Pick a moment", act.video),
    Source(TraceIcons.Batch, "Several photos", "Up to 10 at once", act.batch),
)

/** Root of every Pixel home: the style's own layout, or the photo stage once something is picked. */
@Composable
fun PxHome(s: HomeState, act: HomeActions, content: @Composable BoxScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(cs.surface)) {
        if (pxActive(s)) PxStage(s, act) else content()
    }
}

/** Title row: small subtitle, big title, then Saved / History / Settings icon buttons. */
@Composable
fun PxTop(
    title: String,
    act: HomeActions,
    subtitle: String? = null,
    saved: Boolean = true,
    history: Boolean = false,
    size: Int = 32,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Text(subtitle, color = cs.onSurfaceVariant, fontSize = 14.sp)
            Text(title, color = cs.onSurface, fontSize = size.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
        if (history) SpringIcon(TraceIcons.History, "History", { haptics.tap(); act.history() }, cs.onSurfaceVariant, Color.Transparent)
        if (saved) SpringIcon(TraceIcons.Bookmark, "Saved", { haptics.tap(); act.favorites() }, cs.onSurfaceVariant, Color.Transparent)
        Spacer(Modifier.width(4.dp))
        SpringIcon(Icons.Default.Settings, "Settings", { haptics.tap(); act.settings() }, cs.onSurfaceVariant, Color.Transparent)
    }
}

/**
 * After picking: the photo (circle anything, tap a dot), Crop / Copy text, and one big Search button.
 * The photo's own ✕ starts over, so there is no second close button.
 */
@Composable
fun PxStage(s: HomeState, act: HomeActions, title: String = "Circle what to search") {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            if (s.query is Query.Link) "Search this link" else title,
            color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp).semantics { heading() },
        )
        PhotoPanel(s, act, Modifier.weight(1f), shape = RoundedCornerShape(32.dp), minHeight = 200.dp, background = cs.surfaceContainer)
        if (s.photo != null && !s.busy) {
            Text(
                if (s.highlight != null) "Your selection is ready" else Remote.config.text("circleHint", "Circle anything to search it"),
                color = cs.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp),
            )
            ButtonGroup(listOf("Crop", "Copy text"), null, { if (it == 0) act.crop() else act.ocr() }, icons = listOf(TraceIcons.Crop, TraceIcons.Text))
        }
        ExpressiveButton(searchLabel(s), act.search, Modifier.fillMaxWidth(), enabled = s.ready, icon = Icons.Default.Search)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("Location & metadata removed before upload", color = cs.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

/** A big tile for one source (icon in a tonal square, title, one line of help). */
@Composable
fun SourceTile(src: Source, onClick: () -> Unit, modifier: Modifier = Modifier, bg: Color = MaterialTheme.colorScheme.surfaceContainerHigh, height: Dp = 124.dp) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(
        modifier.heightIn(min = height).clip(RoundedCornerShape(28.dp)).background(bg)
            .clickable(onClickLabel = src.title) { haptics.tap(); onClick() }.padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(src.icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(src.title, color = cs.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(src.subtitle, color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
    }
}

/** All six sources as a two-column grid. */
@Composable
fun SourceGrid(act: HomeActions, ui: HomeUi, onPicked: () -> Unit = {}, bg: Color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sources(act, ui).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { src -> SourceTile(src, { onPicked(); src.onClick() }, Modifier.weight(1f), bg) }
            }
        }
    }
}

/** "Search with…" bottom sheet: the one place every way of searching lives. */
@Composable
fun SourceSheet(onDismiss: () -> Unit, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surfaceContainerLow,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 32.dp).navigationBarsPadding()) {
            Text("Search with…", color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            Text("Choose where your image comes from", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 16.dp))
            SourceGrid(act, ui, onPicked = onDismiss)
        }
    }
}

/** Section heading with an optional "See all" link. */
@Composable
fun PxSection(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) Text(action, color = cs.primary, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clip(CircleShape).clickable(onClickLabel = action) { haptics.tap(); onAction() }.padding(horizontal = 8.dp, vertical = 6.dp))
    }
}

/** Recent searches as a segmented list: thumbnail, title, time. Tap to search again. */
@Composable
fun PxRecentList(act: HomeActions, limit: Int = 3, items: List<HistoryItem> = Store.history.take(limit)) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEachIndexed { i, item ->
            Row(
                Modifier.fillMaxWidth().clip(segmentShape(i, items.size, 24.dp, 6.dp)).background(cs.surfaceContainer)
                    .clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HistoryThumb(item, Modifier.size(52.dp), RoundedCornerShape(14.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(itemTitle(item), color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(timeAgo(item.time), color = cs.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }
    }
}

/** A small hint card (fills the space while history is short). */
@Composable
fun PxTip(text: String = "Tip: share any picture to Trace from another app to search it right away.") {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(cs.tertiaryContainer), contentAlignment = Alignment.Center) {
            Icon(TraceIcons.Lens, null, tint = cs.onTertiaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(text, color = cs.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)
    }
}

/** Gentle Expressive press: the element sinks a little with a spring while pressed. */
@Composable
fun Modifier.pressSpring(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Shown where recent searches would be, before the first one. */
@Composable
fun PxEmpty(text: String = "Your searches will show up here", modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().heightIn(min = 96.dp).clip(RoundedCornerShape(24.dp)).background(cs.surfaceContainerLow).padding(20.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = cs.onSurfaceVariant, fontSize = 14.sp) }
}

/** Thumbnail of a saved result page. */
@Composable
fun FavoriteThumb(fav: Favorite, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(16.dp)) {
    val cs = MaterialTheme.colorScheme
    var img by remember(fav.thumbPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(fav.thumbPath) { fav.thumbPath?.let { img = decodeThumb(it) } }
    Box(modifier.clip(shape).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val i = img
        if (i != null) Image(i, fav.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(TraceIcons.Bookmark, null, tint = cs.onSurfaceVariant)
    }
}

/**
 * Material 3 Expressive FAB menu: the FAB morphs from a rounded square (+) into a circle (✕),
 * and 2–6 pill items spring up above it one after another. No scrim; tapping outside closes it.
 */
@Composable
fun BoxScope.FabMenu(items: List<HomeAction>, bottomPadding: Dp = 16.dp) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var open by remember { mutableStateOf(false) }
    BackHandler(enabled = open) { open = false }
    val p by animateFloatAsState(if (open) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), label = "fabMenu")
    if (open) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open = false })
    }
    Column(
        Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = bottomPadding),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { i, a ->
            val delay = (items.size - 1 - i) * 35
            AnimatedVisibility(
                visible = open,
                enter = fadeIn(tween(160, delay)) +
                    scaleIn(tween(240, delay), initialScale = 0.6f, transformOrigin = TransformOrigin(1f, 1f)) +
                    slideInVertically(tween(240, delay)) { it / 2 },
                exit = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.85f, transformOrigin = TransformOrigin(1f, 1f)),
            ) {
                Row(
                    Modifier.shadow(3.dp, CircleShape).heightIn(min = 56.dp).clip(CircleShape).background(cs.primaryContainer)
                        .clickable(onClickLabel = a.label) { open = false; haptics.tap(); a.onClick() }
                        .padding(start = 18.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(a.icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(a.label, color = cs.onPrimaryContainer, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        val corner = (16f + 12f * p).dp
        val shape = RoundedCornerShape(corner)
        Box(
            Modifier.shadow(6.dp, shape).size(56.dp).clip(shape).background(lerp(cs.primaryContainer, cs.primary, p))
                .clickable(onClickLabel = if (open) "Close menu" else "Open search menu") { haptics.tap(); open = !open }
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (p > 0.5f) Icons.Default.Close else Icons.Default.Add, null,
                tint = lerp(cs.onPrimaryContainer, cs.onPrimary, p),
                modifier = Modifier.rotate(if (p <= 0.5f) p * 90f else (p - 1f) * 90f),
            )
        }
    }
}

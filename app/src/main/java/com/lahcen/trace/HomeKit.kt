package com.lahcen.trace

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Shared pieces the 16 home layouts are built from.

/** One thing the user can do from home. */
class HomeAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** The standard set of ways to start a search. */
fun homeActions(act: HomeActions, ui: HomeUi): List<HomeAction> = listOf(
    HomeAction("Camera", TraceIcons.Camera, act.camera),
    HomeAction("Gallery", TraceIcons.Gallery, act.gallery),
    HomeAction("Video", TraceIcons.Video, act.video),
    HomeAction("Several", TraceIcons.Batch, act.batch),
    HomeAction("Link", TraceIcons.Link, ui.askLink),
)

/** "Search" or "Search selection", from the remote text. */
@Composable
fun searchLabel(s: HomeState): String =
    if (s.highlight != null) "Search selection" else Remote.config.text("searchButton", "Search")

/**
 * The photo area: loading shimmer, the photo with circle-to-search and object dots, an image link,
 * or (empty) a tap-to-choose prompt.
 */
@Composable
fun PhotoPanel(
    s: HomeState,
    act: HomeActions,
    modifier: Modifier = Modifier,
    shape: Shape = CardShape,
    minHeight: Dp = 240.dp,
    background: Color = Card,
    empty: (@Composable () -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    val rc = Remote.config
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(shape)
            .background(background)
            .clickable(enabled = s.query == null && !s.busy, onClickLabel = "Choose a photo") { haptics.tap(); act.gallery() },
        contentAlignment = Alignment.Center,
    ) {
        val photo = s.photo
        when {
            s.busy && Pixel -> Box(Modifier.fillMaxWidth().height(minHeight), contentAlignment = Alignment.Center) { MorphLoader(size = 56.dp) }
            s.busy -> Shimmer(Modifier.fillMaxWidth().height(minHeight), shape)
            photo != null -> PhotoWithDots(photo, s.found, s.highlight, onClearHighlight = act.clearHighlight, circle = rc.feature("circleToSearch")) { box ->
                haptics.success(); act.searchObject(box)
            }
            s.query is Query.Link -> Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(TraceIcons.Link, null, tint = Accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    (s.query as Query.Link).url, color = Ink, fontSize = 14.sp,
                    maxLines = 4, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
            }
            empty != null -> empty()
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                Box(Modifier.size(58.dp).clip(CircleShape).background(Accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Add, null, tint = Accent)
                }
                Spacer(Modifier.height(12.dp))
                Text(rc.text("chooseTitle", "Choose a photo"), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, fontFamily = HeadFont)
                Spacer(Modifier.height(4.dp))
                Text(rc.text("chooseSubtitle", "or share one to Trace from any app"), color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
        if (s.query != null && !s.busy) {
            AppIconButton(
                onClick = { haptics.tap(); act.clear() },
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(36.dp).clip(CircleShape).background(Color(0x99000000)),
            ) { Icon(Icons.Default.Close, "Remove photo", tint = Color.White) }
        }
    }
}

/** Under the photo: the circle hint, Crop / Copy text, and the privacy note. */
@Composable
fun PhotoTools(s: HomeState, act: HomeActions, modifier: Modifier = Modifier) {
    if (s.photo == null || s.busy) return
    val circleHint = Remote.config.text("circleHint", "Circle anything to search it")
    Column(modifier) {
        Text(
            if (s.found.isNotEmpty()) "$circleHint, or tap a dot" else circleHint,
            color = Muted, fontSize = 12.sp, fontFamily = LabelFont, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Crop", act.crop, icon = TraceIcons.Crop)
            SecondaryButton("Copy text", act.ocr, icon = TraceIcons.Text)
        }
        Row(Modifier.padding(top = 10.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, tint = Accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("Location & metadata removed before upload", color = Muted, fontSize = 12.sp, fontFamily = LabelFont)
        }
    }
}

/** Update prompt, remote announcement and copied-image offer, stacked. */
@Composable
fun HomeNotices(s: HomeState, act: HomeActions, modifier: Modifier = Modifier, showClip: Boolean = true) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val rc = Remote.config
    val prefs = remember { Prefs(ctx) }
    var dismissed by remember { mutableStateOf(prefs.dismissedBanner) }
    val installed = remember { installedBuild(ctx) }
    val updateUrl = rc.updateUrl
    val banner = rc.banner
    val showBanner = banner != null && banner.id != dismissed
    val showUpdate = updateUrl != null && rc.latestBuild > installed
    if (!showUpdate && !showBanner && (s.clip == null || !showClip)) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showUpdate && updateUrl != null) {
            NoticeCard("A new version of Trace is ready", "Update") { haptics.tap(); openInBrowser(ctx, updateUrl) }
        }
        if (showBanner && banner != null) {
            NoticeCard(banner.text, if (banner.url != null) "Open" else null, onDismiss = { dismissed = banner.id; prefs.dismissedBanner = banner.id }) {
                banner.url?.let { openInBrowser(ctx, it) }
            }
        }
        if (s.clip != null && showClip) ClipBanner(s.clip, onSearch = { haptics.tap(); act.clipSearch() }, onDismiss = act.clipDismiss)
    }
}

/** Small preview of a past search (photo, or a link icon). */
@Composable
fun HistoryThumb(item: HistoryItem, modifier: Modifier = Modifier, shape: Shape = smallShape()) {
    var img by remember(item.photoPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.photoPath) { item.photoPath?.let { img = decodeThumb(it) } }
    Box(modifier.clip(shape).background(CardSolid), contentAlignment = Alignment.Center) {
        val i = img
        if (i != null) Image(i, "Past search", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(if (item.link != null) TraceIcons.Link else TraceIcons.Gallery, null, tint = Muted)
    }
}

/** A row of recent searches; tap one to search it again. Nothing is shown before the first search. */
@Composable
fun RecentRow(act: HomeActions, modifier: Modifier = Modifier, size: Dp = 64.dp, limit: Int = 8, shape: Shape = smallShape(16), title: String? = "Recent") {
    val items = Store.history.take(limit)
    if (items.isEmpty()) return
    val haptics = rememberHaptics()
    Column(modifier) {
        if (title != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = HeadFont, modifier = Modifier.weight(1f))
                AppTextButton(onClick = { haptics.tap(); act.history() }) { Text("See all", color = Accent, fontSize = 14.sp) }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { item ->
                HistoryThumb(item, Modifier.size(size).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, shape)
            }
        }
    }
}

/** A grid of recent searches. */
@Composable
fun RecentGrid(act: HomeActions, modifier: Modifier = Modifier, columns: Int = 3, limit: Int = 6, shape: Shape = smallShape(16)) {
    val items = Store.history.take(limit)
    if (items.isEmpty()) return
    val haptics = rememberHaptics()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    HistoryThumb(item, Modifier.weight(1f).aspectRatio(1f).clickable(onClickLabel = "Search again") { haptics.tap(); act.openHistory(item) }, shape)
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A tile with an icon and label (used by grid-style homes). */
@Composable
fun ActionTile(a: HomeAction, modifier: Modifier = Modifier, height: Dp = 76.dp, tint: Color = Accent, subtitle: String? = null) {
    val haptics = rememberHaptics()
    Box(
        modifier
            .heightIn(min = height)
            .clip(CardShape)
            .background(Card)
            .then(if (Fam == Family.IOS || Fam == Family.RADAR || Fam == Family.TERMINAL) Modifier.border(1.dp, Line, CardShape) else Modifier)
            .clickable(onClickLabel = a.label) { haptics.tap(); a.onClick() }
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(a.icon, null, tint = tint, modifier = Modifier.size(24.dp))
            Text(a.label, color = Ink, fontSize = 13.sp, maxLines = 1, fontFamily = LabelFont)
            if (subtitle != null) Text(subtitle, color = Muted, fontSize = 11.sp, maxLines = 1)
        }
    }
}

/** A link field in the style's look. */
@Composable
fun LinkField(act: HomeActions, modifier: Modifier = Modifier, placeholder: String = "Paste an image link", trailing: (@Composable () -> Unit)? = null) {
    var link by rememberSaveable { mutableStateOf("") }
    val haptics = rememberHaptics()
    if (IsIos) {
        AppTextField(
            link, { link = it }, placeholder, modifier, leading = Icons.Default.Search,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) act.link(link) }),
            trailing = trailing ?: {
                AppIconButton(onClick = { if (link.isNotBlank()) { haptics.tap(); act.link(link) } }) {
                    Icon(TraceIcons.Link, "Search this link", tint = if (link.isBlank()) Muted else Accent)
                }
            },
        )
        return
    }
    OutlinedTextField(
        value = link,
        onValueChange = { link = it },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = ButtonShape,
        leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
        placeholder = { Text(placeholder, color = Muted, fontFamily = LabelFont) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) act.link(link) }),
        trailingIcon = trailing ?: {
            AppIconButton(onClick = { if (link.isNotBlank()) { haptics.tap(); act.link(link) } }) {
                Icon(TraceIcons.Link, "Search this link", tint = if (link.isBlank()) Muted else Accent)
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent.copy(alpha = 0.6f),
            unfocusedBorderColor = if (Fam == Family.GOOGLE || Fam == Family.HARMONY) Color.Transparent else Line,
            focusedContainerColor = Card,
            unfocusedContainerColor = Card,
            cursorColor = Accent,
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
        ),
    )
}

/** Ask for an image link (for layouts without a visible link field). */
@Composable
fun LinkDialog(onDismiss: () -> Unit, onSearch: (String) -> Unit) {
    var link by remember { mutableStateOf("") }
    AppDialog(
        onDismiss = onDismiss, title = "Search an image link", confirm = "Search",
        onConfirm = { if (link.isNotBlank()) onSearch(link) }, confirmEnabled = link.isNotBlank(),
        message = if (IsIos) "Paste the address of a picture." else null,
    ) {
        AppTextField(
            link, { link = it }, placeholder = "https://…",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) onSearch(link) }),
        )
    }
}

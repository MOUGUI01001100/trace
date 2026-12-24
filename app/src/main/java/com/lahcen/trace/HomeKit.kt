package com.lahcen.trace

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.layout.boundsInWindow

import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.material3.minimumInteractiveComponentSize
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
    /** With a photo, the panel takes the photo's own shape instead of a wide frame with side bars. */
    fitPhoto: Boolean = false,
) {
    val haptics = rememberHaptics()
    val rc = Remote.config
    val wrap = fitPhoto && s.photo != null && !s.busy
    Box(
        modifier
            .then(if (wrap) Modifier else Modifier.fillMaxWidth().heightIn(min = minHeight))
            // Where the photo sits on screen, so the results can fly it from exactly here into their top bar.
            .then(if (s.photo != null) Modifier.onGloballyPositioned { c -> PhotoFlight.from = c.boundsInWindow() } else Modifier)
            .clip(shape)
            .background(background)
            .clickable(enabled = s.query == null && !s.busy, onClickLabel = str(R.string.choose_a_photo)) { haptics.tap(); act.gallery() },
        contentAlignment = Alignment.Center,
    ) {
        val photo = s.photo
        when {
            s.busy -> Box(Modifier.fillMaxWidth().height(minHeight), contentAlignment = Alignment.Center) { MorphLoader(size = 56.dp) }
            s.busy -> Shimmer(Modifier.fillMaxWidth().height(minHeight), shape)
            photo != null -> PhotoWithDots(photo, s.found, s.highlight, onClearHighlight = act.clearHighlight, circle = Flags.circleToSearch) { box ->
                haptics.success(); act.searchObject(box)
            }
            s.query is Query.Link -> Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(TraceIcons.Link, null, tint = Accent)
                Spacer(Modifier.height(8.dp))
                Text(
                    (s.query as Query.Link).url, color = Ink, fontSize = TextSize.Subhead,
                    maxLines = 4, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
            }
            empty != null -> empty()
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                Box(Modifier.size(58.dp).clip(CircleShape).background(Accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(LineIcons.Plus, null, tint = Accent)
                }
                Spacer(Modifier.height(12.dp))
                Text(tx("chooseTitle", str(R.string.choose_a_photo)), color = Ink, fontSize = TextSize.Headline, fontWeight = FontWeight.Medium, fontFamily = HeadFont)
                Spacer(Modifier.height(4.dp))
                Text(tx("chooseSubtitle", str(R.string.or_share_one_to_trace_from)), color = Muted, fontSize = TextSize.Footnote, textAlign = TextAlign.Center)
            }
        }
        if (s.query != null && !s.busy) {
            AppIconButton(
                onClick = { haptics.tap(); act.clear() },
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).minimumInteractiveComponentSize().size(36.dp).clip(CircleShape).background(Tok.scrim),
            ) { Icon(LineIcons.Close, str(R.string.remove_photo), tint = Color.White) }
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
        if (showUpdate && updateUrl != null) UpdatePill { haptics.tap(); openInBrowser(ctx, updateUrl) }
        if (showBanner && banner != null) {
            NoticeCard(banner.text, if (banner.url != null) str(R.string.open) else null, onDismiss = { dismissed = banner.id; prefs.dismissedBanner = banner.id }) {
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
        if (i != null) Image(i, str(R.string.past_search), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(if (item.link != null) TraceIcons.Link else TraceIcons.Gallery, null, tint = Muted)
    }
}

/** Ask for an image link (for layouts without a visible link field). */
@Composable
fun LinkDialog(onDismiss: () -> Unit, onSearch: (String) -> Unit) {
    var link by remember { mutableStateOf("") }
    AppDialog(
        onDismiss = onDismiss, title = str(R.string.search_an_image_link), confirm = str(R.string.search),
        onConfirm = { if (link.isNotBlank()) onSearch(link) }, confirmEnabled = link.isNotBlank(),
        message = null,
    ) {
        AppTextField(
            link, { link = it }, placeholder = "https://…",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) onSearch(link) }),
        )
    }
}


/** The photo's place on the photo screen (window coordinates), for its flight into the results' top bar. */
object PhotoFlight { @Volatile var from: androidx.compose.ui.geometry.Rect? = null }

/** A new version: a small pill (orange dot, "Update available", arrow), calmer than a full card mid-page. */
@Composable
fun UpdatePill(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.springPress(0.96f).height(36.dp).clip(CircleShape).background(Ui.CardBg)
            .clickable(onClickLabel = str(R.string.update), onClick = onClick).padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Ui.Accent))
        Text(str(R.string.update_available), color = cs.onSurface, fontSize = TextSize.Footnote.barCapped(), fontWeight = FontWeight.SemiBold, maxLines = 1)
        Icon(LineIcons.ChevronRight, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

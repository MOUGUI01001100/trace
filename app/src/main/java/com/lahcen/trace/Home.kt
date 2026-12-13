package com.lahcen.trace

import android.graphics.RectF
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.delay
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
    val clearHighlight: () -> Unit,
    val clipSearch: () -> Unit,
    val clipDismiss: () -> Unit,
    val history: () -> Unit,
    val favorites: () -> Unit,
    val settings: () -> Unit,
    val openHistory: (HistoryItem) -> Unit,
    /** Pick the newest screenshot (photo picker, then the crop box). */
    val screenshot: () -> Unit = gallery,
)

/** What the home screen shows right now. */
class HomeState(
    val query: Query?,
    val busy: Boolean,
    val found: List<Found>,
    val highlight: RectF?,
    val clip: ClipOffer?,
) {
    val photo: Query.Photo? get() = query as? Query.Photo
    val ready: Boolean get() = query != null && !busy
}

/** Things only the home screen itself handles. */
class HomeUi(val askLink: () -> Unit)

/** The home screen: one completely different layout per app style. */
@Composable
fun HomeScreen(query: Query?, busy: Boolean, found: List<Found>, highlight: RectF?, clip: ClipOffer?, act: HomeActions) {
    val s = HomeState(query, busy, found, highlight, clip)
    var linkOpen by remember { mutableStateOf(false) }
    val ui = HomeUi(askLink = { linkOpen = true })
    Box(Modifier.fillMaxSize().background(Bg)) {
        StyleGlows()
        when (Palette.style) {
            AppStyle.GLASS_HUB -> HomeGlassHub(s, act, ui)
            AppStyle.SPOTLIGHT -> HomeSpotlight(s, act, ui)
            AppStyle.PHOTO_SHEET -> HomePhotoSheet(s, act, ui)
            AppStyle.WIDGETS -> HomeWidgets(s, act, ui)
            AppStyle.LENS -> HomeLens(s, act, ui)
            AppStyle.MATERIAL_YOU -> HomeMaterialYou(s, act, ui)
            AppStyle.EXPRESSIVE -> HomeExpressive(s, act, ui)
            AppStyle.BOTTOM_NAV -> HomeBottomNav(s, act, ui)
            AppStyle.SERVICE_CARDS -> HomeServiceCards(s, act, ui)
            AppStyle.ORB -> HomeOrb(s, act, ui)
            AppStyle.SPLIT -> HomeSplit(s, act, ui)
            AppStyle.ATOMIC -> HomeAtomic(s, act, ui)
            AppStyle.TERMINAL -> HomeTerminal(s, act, ui)
            AppStyle.EDITORIAL -> HomeEditorial(s, act, ui)
            AppStyle.RADAR -> HomeRadar(s, act, ui)
            AppStyle.SCRAPBOOK -> HomeScrapbook(s, act, ui)
            AppStyle.PX_CAMERA -> HomePxCamera(s, act, ui)
            AppStyle.PX_PHOTOS -> HomePxPhotos(s, act, ui)
            AppStyle.PX_SETTINGS -> HomePxSettings(s, act, ui)
            AppStyle.PX_CIRCLE -> HomePxCircle(s, act, ui)
            AppStyle.PX_EXPRESSIVE -> HomePxExpressive(s, act, ui)
            AppStyle.PX_GLANCE -> HomePxGlance(s, act, ui)
            AppStyle.MY_DISCOVER -> HomeMyDiscover(s, act, ui)
            AppStyle.MY_FAB -> HomeMyFab(s, act, ui)
            AppStyle.MY_TABS -> HomeMyTabs(s, act, ui)
            AppStyle.MY_CAROUSEL -> HomeMyCarousel(s, act, ui)
            AppStyle.MY_WEEK -> HomeMyWeek(s, act, ui)
            AppStyle.MY_SCANNER -> HomeMyScanner(s, act, ui)
            AppStyle.CL_BIG -> HomeClBig(s, act, ui)
            AppStyle.CL_SOURCE -> HomeClSource(s, act, ui)
            AppStyle.CL_SEARCHBAR -> HomeClSearchBar(s, act, ui)
            AppStyle.CL_NAV -> HomeClNav(s, act, ui)
            AppStyle.CL_GRID -> HomeClGrid(s, act, ui)
            AppStyle.CL_SELECT -> HomeClSelect(s, act, ui)
            AppStyle.IOS_TABS -> HomeIosTabs(s, act, ui)
            AppStyle.IOS_LIBRARY -> HomeIosLibrary(s, act, ui)
            AppStyle.IOS_CIRCLE -> HomeIosCircle(s, act, ui)
            AppStyle.IOS_SHEET -> HomeIosSheet(s, act, ui)
            AppStyle.IOS_TODAY -> HomeIosToday(s, act, ui)
            AppStyle.IOS_GRID -> HomeIosGrid(s, act, ui)
        }
    }
    if (linkOpen) LinkDialog(onDismiss = { linkOpen = false }, onSearch = { linkOpen = false; act.link(it) })
}

/**
 * The chosen photo. Like Google's "Circle to Search": draw around anything with a finger and
 * that part is searched. Objects found on the phone also get a dot you can tap.
 */
@Composable
fun PhotoWithDots(
    photo: Query.Photo,
    found: List<Found>,
    highlight: RectF?,
    onClearHighlight: () -> Unit,
    circle: Boolean = true,
    onPick: (RectF) -> Unit,
) {
    val haptics = rememberHaptics()
    val ratio = photo.preview.width.toFloat() / photo.preview.height.coerceAtLeast(1)
    val density = LocalDensity.current
    val dot = with(density) { 10.dp.toPx() }
    val hit = with(density) { 34.dp.toPx() }
    val minSide = with(density) { 28.dp.toPx() }
    val accent = Accent

    var stroke by remember(photo) { mutableStateOf<List<Offset>>(emptyList()) }
    var selection by remember(photo) { mutableStateOf<Rect?>(null) }
    var area by remember { mutableStateOf(Size.Zero) }
    val reveal = remember(photo) { Animatable(0f) }

    // After a circle is drawn: animate the selection in, then search that part.
    LaunchedEffect(selection) {
        val r = selection ?: return@LaunchedEffect
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(380))
        delay(120)
        if (area.width > 0f && area.height > 0f) {
            onPick(RectF(r.left / area.width, r.top / area.height, r.right / area.width, r.bottom / area.height))
        }
        delay(300)
        stroke = emptyList()
        selection = null // the highlight passed in by the app keeps the part outlined
    }

    Box(Modifier.heightIn(max = 420.dp).aspectRatio(ratio)) {
        Image(
            bitmap = photo.preview,
            contentDescription = "Selected photo",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { area = it.toSize() }
                .pointerInput(found, highlight) {
                    detectTapGestures { p ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val best = found.minByOrNull { (Offset(it.box.centerX() * w, it.box.centerY() * h) - p).getDistance() }
                        if (best != null && highlight == null &&
                            (Offset(best.box.centerX() * w, best.box.centerY() * h) - p).getDistance() < hit
                        ) {
                            onPick(best.box)
                        } else if (highlight != null) {
                            onClearHighlight() // tap the photo to clear the selection
                        }
                    }
                }
                .pointerInput(photo, circle) {
                    if (!circle) return@pointerInput
                    detectDragGestures(
                        onDragStart = { p -> selection = null; stroke = listOf(p); haptics.tick() },
                        onDrag = { change, _ ->
                            change.consume() // keep the page from scrolling while drawing
                            val p = change.position
                            stroke = stroke + Offset(p.x.coerceIn(0f, size.width.toFloat()), p.y.coerceIn(0f, size.height.toFloat()))
                        },
                        onDragEnd = {
                            val r = boundsOf(stroke)
                            if (r != null && r.width >= minSide && r.height >= minSide) {
                                haptics.success()
                                selection = r
                            } else {
                                stroke = emptyList()
                            }
                        },
                        onDragCancel = { stroke = emptyList() },
                    )
                }
                .semantics {
                    contentDescription = "Photo. Draw a circle around anything to search it" +
                        if (found.isNotEmpty()) ", or tap one of ${found.size} dots." else "."
                },
        ) {
            // While drawing/animating use the live selection; afterwards keep the last searched part outlined.
            val sel = selection ?: highlight?.let {
                Rect(it.left * size.width, it.top * size.height, it.right * size.width, it.bottom * size.height)
            }
            if (sel != null) {
                // Dim everything outside the selection, then a bright rounded frame.
                val k = if (selection != null) reveal.value else 1f
                val dim = Color.Black.copy(alpha = 0.45f * k)
                drawRect(dim, Offset.Zero, Size(size.width, sel.top))
                drawRect(dim, Offset(0f, sel.bottom), Size(size.width, size.height - sel.bottom))
                drawRect(dim, Offset(0f, sel.top), Size(sel.left, sel.height))
                drawRect(dim, Offset(sel.right, sel.top), Size(size.width - sel.right, sel.height))
                val grow = (1f - k) * 18f
                val frame = Rect(sel.left - grow, sel.top - grow, sel.right + grow, sel.bottom + grow)
                drawRoundRect(
                    accent.copy(alpha = 0.35f * k), frame.topLeft, frame.size, CornerRadius(26f),
                    style = Stroke(width = 10.dp.toPx()),
                )
                drawRoundRect(
                    Color.White.copy(alpha = k), frame.topLeft, frame.size, CornerRadius(26f),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
            if (stroke.size > 1) {
                val path = smoothPath(stroke)
                val fade = if (selection != null) 1f - reveal.value else 1f
                drawPath(path, accent.copy(alpha = 0.35f * fade), style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, Color.White.copy(alpha = 0.95f * fade), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (sel == null && stroke.isEmpty()) {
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

/** The smallest rectangle around the drawn points. */
private fun boundsOf(points: List<Offset>): Rect? {
    if (points.size < 3) return null
    return Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
}

/** A smooth line through the finger's points (midpoint curves), so the circle looks hand-drawn, not jagged. */
private fun smoothPath(points: List<Offset>): Path = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val cur = points[i]
        quadraticTo(prev.x, prev.y, (prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
    }
    lineTo(points.last().x, points.last().y)
}

/** A small card for updates and announcements set in the remote settings file. */
@Composable
fun NoticeCard(text: String, action: String?, onDismiss: (() -> Unit)? = null, onAction: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Accent.copy(alpha = 0.12f))
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        if (action != null) TextButton(onClick = onAction) { Text(action, color = Accent, fontWeight = FontWeight.SemiBold) }
        if (onDismiss != null) IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Dismiss", tint = Muted) }
    }
}

@Composable
fun ClipBanner(clip: ClipOffer?, onSearch: () -> Unit, onDismiss: () -> Unit) {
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

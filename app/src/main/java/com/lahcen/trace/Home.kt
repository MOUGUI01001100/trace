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
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.withFrameNanos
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
    /** Search a picture taken on the home screen (camera-first style). */
    val captured: (android.graphics.Bitmap) -> Unit = {},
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
        HomeComposer(s, act, ui)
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

    // Elastic drawing: the white line follows the finger on a spring, so it trails a little and catches up.
    var stroke by remember(photo) { mutableStateOf<List<Offset>>(emptyList()) } // the drawn (sprung) line
    var finger by remember(photo) { mutableStateOf<List<Offset>>(emptyList()) } // where the finger really went
    var drawing by remember(photo) { mutableStateOf(false) }
    var strokeId by remember(photo) { mutableStateOf(0) } // one per circle, so the spring runs from finger down to settle
    var selection by remember(photo) { mutableStateOf<Rect?>(null) }
    // Adjusting the circled part: drag a corner to resize, drag inside to move it.
    var edit by remember(photo) { mutableStateOf<Rect?>(null) }
    var grab by remember(photo) { mutableStateOf(-1) } // 0..3 = corner (TL, TR, BR, BL), 4 = whole box, -1 = drawing
    val liveHighlight = androidx.compose.runtime.rememberUpdatedState(highlight)
    LaunchedEffect(highlight) { edit = null }
    var area by remember { mutableStateOf(Size.Zero) }
    val reveal = remember(photo) { Animatable(0f) }

    LaunchedEffect(strokeId) {
        if (strokeId == 0) return@LaunchedEffect
        var tip = finger.firstOrNull() ?: return@LaunchedEffect
        val stiff = tx("circleSpring", "520").toFloatOrNull()?.coerceIn(50f, 5000f) ?: 520f
        val damp = tx("circleDamping", "42").toFloatOrNull()?.coerceIn(5f, 200f) ?: 42f
        var vel = Offset.Zero
        var last = 0L
        var settled = 0L
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0.001f, 0.033f)
            last = now
            val goal = finger.lastOrNull() ?: break
            // Spring that keeps the line just behind the finger. Tunable over the air:
            // texts.circleSpring (stiffness) and texts.circleDamping in config/remote.json.
            val acc = (goal - tip) * stiff - vel * damp
            vel += acc * dt
            tip += vel * dt
            if ((tip - (stroke.lastOrNull() ?: Offset.Zero)).getDistance() > 1.5f) stroke = stroke + tip
            if (!drawing) {
                // Finger lifted: let the line reach the end of the circle, then settle into the frame.
                if ((goal - tip).getDistance() < 2f && vel.getDistance() < 60f) break
                if (settled == 0L) settled = now
                if (now - settled > 400_000_000L) break
            }
        }
        if (!drawing) {
            val r = boundsOf(finger)
            if (r != null && r.width >= minSide && r.height >= minSide) {
                haptics.success()
                selection = r
            } else {
                stroke = emptyList()
            }
            finger = emptyList()
        }
    }

    // After a circle is drawn: the line melts into the frame (with a small bounce), then that part is searched.
    LaunchedEffect(selection) {
        val r = selection ?: return@LaunchedEffect
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(340, easing = LinearEasing))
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
                    val reach = 36.dp.toPx()
                    fun current(): Rect? = edit ?: liveHighlight.value?.let {
                        Rect(it.left * size.width, it.top * size.height, it.right * size.width, it.bottom * size.height)
                    }
                    detectDragGestures(
                        onDragStart = { p ->
                            val r = current()
                            val corners = r?.let { listOf(it.topLeft, it.topRight, it.bottomRight, it.bottomLeft) }
                            val near = corners?.withIndex()?.minByOrNull { (it.value - p).getDistance() }
                            grab = when {
                                r == null || selection != null -> -1
                                near != null && (near.value - p).getDistance() < reach -> near.index
                                r.contains(p) -> 4
                                else -> -1
                            }
                            if (grab >= 0) {
                                edit = r; haptics.tick()
                            } else {
                                selection = null; finger = listOf(p); stroke = listOf(p); drawing = true; strokeId++; haptics.tick()
                            }
                        },
                        onDrag = { change, delta ->
                            change.consume() // keep the page from scrolling while drawing
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val r = edit
                            if (grab >= 0 && r != null) {
                                val p = Offset(change.position.x.coerceIn(0f, w), change.position.y.coerceIn(0f, h))
                                edit = when (grab) {
                                    0 -> Rect(minOf(p.x, r.right - minSide), minOf(p.y, r.bottom - minSide), r.right, r.bottom)
                                    1 -> Rect(r.left, minOf(p.y, r.bottom - minSide), maxOf(p.x, r.left + minSide), r.bottom)
                                    2 -> Rect(r.left, r.top, maxOf(p.x, r.left + minSide), maxOf(p.y, r.top + minSide))
                                    3 -> Rect(minOf(p.x, r.right - minSide), r.top, r.right, maxOf(p.y, r.top + minSide))
                                    else -> {
                                        val dx = delta.x.coerceIn(-r.left, w - r.right)
                                        val dy = delta.y.coerceIn(-r.top, h - r.bottom)
                                        r.translate(dx, dy)
                                    }
                                }
                            } else {
                                val p = change.position
                                finger = finger + Offset(p.x.coerceIn(0f, w), p.y.coerceIn(0f, h))
                            }
                        },
                        onDragEnd = {
                            val r = edit
                            if (grab >= 0 && r != null && area.width > 0f) {
                                haptics.tick()
                                onPick(RectF(r.left / area.width, r.top / area.height, r.right / area.width, r.bottom / area.height))
                            } else drawing = false
                            grab = -1
                        },
                        onDragCancel = { if (grab < 0) { drawing = false; finger = emptyList(); stroke = emptyList() }; grab = -1; edit = null },
                    )
                }
                .semantics {
                    contentDescription = "Photo. Draw a circle around anything to search it. Drag a corner of the circled part to resize it, or drag inside it to move it" +
                        if (found.isNotEmpty()) ", or tap one of ${found.size} dots." else "."
                },
        ) {
            // While drawing/animating use the live selection; afterwards keep the last searched part outlined.
            val sel = selection ?: edit ?: highlight?.let {
                Rect(it.left * size.width, it.top * size.height, it.right * size.width, it.bottom * size.height)
            }
            // 0..1 over the melt; the line slides onto the frame with a small overshoot, then the brackets take over.
            val t = if (selection != null) reveal.value else 1f
            if (sel != null) {
                // Dim everything outside the selection, then four white rounded corner brackets.
                val k = ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)
                val radius = 22.dp.toPx()
                // Dim outside a rounded hole whose corners follow the white brackets exactly.
                val hole = Path().apply {
                    fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(sel, CornerRadius(radius)))
                }
                drawPath(hole, Color.Black.copy(alpha = 0.55f * k))
                drawPath(
                    cornerBrackets(sel, (if (grab >= 0) 40 else 34).dp.toPx(), radius), Color.White.copy(alpha = k),
                    style = Stroke(width = (if (grab >= 0) 5 else 4).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            if (stroke.size > 1) {
                val pts = if (selection != null && sel != null) {
                    // Each point slides onto the frame along the line from the centre (easeOutBack = small bounce).
                    val m = 1f + 2.7f * (t - 1f).let { it * it * it } + 1.7f * (t - 1f).let { it * it }
                    val c = sel.center
                    val hw = sel.width / 2f
                    val hh = sel.height / 2f
                    stroke.map { p ->
                        val d = p - c
                        val f = minOf(if (d.x != 0f) hw / kotlin.math.abs(d.x) else Float.MAX_VALUE, if (d.y != 0f) hh / kotlin.math.abs(d.y) else Float.MAX_VALUE)
                        val target = if (f == Float.MAX_VALUE) p else c + d * f
                        p + (target - p) * m
                    }
                } else stroke
                val fade = if (selection != null) (1f - (t - 0.55f) / 0.45f).coerceIn(0f, 1f) else 1f
                drawPath(smoothPath(pts), Color.White.copy(alpha = 0.95f * fade), style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                // A soft glow under the fingertip while drawing.
                if (selection == null) {
                    val tip = pts.last()
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent), center = tip, radius = 22.dp.toPx()),
                        radius = 22.dp.toPx(), center = tip,
                    )
                }
            }
        }
        // Objects the phone found by itself: a small "Tap to select" chip on each, like Claude's buttons.
        if (highlight == null && selection == null && edit == null && stroke.isEmpty() && area.width > 0f) {
            val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            found.forEach { f ->
                val cx = (f.box.centerX() * area.width).toInt()
                val cy = (f.box.centerY() * area.height).toInt()
                Row(
                    Modifier
                        .layout { m, c ->
                            val pl = m.measure(c.copy(minWidth = 0, minHeight = 0))
                            layout(0, 0) { pl.place(cx - pl.width / 2, cy - pl.height / 2) }
                        }
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color(0xEB303030) else Color(0xEBF4F3EE))
                        .border(1.dp, if (dark) Color(0xFF393939) else Color(0x1F000000), CircleShape)
                        .clickable(onClickLabel = "Select this object") { haptics.tap(); onPick(f.box) }
                        .padding(start = 12.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (dark) Color.White else Color(0xFF141414)))
                    Text(
                        tx("tapToSelect", "Tap to select"), color = if (dark) Color.White else Color(0xFF141414),
                        fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/** Four rounded corner brackets around [r]: arms [arm] long, corner radius [radius]. */
private fun cornerBrackets(r: Rect, arm: Float, radius: Float): Path = Path().apply {
    val a = minOf(arm, r.width / 2f, r.height / 2f)
    val rr = minOf(radius, a)
    val d = rr * 2f
    moveTo(r.left, r.top + a); lineTo(r.left, r.top + rr)
    arcTo(Rect(r.left, r.top, r.left + d, r.top + d), 180f, 90f, false); lineTo(r.left + a, r.top)
    moveTo(r.right - a, r.top); lineTo(r.right - rr, r.top)
    arcTo(Rect(r.right - d, r.top, r.right, r.top + d), 270f, 90f, false); lineTo(r.right, r.top + a)
    moveTo(r.right, r.bottom - a); lineTo(r.right, r.bottom - rr)
    arcTo(Rect(r.right - d, r.bottom - d, r.right, r.bottom), 0f, 90f, false); lineTo(r.right - a, r.bottom)
    moveTo(r.left + a, r.bottom); lineTo(r.left + rr, r.bottom)
    arcTo(Rect(r.left, r.bottom - d, r.left + d, r.bottom), 90f, 90f, false); lineTo(r.left, r.bottom - a)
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
        if (action != null) AppTextButton(onClick = onAction) { Text(action, color = Accent, fontWeight = FontWeight.SemiBold) }
        if (onDismiss != null) AppIconButton(onClick = onDismiss) { Icon(LineIcons.Close, "Dismiss", tint = Muted) }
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
        AppTextButton(onClick = onSearch) { Text("Search", color = Accent) }
        AppIconButton(onClick = onDismiss) { Icon(LineIcons.Close, "Dismiss", tint = Muted) }
    }
}

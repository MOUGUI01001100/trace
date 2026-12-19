package com.lahcen.trace
import androidx.compose.runtime.mutableStateListOf

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.min

private enum class Grab { NONE, MOVE, TL, TR, BL, BR }

/** Aspect ratios for the frame (null = free, 0 = the photo's own). */
private val Ratios get() = listOf(str(R.string.ratio_free) to null, str(R.string.ratio_square) to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "16:9" to 16f / 9f, str(R.string.ratio_original) to 0f)

private fun editIcon(name: String, d: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        PathParser().parsePathString(d).toNodes(), fill = null,
        stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )
}.build()
internal val IconRotate by lazy { editIcon("rotate", "M4.5 12a7.5 7.5 0 1 0 2.2-5.3M4.5 4.5v4h4") }
internal val IconFlipH by lazy { editIcon("fliph", "M12 3v2M12 8v2M12 13v2M12 18v3M9 6L3.5 18H9zM15 6l5.5 12H15z") }
private val IconFlipV by lazy { editIcon("flipv", "M3 12h2M8 12h2M13 12h2M18 12h3M6 9L18 3.5V9zM6 15l12 5.5V15z") }
private val IconWand by lazy { editIcon("wand", "M4 20L15 9M14 4v3M12.5 5.5h3M19 9v3M17.5 10.5h3") }
internal val IconUndo by lazy { editIcon("undo", "M9 7L4.5 11.5 9 16M4.5 11.5H15a5 5 0 0 1 0 10h-2") }

/**
 * Edit before searching: frame (same corner brackets as circling, with ratio chips), rotate, flip,
 * enhance, snap the frame to an object the phone found, and a plain background (object cut out).
 */
@Composable
fun CropScreen(bitmap: Bitmap, onCancel: () -> Unit, onDone: (Bitmap) -> Unit, actionLabel: String = str(R.string.search_this_part)) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val line = Tok.line
    // Ask Google Play to download the cut-out model now, so "Plain background" works on the first tap.
    LaunchedEffect(Unit) { prefetchCutOut(ctx) }

    // The edit steps; the picture shown is rebuilt from the original each time, so Reset is exact.
    var turns by remember { mutableIntStateOf(0) }
    var flipH by remember { mutableStateOf(false) }
    var flipV by remember { mutableStateOf(false) }
    var enhance by remember { mutableStateOf(false) }
    var plain by remember { mutableStateOf(false) }
    var cutout by remember { mutableStateOf<Bitmap?>(null) }
    var cutting by remember { mutableStateOf(false) }
    var work by remember { mutableStateOf(bitmap) }
    LaunchedEffect(turns, flipH, flipV, enhance, plain, cutout) {
        val base = if (plain) cutout ?: bitmap else bitmap
        work = withContext(Dispatchers.Default) { edited(base, turns, flipH, flipV, enhance) }
    }
    val img: ImageBitmap = remember(work) { work.asImageBitmap() }

    var area by remember { mutableStateOf(Size.Zero) }
    var sel by remember { mutableStateOf(Rect(0.1f, 0.1f, 0.9f, 0.9f)) }
    var ratio by remember { mutableIntStateOf(0) } // index into Ratios
    val handle = with(LocalDensity.current) { 34.dp.toPx() }
    val minFrac = 0.06f

    // Objects for "Snap to an object".
    var found by remember { mutableStateOf<List<Found>>(emptyList()) }
    LaunchedEffect(work) { found = runCatching { detectObjects(work) }.getOrDefault(emptyList()).take(4) }

    fun fitted(): Rect {
        if (area.width <= 0f || area.height <= 0f) return Rect.Zero
        val s = min(area.width / work.width, area.height / work.height)
        val w = work.width * s
        val h = work.height * s
        val l = (area.width - w) / 2f
        val t = (area.height - h) / 2f
        return Rect(l, t, l + w, t + h)
    }
    fun toScreen(r: Rect, f: Rect) = Rect(f.left + r.left * f.width, f.top + r.top * f.height, f.left + r.right * f.width, f.top + r.bottom * f.height)
    /** The ratio as width/height in fractions of this picture (null = free). */
    fun fracRatio(): Float? {
        val r = Ratios[ratio].second ?: return null
        val px = if (r == 0f) work.width.toFloat() / work.height else r
        return px * work.height / work.width
    }
    fun applyRatio() {
        val fr = fracRatio() ?: return
        val c = sel.center
        var w = sel.width
        var h = w / fr
        if (h > 1f) { h = 1f; w = h * fr }
        if (w > 1f) { w = 1f; h = w / fr }
        val l = (c.x - w / 2).coerceIn(0f, 1f - w)
        val t = (c.y - h / 2).coerceIn(0f, 1f - h)
        sel = Rect(l, t, l + w, t + h)
    }
    // Undo: every step (rotate, flip, enhance, ratio, snap, cut-out, a frame drag) can be taken back.
    val undo = remember { mutableStateListOf<EditSnap>() }
    fun snap() { undo.add(EditSnap(turns, flipH, flipV, enhance, plain, sel, ratio)); if (undo.size > 30) undo.removeAt(0) }
    fun undoLast() {
        val u = undo.removeLastOrNull() ?: return
        turns = u.turns; flipH = u.flipH; flipV = u.flipV; enhance = u.enhance; plain = u.plain; sel = u.sel; ratio = u.ratio
    }
    // Rotations and flips carry the frame along with the picture.
    fun rotateSel(r: Rect) = Rect(1f - r.bottom, r.left, 1f - r.top, r.right)

    Column(Modifier.fillMaxSize().background(cs.surface).navigationBarsPadding()) {
        ScreenBar(str(R.string.edit), onCancel, height = 52.dp) {
            AppIconButton(onClick = { haptics.tap(); undoLast() }, enabled = undo.isNotEmpty()) {
                Icon(IconUndo, str(R.string.undo), tint = if (undo.isNotEmpty()) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(22.dp))
            }
            AppTextButton(onClick = {
                haptics.tap(); snap(); turns = 0; flipH = false; flipV = false; enhance = false; plain = false; ratio = 0
                sel = Rect(0.1f, 0.1f, 0.9f, 0.9f)
            }) { Text(str(R.string.reset), color = cs.onSurfaceVariant, fontSize = TextSize.Body) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            var grab by remember { mutableStateOf(Grab.NONE) }
            Canvas(
                Modifier.fillMaxSize().onSizeChanged { area = it.toSize() }.pointerInput(work) {
                    detectDragGestures(
                        onDragStart = { p ->
                            val s = toScreen(sel, fitted())
                            fun near(o: Offset) = abs(p.x - o.x) < handle && abs(p.y - o.y) < handle
                            grab = when {
                                near(s.topLeft) -> Grab.TL
                                near(s.topRight) -> Grab.TR
                                near(s.bottomLeft) -> Grab.BL
                                near(s.bottomRight) -> Grab.BR
                                s.contains(p) -> Grab.MOVE
                                else -> Grab.NONE
                            }
                            if (grab != Grab.NONE) { haptics.tick(); snap() }
                        },
                        onDragEnd = { if (grab != Grab.NONE) haptics.tick(); grab = Grab.NONE },
                        onDragCancel = { grab = Grab.NONE },
                        onDrag = { change, d ->
                            val f = fitted()
                            if (f.width <= 0f || grab == Grab.NONE) return@detectDragGestures
                            change.consume()
                            val dx = d.x / f.width
                            val dy = d.y / f.height
                            val r = sel
                            var n = when (grab) {
                                Grab.MOVE -> {
                                    val mx = dx.coerceIn(-r.left, 1f - r.right)
                                    val my = dy.coerceIn(-r.top, 1f - r.bottom)
                                    Rect(r.left + mx, r.top + my, r.right + mx, r.bottom + my)
                                }
                                Grab.TL -> Rect((r.left + dx).coerceIn(0f, r.right - minFrac), (r.top + dy).coerceIn(0f, r.bottom - minFrac), r.right, r.bottom)
                                Grab.TR -> Rect(r.left, (r.top + dy).coerceIn(0f, r.bottom - minFrac), (r.right + dx).coerceIn(r.left + minFrac, 1f), r.bottom)
                                Grab.BL -> Rect((r.left + dx).coerceIn(0f, r.right - minFrac), r.top, r.right, (r.bottom + dy).coerceIn(r.top + minFrac, 1f))
                                Grab.BR -> Rect(r.left, r.top, (r.right + dx).coerceIn(r.left + minFrac, 1f), (r.bottom + dy).coerceIn(r.top + minFrac, 1f))
                                Grab.NONE -> r
                            }
                            // A chosen ratio stays locked while resizing: the height follows the width.
                            val fr = fracRatio()
                            if (fr != null && grab != Grab.MOVE) {
                                val h = (n.width / fr).coerceAtMost(1f)
                                n = when (grab) {
                                    Grab.TL, Grab.TR -> Rect(n.left, (n.bottom - h).coerceAtLeast(0f), n.right, n.bottom)
                                    else -> Rect(n.left, n.top, n.right, (n.top + h).coerceAtMost(1f))
                                }
                            }
                            sel = n
                        },
                    )
                },
            ) {
                val f = fitted()
                if (f.width <= 0f) return@Canvas
                drawImage(img, dstOffset = IntOffset(f.left.toInt(), f.top.toInt()), dstSize = IntSize(f.width.toInt(), f.height.toInt()))
                val s = toScreen(sel, f)
                val radius = 22.dp.toPx().coerceAtMost(min(s.width, s.height) / 3f)
                // Dim outside a rounded frame, faint thirds inside, white corner brackets (same as circling).
                drawPath(Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(f)
                    addRoundRect(RoundRect(s, CornerRadius(radius)))
                }, Color.Black.copy(alpha = 0.55f))
                for (i in 1..2) {
                    val x = s.left + s.width * i / 3f
                    val y = s.top + s.height * i / 3f
                    drawLine(Color.White.copy(alpha = 0.25f), Offset(x, s.top), Offset(x, s.bottom), 1.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.25f), Offset(s.left, y), Offset(s.right, y), 1.dp.toPx())
                }
                drawPath(
                    editBrackets(s, (if (grab != Grab.NONE) 40 else 34).dp.toPx(), radius), Color.White,
                    style = Stroke(width = (if (grab != Grab.NONE) 5 else 4).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            if (cutting) MorphLoader(Modifier.align(Alignment.Center), size = 36.dp, color = Color.White)
        }

        // Ratio chips.
        Row(
            Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Ratios.forEachIndexed { i, (label, _) ->
                val on = i == ratio
                Box(
                    Modifier.height(42.dp).clip(CircleShape)
                        .then(if (on) Modifier.background(cs.onSurface) else Modifier.border(1.dp, line, CircleShape))
                        .clickable(onClickLabel = label) { haptics.tick(); snap(); ratio = i; applyRatio() }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (on) cs.surface else cs.onSurfaceVariant, fontSize = TextSize.Footnote, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
            }
        }
        // Tools.
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
            EditTool(IconRotate, str(R.string.rotate), Modifier.weight(1f)) { haptics.tap(); snap(); turns = (turns + 1) % 4; sel = rotateSel(sel) }
            EditTool(IconFlipH, str(R.string.flip), Modifier.weight(1f)) { haptics.tap(); snap(); flipH = !flipH; sel = Rect(1f - sel.right, sel.top, 1f - sel.left, sel.bottom) }
            EditTool(IconFlipV, str(R.string.flip_up), Modifier.weight(1f)) { haptics.tap(); snap(); flipV = !flipV; sel = Rect(sel.left, 1f - sel.bottom, sel.right, 1f - sel.top) }
            EditTool(IconWand, str(R.string.enhance), Modifier.weight(1f), on = enhance) { haptics.tap(); snap(); enhance = !enhance }
        }
        // Snap the frame to an object the phone found.
        if (found.isNotEmpty()) {
            Text(str(R.string.snap_to_an_object), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                found.forEachIndexed { i, o ->
                    val thumb = remember(work, o) { runCatching { cropTo(work, o.box, 0.02f).asImageBitmap() }.getOrNull() }
                    Row(
                        Modifier.height(48.dp).clip(CircleShape).border(1.dp, line, CircleShape)
                            .clickable(onClickLabel = "Frame ${o.label ?: "object ${i + 1}"}") {
                                haptics.tick(); snap()
                                val b = o.box
                                val m = 0.03f
                                sel = Rect((b.left - m).coerceAtLeast(0f), (b.top - m).coerceAtLeast(0f), (b.right + m).coerceAtMost(1f), (b.bottom + m).coerceAtMost(1f))
                                ratio = 0
                            }.padding(start = 5.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (thumb != null) Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.size(30.dp).clip(CircleShape))
                        Text(o.label ?: str(R.string.object_x, i + 1), color = cs.onSurface, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        // Plain background: cut the object out onto white, which often makes search results sharper.
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 6.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(str(R.string.plain_background), color = cs.onSurface, fontSize = TextSize.Body, modifier = Modifier.weight(1f))
            Switch(
                checked = plain,
                onCheckedChange = { on ->
                    haptics.tick(); snap()
                    if (!on) { plain = false; return@Switch }
                    if (cutout != null) { plain = true; return@Switch }
                    cutting = true
                    scope.launch {
                        val r = cutOut(bitmap)
                        cutting = false
                        if (r != null) { cutout = r; plain = true }
                        else Toast.makeText(ctx, str(R.string.the_cut_out_tool_is_getting), Toast.LENGTH_SHORT).show()
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = cs.onSurface, checkedThumbColor = cs.surface),
            )
        }
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp).fillMaxWidth().height(56.dp).clip(CircleShape).background(cs.onSurface)
                .clickable(onClickLabel = actionLabel) {
                    haptics.success()
                    val w0 = work
                    val x = (sel.left * w0.width).toInt().coerceIn(0, w0.width - 1)
                    val y = (sel.top * w0.height).toInt().coerceIn(0, w0.height - 1)
                    val w = (sel.width * w0.width).toInt().coerceIn(1, w0.width - x)
                    val h = (sel.height * w0.height).toInt().coerceIn(1, w0.height - y)
                    onDone(Bitmap.createBitmap(w0, x, y, w, h))
                },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(if (actionLabel.startsWith(str(R.string.search))) LineIcons.Search else LineIcons.Check, null, tint = cs.surface, modifier = Modifier.size(20.dp))
            Text(actionLabel, color = cs.surface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp))
        }
    }
}

@Composable
private fun EditTool(icon: ImageVector, label: String, modifier: Modifier, on: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).clickable(onClickLabel = label, onClick = onClick).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).then(if (on) Modifier.background(cs.onSurface) else Modifier.border(1.dp, cs.outlineVariant, CircleShape)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (on) cs.surface else cs.onSurface, modifier = Modifier.size(20.dp)) }
        Text(label, color = if (on) cs.onSurface else cs.onSurfaceVariant, fontSize = TextSize.Caption, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Corner brackets around [r] (the same look as the circle screen). */
private fun editBrackets(r: Rect, arm: Float, radius: Float): Path = Path().apply {
    val a = minOf(arm, r.width / 2f, r.height / 2f)
    val rr = minOf(radius, a)
    val d = rr * 2f
    moveTo(r.left, r.top + a); lineTo(r.left, r.top + rr); arcTo(Rect(r.left, r.top, r.left + d, r.top + d), 180f, 90f, false); lineTo(r.left + a, r.top)
    moveTo(r.right - a, r.top); lineTo(r.right - rr, r.top); arcTo(Rect(r.right - d, r.top, r.right, r.top + d), 270f, 90f, false); lineTo(r.right, r.top + a)
    moveTo(r.right, r.bottom - a); lineTo(r.right, r.bottom - rr); arcTo(Rect(r.right - d, r.bottom - d, r.right, r.bottom), 0f, 90f, false); lineTo(r.right - a, r.bottom)
    moveTo(r.left + a, r.bottom); lineTo(r.left + rr, r.bottom); arcTo(Rect(r.left, r.bottom - d, r.left + d, r.bottom), 90f, 90f, false); lineTo(r.left, r.bottom - a)
}

/** The picture after rotation (quarter turns), flips and auto-enhance. */
private fun edited(src: Bitmap, turns: Int, flipH: Boolean, flipV: Boolean, enhance: Boolean): Bitmap {
    var b = src
    if (turns != 0 || flipH || flipV) {
        val m = Matrix().apply {
            if (flipH || flipV) postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
            if (turns != 0) postRotate(90f * turns)
        }
        b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }
    if (enhance) b = autoEnhance(b)
    return b
}

/** Stretches dark/flat photos to full contrast (from the 2nd to 98th percentile) and adds a little colour. */
private fun autoEnhance(src: Bitmap): Bitmap {
    val small = Bitmap.createScaledBitmap(src, 64, (64f * src.height / src.width).toInt().coerceAtLeast(1), true)
    val px = IntArray(small.width * small.height)
    small.getPixels(px, 0, small.width, 0, 0, small.width, small.height)
    val lum = px.map { c -> ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10 }.sorted()
    val lo = lum[(lum.size * 0.02f).toInt()].toFloat()
    val hi = lum[(lum.size * 0.98f).toInt().coerceAtMost(lum.lastIndex)].toFloat().coerceAtLeast(lo + 20f)
    val scale = 255f / (hi - lo)
    val cm = ColorMatrix().apply { setSaturation(1.12f) }
    cm.postConcat(ColorMatrix(floatArrayOf(scale, 0f, 0f, 0f, -lo * scale, 0f, scale, 0f, 0f, -lo * scale, 0f, 0f, scale, 0f, -lo * scale, 0f, 0f, 0f, 1f, 0f)))
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
    return out
}

/** The main object cut out onto a white background (Google's on-phone subject segmentation), or null. */
/** Download the subject-segmentation module in the background (once; harmless if it's already there). */
private var cutOutRequested = false
fun prefetchCutOut(ctx: android.content.Context) {
    if (cutOutRequested) return
    cutOutRequested = true
    runCatching {
        val seg = com.google.mlkit.vision.segmentation.subject.SubjectSegmentation.getClient(
            com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions.Builder().enableForegroundBitmap().build(),
        )
        com.google.android.gms.common.moduleinstall.ModuleInstall.getClient(ctx).installModules(
            com.google.android.gms.common.moduleinstall.ModuleInstallRequest.newBuilder().addApi(seg).build(),
        ).addOnFailureListener { cutOutRequested = false }
    }.onFailure { cutOutRequested = false }
}

private suspend fun cutOut(src: Bitmap): Bitmap? = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
    runCatching {
        val seg = com.google.mlkit.vision.segmentation.subject.SubjectSegmentation.getClient(
            com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions.Builder().enableForegroundBitmap().build(),
        )
        seg.process(com.google.mlkit.vision.common.InputImage.fromBitmap(src, 0))
            .addOnSuccessListener { r ->
                val fg = r.foregroundBitmap
                if (fg == null) { if (cont.isActive) cont.resume(null); return@addOnSuccessListener }
                val out = Bitmap.createBitmap(fg.width, fg.height, Bitmap.Config.ARGB_8888)
                android.graphics.Canvas(out).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(fg, 0f, 0f, null) }
                if (cont.isActive) cont.resume(out)
            }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
    }.onFailure { if (cont.isActive) cont.resume(null) }
}

/** One step of the editor, for Undo. */
private data class EditSnap(val turns: Int, val flipH: Boolean, val flipV: Boolean, val enhance: Boolean, val plain: Boolean, val sel: Rect, val ratio: Int)

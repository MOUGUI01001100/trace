package com.lahcen.trace

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.min

private enum class Grab { NONE, MOVE, TL, TR, BL, BR }

/** Drag a box over the photo to search only part of it. */
@Composable
fun CropScreen(bitmap: Bitmap, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    val img = remember(bitmap) { bitmap.asImageBitmap() }
    val haptics = rememberHaptics()
    var area by remember { mutableStateOf(Size.Zero) }
    // Selection in image fractions (0..1).
    var sel by remember { mutableStateOf(Rect(0.1f, 0.1f, 0.9f, 0.9f)) }
    val handle = with(LocalDensity.current) { 32.dp.toPx() }
    val minFrac = 0.06f

    /** Where the photo sits inside the drawing area (fit, centred). */
    fun fitted(): Rect {
        if (area.width <= 0f || area.height <= 0f) return Rect.Zero
        val s = min(area.width / bitmap.width, area.height / bitmap.height)
        val w = bitmap.width * s
        val h = bitmap.height * s
        val l = (area.width - w) / 2f
        val t = (area.height - h) / 2f
        return Rect(l, t, l + w, t + h)
    }

    fun toScreen(r: Rect, f: Rect) = Rect(
        f.left + r.left * f.width, f.top + r.top * f.height,
        f.left + r.right * f.width, f.top + r.bottom * f.height,
    )

    Column(Modifier.fillMaxSize().background(Bg).navigationBarsPadding()) {
        ScreenBar("Crop", onCancel) {
            AppTextButton(onClick = { haptics.tap(); sel = Rect(0f, 0f, 1f, 1f) }) { Text("Reset", color = Muted) }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
            var grab by remember { mutableStateOf(Grab.NONE) }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { area = it.toSize() }
                    .pointerInput(bitmap) {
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
                                if (grab != Grab.NONE) haptics.tick()
                            },
                            onDragEnd = { grab = Grab.NONE },
                            onDragCancel = { grab = Grab.NONE },
                            onDrag = { change, d ->
                                val f = fitted()
                                if (f.width <= 0f || grab == Grab.NONE) return@detectDragGestures
                                change.consume()
                                val dx = d.x / f.width
                                val dy = d.y / f.height
                                val r = sel
                                sel = when (grab) {
                                    Grab.MOVE -> {
                                        val mx = dx.coerceIn(-r.left, 1f - r.right)
                                        val my = dy.coerceIn(-r.top, 1f - r.bottom)
                                        Rect(r.left + mx, r.top + my, r.right + mx, r.bottom + my)
                                    }
                                    Grab.TL -> Rect(
                                        (r.left + dx).coerceIn(0f, r.right - minFrac),
                                        (r.top + dy).coerceIn(0f, r.bottom - minFrac), r.right, r.bottom,
                                    )
                                    Grab.TR -> Rect(
                                        r.left, (r.top + dy).coerceIn(0f, r.bottom - minFrac),
                                        (r.right + dx).coerceIn(r.left + minFrac, 1f), r.bottom,
                                    )
                                    Grab.BL -> Rect(
                                        (r.left + dx).coerceIn(0f, r.right - minFrac), r.top,
                                        r.right, (r.bottom + dy).coerceIn(r.top + minFrac, 1f),
                                    )
                                    Grab.BR -> Rect(
                                        r.left, r.top,
                                        (r.right + dx).coerceIn(r.left + minFrac, 1f),
                                        (r.bottom + dy).coerceIn(r.top + minFrac, 1f),
                                    )
                                    Grab.NONE -> r
                                }
                            },
                        )
                    },
            ) {
                val f = fitted()
                if (f.width <= 0f) return@Canvas
                drawImage(
                    image = img,
                    dstOffset = IntOffset(f.left.toInt(), f.top.toInt()),
                    dstSize = IntSize(f.width.toInt(), f.height.toInt()),
                )
                val s = toScreen(sel, f)
                val dim = Color(0xAA000000)
                drawRect(dim, Offset(f.left, f.top), Size(f.width, s.top - f.top))
                drawRect(dim, Offset(f.left, s.bottom), Size(f.width, f.bottom - s.bottom))
                drawRect(dim, Offset(f.left, s.top), Size(s.left - f.left, s.height))
                drawRect(dim, Offset(s.right, s.top), Size(f.right - s.right, s.height))
                drawRect(Color.White, s.topLeft, s.size, style = Stroke(width = 2.dp.toPx()))
                listOf(s.topLeft, s.topRight, s.bottomLeft, s.bottomRight).forEach {
                    drawCircle(Accent, radius = 7.dp.toPx(), center = it)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrimaryButton(
                "Use selection",
                onClick = {
                    val x = (sel.left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                    val y = (sel.top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
                    val w = (sel.width * bitmap.width).toInt().coerceIn(1, bitmap.width - x)
                    val h = (sel.height * bitmap.height).toInt().coerceIn(1, bitmap.height - y)
                    onDone(Bitmap.createBitmap(bitmap, x, y, w, h))
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

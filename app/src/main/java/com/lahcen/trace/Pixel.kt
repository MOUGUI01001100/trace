package com.lahcen.trace

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Material 3 Expressive pieces, hand-built to match Google's Pixel apps (style 6).

/** True when the Pixel / Material 3 Expressive style is active. */
val Pixel: Boolean get() = Palette.style == AppStyle.MATERIAL_YOU

/** Radius of a soft "wavy" polygon at angle [t]: [bumps] waves of relative [depth]. */
private fun waveRadius(t: Float, r: Float, bumps: Int, depth: Float) =
    r * (1f - depth) + r * depth * cos(bumps * t)

/**
 * A shape that morphs between two Material Expressive shapes as [progress] goes 0 → 1
 * (e.g. the 9-wave "cookie" into the 4-leaf "clover").
 */
fun morphShape(progress: Float, fromBumps: Int = 9, fromDepth: Float = 0.08f, toBumps: Int = 4, toDepth: Float = 0.16f): Shape =
    GenericShape { size, _ ->
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(cx, cy)
        val steps = 140
        for (i in 0..steps) {
            val t = (2 * PI * i / steps).toFloat()
            val a = waveRadius(t, r, fromBumps, fromDepth)
            val b = waveRadius(t, r, toBumps, toDepth)
            val rr = a + (b - a) * progress
            val x = cx + rr * cos(t)
            val y = cy + rr * sin(t)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

/** Material 3 Expressive loading indicator: a shape that keeps morphing and turning. */
@Composable
fun MorphLoader(modifier: Modifier = Modifier, size: Dp = 48.dp, color: Color = MaterialTheme.colorScheme.primary) {
    val tr = rememberInfiniteTransition(label = "morph")
    val p by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    val turn by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "turn")
    Box(modifier.size(size).rotate(turn).clip(morphShape(p)).background(color))
}

/** Material 3 Expressive wavy progress bar. [progress] null = moving waves without a fill amount. */
@Composable
fun WavyProgress(progress: Float?, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, track: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val tr = rememberInfiniteTransition(label = "wave")
    val phase by tr.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(900, easing = LinearEasing)), label = "phase")
    val shown by animateFloatAsState(progress ?: 0.35f, spring(stiffness = Spring.StiffnessLow), label = "fill")
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val mid = size.height / 2f
        val amp = size.height * 0.28f
        val end = size.width * shown.coerceIn(0f, 1f)
        val wave = Path()
        var x = 0f
        val step = 2f
        wave.moveTo(0f, mid)
        while (x <= end) {
            wave.lineTo(x, mid + amp * sin(x / 9.dp.toPx() * 1.0f + phase))
            x += step
        }
        drawPath(wave, color, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
        val gap = 6.dp.toPx()
        if (end + gap < size.width) {
            drawLine(track, Offset(end + gap, mid), Offset(size.width, mid), 4.dp.toPx(), StrokeCap.Round)
            drawCircle(color, 2.dp.toPx(), Offset(size.width - 2.dp.toPx(), mid))
        }
    }
}

/**
 * Connected button group (Material 3 Expressive): buttons share an edge, outer corners are
 * fully round, inner corners small; the selected one is filled and its corners round out.
 */
@Composable
fun ButtonGroup(labels: List<String>, selected: Int?, onClick: (Int) -> Unit, modifier: Modifier = Modifier, icons: List<ImageVector?> = emptyList()) {
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val first = i == 0
            val last = i == labels.lastIndex
            val inner by animateFloatAsState(if (on) 24f else 8f, spring(dampingRatio = 0.6f), label = "corner")
            val shape = RoundedCornerShape(
                topStart = if (first) 24.dp else inner.dp, bottomStart = if (first) 24.dp else inner.dp,
                topEnd = if (last) 24.dp else inner.dp, bottomEnd = if (last) 24.dp else inner.dp,
            )
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(shape)
                    .background(if (on) cs.primary else cs.surfaceContainerHighest)
                    .clickable(onClickLabel = label) { haptics.tick(); onClick(i) }
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icons.getOrNull(i)?.let {
                    Icon(it, null, tint = if (on) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(label, color = if (on) cs.onPrimary else cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** Corner shape of row [i] of [n] in a segmented group: big outer corners, small inner ones. */
fun segmentShape(i: Int, n: Int, outer: Dp = 28.dp, inner: Dp = 6.dp): Shape = RoundedCornerShape(
    topStart = if (i == 0) outer else inner, topEnd = if (i == 0) outer else inner,
    bottomStart = if (i == n - 1) outer else inner, bottomEnd = if (i == n - 1) outer else inner,
)

/** A Pixel-Settings style row inside a segmented group. */
@Composable
fun SegmentRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    iconColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    iconBg: Color = MaterialTheme.colorScheme.primaryContainer,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(segmentShape(index, count)).background(cs.surfaceContainer)
            .clickable(onClickLabel = title) { haptics.tap(); onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, fontSize = 17.sp)
            if (subtitle != null) Text(subtitle, color = cs.onSurfaceVariant, fontSize = 14.sp)
        }
        if (trailing != null) trailing() else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
    }
}

/** Stack of segmented rows with the 2dp gaps Pixel apps use. */
@Composable
fun SegmentGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
}

/**
 * Floating toolbar (Material 3 Expressive): a raised pill of icon buttons with a FAB beside it.
 * The pressed button springs.
 */
@Composable
fun FloatingToolbar(items: List<Triple<ImageVector, String, () -> Unit>>, fabIcon: ImageVector, fabLabel: String, onFab: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.shadow(8.dp, CircleShape).clip(CircleShape).background(cs.surfaceContainerHigh).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEach { (icon, label, action) ->
                SpringIcon(icon, label, { haptics.tap(); action() }, cs.onSurface, Color.Transparent)
            }
        }
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val sc by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "fab")
        Box(
            Modifier.scale(sc).shadow(10.dp, RoundedCornerShape(20.dp)).size(64.dp).clip(RoundedCornerShape(20.dp)).background(cs.primaryContainer)
                .clickable(interactionSource = source, indication = null, onClickLabel = fabLabel) { haptics.success(); onFab() },
            contentAlignment = Alignment.Center,
        ) { Icon(fabIcon, fabLabel, tint = cs.onPrimaryContainer, modifier = Modifier.size(26.dp)) }
    }
}

/** An icon button that squishes when pressed (spring motion). */
@Composable
fun SpringIcon(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color, bg: Color, size: Dp = 48.dp) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "press")
    Box(
        Modifier.scale(sc).size(size).clip(CircleShape).background(bg)
            .clickable(interactionSource = source, indication = null, onClickLabel = label) { onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp)) }
}

/** A big expressive button whose corners morph from round to squarer while pressed. */
@Composable
fun ExpressiveButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateFloatAsState(if (pressed) 14f else 32f, spring(dampingRatio = 0.55f), label = "corner")
    Row(
        modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(corner.dp))
            .background(if (enabled) cs.primary else cs.surfaceContainerHighest)
            .clickable(enabled = enabled, interactionSource = source, indication = null, onClickLabel = text) { haptics.tap(); onClick() }
            .padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (enabled) cs.onPrimary else cs.onSurfaceVariant
        if (icon != null) { Icon(icon, null, tint = c, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, color = c, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

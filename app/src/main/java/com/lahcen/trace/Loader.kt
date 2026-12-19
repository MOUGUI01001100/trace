package com.lahcen.trace

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Trace's loading indicator: a thin arc turning (Claude style). */
@Composable
fun MorphLoader(modifier: Modifier = Modifier, size: Dp = 48.dp, color: Color = MaterialTheme.colorScheme.primary) {
    val tr = rememberInfiniteTransition(label = "spin")
    val turn by tr.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn")
    val stroke = (size.value / 14f).coerceIn(2.5f, 4f)
    androidx.compose.foundation.Canvas(modifier.size(size * 0.62f).rotate(turn)) {
        drawArc(color.copy(alpha = 0.18f), 0f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke.dp.toPx()))
        drawArc(color, 0f, 90f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke.dp.toPx(), cap = StrokeCap.Round))
    }
}

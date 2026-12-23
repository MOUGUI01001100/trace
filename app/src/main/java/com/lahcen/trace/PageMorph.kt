package com.lahcen.trace

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * Where a website opens from: the tapped result's place on screen and its picture. The page grows out of that
 * tile (a container transform, like Google's apps) and shrinks back into it on the way back.
 */
object OpenFrom {
    var rect: Rect? = null; private set
    var picture: String? = null; private set
    fun set(r: Rect?, pic: String?) { rect = r?.takeIf { it.width > 4f && it.height > 4f }; picture = pic }
    /** Taken once by the page that opens (so an old tile is never reused by a later page). */
    fun take(): Pair<Rect?, String?> = (rect to picture).also { rect = null; picture = null }
}

/**
 * The page morph: [t] 0 = the page is the tapped tile (or a slightly smaller, see-through page when there's
 * no tile), 1 = the full screen. The tile's picture sits on top early on and fades as the page takes over.
 */
@Composable
fun MorphFrom(from: Rect?, picture: String?, t: Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    var box by remember { mutableStateOf<Rect?>(null) }
    val thumb: ImageBitmap? = remember(picture) { picture?.let { thumbCache.get(it) } }
    val p = t.coerceIn(0f, 1f)
    fun mix(a: Float, b: Float) = a + (b - a) * p
    Box(
        modifier.fillMaxSize().onGloballyPositioned { box = it.boundsInWindow() }.graphicsLayer {
            val b = box
            if (from != null && b != null && b.width > 0f) {
                transformOrigin = TransformOrigin(0f, 0f)
                val sx = mix(from.width / b.width, 1f); val sy = mix(from.height / b.height, 1f)
                scaleX = sx; scaleY = sy
                translationX = mix(from.left - b.left, 0f); translationY = mix(from.top - b.top, 0f)
                // Rounded like the tile at first, square at the end (divided by the scale so it looks even).
                val r = mix(16.dp.toPx(), 0f)
                shape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, sz.width, sz.height,
                        androidx.compose.ui.geometry.CornerRadius(r / sx.coerceAtLeast(0.05f), r / sy.coerceAtLeast(0.05f))))
                }
                clip = true
            } else {
                // No tile: a gentle zoom in, like an app opening.
                val sc = mix(0.92f, 1f); scaleX = sc; scaleY = sc
                alpha = (p * 1.6f).coerceIn(0f, 1f)
            }
        },
    ) {
        content()
        if (from != null && thumb != null && p < 0.85f) Image(
            thumb, null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = (1f - p / 0.85f).coerceIn(0f, 1f) },
        )
    }
}

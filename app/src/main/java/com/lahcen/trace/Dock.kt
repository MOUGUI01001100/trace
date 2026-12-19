package com.lahcen.trace
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip

/**
 * The home bottom bar: one rounded box with the camera, a white "Choose a photo" pill and "+".
 * (The other bar designs and their Settings picker were removed.) Callers give the haptic feedback.
 */
@Composable
fun TraceDock(
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    open: Boolean = false,
    /** "Bar unfolds": these rows appear inside the bar, above the buttons, while open. */
    unfold: List<MenuEntry>? = null,
    /** "Swap in the bar": these become tiles in place of the white pill while open. */
    tiles: List<MenuEntry>? = null,
) {
    val cs = MaterialTheme.colorScheme
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 45f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 500f), label = "plusTurn")
    val radius by androidx.compose.animation.core.animateDpAsState(if (open && unfold != null) 30.dp else 34.dp, label = "dockRadius")
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(radius)
    Column(
        modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 14.dp)
            .clip(shape).background(cs.surfaceContainerHigh).border(1.dp, cs.surfaceContainerHighest, shape),
    ) {
        // Smooth grow: the rows open upward from the bar (the bar itself never moves), fade in after the
        // height, and on close fade out first, then the panel shrinks back down.
        androidx.compose.animation.AnimatedVisibility(
            visible = open && unfold != null,
            enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 380f), expandFrom = Alignment.Bottom) +
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200, delayMillis = 140)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(110)) +
                androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(260, delayMillis = 70, easing = androidx.compose.animation.core.FastOutSlowInEasing), shrinkTowards = Alignment.Bottom),
        ) {
            Column(Modifier.padding(top = 10.dp, start = 6.dp, end = 6.dp)) {
                unfold.orEmpty().forEach { e -> DockRow(e) }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(68.dp).padding(7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledCircle(LineIcons.Camera, "Camera", onCamera)
            val swap = open && tiles != null
            androidx.compose.animation.AnimatedContent(swap, Modifier.weight(1f), label = "swap", transitionSpec = {
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, 90)) + androidx.compose.animation.slideInHorizontally { it / 3 }) togetherWith
                    (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) + androidx.compose.animation.slideOutHorizontally { -it / 3 })
            }) { sw ->
                if (sw && tiles != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tiles.forEach { e -> DockTile(e, Modifier.weight(1f)) }
                } else WhitePill("Choose a photo", onPhotos, Modifier.fillMaxWidth(), height = 54.dp)
            }
            FilledCircle(LineIcons.Plus, if (open) "Close" else "More ways to search", onMore, rotate = turn)
        }
    }
}

/** Slides and fades a row in, a little after the one before it. */
@Composable
fun StaggerIn(index: Int, content: @Composable () -> Unit) {
    val p = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(40L + index * 55L)
        p.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 380f))
    }
    Box(Modifier.graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 24.dp.toPx() }) { content() }
}

@Composable
private fun DockRow(e: MenuEntry) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .clickable(onClickLabel = e.text) { haptics.tap(); e.onClick() }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (e.icon != null) Icon(e.icon, null, tint = cs.onSurface, modifier = Modifier.size(20.dp))
        Text(e.text, color = cs.onSurface, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp))
    }
}

@Composable
private fun DockTile(e: MenuEntry, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(
        modifier.height(54.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(cs.surfaceContainerHighest)
            .clickable(onClickLabel = e.text) { haptics.tap(); e.onClick() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (e.icon != null) Icon(e.icon, null, tint = cs.onSurface, modifier = Modifier.size(19.dp))
        Text(e.text.substringBefore(" ").replaceFirstChar { it.uppercase() }, color = cs.onSurfaceVariant, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun FilledCircle(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = 54.dp, rotate: Float = 0f) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(CircleShape).background(cs.surfaceContainerHighest).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = cs.onSurface, modifier = Modifier.size(size * 0.42f).graphicsLayer { rotationZ = rotate }) }
}

@Composable
private fun WhitePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.height(height).clip(CircleShape).background(cs.onSurface).clickable(onClickLabel = text, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(LineIcons.Photo, null, tint = cs.surface, modifier = Modifier.size(21.dp))
        Text(text, color = cs.surface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp), maxLines = 1)
    }
}

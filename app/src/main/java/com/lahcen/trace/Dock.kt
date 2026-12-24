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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * The home bottom bar: one rounded box with the camera, a white "Choose a photo" pill and "+".
 * (The other bar designs and their Settings picker were removed.) Callers give the haptic feedback.
 */
@Composable
fun TraceDock(
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
    open: Boolean = false,
    /** "Bar unfolds": these rows appear inside the bar, above the buttons, while open. */
    unfold: List<MenuEntry>? = null,
) {
    val cs = MaterialTheme.colorScheme
    val turn by animateFloatAsState(if (open) 45f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "plusTurn")
    val radius by animateDpAsState(if (open && unfold != null) 30.dp else 31.dp, label = "dockRadius")
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(radius)
    Column(
        // The same floating card as the results and website bars: 10 dp margins, 62 dp tall, same colours and edge.
        modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 12.dp)
            .shadow(14.dp, shape, ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
            .clip(shape).background(Cards.bg).border(1.dp, Cards.edge, shape),
    ) {
        // Smooth grow: the rows open upward from the bar (the bar itself never moves), fade in after the
        // height, and on close fade out first, then the panel shrinks back down.
        androidx.compose.animation.AnimatedVisibility(
            visible = open && unfold != null,
            enter = androidx.compose.animation.expandVertically(spring(dampingRatio = 0.9f, stiffness = 380f), expandFrom = Alignment.Bottom) +
                androidx.compose.animation.fadeIn(tween(200, delayMillis = 140)),
            exit = androidx.compose.animation.fadeOut(tween(110)) +
                androidx.compose.animation.shrinkVertically(tween(260, delayMillis = 70, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Bottom),
        ) {
            Column(Modifier.padding(top = 10.dp, start = 6.dp, end = 6.dp)) {
                unfold.orEmpty().forEach { e -> DockRow(e) }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = Ui.BarHeight).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledCircle(LineIcons.Camera, str(R.string.camera), onCamera)
            WhitePill(str(R.string.choose_a_photo), onPhotos, Modifier.weight(1f), height = Ui.BarButton)
            // No "+" any more on home: Choose a photo opens a sheet with every other way in.
            if (onMore != null) FilledCircle(LineIcons.Plus, if (open) str(R.string.close) else str(R.string.more_ways_to_search), onMore, rotate = turn)
        }
    }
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
        Text(e.text, color = cs.onSurface, fontSize = TextSize.Callout.barCapped(), modifier = Modifier.padding(start = 14.dp))
    }
}

@Composable
private fun FilledCircle(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = Ui.BarButton, rotate: Float = 0f) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.springPress(0.9f).size(size).clip(CircleShape).background(Cards.button).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = cs.onSurface, modifier = Modifier.size(size * 0.42f).graphicsLayer { rotationZ = rotate }) }
}

@Composable
private fun WhitePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.springPress().heightIn(min = height).clip(CircleShape).background(cs.onSurface).clickable(onClickLabel = text, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(LineIcons.Photo, null, tint = cs.surface, modifier = Modifier.size(21.dp))
        // With large text the label gets a little smaller to fit, instead of being cut ("Choose a p…").
        androidx.compose.foundation.text.BasicText(
            text, Modifier.padding(start = 9.dp),
            style = androidx.compose.ui.text.TextStyle(color = cs.surface, fontSize = TextSize.Headline.barCapped(), fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = TextSize.Headline),
        )
    }
}

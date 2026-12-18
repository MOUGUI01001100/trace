package com.lahcen.trace

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures

/*
 * iOS versions of the controls the rest of the app uses. In the Glass (iOS) styles every screen
 * uses these, so nothing Material (ripples, Material dialogs, menus, chips, switches) shows up.
 * The other styles keep their Material look: each control falls back to the Material one.
 */

val IsIos: Boolean get() = Fam == Family.IOS

val IosRed = Color(0xFFFF453A)
private val IosGreen = Color(0xFF30D158)
/** Text and icons on Trace's tint: near-black on the light periwinkle (dark mode), white on the deeper one (light mode). */
val TintText: Color get() = if (Palette.dark) Color(0xFF0B1230) else Color.White
/** The thick material behind menus and alerts. */
val IosSurface: Color get() = if (Palette.dark) Color(0xF5262629) else Color(0xF7F9F9FB)
/** Grey fill for fields, unselected chips and switch tracks. */
val IosFill: Color get() = if (Palette.dark) Color(0x3D767680) else Color(0x1F767680)
val IosSep: Color get() = if (Palette.dark) Color(0x80545458) else Color(0x4A3C3C43)

/** iOS ellipsis ("more"), in place of Android's three vertical dots. */
val Ellipsis: ImageVector by lazy {
    ImageVector.Builder("Ellipsis", 24.dp, 24.dp, 24f, 24f).path(fill = SolidColor(Color.Black)) {
        listOf(5f, 12f, 19f).forEach { x ->
            moveTo(x - 1.8f, 12f)
            arcToRelative(1.8f, 1.8f, 0f, true, true, 3.6f, 0f)
            arcToRelative(1.8f, 1.8f, 0f, true, true, -3.6f, 0f)
            close()
        }
    }.build()
}
val MoreIcon: ImageVector get() = if (IsIos) Ellipsis else Icons.Default.MoreVert

/** iOS press feedback: no ripple; the thing dims (or a row greys) while the finger is down. */
@Composable
fun Modifier.iosClick(enabled: Boolean = true, highlight: Boolean = false, label: String? = null, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val m = if (highlight) this.background(if (pressed) IosFill else Color.Transparent)
    else this.graphicsLayer { alpha = if (!enabled) 0.35f else if (pressed) 0.45f else 1f }
    return m.clickable(src, null, enabled, label, Role.Button, onClick)
}

/** A text button (iOS: plain tinted text, no ripple). */
@Composable
fun AppTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    if (!IsIos) { TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content); return }
    Row(
        modifier.heightIn(min = 44.dp).iosClick(enabled, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides Accent) { ProvideTextStyle(TextStyle(fontSize = 17.sp)) { content() } }
    }
}

/** An icon button (iOS: no ripple, dims while pressed). */
@Composable
fun AppIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    if (!IsIos) { IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content); return }
    Box(modifier.size(44.dp).clip(CircleShape).iosClick(enabled, onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

class MenuEntry(val text: String, val icon: ImageVector? = null, val destructive: Boolean = false, val onClick: () -> Unit)

/** A pop-up menu. iOS: a rounded menu that grows from the button, rows with icons on the right, red for Delete. */
@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    if (!IsIos) {
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = modifier) {
            entries.forEach { e ->
                DropdownMenuItem(
                    text = { Text(e.text) },
                    leadingIcon = if (e.icon == null) null else slot { Icon(e.icon, null) },
                    onClick = { onDismiss(); e.onClick() },
                )
            }
        }
        return
    }
    if (!expanded) return
    val d = LocalDensity.current
    Popup(
        alignment = Alignment.TopEnd, offset = with(d) { IntOffset(-4.dp.roundToPx(), 4.dp.roundToPx()) },
        onDismissRequest = onDismiss, properties = PopupProperties(focusable = true),
    ) {
        val grow = remember { Animatable(0.6f) }
        LaunchedEffect(Unit) { haptics.tick(); grow.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f)) }
        Column(
            Modifier
                .graphicsLayer { scaleX = grow.value; scaleY = grow.value; alpha = ((grow.value - 0.6f) / 0.4f).coerceIn(0f, 1f); transformOrigin = TransformOrigin(1f, 0f) }
                .width(250.dp).shadow(28.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(RoundedCornerShape(22.dp)).background(IosSurface),
        ) {
            entries.forEachIndexed { i, e ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(IosSep))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp).iosClick(highlight = true, label = e.text) { haptics.tap(); onDismiss(); e.onClick() }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val c = if (e.destructive) IosRed else Ink
                    Text(e.text, color = c, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp), maxLines = 2)
                    if (e.icon != null) { Spacer(Modifier.width(10.dp)); Icon(e.icon, null, tint = c, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

/** An alert. iOS: centred title and message, buttons side by side under a hairline; Cancel on the left. */
@Composable
fun AppDialog(
    onDismiss: () -> Unit, title: String, confirm: String, onConfirm: () -> Unit,
    dismiss: String? = "Cancel", onDismissClick: () -> Unit = onDismiss, message: String? = null,
    destructive: Boolean = false, confirmEnabled: Boolean = true, content: (@Composable () -> Unit)? = null,
) {
    if (!IsIos) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = CardSolid,
            title = { Text(title, color = Ink, fontFamily = HeadFont) },
            text = if (message == null && content == null) null else slot {
                Column {
                    if (message != null) Text(message, color = Muted)
                    if (message != null && content != null) Spacer(Modifier.height(12.dp))
                    content?.invoke()
                }
            },
            confirmButton = { TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirm, color = if (destructive) IosRed else Accent) } },
            dismissButton = if (dismiss == null) null else slot { TextButton(onClick = onDismissClick) { Text(dismiss, color = Muted) } },
        )
        return
    }
    Dialog(onDismissRequest = onDismiss) {
        val grow = remember { Animatable(1.12f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 600f)) }
        Column(Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }.width(300.dp).clip(RoundedCornerShape(32.dp)).background(IosSurface)) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                if (message != null) Text(message, color = Ink, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                if (content != null) Box(Modifier.fillMaxWidth().padding(top = 14.dp)) { content() }
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(IosSep))
            Row(Modifier.fillMaxWidth().height(50.dp)) {
                if (dismiss != null) {
                    Box(Modifier.weight(1f).fillMaxHeight().iosClick(highlight = true, label = dismiss, onClick = onDismissClick), contentAlignment = Alignment.Center) {
                        Text(dismiss, color = Accent, fontSize = 17.sp)
                    }
                    Box(Modifier.fillMaxHeight().width(0.5.dp).background(IosSep))
                }
                Box(Modifier.weight(1f).fillMaxHeight().iosClick(confirmEnabled, highlight = true, label = confirm, onClick = onConfirm), contentAlignment = Alignment.Center) {
                    Text(confirm, color = if (!confirmEnabled) Muted else if (destructive) IosRed else Accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** The iOS switch: 51×31, green when on, white knob that slides with a spring. */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, spring(dampingRatio = 0.7f, stiffness = 700f), label = "knob")
    val track by animateColorAsState(if (checked) IosGreen else IosFill, tween(180), label = "track")
    Box(
        modifier.width(51.dp).height(31.dp).clip(CircleShape).background(track)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Switch) { haptics.tick(); onCheckedChange(!checked) },
    ) {
        Box(Modifier.offset(x = x, y = 2.dp).size(27.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** A tick in a circle (iOS edit lists): filled tint when on, an empty ring when off. */
@Composable
fun IosCheck(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    Box(modifier.size(44.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Checkbox) { haptics.tick(); onCheckedChange(!checked) }, contentAlignment = Alignment.Center) {
        if (checked) Box(Modifier.size(24.dp).clip(CircleShape).background(Accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Check, null, tint = TintText, modifier = Modifier.size(16.dp))
        } else Box(Modifier.size(24.dp).border(1.5.dp, Muted.copy(alpha = 0.6f), CircleShape))
    }
}

/** A chip. iOS: a capsule, grey when off, filled tint when on. */
@Composable
fun AppChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier = Modifier) {
    if (!IsIos) {
        FilterChip(
            selected = selected, onClick = onClick, label = { Text(label) }, modifier = modifier,
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent, selectedLabelColor = OnAccent, labelColor = Ink),
        )
        return
    }
    Box(
        modifier.height(34.dp).clip(CircleShape).background(if (selected) Accent else IosFill).iosClick(label = label, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) TintText else Ink, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1) }
}

/** A choice of a few options. iOS: a segmented control (the selected segment lifts out); otherwise chips. */
@Composable
fun AppSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (!IsIos || options.size > 4) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, l -> AppChip(selected == i, { onSelect(i) }, l) }
        }
        return
    }
    val haptics = rememberHaptics()
    var w by remember { mutableStateOf(0) }
    val d = LocalDensity.current
    val seg = if (w == 0) 0.dp else with(d) { (w / options.size).toDp() }
    val x by animateDpAsState(seg * selected, spring(dampingRatio = 0.8f, stiffness = 600f), label = "seg")
    Box(modifier.fillMaxWidth().height(36.dp).clip(CircleShape).background(IosFill).padding(2.dp).onSizeChanged { w = it.width }) {
        if (w > 0) Box(Modifier.offset(x = x).width(seg).fillMaxHeight().shadow(3.dp, CircleShape).clip(CircleShape).background(if (Palette.dark) Color(0xFF636366) else Color.White))
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { i, l ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { if (i != selected) { haptics.tick(); onSelect(i) } },
                    contentAlignment = Alignment.Center,
                ) { Text(l, color = Ink, fontSize = 13.sp, fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1) }
            }
        }
    }
}

/** A thin loading bar. */
@Composable
fun AppLinearProgress(progress: Float, modifier: Modifier = Modifier) {
    if (!IsIos) { LinearProgressIndicator(progress = { progress }, modifier = modifier.height(2.dp), color = Accent, trackColor = Line); return }
    Box(modifier.height(2.dp).background(Color.Transparent)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Accent))
    }
}

/** A spinner. iOS: the activity indicator (eight fading spokes). */
@Composable
fun AppSpinner(modifier: Modifier = Modifier) {
    if (!IsIos) { CircularProgressIndicator(color = Accent, modifier = modifier); return }
    val t = rememberInfiniteTransition(label = "spin")
    val step by t.animateFloat(0f, 8f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "step")
    val ink = Muted
    Canvas(modifier.size(28.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val r1 = size.minDimension * 0.22f
        val r2 = size.minDimension * 0.46f
        val head = step.toInt()
        for (i in 0 until 8) {
            val a = Math.toRadians((i * 45 - 90).toDouble())
            val age = (head - i + 8) % 8
            val dir = Offset(Math.cos(a).toFloat(), Math.sin(a).toFloat())
            drawLine(ink.copy(alpha = 1f - age * 0.11f), c + dir * r1, c + dir * r2, size.minDimension * 0.09f, StrokeCap.Round)
        }
    }
}

/** A slider. iOS: thin track, tinted fill, a white round knob with a shadow. */
@Composable
fun AppSlider(value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>, enabled: Boolean = true, modifier: Modifier = Modifier) {
    if (!IsIos) {
        Slider(value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, valueRange = valueRange, colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Line))
        return
    }
    var w by remember { mutableStateOf(1) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    fun at(px: Float) = valueRange.start + (px / w).coerceIn(0f, 1f) * span
    val knob = 28.dp
    val d = LocalDensity.current
    Box(
        modifier.fillMaxWidth().height(44.dp).padding(horizontal = 14.dp).onSizeChanged { w = it.width.coerceAtLeast(1) }
            .pointerInput(enabled, w) { if (enabled) detectTapGestures { onValueChange(at(it.x)) } }
            .pointerInput(enabled, w) { if (enabled) detectHorizontalDragGestures { ch, _ -> ch.consume(); onValueChange(at(ch.position.x)) } }
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(IosFill))
        Box(Modifier.fillMaxWidth(frac).height(4.dp).clip(CircleShape).background(Accent))
        Box(Modifier.offset(x = with(d) { (w * frac).toDp() } - knob / 2).size(knob).shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White))
    }
}

/** A one-line text field. iOS: a grey rounded field with a placeholder (no outline, no floating label). */
@Composable
fun AppTextField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    label: String? = null, leading: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (!IsIos) {
        OutlinedTextField(
            value = value, onValueChange = onValueChange, modifier = modifier, singleLine = true,
            label = if (label == null) null else slot { Text(label) }, placeholder = { Text(placeholder, color = Muted) },
            leadingIcon = if (leading == null) null else slot { Icon(leading, null, tint = Muted) }, trailingIcon = trailing,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
        )
        return
    }
    Row(
        modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp)).background(IosFill).padding(start = 12.dp, end = if (trailing != null) 2.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = Muted, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        BasicTextField(
            value = value, onValueChange = onValueChange, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 17.sp), cursorBrush = SolidColor(Accent),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, modifier = Modifier.weight(1f),
            decorationBox = { field -> Box { if (value.isEmpty()) Text(placeholder, color = Muted, fontSize = 17.sp, maxLines = 1); field() } },
        )
        if (value.isNotEmpty()) {
            Box(Modifier.size(32.dp).iosClick(label = "Clear") { onValueChange("") }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(Muted.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Close, null, tint = Bg, modifier = Modifier.size(12.dp))
                }
            }
        }
        trailing?.invoke()
    }
}

/** The undo bar. iOS: a floating rounded banner with the action in tint, no Material snackbar. */
@Composable
fun AppSnackbar(data: SnackbarData) {
    if (!IsIos) { Snackbar(data); return }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 50.dp)
            .shadow(20.dp, CircleShape).clip(CircleShape).background(IosSurface).padding(start = 20.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(data.visuals.message, color = Ink, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 2)
        val action = data.visuals.actionLabel
        if (action != null) {
            Box(Modifier.heightIn(min = 44.dp).iosClick(label = action) { data.performAction() }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(action, color = Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Turns a block into a composable slot (for optional slots such as an icon that may be missing). */
private fun slot(content: @Composable () -> Unit): @Composable () -> Unit = content

package com.lahcen.trace

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/*
 * Small parts made to match the Claude Android app: dialogs with a plain title, a big rounded field
 * that lights up blue when focused, and two pill buttons side by side; rounded pop-up menus; pill snackbars.
 */

/** Claude's focus blue (field outline, text cursor). */
val FocusBlue: Color get() = if (Palette.dark) Color(0xFF5E9BEA) else Color(0xFF2F6FD6)

/** Dialog surface and button greys, as in Claude's dialogs. */
internal val DialogBg: Color get() = if (Palette.dark) Color(0xFF2A2A2A) else Color(0xFFF4F3EE)
private val ButtonGrey: Color get() = if (Palette.dark) Color(0xFF454545) else Color(0xFFE2E0D8)
private val ButtonDim: Color get() = if (Palette.dark) Color(0xFF333333) else Color(0xFFECEAE3)

@Composable
fun ClaudeDialog(
    onDismiss: () -> Unit, title: String, confirm: String, onConfirm: () -> Unit,
    dismiss: String?, onDismissClick: () -> Unit, message: String?,
    destructive: Boolean, confirmEnabled: Boolean, content: (@Composable () -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val grow = remember { Animatable(0.92f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 700f)) }
        Column(
            Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value }
                .padding(horizontal = 16.dp).widthIn(max = 520.dp).fillMaxWidth()
                .clip(RoundedCornerShape(36.dp)).background(DialogBg).padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
        ) {
            Text(title, color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            if (message != null) Text(message, color = cs.onSurfaceVariant, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 10.dp))
            if (content != null) Box(Modifier.padding(top = 20.dp)) { content() }
            Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (dismiss != null) Box(
                    Modifier.weight(1f).height(52.dp).clip(CircleShape).background(ButtonGrey)
                        .clickable(onClickLabel = dismiss) { haptics.tap(); onDismissClick() },
                    contentAlignment = Alignment.Center,
                ) { Text(dismiss, color = cs.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                val bg = when { !confirmEnabled -> ButtonDim; destructive -> Color(0xFFD13438); else -> cs.onSurface }
                val fg = when { !confirmEnabled -> cs.onSurfaceVariant.copy(alpha = 0.7f); destructive -> Color.White; else -> cs.surface }
                Box(
                    Modifier.weight(1f).height(52.dp).clip(CircleShape).background(bg)
                        .clickable(enabled = confirmEnabled, onClickLabel = confirm) { haptics.success(); onConfirm() },
                    contentAlignment = Alignment.Center,
                ) { Text(confirm, color = fg, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/** Claude's text field: tall, very rounded, blue outline while typing; opens the keyboard by itself in dialogs. */
@Composable
fun ClaudeField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier,
    leading: ImageVector?, keyboardOptions: KeyboardOptions, keyboardActions: KeyboardActions,
    trailing: (@Composable () -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(22.dp))
            .border(if (focused) 2.dp else 1.dp, if (focused) FocusBlue else cs.outline.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            .padding(start = 20.dp, end = if (trailing != null) 6.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        BasicTextField(
            value = value, onValueChange = onValueChange, singleLine = true,
            textStyle = TextStyle(color = cs.onSurface, fontSize = 17.sp), cursorBrush = SolidColor(FocusBlue),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { focused = it.isFocused },
            decorationBox = { field -> Box { if (value.isEmpty()) Text(placeholder, color = cs.onSurfaceVariant.copy(alpha = 0.8f), fontSize = 17.sp, maxLines = 1); field() } },
        )
        trailing?.invoke()
    }
}

/** Claude's pop-up menu: a rounded dark card, icon on the left of each item, red for Delete. */
@Composable
fun ClaudeMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>) {
    if (!expanded) return
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val d = LocalDensity.current
    Popup(
        alignment = Alignment.TopEnd, offset = with(d) { IntOffset(-8.dp.roundToPx(), 8.dp.roundToPx()) },
        onDismissRequest = onDismiss, properties = PopupProperties(focusable = true),
    ) {
        val grow = remember { Animatable(0.85f) }
        LaunchedEffect(Unit) { haptics.tick(); grow.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 650f)) }
        Column(
            Modifier.graphicsLayer {
                scaleX = grow.value; scaleY = grow.value; alpha = ((grow.value - 0.85f) / 0.15f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(1f, 0f)
            }.widthIn(min = 220.dp, max = 280.dp).clip(RoundedCornerShape(28.dp))
                .background(if (Palette.dark) Color(0xFF303030) else DialogBg)
                .border(1.dp, if (Palette.dark) Color(0xFF393939) else cs.outlineVariant, RoundedCornerShape(28.dp)).padding(vertical = 8.dp),
        ) {
            entries.forEach { e ->
                val c = if (e.destructive) Color(0xFFE5484D) else cs.onSurface
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = e.text) { haptics.tap(); onDismiss(); e.onClick() }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (e.icon != null) { Icon(e.icon, null, tint = c, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(16.dp)) }
                    Text(e.text, color = c, fontSize = 16.sp)
                }
            }
        }
    }
}

/** Claude's snackbar: a rounded grey pill with the action on the right. */
@Composable
fun ClaudeSnackbar(data: SnackbarData) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 54.dp)
            .shadow(12.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(DialogBg).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(data.visuals.message, color = cs.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 2)
        val action = data.visuals.actionLabel
        if (action != null) Box(
            Modifier.heightIn(min = 40.dp).clip(CircleShape).background(ButtonGrey).clickable(onClick = withTap { data.performAction() }).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text(action, color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** Claude's buttons: full pills. Primary is the bright one, secondary is grey. */
@Composable
fun ClaudeButton(text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, icon: ImageVector?, primary: Boolean) {
    val cs = MaterialTheme.colorScheme
    val bg = when { !enabled -> ButtonDim; primary -> cs.onSurface; else -> ButtonGrey }
    val fg = when { !enabled -> cs.onSurfaceVariant.copy(alpha = 0.7f); primary -> cs.surface; else -> cs.onSurface }
    Row(
        modifier.heightIn(min = 52.dp).clip(CircleShape).background(bg).clickable(enabled = enabled, onClickLabel = text, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Claude's chip: a grey pill; the chosen one is bright. */
@Composable
fun ClaudeChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.height(40.dp).clip(CircleShape).background(if (selected) cs.onSurface else ButtonDim).clickable(onClickLabel = label, onClick = withTap(onClick)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) cs.surface else cs.onSurface, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1) }
}

// ---- Parts matched to the Claude app tour (Dec 2026) ----

/** Claude's grey for round top-bar buttons and filled rows. */
val ClaudeFill: Color get() = if (Store.incognito) Color(0xFF1A1A1A) else if (Palette.dark) Color(0xFF2A2A2A) else Color(0xFFE9E7E0)
/** Settings rows: a slightly lighter card on the page. */
val ClaudeRow: Color get() = if (Store.incognito) Color(0xFF141414) else if (Palette.dark) Color(0xFF232323) else Color(0xFFF1EFE9)
/** Claude's switch blue. */
val ClaudeBlue: Color get() = if (Palette.dark) Color(0xFF3B82F6) else Color(0xFF2F6FD6)

/** The round grey 40 dp button Claude uses in its top bars (menu, back, info…). */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Box(
        modifier.size(size).clip(CircleShape).background(ClaudeFill).clickable(onClickLabel = label) { haptics.tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint ?: cs.onSurface, modifier = Modifier.size(20.dp)) }
}

/** Claude's switch: blue track with a white knob when on, grey when off. */
@Composable
fun ClaudeSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    val x by androidx.compose.animation.core.animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 700f), label = "switch")
    val track = androidx.compose.ui.graphics.lerp(if (Palette.dark) Color(0xFF3A3A3A) else Color(0xFFD5D3CC), ClaudeBlue, x)
    Box(
        Modifier.size(width = 44.dp, height = 26.dp).clip(CircleShape).background(track)
            .clickable(onClickLabel = if (checked) "Turn off" else "Turn on") { haptics.tick(); onChange(!checked) }
            .padding(3.dp),
    ) {
        Box(
            Modifier.graphicsLayer { translationX = x * 18.dp.toPx() }.size(20.dp).clip(CircleShape)
                .background(if (checked) Color.White else if (Palette.dark) Color(0xFFBDBDBD) else Color.White),
        )
    }
}

/**
 * Claude's small choice menu (font style, code font…): a dark card with the chosen item tinted blue
 * and a check on the right. Opens under the row it belongs to.
 */
@Composable
fun ClaudeChoiceMenu(expanded: Boolean, onDismiss: () -> Unit, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    if (!expanded) return
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val d = LocalDensity.current
    Popup(alignment = Alignment.TopStart, offset = with(d) { IntOffset(8.dp.roundToPx(), 44.dp.roundToPx()) }, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        val grow = remember { Animatable(0.9f) }
        LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 700f)) }
        Column(
            Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value; transformOrigin = TransformOrigin(0f, 0f) }
                .widthIn(min = 180.dp, max = 280.dp).clip(RoundedCornerShape(22.dp))
                .background(if (Palette.dark) Color(0xFF2B2B2B) else DialogBg).padding(6.dp),
        ) {
            options.forEachIndexed { i, o ->
                val on = i == selected
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (on) ClaudeBlue.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable(onClickLabel = o) { haptics.tick(); onDismiss(); onSelect(i) }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(o, color = if (on) ClaudeBlue else cs.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (on) Icon(LineIcons.Check, null, tint = ClaudeBlue, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Claude's "+" menu: a rounded card that pops up from the + button, groups split by a thin line.
 * [fromEnd] = the button is on the right of the bar.
 */
@Composable
fun ClaudePlusMenu(expanded: Boolean, onDismiss: () -> Unit, groups: List<List<MenuEntry>>, fromEnd: Boolean = true, lift: androidx.compose.ui.unit.Dp = 84.dp) {
    if (!expanded) return
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val d = LocalDensity.current
    Popup(
        alignment = if (fromEnd) Alignment.BottomEnd else Alignment.BottomStart,
        offset = with(d) { IntOffset((if (fromEnd) -16 else 16).dp.roundToPx(), -lift.roundToPx()) },
        onDismissRequest = onDismiss, properties = PopupProperties(focusable = true),
    ) {
        val grow = remember { Animatable(0.85f) }
        LaunchedEffect(Unit) { haptics.tick(); grow.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 650f)) }
        Column(
            Modifier.graphicsLayer {
                scaleX = grow.value; scaleY = grow.value; alpha = ((grow.value - 0.85f) / 0.15f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(if (fromEnd) 1f else 0f, 1f)
            }.widthIn(min = 220.dp, max = 280.dp).clip(RoundedCornerShape(24.dp))
                .background(if (Palette.dark) Color(0xFF2B2B2B) else DialogBg)
                .border(1.dp, if (Palette.dark) Color(0xFF363636) else cs.outlineVariant, RoundedCornerShape(24.dp)).padding(vertical = 8.dp),
        ) {
            groups.filter { it.isNotEmpty() }.forEachIndexed { gi, g ->
                if (gi > 0) Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(if (Palette.dark) Color(0xFF3A3A3A) else cs.outlineVariant))
                g.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 46.dp).clickable(onClickLabel = e.text) { haptics.tap(); onDismiss(); e.onClick() }.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (e.icon != null) { Icon(e.icon, null, tint = cs.onSurface, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(14.dp)) }
                        Text(e.text, color = cs.onSurface, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

/** Claude's segmented choice: a grey track with the chosen option on a lighter pill. */
@Composable
fun ClaudeSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(modifier.clip(CircleShape).background(ClaudeFill).padding(4.dp)) {
        options.forEachIndexed { i, l ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(40.dp).clip(CircleShape).background(if (on) (if (Palette.dark) Color(0xFF454545) else Color.White) else Color.Transparent)
                    .clickable(onClickLabel = l) { if (!on) { haptics.tick(); onSelect(i) } },
                contentAlignment = Alignment.Center,
            ) { Text(l, color = if (on) cs.onSurface else cs.onSurfaceVariant, fontSize = 15.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal) }
        }
    }
}

/** One-time tips: each shows until you close it or use the feature once (Tips.done). */
object Tips {
    private val doneKeys = androidx.compose.runtime.mutableStateListOf<String>()
    private var sp: android.content.SharedPreferences? = null
    fun init(ctx: android.content.Context) { if (sp == null) sp = ctx.getSharedPreferences("tips", 0) }
    fun seen(key: String) = key in doneKeys || sp?.getBoolean(key, false) == true
    fun done(key: String) { if (key !in doneKeys) doneKeys.add(key); sp?.edit()?.putBoolean(key, true)?.apply() }
}

/** A small tip pill with an ✕ (Claude style). Hidden for good once closed or once the feature is used. */
@Composable
fun Tip(key: String, text: String, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember { Tips.init(ctx); 0 }
    val cs = MaterialTheme.colorScheme
    androidx.compose.animation.AnimatedVisibility(
        !Tips.seen(key), modifier,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ClaudeBlue.copy(alpha = 0.14f)).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Info, null, tint = ClaudeBlue, modifier = Modifier.size(18.dp))
            Text(text, color = cs.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = "Close tip") { Tips.done(key) }, contentAlignment = Alignment.Center) {
                Icon(LineIcons.Close, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

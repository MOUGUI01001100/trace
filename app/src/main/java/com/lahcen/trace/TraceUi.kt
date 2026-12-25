package com.lahcen.trace

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown

import androidx.compose.foundation.gestures.awaitEachGesture

import androidx.compose.foundation.gestures.waitForUpOrCancellation

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.composed

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

/*
 * Trace's design system in one place: colour tokens, the text scale, and every shared component
 * (dialogs, menus, chips, fields, buttons, switches, snackbars). Screens use these, never raw values.
 */

/** Named colours, each with a dark and a light value. */
object Tok {
    private val dark get() = Palette.dark
    /** A card raised on the page (lists, sheets). */
    val raised: Color get() = if (dark) Color(0xFF1C1C1C) else Card
    val raisedLine: Color get() = if (dark) Color(0xFF2E2E2E) else Line
    /** Floating surfaces: menus, pills, banners, cards over content. */
    val popup: Color get() = if (dark) Color(0xFF2B2B2B) else DialogBg
    val popupLine: Color get() = if (dark) Color(0xFF393939) else Palette.colors.line
    /** Hairlines and outlines on the page. */
    val line: Color get() = if (dark) Color(0xFF393939) else Palette.colors.line
    val danger: Color get() = if (dark) Color(0xFFE5484D) else Color(0xFFD13438)
    val warning: Color get() = if (dark) Color(0xFFE5A50A) else Color(0xFFB7791F)
    /** Dark veil behind buttons drawn over photos. */
    val scrim: Color get() = Color(0x99000000)
    /** Incognito: the violet pill. */
    val violet: Color get() = Color(0xFFC9C0FF)
    val violetBg: Color get() = Color(0xFF2C2550)
    /** Loading placeholders. */
    val skeleton: Color get() = if (dark) Color(0xFF1F1F1F) else Color(0xFFECEAE4)
    val skeletonShine: Color get() = if (dark) Color(0xFF2E2E2E) else Color(0xFFF7F6F2)
}

/** The text scale: every text size in the app is one of these. */
object TextSize {
    val Caption: TextUnit = 12.sp
    val Footnote: TextUnit = 13.sp
    val Subhead: TextUnit = 14.sp
    val Body: TextUnit = 15.sp
    val Callout: TextUnit = 16.sp
    val Headline: TextUnit = 17.sp
    val Title: TextUnit = 22.sp
    val LargeTitle: TextUnit = 28.sp
    val Display: TextUnit = 34.sp
}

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
            Text(title, color = cs.onSurface, fontSize = TextSize.Title, fontWeight = FontWeight.Medium)
            if (message != null) Text(message, color = cs.onSurfaceVariant, fontSize = TextSize.Body, lineHeight = 21.sp, modifier = Modifier.padding(top = 10.dp))
            if (content != null) Box(Modifier.padding(top = 20.dp)) { content() }
            Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (dismiss != null) Box(
                    Modifier.weight(1f).springPress().height(52.dp).clip(CircleShape).background(ButtonGrey)
                        .clickable(onClickLabel = dismiss) { haptics.tap(); onDismissClick() },
                    contentAlignment = Alignment.Center,
                ) { Text(dismiss, color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold) }
                val bg = when { !confirmEnabled -> ButtonDim; destructive -> Tok.danger; else -> cs.onSurface }
                val fg = when { !confirmEnabled -> cs.onSurfaceVariant.copy(alpha = 0.7f); destructive -> Color.White; else -> cs.surface }
                Box(
                    Modifier.weight(1f).springPress().height(52.dp).clip(CircleShape).background(bg)
                        .clickable(enabled = confirmEnabled, onClickLabel = confirm) { haptics.success(); onConfirm() },
                    contentAlignment = Alignment.Center,
                ) { Text(confirm, color = fg, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold) }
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
    /** Dialog fields take the keyboard at once; fields on a page (filters) wait for a tap. */
    autoFocus: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { focus.requestFocus() } }
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(22.dp))
            .border(if (focused) 2.dp else 1.dp, if (focused) FocusBlue else cs.outline.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            .padding(start = 20.dp, end = if (trailing != null) 6.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Icon(leading, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)) }
        // The cursor starts at the end of any text already there (typing used to go in front of it).
        var tfv by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))) }
        if (tfv.text != value) tfv = androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))
        BasicTextField(
            value = tfv, onValueChange = { tfv = it; if (it.text != value) onValueChange(it.text) }, singleLine = true,
            textStyle = TextStyle(color = cs.onSurface, fontSize = TextSize.Headline), cursorBrush = SolidColor(FocusBlue),
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
            modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { focused = it.isFocused },
            decorationBox = { field -> Box { if (value.isEmpty()) Text(placeholder, color = cs.onSurfaceVariant.copy(alpha = 0.8f), fontSize = TextSize.Headline, maxLines = 1); field() } },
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
                .background(Tok.popup)
                .border(1.dp, Tok.popupLine, RoundedCornerShape(28.dp)).padding(vertical = 8.dp),
        ) {
            entries.forEach { e ->
                val c = if (e.destructive) Tok.danger else cs.onSurface
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = e.text) { haptics.tap(); onDismiss(); e.onClick() }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (e.icon != null) { Icon(e.icon, null, tint = c, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(16.dp)) }
                    Text(e.text, color = c, fontSize = TextSize.Callout)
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
        Text(data.visuals.message, color = cs.onSurface, fontSize = TextSize.Body, modifier = Modifier.weight(1f), maxLines = 2)
        val action = data.visuals.actionLabel
        // Undo pills: a small ring with the seconds left before it goes.
        if (action != null && action == str(R.string.undo)) {
            val left = remember(data) { androidx.compose.animation.core.Animatable(1f) }
            LaunchedEffect(data) { left.animateTo(0f, androidx.compose.animation.core.tween(UNDO_MS.toInt(), easing = androidx.compose.animation.core.LinearEasing)) }
            val secs = kotlin.math.ceil(left.value * UNDO_MS / 1000f).toInt().coerceAtLeast(1)
            Box(Modifier.padding(end = 10.dp).size(28.dp), contentAlignment = Alignment.Center) {
                val ring = cs.onSurface; val track = cs.onSurface.copy(alpha = 0.18f)
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val st = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawArc(track, 0f, 360f, false, style = st)
                    drawArc(ring, -90f, 360f * left.value, false, style = st)
                }
                Text("$secs", color = cs.onSurface, fontSize = TextSize.Caption, fontWeight = FontWeight.SemiBold)
            }
        }
        if (action != null) Box(
            Modifier.heightIn(min = 40.dp).clip(CircleShape).background(ButtonGrey).clickable(onClick = withTap { data.performAction() }).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) { Text(action, color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold) }
    }
}

/** Long-press menus open sooner (0.3 s instead of Android's ~0.5 s) for the rows inside. */
@Composable
fun FastLongPress(content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalViewConfiguration.current
    val fast = remember(base) {
        object : androidx.compose.ui.platform.ViewConfiguration by base {
            override val longPressTimeoutMillis: Long get() = 300L
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalViewConfiguration provides fast, content = content)
}

/** Claude's buttons: full pills. Primary is the bright one, secondary is grey. */
@Composable
fun ClaudeButton(text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, icon: ImageVector?, primary: Boolean) {
    val cs = MaterialTheme.colorScheme
    val bg = when { !enabled -> ButtonDim; primary -> cs.onSurface; else -> ButtonGrey }
    val fg = when { !enabled -> cs.onSurfaceVariant.copy(alpha = 0.7f); primary -> cs.surface; else -> cs.onSurface }
    Row(
        modifier.springPress().heightIn(min = 52.dp).clip(CircleShape).background(bg).clickable(enabled = enabled, onClickLabel = text, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = fg, fontSize = TextSize.Callout.barCapped(), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Claude's chip: a grey pill; the chosen one is bright. */
@Composable
fun ClaudeChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.minimumInteractiveComponentSize().springPress().height(40.dp).clip(CircleShape).background(if (selected) cs.onSurface else ButtonDim).clickable(onClickLabel = label, onClick = withTap(onClick)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (selected) cs.surface else cs.onSurface, fontSize = TextSize.Body, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1) }
}

// ---- Parts matched to the Claude app tour (Dec 2026) ----

/** Claude's grey for round top-bar buttons and filled rows. */
val ClaudeFill: Color get() = if (Palette.dark) Color(0xFF2A2A2A) else Color(0xFFE9E7E0)
/** Settings rows: a slightly lighter card on the page. */
val ClaudeRow: Color get() = if (Palette.dark) Color(0xFF232323) else Color(0xFFF1EFE9)
/** Claude's switch blue. */
val ClaudeBlue: Color get() = if (Palette.dark) Color(0xFF3B82F6) else Color(0xFF2F6FD6)

/** The round grey 40 dp button Claude uses in its top bars (menu, back, info…). */
@Composable
fun RoundIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Box(
        modifier.springPress(0.9f).size(size).clip(CircleShape).background(ClaudeFill).clickable(onClickLabel = label) { haptics.tap(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint ?: cs.onSurface, modifier = Modifier.size(20.dp)) }
}

/** Claude's switch: blue track with a white knob when on, grey when off. */
@Composable
fun ClaudeSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    val x by androidx.compose.animation.core.animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 700f), label = "switch")
    val track = androidx.compose.ui.graphics.lerp(if (Palette.dark) Color(0xFF3A3A3A) else Color(0xFFD5D3CC), ClaudeBlue, x)
    // The knob moves toward the end of the line: left in right-to-left (Arabic).
    val rtlSign = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1f else 1f
    Box(
        Modifier.size(width = 44.dp, height = 26.dp).clip(CircleShape).background(track)
            .clickable(onClickLabel = if (checked) str(R.string.turn_off) else str(R.string.turn_on)) { haptics.tick(); onChange(!checked) }
            .padding(3.dp),
    ) {
        Box(
            Modifier.graphicsLayer { translationX = x * 18.dp.toPx() * rtlSign }.size(20.dp).clip(CircleShape)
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
                .background(Tok.popup).padding(6.dp),
        ) {
            options.forEachIndexed { i, o ->
                val on = i == selected
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (on) ClaudeBlue.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable(onClickLabel = o) { haptics.tick(); onDismiss(); onSelect(i) }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(o, color = if (on) ClaudeBlue else cs.onSurface, fontSize = TextSize.Body, modifier = Modifier.weight(1f))
                    if (on) Icon(LineIcons.Check, null, tint = ClaudeBlue, modifier = Modifier.size(18.dp))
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
            ) { Text(l, color = if (on) cs.onSurface else cs.onSurfaceVariant, fontSize = TextSize.Body, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal) }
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
    /** Counts the times a tip has been shown (once per app open); after [max] it's done by itself. */
    private val countedThisRun = HashSet<String>()
    fun shown(key: String, max: Int) {
        if (!countedThisRun.add(key)) return
        val n = (sp?.getInt("n_$key", 0) ?: 0) + 1
        sp?.edit()?.putInt("n_$key", n)?.apply()
        if (n > max) done(key)
    }
}

/** A small tip pill with an ✕ (Claude style). Hidden for good once closed or once the feature is used. */
@Composable
fun Tip(key: String, text: String, modifier: Modifier = Modifier, autoAfterOpens: Int = 3) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember { Tips.init(ctx); 0 }
    // A tip goes by itself after a few app opens (you've seen it): it never stays forever until ✕.
    LaunchedEffect(key) { if (!Tips.seen(key)) Tips.shown(key, autoAfterOpens) }
    // At large text sizes one line, so a tip never covers a third of the screen.
    val big = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
    val cs = MaterialTheme.colorScheme
    androidx.compose.animation.AnimatedVisibility(
        // One card at a time: tips wait while a "What's new" or first-use card is up.
        !Tips.seen(key) && FirstUse.cardUp == null, modifier,
        // In: fades and grows. Out ("Got it" / ✕): shrinks towards the bottom, where the feature it's about lives.
        enter = androidx.compose.animation.fadeIn(tween(220)) + androidx.compose.animation.expandVertically(spring(dampingRatio = 0.9f, stiffness = 500f)),
        exit = androidx.compose.animation.fadeOut(tween(160)) +
            androidx.compose.animation.scaleOut(tween(220), targetScale = 0.85f, transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)) +
            androidx.compose.animation.shrinkVertically(tween(240, delayMillis = 60)),
    ) {
        // Trace's warm card with a small orange dot (the blue info card looked borrowed from another app).
        Row(
            Modifier.traceCard().padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Ui.Accent))
            // Capped like bar text: at the biggest text size a tip used to cover half the screen.
            Text(text, color = cs.onSurface, fontSize = TextSize.Subhead.barCapped(1.25f), lineHeight = TextSize.Subhead.barCapped(1.25f) * 1.35f,
                maxLines = if (big) 1 else Int.MAX_VALUE, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 11.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = str(R.string.close_tip)) { Tips.done(key) }, contentAlignment = Alignment.Center) {
                Icon(LineIcons.Close, str(R.string.close_tip), tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}


/** "More" as three dots in a row. */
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

@Composable
fun AppTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)

@Composable
fun AppIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    IconButton(onClick = onClick, modifier = modifier.springPress(0.88f), enabled = enabled, content = content)

class MenuEntry(val text: String, val icon: ImageVector? = null, val destructive: Boolean = false, val onClick: () -> Unit)

@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>, @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier) =
    ClaudeMenu(expanded, onDismiss, entries)

@Composable
fun AppDialog(
    onDismiss: () -> Unit, title: String, confirm: String, onConfirm: () -> Unit,
    dismiss: String? = str(R.string.cancel), onDismissClick: () -> Unit = onDismiss, message: String? = null,
    destructive: Boolean = false, confirmEnabled: Boolean = true, content: (@Composable () -> Unit)? = null,
) = ClaudeDialog(onDismiss, title, confirm, onConfirm, dismiss, onDismissClick, message, destructive, confirmEnabled, content)

@Composable
fun AppChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier = Modifier) =
    ClaudeChip(selected, onClick, label, modifier)

@Composable
fun AppSpinner(modifier: Modifier = Modifier) = CircularProgressIndicator(color = Accent, modifier = modifier)

@Composable
fun AppSlider(value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>, enabled: Boolean = true, modifier: Modifier = Modifier) =
    Slider(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, valueRange = valueRange,
        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Line),
    )

@Composable
fun AppTextField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") label: String? = null, leading: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
    autoFocus: Boolean = true,
) = ClaudeField(value, onValueChange, placeholder, modifier, leading, keyboardOptions, keyboardActions, trailing, autoFocus)

@Composable
fun AppSnackbar(data: SnackbarData) = ClaudeSnackbar(data)


/**
 * The accent becomes the text colour (white in dark, near-black in light), like Claude's app on web content:
 * switches, loaders, links, text selection and progress lose the orange.
 */
@Composable
fun MonoAccent(content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val mono = cs.copy(
        primary = cs.onSurface, onPrimary = cs.surface, primaryContainer = cs.surfaceContainerHighest, onPrimaryContainer = cs.onSurface,
        secondary = cs.onSurface, onSecondary = cs.surface, tertiary = cs.onSurface, onTertiary = cs.surface,
    )
    val sel = androidx.compose.foundation.text.selection.TextSelectionColors(cs.onSurface, cs.onSurface.copy(alpha = 0.3f))
    MaterialTheme(colorScheme = mono, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.text.selection.LocalTextSelectionColors provides sel) {
            content()
        }
    }
}


/** Claude's sheet header: × on the left, the title centred, nothing on the right. */
@androidx.compose.runtime.Composable
fun SheetHeader(title: String, onClose: () -> Unit) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
    ) {
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.CenterStart).size(44.dp)
                .clip(androidx.compose.foundation.shape.CircleShape).clickable(onClickLabel = str(R.string.close), onClick = onClose),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) { androidx.compose.material3.Icon(LineIcons.Close, str(R.string.close), tint = cs.onSurface, modifier = androidx.compose.ui.Modifier.size(20.dp)) }
        androidx.compose.material3.Text(
            title, color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            maxLines = 1, modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.Center).padding(horizontal = 52.dp),
        )
    }
}


/**
 * Press feedback like a native premium app: the thing shrinks a little under your finger and springs back.
 * Doesn't take the touch, so the click still works as usual.
 */
fun Modifier.springPress(scale: Float = 0.96f): Modifier = composed {
    var down by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val k by androidx.compose.animation.core.animateFloatAsState(
        if (down) scale else 1f,
        if (down) androidx.compose.animation.core.spring(stiffness = 1400f) else androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 700f),
        label = "press",
    )
    this.graphicsLayer { scaleX = k; scaleY = k }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            down = true
            waitForUpOrCancellation()
            down = false
        }
    }
}

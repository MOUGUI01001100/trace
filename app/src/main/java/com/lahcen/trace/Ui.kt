package com.lahcen.trace

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The current style's card shape. */
val CardShape: Shape
    get() = Palette.style.cardRadius.let { if (it == 0) RectangleShape else RoundedCornerShape(it.dp) }

/** The current style's button shape. */
val ButtonShape: Shape
    get() = Palette.style.buttonRadius.let {
        when (it) {
            0 -> RectangleShape
            999 -> CircleShape
            else -> RoundedCornerShape(it.dp)
        }
    }

/** A shape with the style's corners but capped at [max] (for small things like thumbnails). */
fun smallShape(max: Int = 14): Shape =
    Palette.style.cardRadius.let { if (it == 0) RectangleShape else RoundedCornerShape(minOf(it, max).dp) }

/** Dashed outline (Scrapbook buttons, Terminal boxes). */
fun Modifier.dashedBorder(color: Color, radius: Dp = 0.dp, width: Dp = 1.dp): Modifier = drawBehind {
    val r = radius.toPx()
    drawRoundRect(
        color = color,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
        style = Stroke(width = width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
}

/**
 * A panel in the style's look: frosted glass (iOS), tonal card (Google), rounded service card
 * (HarmonyOS), sharp outlined box (Terminal), ruled block (Editorial), outlined (Radar), paper (Scrapbook).
 */
@Composable
fun StyledBox(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = CardShape
    val base = modifier.clip(shape)
    val styled = if (Pixel) modifier.clip(RoundedCornerShape(28.dp)).background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer)
    else when (Fam) {
        Family.IOS -> base.background(Card).border(1.dp, Line, shape)
        Family.GOOGLE, Family.HARMONY -> base.background(Card)
        Family.TERMINAL -> base.background(Card).border(1.dp, Line, shape)
        Family.EDITORIAL -> base.drawBehind {
            drawLine(Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }
        Family.RADAR -> base.background(Card).border(1.dp, Line, shape)
        Family.SCRAPBOOK -> base.background(Card).dashedBorder(Line, Palette.style.cardRadius.dp)
    }
    Column(styled.padding(padding), content = content)
}

/** Soft colour glows behind iOS glass. Draw once behind a screen. */
@Composable
fun BoxScope.StyleGlows() {
    val glows = Palette.style.glows
    if (glows.isEmpty() || !Palette.dark) return
    Box(
        Modifier.matchParentSize().drawBehind {
            glows.forEachIndexed { i, c ->
                val center = if (i == 0) Offset(size.width * 0.1f, size.height * 0.25f) else Offset(size.width * 0.95f, size.height * 0.62f)
                drawCircle(
                    Brush.radialGradient(listOf(c.copy(alpha = 0.42f), Color.Transparent), center, size.width * 0.75f),
                    radius = size.width * 0.75f, center = center,
                )
            }
        },
    )
}

/** Title text in the style's display face. */
@Composable
fun TitleText(text: String, size: Int = 30, modifier: Modifier = Modifier, color: Color = Ink) {
    when (Fam) {
        Family.TERMINAL -> Text(
            text.uppercase() + "_", color = Accent, fontFamily = HeadFont, fontWeight = FontWeight.Bold,
            fontSize = size.sp, modifier = modifier.semantics { heading() },
        )
        Family.EDITORIAL -> Text(
            text, color = color, fontFamily = HeadFont, fontWeight = FontWeight.Normal,
            fontSize = (size + 4).sp, modifier = modifier.semantics { heading() },
        )
        Family.SCRAPBOOK -> Text(
            text, color = Accent, fontFamily = HeadFont, fontWeight = FontWeight.Bold,
            fontSize = (size + 2).sp, modifier = modifier.rotate(-2f).semantics { heading() },
        )
        else -> Text(
            text, color = color, fontFamily = HeadFont,
            fontWeight = if (Fam == Family.GOOGLE) FontWeight.Medium else FontWeight.Bold,
            fontSize = size.sp, modifier = modifier.semantics { heading() },
        )
    }
}

/**
 * Top bar used on every secondary screen, drawn in the style's own way.
 * Includes the status-bar inset itself, so screens shouldn't add it again.
 */
@Composable
fun ScreenBar(title: String, onBack: () -> Unit, height: androidx.compose.ui.unit.Dp = 60.dp, actions: @Composable RowScope.() -> Unit = {}) {
    val haptics = rememberHaptics()
    val back = { haptics.tap(); onBack() }
    if (Pixel) {
        // Claude-style bar: back arrow, title, actions on the right.
        val cs = androidx.compose.material3.MaterialTheme.colorScheme
        Row(
            Modifier.background(cs.surface).statusBarsPadding().fillMaxWidth().heightIn(min = height).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.IconButton(onClick = back) { Icon(LineIcons.Back, "Back", tint = cs.onSurface) }
            Text(title, color = cs.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
            actions()
        }
        return
    }
    if (false) {
        val cs = androidx.compose.material3.MaterialTheme.colorScheme
        Column(Modifier.background(cs.surface).statusBarsPadding().padding(horizontal = 8.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
                SpringIcon(LineIcons.Back, "Back", back, cs.onSecondaryContainer, cs.secondaryContainer)
                Spacer(Modifier.weight(1f))
                actions()
            }
            Text(
                title, color = cs.onSurface, fontSize = 32.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 12.dp).semantics { heading() },
            )
        }
        return
    }
    when (Fam) {
        Family.IOS -> Column(Modifier.background(Glass).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(onClick = back) { Icon(LineIcons.ChevronLeft, "Back", tint = Accent) }
                Spacer(Modifier.weight(1f))
                actions()
            }
            TitleText(title, 32, Modifier.padding(start = 20.dp, bottom = 10.dp))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Line))
        }
        Family.GOOGLE -> Row(
            Modifier.background(Bg).statusBarsPadding().fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = back) { Icon(LineIcons.Back, "Back", tint = Ink) }
            Text(title, color = Ink, fontSize = 22.sp, modifier = Modifier.weight(1f).semantics { heading() })
            actions()
        }
        Family.HARMONY -> Row(
            Modifier.background(Bg).statusBarsPadding().fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = back, modifier = Modifier.size(40.dp).clip(CircleShape).background(Card)) {
                Icon(LineIcons.Back, "Back", tint = Ink, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            TitleText(title, 22, Modifier.weight(1f))
            actions()
        }
        Family.TERMINAL -> Column(Modifier.background(Bg).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = back) { Text("< back", color = Accent, fontFamily = LabelFont, fontSize = 15.sp) }
                Text(
                    "~/" + title.lowercase().replace(' ', '-'), color = Ink, fontFamily = LabelFont, fontSize = 15.sp,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                actions()
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Line))
        }
        Family.EDITORIAL -> Column(Modifier.background(Bg).statusBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = back, contentPadding = PaddingValues(0.dp)) {
                    Text("← Trace", color = Muted, fontSize = 13.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.weight(1f))
                actions()
            }
            TitleText(title, 34, Modifier.padding(bottom = 8.dp))
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Line))
        }
        Family.RADAR -> Row(
            Modifier.background(Bg).statusBarsPadding().fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = back, modifier = Modifier.size(40.dp).border(1.dp, Line, CircleShape)) {
                Icon(LineIcons.Back, "Back", tint = Ink, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                TitleText(title, 20)
                Text("TRACE · ONLINE", color = Accent, fontFamily = LabelFont, fontSize = 11.sp)
            }
            actions()
        }
        Family.SCRAPBOOK -> Row(
            Modifier.background(Bg).statusBarsPadding().fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = back) { Icon(LineIcons.Back, "Back", tint = Ink) }
            TitleText(title, 30, Modifier.weight(1f))
            actions()
        }
    }
}

/** The app's main button in the style's look. Grows with large text sizes instead of clipping. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null) {
    val haptics = rememberHaptics()
    if (Pixel) { ClaudeButton(text, { haptics.tap(); onClick() }, modifier, enabled, icon, primary = true); return }
    Button(
        onClick = { haptics.tap(); onClick() },
        enabled = enabled,
        modifier = modifier.heightIn(min = 54.dp),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (Fam == Family.IOS && Palette.dark) Ink else Accent,
            contentColor = if (Fam == Family.IOS && Palette.dark) Bg else OnAccent,
            disabledContainerColor = CardSolid, disabledContentColor = Muted,
        ),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            if (Fam == Family.TERMINAL) text.uppercase() else text,
            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = if (Fam == Family.TERMINAL) LabelFont else null,
        )
    }
}

/** A secondary button in the style's look. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val haptics = rememberHaptics()
    if (Pixel) { ClaudeButton(text, { haptics.tap(); onClick() }, modifier, true, icon, primary = false); return }
    val border = when (Fam) {
        Family.SCRAPBOOK -> null
        Family.GOOGLE, Family.HARMONY -> null
        else -> BorderStroke(1.dp, Line)
    }
    OutlinedButton(
        onClick = { haptics.tap(); onClick() },
        modifier = modifier.heightIn(min = 52.dp).then(if (Fam == Family.SCRAPBOOK) Modifier.dashedBorder(Line, 16.dp) else Modifier),
        shape = ButtonShape,
        border = border,
        contentPadding = PaddingValues(horizontal = 14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = when (Fam) {
                Family.SCRAPBOOK, Family.EDITORIAL -> Color.Transparent
                else -> Card
            },
            contentColor = if (Fam == Family.HARMONY) Accent else Ink,
        ),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp), tint = Accent)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            if (Fam == Family.TERMINAL) text.lowercase() else text,
            fontSize = 15.sp, maxLines = 1, fontFamily = if (Fam == Family.TERMINAL) LabelFont else null,
        )
    }
}

/** Engine tabs on the results screen, one look per family. */
@Composable
fun EngineTabs(
    labels: List<String>, selected: Int, onSelect: (Int) -> Unit,
    engines: List<Engine>? = null, loading: Set<Int> = emptySet(), unseen: Set<Int> = emptySet(),
) {
    if (Pixel) {
        // Equal pills that always fit: the open engine is white, the others outlined;
        // a small spinner while it loads, a dot when it's ready and not looked at yet.
        val cs = androidx.compose.material3.MaterialTheme.colorScheme
        val line = if (cs.surface.luminance() < 0.5f) Color(0xFF393939) else cs.outlineVariant
        Row(
            Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            labels.forEachIndexed { i, l ->
                val on = i == selected
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        Modifier.fillMaxSize().clip(CircleShape)
                            .then(if (on) Modifier.background(cs.onSurface) else Modifier.border(1.dp, line, CircleShape))
                            .clickable(onClickLabel = l) { onSelect(i) }.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
                    ) {
                        val busy = i in loading
                        if (busy) MorphLoader(size = 13.dp, color = if (on) cs.surface else cs.onSurfaceVariant)
                        Text(
                            if (l.length > 8) l.substringBefore(' ') else l, color = if (on) cs.surface else cs.onSurfaceVariant, fontSize = 14.sp,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
                            modifier = Modifier.padding(start = if (busy) 6.dp else 0.dp),
                        )
                    }
                    if (i in unseen && !on) Box(Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp).size(7.dp).clip(CircleShape).background(cs.onSurface))
                }
            }
        }
        return
    }
    if (Fam == Family.GOOGLE) {
        TabRow(selectedTabIndex = selected, containerColor = Color.Transparent, contentColor = Accent, divider = {}) {
            labels.forEachIndexed { i, l ->
                Tab(
                    selected = i == selected, onClick = { onSelect(i) },
                    selectedContentColor = Ink, unselectedContentColor = Muted,
                    text = { Text(l, fontSize = 13.sp, maxLines = 1) },
                )
            }
        }
        return
    }
    val container = when (Fam) {
        Family.IOS -> Modifier.padding(horizontal = 16.dp, vertical = 6.dp).clip(CircleShape).background(Card).padding(3.dp)
        else -> Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    }
    Row(
        container.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(if (Fam == Family.IOS) 2.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            when (Fam) {
                Family.IOS -> Box(
                    Modifier.height(36.dp).clip(CircleShape).background(if (on) Ink.copy(alpha = 0.92f) else Color.Transparent)
                        .iosClick(label = l) { onSelect(i) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(l, color = if (on) Bg else Muted, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
                Family.HARMONY -> TextButton(
                    onClick = { onSelect(i) }, shape = CircleShape,
                    colors = ButtonDefaults.textButtonColors(containerColor = if (on) Accent else Card),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) { Text(l, color = if (on) OnAccent else Ink, fontSize = 14.sp) }
                Family.TERMINAL -> TextButton(onClick = { onSelect(i) }, shape = RectangleShape, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(if (on) "[${l.lowercase()}]" else l.lowercase(), color = if (on) Accent else Muted, fontFamily = LabelFont, fontSize = 15.sp)
                }
                Family.EDITORIAL -> TextButton(onClick = { onSelect(i) }, shape = RectangleShape, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(
                        l, color = if (on) Ink else Muted, fontFamily = HeadFont, fontSize = 19.sp,
                        fontStyle = if (on) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (on) TextDecoration.Underline else null,
                    )
                }
                Family.RADAR -> OutlinedButton(
                    onClick = { onSelect(i) }, shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (on) Accent else Line),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = if (on) Accent.copy(alpha = 0.12f) else Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { Text(l.uppercase(), color = if (on) Accent else Muted, fontFamily = LabelFont, fontSize = 12.sp) }
                else -> TextButton( // Scrapbook: little paper labels
                    onClick = { onSelect(i) },
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.rotate(if (i % 2 == 0) -2f else 2f),
                    colors = ButtonDefaults.textButtonColors(containerColor = if (on) Accent else Card),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { Text(l, color = if (on) OnAccent else Ink, fontFamily = HeadFont, fontSize = 16.sp) }
            }
        }
    }
}

/** Small round icon button in the style's look (header icons). */
@Composable
fun StyleIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val bg = when (Fam) {
        Family.IOS -> Modifier.clip(CircleShape).background(Card).border(1.dp, Line, CircleShape)
        Family.HARMONY -> Modifier.clip(CircleShape).background(Card)
        Family.RADAR -> Modifier.border(1.dp, Line, CircleShape)
        Family.TERMINAL -> Modifier.border(1.dp, Line, RectangleShape)
        else -> Modifier
    }
    IconButton(onClick = { haptics.tap(); onClick() }, modifier = modifier.size(44.dp).then(bg)) {
        Icon(icon, label, tint = if (Fam == Family.TERMINAL) Accent else Ink, modifier = Modifier.size(21.dp))
    }
}

/** A soft moving highlight over a placeholder shape, shown while something loads. */
@Composable
fun Shimmer(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(8.dp)) {
    val t = rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(
        initialValue = -1f, targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX",
    )
    val base = CardSolid
    val shine = if (Palette.dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    Box(
        modifier
            .clip(shape)
            .background(base)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color.Transparent, shine, Color.Transparent),
                    start = Offset(x * 600f, 0f),
                    end = Offset(x * 600f + 400f, 200f),
                ),
            ),
    )
}

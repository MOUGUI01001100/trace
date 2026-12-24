package com.lahcen.trace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Trace's design system: the one place for the sizes, shapes and accent colour every screen shares.
 * Bars (home card, results top and engine bars, website top bar, website rail) all use these, so they
 * can't drift apart again. Change a value here and every screen follows.
 */
object Ui {
    /** Height of every floating bar/card (home bottom card, results bars, website bar and rail). */
    val BarHeight = 62.dp
    /** Round buttons and pills inside a bar. */
    val BarButton = 50.dp
    /** Space between a bar's edge and its buttons: (BarHeight − BarButton) / 2. */
    val BarPad = 6.dp
    /** Space between a bar and the screen's sides. */
    val SideMargin = 10.dp
    /** Fully rounded bar ends. */
    val BarShape = RoundedCornerShape(31.dp)
    /** Trace's accent (badges, your photo's ring, highlights). */
    val Accent = Color(0xFFD97757)
    /** Small count badges (results count on the rail and similar). */
    val BadgeHeight = 15.dp
    /** Every card (notices, tips, permission, what's new, copied image): one shape and one inner space. */
    val CardShape = RoundedCornerShape(20.dp)
    val CardPad = 16.dp
    /** Cards sit one step above the page; in dark mode a clearer step, so they don't melt into it. */
    val CardBg: Color get() = if (Palette.dark) Color(0xFF2B2A28) else Color(0xFFF1EFE9)
}

/** The one card look: full width, [Ui.CardShape], [Ui.CardBg]. Add padding after it. */
fun Modifier.traceCard(): Modifier = this.fillMaxWidth().clip(Ui.CardShape).background(Ui.CardBg)

/**
 * Text inside fixed-height bars, pills and buttons grows with the phone's text size only up to [max] (1.3×),
 * like Google's own apps: any bigger and the words are cut off ("Searc…"). Body text elsewhere is not capped.
 */
@androidx.compose.runtime.Composable
fun androidx.compose.ui.unit.TextUnit.barCapped(max: Float = 1.3f): androidx.compose.ui.unit.TextUnit {
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return if (fs <= max || this == androidx.compose.ui.unit.TextUnit.Unspecified) this
    else androidx.compose.ui.unit.TextUnit(this.value * max / fs, this.type)
}

package com.lahcen.trace

import androidx.compose.foundation.shape.RoundedCornerShape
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
}

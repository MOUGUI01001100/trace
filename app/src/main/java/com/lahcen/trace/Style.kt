package com.lahcen.trace

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** One set of colours. */
class StyleColors(
    val bg: Color,
    val card: Color,
    val line: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val glass: Color,
)

/** Trace's one look: warm greys, plain ink accents and serif headings (Claude style). */
enum class AppStyle(
    private val darkColors: StyleColors,
    private val lightColors: StyleColors,
    /** Its Material 3 colour scheme. */
    val seed: Seed,
) {
    TRACE(Seed.WARM.styleColors(true), Seed.WARM.styleColors(false), Seed.WARM);

    fun colors(dark: Boolean): StyleColors = if (dark) darkColors else lightColors

    /** Corner radius of cards and panels, in dp. */
    val cardRadius: Int get() = 28

    val headFont: FontFamily get() = FontFamily.Serif
    val bodyFont: FontFamily get() = FontFamily.Default

    companion object {
        fun byName(name: String?): AppStyle? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

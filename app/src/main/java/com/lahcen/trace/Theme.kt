package com.lahcen.trace

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalView

enum class ThemeMode(private val res: Int) {
    SYSTEM(R.string.theme_system), LIGHT(R.string.theme_light), DARK(R.string.theme_dark);
    val label: String get() = str(res)
}

/**
 * Live theme state. The colour values below read it, so every screen
 * repaints by itself when the theme or wallpaper colours change.
 */
object Palette {
    var style by mutableStateOf(AppStyle.TRACE)
    var mode by mutableStateOf(ThemeMode.SYSTEM)
    var systemDark by mutableStateOf(true)
    /** SafeSearch for all engines: 0 Strict, 1 Moderate, 2 Off. */
    var safeSearch by mutableStateOf(1)

    /** Trace's Material colour scheme (incognito turns it pure black). */
    val pixelScheme: ColorScheme
        get() {
            val base = style.seed.scheme(dark)
            // Incognito (concept A): the whole app goes pure black.
            return if (Store.incognito) base.copy(
                surface = Color.Black, background = Color.Black, onSurface = Color(0xFFEDEDED), onBackground = Color(0xFFEDEDED),
                surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0A0A0A), surfaceContainer = Color(0xFF111111),
                surfaceContainerHigh = Color(0xFF161616), surfaceContainerHighest = Color(0xFF1C1C1C),
                outlineVariant = Color(0xFF2A2A2A),
            ) else base
        }

    val dark: Boolean
        get() = Store.incognito || when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

    val colors: StyleColors
        get() = pixelScheme.let { cs ->
            StyleColors(
                bg = cs.surface, card = cs.surfaceContainerHigh, line = cs.outlineVariant, ink = cs.onSurface,
                muted = cs.onSurfaceVariant, accent = cs.primary, onAccent = cs.onPrimary, glass = cs.surface.copy(alpha = 0.92f),
            )
        }

    /** Read the phone's night mode (call on start and on config change). */
    fun refresh(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    fun load(prefs: Prefs) {
        mode = prefs.themeMode
        style = prefs.appStyle
        safeSearch = prefs.safeSearch
    }
}

val Bg: Color get() = Palette.colors.bg
val Card: Color get() = Palette.colors.card
/** [Card] made fully opaque, for dialogs and menus that float over content. */
val CardSolid: Color get() = Palette.colors.card.compositeOver(Palette.colors.bg)
val Line: Color get() = Palette.colors.line
val Ink: Color get() = Palette.colors.ink
val Muted: Color get() = Palette.colors.muted
/** Claude-style accent: plain ink (white on dark, near-black on light) — no more periwinkle/blue. */
val Accent: Color get() = Palette.colors.ink
val OnAccent: Color get() = Palette.colors.bg
/** Translucent bar colour that content scrolls underneath. */
val Glass: Color get() = Palette.colors.glass
val HeadFont: FontFamily get() = Palette.style.headFont

/** Light, consistent haptic feedback. */
/** Settings → App → Haptic feedback (mirrors Prefs.haptics). */
object HapticsPref { var on = true }

class Haptics(private val view: View) {
    private fun buzz(k: Int) { if (HapticsPref.on) view.performHapticFeedback(k) }
    fun tap() = buzz(HapticFeedbackConstants.VIRTUAL_KEY)
    fun tick() = buzz(HapticFeedbackConstants.CLOCK_TICK)
    fun success() = buzz(HapticFeedbackConstants.CONFIRM)
    fun longPress() = buzz(HapticFeedbackConstants.LONG_PRESS)
    fun reject() = buzz(HapticFeedbackConstants.REJECT)
}

/** Wrap a click so it gives the standard light tap (used where a part had none). */
@Composable
fun withTap(f: () -> Unit): () -> Unit { val h = rememberHaptics(); return { h.tap(); f() } }

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** The floating cards (results top bar, engine bar, website bars): one place for their colours, so every bar
 *  stays the same. 95% opaque with a faint light edge. */
object Cards {
    val bg: Color get() = if (Palette.dark) Color(0xF22B2A27) else Color(0xF2F1EFE8)
    /** The engine bar at the bottom of the results: fully solid, so nothing shows through it. */
    val solid: Color get() = if (Palette.dark) Color(0xFF2B2A27) else Color(0xFFF1EFE8)
    val button: Color get() = if (Palette.dark) Color(0xFF353431) else Color(0xFFE4E1D8)
    val edge: Color get() = if (Palette.dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
}

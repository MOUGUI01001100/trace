package com.lahcen.trace

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalView

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/**
 * Live theme state. The colour values below read it, so every screen
 * repaints by itself when the theme or wallpaper colours change.
 */
object Palette {
    var style by mutableStateOf(AppStyle.TRACE)
    var mode by mutableStateOf(ThemeMode.SYSTEM)
    var systemDark by mutableStateOf(true)
    var useWallpaper by mutableStateOf(false)
    /** Glass styles: "+" menu design, press & slide, glass look (0 Clear, 1 Default, 2 Tinted). */
    var plusMenu by mutableStateOf(0)
    var plusStyle by mutableStateOf(0)
    var nativeLayout by mutableStateOf(0)
    var safeSearch by mutableStateOf(1)
    var resultsStyle by mutableStateOf(0)
    var pressSlide by mutableStateOf(true)
    var glassLook by mutableStateOf(1)
    private var wallDark by mutableStateOf<Color?>(null)
    private var wallLight by mutableStateOf<Color?>(null)
    /** Full wallpaper-based colour schemes (Pixel style uses every role from these). */
    var dynamicDark by mutableStateOf<ColorScheme?>(null)
        private set
    var dynamicLight by mutableStateOf<ColorScheme?>(null)
        private set

    /** The Pixel style (6) always takes the phone's wallpaper colours, like Google's own apps. */
    val pixelScheme: ColorScheme?
        get() {
            val wall = if (dark) dynamicDark else dynamicLight
            val seed = style.seed ?: return null
            val base = if (useWallpaper && wall != null && !style.composer) wall else seed.scheme(dark)
            // Incognito (concept A): the whole app goes pure black.
            return if (Store.incognito) base.copy(
                surface = Color.Black, background = Color.Black, onSurface = Color(0xFFEDEDED), onBackground = Color(0xFFEDEDED),
                surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF0A0A0A), surfaceContainer = Color(0xFF111111),
                surfaceContainerHigh = Color(0xFF161616), surfaceContainerHighest = Color(0xFF1C1C1C),
                outlineVariant = Color(0xFF2A2A2A),
            ) else base
        }

    val dark: Boolean
        get() = Store.incognito || style.alwaysDark || when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

    val colors: StyleColors
        get() = pixelScheme?.let { cs ->
            StyleColors(
                bg = cs.surface, card = cs.surfaceContainerHigh, line = cs.outlineVariant, ink = cs.onSurface,
                muted = cs.onSurfaceVariant, accent = cs.primary, onAccent = cs.onPrimary, glass = cs.surface.copy(alpha = 0.92f),
            )
        } ?: style.colors(dark)

    val wallpaperAccent: Color?
        // Glass styles always use Trace's own tint (the app icon's periwinkle), like iOS apps keep one app colour.
        get() = if (!useWallpaper || style.alwaysDark || style.pixel || style.family == Family.IOS) null else if (dark) wallDark else wallLight

    /** Read the phone's night mode and wallpaper colours (call on start and on config change). */
    fun refresh(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= 31) {
            dynamicDark = dynamicDarkColorScheme(ctx)
            dynamicLight = dynamicLightColorScheme(ctx)
            wallDark = dynamicDark?.primary
            wallLight = dynamicLight?.primary
        }
    }

    fun load(prefs: Prefs) {
        mode = prefs.themeMode
        useWallpaper = prefs.wallpaperColors
        style = prefs.appStyle
        plusMenu = prefs.plusMenu
        plusStyle = prefs.plusStyle
        nativeLayout = prefs.nativeLayout
        safeSearch = prefs.safeSearch
        resultsStyle = prefs.resultsStyle
        pressSlide = prefs.pressSlide
        glassLook = prefs.glassLook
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
val LabelFont: FontFamily get() = Palette.style.labelFont
val Fam: Family get() = Palette.style.family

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

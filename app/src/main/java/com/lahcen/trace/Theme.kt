package com.lahcen.trace

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/**
 * Live theme state. The colour values below read it, so every screen
 * repaints by itself when the theme or wallpaper colours change.
 */
object Palette {
    var mode by mutableStateOf(ThemeMode.SYSTEM)
    var systemDark by mutableStateOf(true)
    var useWallpaper by mutableStateOf(false)
    private var wallDark by mutableStateOf<Color?>(null)
    private var wallLight by mutableStateOf<Color?>(null)

    val dark: Boolean
        get() = when (mode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

    val wallpaperAccent: Color?
        get() = if (!useWallpaper) null else if (dark) wallDark else wallLight

    /** Read the phone's night mode and wallpaper colours (call on start and on config change). */
    fun refresh(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= 31) {
            wallDark = dynamicDarkColorScheme(ctx).primary
            wallLight = dynamicLightColorScheme(ctx).primary
        }
    }

    fun load(prefs: Prefs) {
        mode = prefs.themeMode
        useWallpaper = prefs.wallpaperColors
    }
}

val Bg: Color get() = if (Palette.dark) Color(0xFF0A0B0E) else Color(0xFFF4F5F8)
val Card: Color get() = if (Palette.dark) Color(0xFF14161C) else Color(0xFFFFFFFF)
val Line: Color get() = if (Palette.dark) Color(0x14FFFFFF) else Color(0x16000000)
val Ink: Color get() = if (Palette.dark) Color(0xFFF2F4F8) else Color(0xFF101217)
val Muted: Color get() = if (Palette.dark) Color(0xFF8A93A6) else Color(0xFF5D6575)
val Accent: Color
    get() = Palette.wallpaperAccent
        ?: (if (Palette.dark) Remote.config.accentDark else Remote.config.accentLight)
        ?: if (Palette.dark) Color(0xFF9DB8FF) else Color(0xFF3A5FD9)
val OnAccent: Color get() = if (Palette.dark) Color(0xFF0A0B0E) else Color.White
/** Translucent bar colour that content scrolls underneath. */
val Glass: Color get() = if (Palette.dark) Color(0xD90A0B0E) else Color(0xE6F4F5F8)

/** Light, consistent haptic feedback. */
class Haptics(private val view: View) {
    fun tap() { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
    fun tick() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    fun success() { view.performHapticFeedback(HapticFeedbackConstants.CONFIRM) }
    fun longPress() { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }
    fun reject() { view.performHapticFeedback(HapticFeedbackConstants.REJECT) }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

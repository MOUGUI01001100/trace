package com.lahcen.trace

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Trace's hand-tuned Material 3 colour set (warm greys, Claude style), dark and light.
 * Order of the 17 roles: primary, onPrimary, primaryContainer, onPrimaryContainer,
 * secondaryContainer, onSecondaryContainer, tertiaryContainer, onTertiaryContainer,
 * surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
 * onSurface, onSurfaceVariant, outline, outlineVariant.
 */
enum class Seed(private val darkRoles: LongArray, private val lightRoles: LongArray) {
    /** Composer styles: Trace periwinkle on warm neutral greys (paper-like in light mode). */
    WARM(
        longArrayOf(0xFF9DB8FF, 0xFF0B1230, 0xFF2E3A5C, 0xFFDCE4FF, 0xFF2E2E2E, 0xFFECECEC, 0xFF4A3A2E, 0xFFF5E0CC,
            0xFF141414, 0xFF181818, 0xFF1E1E1E, 0xFF262626, 0xFF333333, 0xFFF2F2F2, 0xFF9B9B9B, 0xFF5A5A5A, 0xFF2E2E2E),
        longArrayOf(0xFF3A5FD9, 0xFFFFFFFF, 0xFFDCE4FF, 0xFF0B1E5C, 0xFFE9E6DC, 0xFF2A2925, 0xFFF2E2D2, 0xFF3A2A1C,
            0xFFFAF9F5, 0xFFF4F2EC, 0xFFEFEDE6, 0xFFE9E6DE, 0xFFE3E0D7, 0xFF1F1E1D, 0xFF6B6860, 0xFF8C887E, 0xFFD9D5CB),
    )
    ;

    private fun roles(dark: Boolean) = (if (dark) darkRoles else lightRoles).map { Color(it) }

    fun scheme(dark: Boolean): ColorScheme {
        val r = roles(dark)
        return if (dark) darkColorScheme(
            primary = r[0], onPrimary = r[1], primaryContainer = r[2], onPrimaryContainer = r[3],
            secondary = r[5], onSecondary = r[4], secondaryContainer = r[4], onSecondaryContainer = r[5],
            tertiary = r[7], onTertiary = r[6], tertiaryContainer = r[6], onTertiaryContainer = r[7],
            background = r[8], onBackground = r[13], surface = r[8], onSurface = r[13],
            surfaceVariant = r[12], onSurfaceVariant = r[14], surfaceTint = r[0],
            surfaceDim = r[8], surfaceBright = r[12], surfaceContainerLowest = r[8], surfaceContainerLow = r[9],
            surfaceContainer = r[10], surfaceContainerHigh = r[11], surfaceContainerHighest = r[12],
            outline = r[15], outlineVariant = r[16], inverseSurface = r[13], inverseOnSurface = r[8], inversePrimary = r[2],
        ) else lightColorScheme(
            primary = r[0], onPrimary = r[1], primaryContainer = r[2], onPrimaryContainer = r[3],
            secondary = r[5], onSecondary = Color.White, secondaryContainer = r[4], onSecondaryContainer = r[5],
            tertiary = r[7], onTertiary = Color.White, tertiaryContainer = r[6], onTertiaryContainer = r[7],
            background = r[8], onBackground = r[13], surface = r[8], onSurface = r[13],
            surfaceVariant = r[12], onSurfaceVariant = r[14], surfaceTint = r[0],
            surfaceDim = r[12], surfaceBright = r[8], surfaceContainerLowest = Color.White, surfaceContainerLow = r[9],
            surfaceContainer = r[10], surfaceContainerHigh = r[11], surfaceContainerHighest = r[12],
            outline = r[15], outlineVariant = r[16], inverseSurface = r[13], inverseOnSurface = r[8], inversePrimary = r[2],
        )
    }

    /** The same colours in the app's simpler [StyleColors] form (used by the Settings previews). */
    fun styleColors(dark: Boolean): StyleColors {
        val r = roles(dark)
        return StyleColors(bg = r[8], card = r[11], line = r[16], ink = r[13], muted = r[14], accent = r[0], onAccent = r[1], glass = r[8].copy(alpha = 0.92f))
    }
}

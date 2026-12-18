package com.lahcen.trace

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Hand-tuned Material 3 tonal colour sets for the Pixel / Material You / Clean styles.
 * Order of the 17 roles: primary, onPrimary, primaryContainer, onPrimaryContainer,
 * secondaryContainer, onSecondaryContainer, tertiaryContainer, onTertiaryContainer,
 * surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
 * onSurface, onSurfaceVariant, outline, outlineVariant.
 */
enum class Seed(private val darkRoles: LongArray, private val lightRoles: LongArray) {
    BLUE(
        longArrayOf(0xFFA8C8FF, 0xFF04305F, 0xFF254777, 0xFFD5E3FF, 0xFF3E4759, 0xFFDAE2F9, 0xFF573E5C, 0xFFFAD8FD,
            0xFF111318, 0xFF191C20, 0xFF1D2024, 0xFF282A2F, 0xFF33353A, 0xFFE2E2E9, 0xFFC4C6D0, 0xFF8E9099, 0xFF44474E),
        longArrayOf(0xFF415F91, 0xFFFFFFFF, 0xFFD6E3FF, 0xFF001B3E, 0xFFDAE2F9, 0xFF131C2B, 0xFFFAD8FD, 0xFF28132E,
            0xFFF9F9FF, 0xFFF3F3FA, 0xFFEDEDF4, 0xFFE7E8EE, 0xFFE2E2E9, 0xFF191C20, 0xFF44474E, 0xFF74777F, 0xFFC4C6D0),
    ),
    GREEN(
        longArrayOf(0xFF9ED48A, 0xFF0A390C, 0xFF205107, 0xFFB9F1A4, 0xFF3B4B33, 0xFFD7E8CB, 0xFF1F4D4F, 0xFFBCEBEE,
            0xFF11140F, 0xFF191D17, 0xFF1D211B, 0xFF272B25, 0xFF32362F, 0xFFE1E4DB, 0xFFC3C8BB, 0xFF8D9286, 0xFF43483F),
        longArrayOf(0xFF3B6939, 0xFFFFFFFF, 0xFFBCF0B4, 0xFF002204, 0xFFD7E8CD, 0xFF121F0E, 0xFFBCEBEE, 0xFF002022,
            0xFFF7FBF1, 0xFFF1F5EC, 0xFFEBEFE6, 0xFFE6E9E0, 0xFFE0E4DB, 0xFF181D17, 0xFF424940, 0xFF72796F, 0xFFC2C9BD),
    ),
    PURPLE(
        longArrayOf(0xFFD0BCFF, 0xFF381E72, 0xFF4F378B, 0xFFEADDFF, 0xFF4A4458, 0xFFE8DEF8, 0xFF633B48, 0xFFFFD8E4,
            0xFF141218, 0xFF1D1B20, 0xFF211F26, 0xFF2B2930, 0xFF36343B, 0xFFE6E0E9, 0xFFCAC4D0, 0xFF938F99, 0xFF49454F),
        longArrayOf(0xFF6750A4, 0xFFFFFFFF, 0xFFEADDFF, 0xFF21005D, 0xFFE8DEF8, 0xFF1D192B, 0xFFFFD8E4, 0xFF31111D,
            0xFFFEF7FF, 0xFFF7F2FA, 0xFFF3EDF7, 0xFFECE6F0, 0xFFE6E0E9, 0xFF1D1B20, 0xFF49454F, 0xFF79747E, 0xFFCAC4D0),
    ),
    PEACH(
        longArrayOf(0xFFFFB68C, 0xFF522300, 0xFF6E3813, 0xFFFFDBC9, 0xFF5B4033, 0xFFFFDBC9, 0xFF46491D, 0xFFE1E3AF,
            0xFF19120D, 0xFF221A15, 0xFF261E18, 0xFF312822, 0xFF3D332C, 0xFFF0DFD7, 0xFFD7C2B8, 0xFF9F8D84, 0xFF52443C),
        longArrayOf(0xFF8D4F28, 0xFFFFFFFF, 0xFFFFDBC9, 0xFF341100, 0xFFFFDBC9, 0xFF2B160A, 0xFFE1E3AF, 0xFF1B1D00,
            0xFFFFF8F5, 0xFFFFF1EB, 0xFFFCEAE3, 0xFFF6E5DD, 0xFFF0DFD7, 0xFF231A15, 0xFF52443C, 0xFF85736B, 0xFFD7C2B8),
    ),
    AMBER(
        longArrayOf(0xFFFFB95C, 0xFF462A00, 0xFF643F00, 0xFFFFDDB4, 0xFF584430, 0xFFFBDEBC, 0xFF3D4C34, 0xFFD4E8C6,
            0xFF18130D, 0xFF211B15, 0xFF251F19, 0xFF302923, 0xFF3B342D, 0xFFEDE1D7, 0xFFD5C4B0, 0xFF9D8E7C, 0xFF514534),
        longArrayOf(0xFF845400, 0xFFFFFFFF, 0xFFFFDDB4, 0xFF291800, 0xFFFBDEBC, 0xFF271904, 0xFFD4E8C6, 0xFF0F200A,
            0xFFFFF8F4, 0xFFFDF2EA, 0xFFF7ECE4, 0xFFF1E6DF, 0xFFEBE1D9, 0xFF201B14, 0xFF514534, 0xFF837562, 0xFFD5C4B0),
    ),
    ROSE(
        longArrayOf(0xFFFFB1C3, 0xFF5E1130, 0xFF7B2946, 0xFFFFD9E1, 0xFF5A3F45, 0xFFFFD9E1, 0xFF5D4319, 0xFFFFDDB0,
            0xFF1A1113, 0xFF22191B, 0xFF271D20, 0xFF32282A, 0xFF3D3235, 0xFFF0DEE0, 0xFFD5C2C5, 0xFF9E8C8F, 0xFF524345),
        longArrayOf(0xFF8E4960, 0xFFFFFFFF, 0xFFFFD9E2, 0xFF3A071D, 0xFFFFD9E2, 0xFF2B151C, 0xFFFFDDB0, 0xFF281800,
            0xFFFFF8F8, 0xFFFFF0F2, 0xFFFBEAEC, 0xFFF5E4E6, 0xFFEFDEE1, 0xFF22191B, 0xFF524345, 0xFF847375, 0xFFD5C2C5),
    ),
    TEAL(
        longArrayOf(0xFF82D5CB, 0xFF003733, 0xFF00504A, 0xFF9EF2E7, 0xFF324B48, 0xFFCCE8E3, 0xFF344863, 0xFFD1E4FF,
            0xFF0E1514, 0xFF161D1C, 0xFF1A2120, 0xFF252B2A, 0xFF2F3635, 0xFFDDE4E2, 0xFFBEC9C6, 0xFF889391, 0xFF3F4947),
        longArrayOf(0xFF006A63, 0xFFFFFFFF, 0xFF9EF2E7, 0xFF00201D, 0xFFCCE8E3, 0xFF051F1C, 0xFFD1E4FF, 0xFF061D36,
            0xFFF4FBF9, 0xFFEEF5F3, 0xFFE9EFED, 0xFFE3EAE8, 0xFFDDE4E2, 0xFF161D1C, 0xFF3F4947, 0xFF6F7977, 0xFFBEC9C6),
    ),
    CYAN(
        longArrayOf(0xFF82D3E0, 0xFF00363D, 0xFF004F58, 0xFF9EEFFD, 0xFF334B4F, 0xFFCDE7EC, 0xFF3A4664, 0xFFDBE1FF,
            0xFF0E1415, 0xFF161D1E, 0xFF1A2122, 0xFF252B2C, 0xFF2F3637, 0xFFDEE3E5, 0xFFBFC8CA, 0xFF899294, 0xFF3F484A),
        longArrayOf(0xFF006874, 0xFFFFFFFF, 0xFF9EEFFD, 0xFF001F24, 0xFFCDE7EC, 0xFF051F23, 0xFFDBE1FF, 0xFF0E1B37,
            0xFFF5FAFC, 0xFFEFF5F6, 0xFFE9EFF0, 0xFFE3E9EA, 0xFFDEE3E5, 0xFF171D1E, 0xFF3F484A, 0xFF6F797A, 0xFFBFC8CA),
    ),
    INDIGO(
        longArrayOf(0xFFBEC2FF, 0xFF252A62, 0xFF3F4483, 0xFFE0E0FF, 0xFF444559, 0xFFE1E0F9, 0xFF5D3C5D, 0xFFFFD6FA,
            0xFF121318, 0xFF1B1B21, 0xFF1F1F25, 0xFF292A2F, 0xFF34343A, 0xFFE4E1EC, 0xFFC6C5D0, 0xFF90909A, 0xFF46464F),
        longArrayOf(0xFF565A9A, 0xFFFFFFFF, 0xFFE0E0FF, 0xFF121651, 0xFFE2E0F9, 0xFF191A2C, 0xFFFFD6FA, 0xFF2D112D,
            0xFFFBF8FF, 0xFFF5F2FA, 0xFFEFEDF4, 0xFFEAE7EF, 0xFFE4E1E9, 0xFF1B1B21, 0xFF46464F, 0xFF767680, 0xFFC6C5D0),
    ),
    RED(
        longArrayOf(0xFFFFB4AB, 0xFF690005, 0xFF93000A, 0xFFFFDAD6, 0xFF5D3F3B, 0xFFFFDAD5, 0xFF5A4300, 0xFFFFDF9F,
            0xFF1A1111, 0xFF231919, 0xFF271D1D, 0xFF322827, 0xFF3D3231, 0xFFF1DEDC, 0xFFD8C2BF, 0xFFA08C8A, 0xFF534341),
        longArrayOf(0xFF904A42, 0xFFFFFFFF, 0xFFFFDAD5, 0xFF3B0907, 0xFFFFDAD5, 0xFF2C1512, 0xFFFBDFA6, 0xFF251A00,
            0xFFFFF8F7, 0xFFFFF0EE, 0xFFFCEAE7, 0xFFF6E4E2, 0xFFF1DEDC, 0xFF231919, 0xFF534341, 0xFF857371, 0xFFD8C2BF),
    ),
    OLIVE(
        longArrayOf(0xFFC3D27C, 0xFF2E3500, 0xFF434B00, 0xFFDFEE95, 0xFF46482E, 0xFFE3E4C5, 0xFF1F4E44, 0xFFBDEDDC,
            0xFF12140D, 0xFF1A1C15, 0xFF1E2018, 0xFF292B22, 0xFF33352A, 0xFFE3E3D7, 0xFFC7C8B4, 0xFF919280, 0xFF46483A),
        longArrayOf(0xFF5A631A, 0xFFFFFFFF, 0xFFDFEE95, 0xFF1A1E00, 0xFFE3E4C5, 0xFF1B1D0A, 0xFFBDEDDC, 0xFF00201A,
            0xFFFBFAEE, 0xFFF5F4E8, 0xFFEFEEE2, 0xFFE9E9DD, 0xFFE3E3D7, 0xFF1B1C15, 0xFF46483A, 0xFF77786A, 0xFFC7C8B4),
    ),
    /** Composer styles: Trace periwinkle on warm neutral greys (paper-like in light mode). */
    WARM(
        longArrayOf(0xFF9DB8FF, 0xFF0B1230, 0xFF2E3A5C, 0xFFDCE4FF, 0xFF3A3935, 0xFFECEAE2, 0xFF4A3A2E, 0xFFF5E0CC,
            0xFF1F1E1D, 0xFF252422, 0xFF2A2927, 0xFF34332F, 0xFF3D3C38, 0xFFF5F4EE, 0xFFA8A59C, 0xFF7A776F, 0xFF3D3B37),
        longArrayOf(0xFF3A5FD9, 0xFFFFFFFF, 0xFFDCE4FF, 0xFF0B1E5C, 0xFFE9E6DC, 0xFF2A2925, 0xFFF2E2D2, 0xFF3A2A1C,
            0xFFFAF9F5, 0xFFF4F2EC, 0xFFEFEDE6, 0xFFE9E6DE, 0xFFE3E0D7, 0xFF1F1E1D, 0xFF6B6860, 0xFF8C887E, 0xFFD9D5CB),
    ),
    MONO(
        longArrayOf(0xFFE5E2E1, 0xFF313030, 0xFF474646, 0xFFE5E2E1, 0xFF3D3C3C, 0xFFE5E2E1, 0xFF93000A, 0xFFFFDAD4,
            0xFF141313, 0xFF1C1B1B, 0xFF201F1F, 0xFF2B2A2A, 0xFF363434, 0xFFE5E2E1, 0xFFC8C6C5, 0xFF929090, 0xFF474646),
        longArrayOf(0xFF1C1B1B, 0xFFFFFFFF, 0xFFE5E2E1, 0xFF1C1B1B, 0xFFE5E2E1, 0xFF1C1B1B, 0xFFFFDAD4, 0xFF410000,
            0xFFFDF8F8, 0xFFF7F3F2, 0xFFF1EDEC, 0xFFEBE7E6, 0xFFE5E2E1, 0xFF1C1B1B, 0xFF474646, 0xFF787676, 0xFFC8C6C5),
    );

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

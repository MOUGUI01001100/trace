package com.lahcen.trace

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/** The design language a style belongs to. Each family has its own bars, tabs, lists and controls. */
enum class Family(val label: String) {
    IOS("iOS 26"),
    GOOGLE("Google"),
    HARMONY("HarmonyOS"),
    TERMINAL("Surprise"),
    EDITORIAL("Surprise"),
    RADAR("Surprise"),
    SCRAPBOOK("Surprise"),
}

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

private fun dark(bg: Long, card: Long, accent: Long, onAccent: Long = 0xFF0A0B0E, line: Long = 0x1AFFFFFF,
                 ink: Long = 0xFFF2F4F8, muted: Long = 0xFF8E95A6, glass: Long? = null) = StyleColors(
    Color(bg), Color(card), Color(line), Color(ink), Color(muted), Color(accent), Color(onAccent),
    glass?.let { Color(it) } ?: Color(bg).copy(alpha = 0.86f),
)

private fun light(bg: Long, card: Long, accent: Long, onAccent: Long = 0xFFFFFFFF) = StyleColors(
    Color(bg), Color(card), Color(0x16000000), Color(0xFF101217), Color(0xFF5D6575), Color(accent), Color(onAccent),
    Color(bg).copy(alpha = 0.9f),
)

/**
 * The app styles. Picking one in Settings changes the whole app: the home screen layout,
 * the bars, tabs, lists, buttons, fonts, shapes and colours of every screen.
 */
enum class AppStyle(
    val number: Int,
    val label: String,
    val family: Family,
    private val darkColors: StyleColors,
    private val lightColors: StyleColors?,
    /** Soft colour glows behind iOS-style glass. */
    val glows: List<Color> = emptyList(),
    /** Pixel / Material You / Clean styles: their own Material 3 colour scheme. */
    val seed: Seed? = null,
    /** Group heading in Settings. */
    private val groupLabel: String? = null,
) {
    CL_BIG(1, "One big button", Family.GOOGLE, Seed.GREEN.styleColors(true), Seed.GREEN.styleColors(false), seed = Seed.GREEN, groupLabel = "Material 3"),
    CL_NAV(2, "Nav bar + FAB", Family.GOOGLE, Seed.TEAL.styleColors(true), Seed.TEAL.styleColors(false), seed = Seed.TEAL, groupLabel = "Material 3"),
    PX_SETTINGS(3, "Simple list", Family.GOOGLE, Seed.PURPLE.styleColors(true), Seed.PURPLE.styleColors(false), seed = Seed.PURPLE, groupLabel = "Material 3"),
    PL_HERO(5, "Hero + quick row", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Material 3"),
    PL_SEARCH(6, "Search bar first", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Material 3"),
    PL_SPLIT(7, "Split button", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Material 3"),
    PL_TOOLBAR(8, "Floating toolbar", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Material 3"),
    PL_TILES(9, "Expressive tiles", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Material 3"),
    PL_LIST(10, "List + big FAB", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Material 3"),
    G_WALL(11, "Photo wall", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass"),
    G_FEATURED(12, "Featured", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass"),
    G_CAMERA(13, "Camera first", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass"),
    G_TODAY(14, "Today", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass"),
    G_SEARCH(15, "Search first", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass"),
    G_SAVED(16, "Collections", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass"),
    C_LIBRARY(17, "Library", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass clean"),
    C_VISUAL(18, "Visual search", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass clean"),
    C_TODAY(19, "Today card", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass clean"),
    C_LIST(20, "Searches", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass clean"),
    C_JOURNAL(21, "Journal", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass clean"),
    C_TAB(22, "Search tab", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass clean"),
    CO_GREET(23, "Greeting", Family.GOOGLE, Seed.WARM.styleColors(true), Seed.WARM.styleColors(false), seed = Seed.WARM, groupLabel = "Composer"),
    CO_RECENTS(24, "Recents", Family.GOOGLE, Seed.WARM.styleColors(true), Seed.WARM.styleColors(false), seed = Seed.WARM, groupLabel = "Composer"),
    IOS_TABS(4, "Glass", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "Glass");

    /** Uses the Pixel (Material 3 Expressive) components and a full Material colour scheme. */
    val pixel: Boolean get() = seed != null

    /** Heading this style is listed under in Settings. */
    val group: String get() = groupLabel ?: family.label

    /** Surprise styles were designed for dark mode only. */
    val alwaysDark: Boolean get() = lightColors == null

    fun colors(dark: Boolean): StyleColors = if (dark || lightColors == null) darkColors else lightColors

    /** Corner radius of cards and panels, in dp. */
    val cardRadius: Int
        get() = when (family) {
            Family.IOS, Family.GOOGLE -> 28
            Family.HARMONY -> 24
            Family.RADAR -> 18
            Family.SCRAPBOOK -> 16
            Family.TERMINAL, Family.EDITORIAL -> 0
        }

    /** Corner radius of buttons, in dp (999 = pill). */
    val buttonRadius: Int
        get() = when (family) {
            Family.IOS, Family.GOOGLE, Family.HARMONY -> 999
            Family.RADAR, Family.SCRAPBOOK -> 16
            Family.TERMINAL, Family.EDITORIAL -> 0
        }

    val glass: Boolean get() = family == Family.IOS

    val headFont: FontFamily
        get() = if (family == Family.IOS) Fonts.inter else if (seed == Seed.WARM) FontFamily.Serif else FontFamily.Default

    val bodyFont: FontFamily
        get() = if (family == Family.IOS) Fonts.inter else FontFamily.Default

    val labelFont: FontFamily get() = bodyFont

    companion object {
        fun byName(name: String?): AppStyle? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** Fonts bundled with the app (all SIL Open Font License; see docs/licenses). */
object Fonts {
    val inter = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )
}

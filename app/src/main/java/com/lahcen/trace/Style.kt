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
 * The 16 app styles. Picking one in Settings changes the whole app: the home screen layout,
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
    GLASS_HUB(1, "Glass hub", Family.IOS,
        dark(0xFF05060A, 0x14FFFFFF, 0xFF9DB8FF, glass = 0xB305060A), light(0xFFF2F3F7, 0xCCFFFFFF, 0xFF3A5FD9),
        listOf(Color(0xFF3B5BDB), Color(0xFF0CA678))),
    SPOTLIGHT(2, "Spotlight", Family.IOS,
        dark(0xFF000000, 0x14FFFFFF, 0xFFC9B8FF, glass = 0xB3000000), light(0xFFF5F3FA, 0xCCFFFFFF, 0xFF6D4FD8),
        listOf(Color(0xFF5F3DC4))),
    PHOTO_SHEET(3, "Photo sheet", Family.IOS,
        dark(0xFF0B0D12, 0x1FFFFFFF, 0xFF9DB8FF, glass = 0x8C1E2028), light(0xFFF2F3F7, 0xD9FFFFFF, 0xFF3A5FD9)),
    WIDGETS(4, "Widget stack", Family.IOS,
        dark(0xFF07080C, 0x12FFFFFF, 0xFFFFB27A, glass = 0xB307080C), light(0xFFF6F2EE, 0xCCFFFFFF, 0xFFD9631E),
        listOf(Color(0xFFE8590C), Color(0xFF1971C2))),

    LENS(5, "Lens first", Family.GOOGLE,
        dark(0xFF0E0F12, 0xFF1F2024, 0xFF8AB4F8, onAccent = 0xFF062E6F, ink = 0xFFE3E3E8, muted = 0xFFA8AAB2),
        light(0xFFF8F9FC, 0xFFEDEEF3, 0xFF1A73E8)),
    MATERIAL_YOU(6, "Material You", Family.GOOGLE,
        dark(0xFF141218, 0xFF2B2930, 0xFFD0BCFF, onAccent = 0xFF381E72, ink = 0xFFE6E0E9, muted = 0xFFCAC4D0),
        light(0xFFFEF7FF, 0xFFF3EDF7, 0xFF6750A4)),
    EXPRESSIVE(7, "Expressive", Family.GOOGLE,
        dark(0xFF111214, 0xFF2A2B30, 0xFFA8C7FA, onAccent = 0xFF062E6F, ink = 0xFFE3E3E8, muted = 0xFFA9ABB3),
        light(0xFFF9F9FC, 0xFFECEDF2, 0xFF0B57D0)),
    BOTTOM_NAV(8, "Bottom nav", Family.GOOGLE,
        dark(0xFF131314, 0xFF1E1F20, 0xFF8AB4F8, onAccent = 0xFF062E6F, ink = 0xFFE3E3E3, muted = 0xFFA6A9A8),
        light(0xFFFFFFFF, 0xFFF0F4F9, 0xFF0B57D0)),

    SERVICE_CARDS(9, "Service cards", Family.HARMONY,
        dark(0xFF000000, 0xFF1A1A1A, 0xFF317AF7, onAccent = 0xFFFFFFFF, ink = 0xFFE5E5E5, muted = 0xFF9A9A9A),
        light(0xFFF1F3F5, 0xFFFFFFFF, 0xFF0A59F7)),
    ORB(10, "Capture orb", Family.HARMONY,
        dark(0xFF0A0A0B, 0xFF1F1F21, 0xFF317AF7, onAccent = 0xFFFFFFFF, ink = 0xFFE5E5E5, muted = 0xFF9A9A9A),
        light(0xFFF1F3F5, 0xFFFFFFFF, 0xFF0A59F7)),
    SPLIT(11, "Split sheet", Family.HARMONY,
        dark(0xFF000000, 0xFF1A1A1A, 0xFF317AF7, onAccent = 0xFFFFFFFF, ink = 0xFFE5E5E5, muted = 0xFF9A9A9A),
        light(0xFFF1F3F5, 0xFFFFFFFF, 0xFF0A59F7)),
    ATOMIC(12, "Atomic grid", Family.HARMONY,
        dark(0xFF000000, 0xFF1A1A1A, 0xFF317AF7, onAccent = 0xFFFFFFFF, ink = 0xFFE5E5E5, muted = 0xFF9A9A9A),
        light(0xFFF1F3F5, 0xFFFFFFFF, 0xFF0A59F7)),

    TERMINAL(13, "Terminal", Family.TERMINAL,
        dark(0xFF070806, 0xFF0D0F0B, 0xFFB8FF5C, onAccent = 0xFF070806, line = 0xFF2B2F25, ink = 0xFFD6E8C4, muted = 0xFF7D8C6D), null),
    EDITORIAL(14, "Editorial", Family.EDITORIAL,
        dark(0xFF12110F, 0xFF1C1A17, 0xFFE8A65A, onAccent = 0xFF12110F, line = 0xFF2E2A26, ink = 0xFFEDE6DA, muted = 0xFFA39B8F), null),
    RADAR(15, "Radar", Family.RADAR,
        dark(0xFF03070A, 0xFF06121A, 0xFF4FD1C5, onAccent = 0xFF03070A, line = 0xFF14373E, ink = 0xFFDDF7F2, muted = 0xFF84ABA5), null),
    SCRAPBOOK(16, "Scrapbook", Family.SCRAPBOOK,
        dark(0xFF1A1512, 0xFF27201B, 0xFFF4C77A, onAccent = 0xFF1A1512, line = 0xFF5A4B3E, ink = 0xFFEFE7DA, muted = 0xFFB0A193), null),

    PX_CAMERA(17, "Camera first", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Pixel"),
    PX_PHOTOS(18, "Photos", Family.GOOGLE, Seed.GREEN.styleColors(true), Seed.GREEN.styleColors(false), seed = Seed.GREEN, groupLabel = "Pixel"),
    PX_SETTINGS(19, "Settings style", Family.GOOGLE, Seed.PURPLE.styleColors(true), Seed.PURPLE.styleColors(false), seed = Seed.PURPLE, groupLabel = "Pixel"),
    PX_CIRCLE(20, "Circle to Search", Family.GOOGLE, Seed.INDIGO.styleColors(true), Seed.INDIGO.styleColors(false), seed = Seed.INDIGO, groupLabel = "Pixel"),
    PX_EXPRESSIVE(21, "Expressive", Family.GOOGLE, Seed.RED.styleColors(true), Seed.RED.styleColors(false), seed = Seed.RED, groupLabel = "Pixel"),
    PX_GLANCE(22, "At a glance", Family.GOOGLE, Seed.CYAN.styleColors(true), Seed.CYAN.styleColors(false), seed = Seed.CYAN, groupLabel = "Pixel"),
    MY_DISCOVER(23, "Discover feed", Family.GOOGLE, Seed.AMBER.styleColors(true), Seed.AMBER.styleColors(false), seed = Seed.AMBER, groupLabel = "Material You"),
    MY_FAB(24, "FAB menu", Family.GOOGLE, Seed.INDIGO.styleColors(true), Seed.INDIGO.styleColors(false), seed = Seed.INDIGO, groupLabel = "Material You"),
    MY_TABS(25, "Tabs & list", Family.GOOGLE, Seed.ROSE.styleColors(true), Seed.ROSE.styleColors(false), seed = Seed.ROSE, groupLabel = "Material You"),
    MY_CAROUSEL(26, "Carousel", Family.GOOGLE, Seed.CYAN.styleColors(true), Seed.CYAN.styleColors(false), seed = Seed.CYAN, groupLabel = "Material You"),
    MY_WEEK(27, "Your week", Family.GOOGLE, Seed.OLIVE.styleColors(true), Seed.OLIVE.styleColors(false), seed = Seed.OLIVE, groupLabel = "Material You"),
    MY_SCANNER(28, "Minimal scanner", Family.GOOGLE, Seed.MONO.styleColors(true), Seed.MONO.styleColors(false), seed = Seed.MONO, groupLabel = "Material You"),
    CL_BIG(29, "One big button", Family.GOOGLE, Seed.GREEN.styleColors(true), Seed.GREEN.styleColors(false), seed = Seed.GREEN, groupLabel = "Clean"),
    CL_SOURCE(30, "Pick a source", Family.GOOGLE, Seed.INDIGO.styleColors(true), Seed.INDIGO.styleColors(false), seed = Seed.INDIGO, groupLabel = "Clean"),
    CL_SEARCHBAR(31, "Search bar", Family.GOOGLE, Seed.PEACH.styleColors(true), Seed.PEACH.styleColors(false), seed = Seed.PEACH, groupLabel = "Clean"),
    CL_NAV(32, "Nav bar + FAB", Family.GOOGLE, Seed.TEAL.styleColors(true), Seed.TEAL.styleColors(false), seed = Seed.TEAL, groupLabel = "Clean"),
    CL_GRID(33, "Photo grid", Family.GOOGLE, Seed.ROSE.styleColors(true), Seed.ROSE.styleColors(false), seed = Seed.ROSE, groupLabel = "Clean"),
    CL_SELECT(34, "Select & search", Family.GOOGLE, Seed.BLUE.styleColors(true), Seed.BLUE.styleColors(false), seed = Seed.BLUE, groupLabel = "Clean"),
    IOS_TABS(35, "Floating tab bar", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "iOS 26"),
    IOS_LIBRARY(36, "Library", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "iOS 26"),
    IOS_CIRCLE(37, "Circle & search", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "iOS 26"),
    IOS_SHEET(38, "Glass sheet", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "iOS 26"),
    IOS_TODAY(39, "Today", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "iOS 26"),
    IOS_GRID(40, "Results grid", Family.IOS,
        dark(0xFF000000, 0x1FFFFFFF, 0xFF0A84FF, onAccent = 0xFFFFFFFF, ink = 0xFFFFFFFF, muted = 0x99EBEBF5, glass = 0xB3000000),
        light(0xFFF2F2F7, 0xD9FFFFFF, 0xFF007AFF), groupLabel = "iOS 26");

    /** Uses the Pixel (Material 3 Expressive) components and a full Material colour scheme. */
    val pixel: Boolean get() = this == MATERIAL_YOU || seed != null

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
        get() = when (family) {
            Family.IOS -> Fonts.inter
            Family.GOOGLE -> FontFamily.Default
            Family.HARMONY, Family.RADAR -> Fonts.fira
            Family.TERMINAL -> Fonts.anon
            Family.EDITORIAL -> Fonts.crimson
            Family.SCRAPBOOK -> Fonts.comic
        }

    val bodyFont: FontFamily
        get() = when (family) {
            Family.IOS, Family.EDITORIAL, Family.SCRAPBOOK -> Fonts.inter
            Family.GOOGLE -> FontFamily.Default
            Family.HARMONY, Family.RADAR -> Fonts.fira
            Family.TERMINAL -> Fonts.anon
        }

    /** Small technical labels (Terminal and Radar use a mono face). */
    val labelFont: FontFamily
        get() = when (family) {
            Family.TERMINAL, Family.RADAR -> Fonts.anon
            else -> bodyFont
        }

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
    val fira = FontFamily(
        Font(R.font.fira_regular, FontWeight.Normal),
        Font(R.font.fira_medium, FontWeight.Medium),
        Font(R.font.fira_semibold, FontWeight.SemiBold),
        Font(R.font.fira_bold, FontWeight.Bold),
    )
    val anon = FontFamily(
        Font(R.font.anon_regular, FontWeight.Normal),
        Font(R.font.anon_bold, FontWeight.Bold),
    )
    val crimson = FontFamily(
        Font(R.font.crimson_regular, FontWeight.Normal),
        Font(R.font.crimson_semibold, FontWeight.SemiBold),
        Font(R.font.crimson_italic, FontWeight.Normal, FontStyle.Italic),
    )
    val comic = FontFamily(
        Font(R.font.comic_regular, FontWeight.Normal),
        Font(R.font.comic_bold, FontWeight.Bold),
    )
}

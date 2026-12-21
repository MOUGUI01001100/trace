package com.lahcen.trace

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Thin, rounded line icons used everywhere (Claude-app feel). Gear outline adapted from Lucide (ISC licence). */
object LineIcons {
    /** Arrows that point "back" or "forward" flip in right-to-left languages (Arabic). */
    private val mirrored = setOf("back", "chev_l", "chev_r")

    private fun line(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = name in mirrored)
        paths.forEach { d ->
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    /** Thin horizontal ⋯ (three round dots). */
    val MoreH by lazy {
        ImageVector.Builder("more_h", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString("M5.5 12h.01M12 12h.01M18.5 12h.01").toNodes(),
                fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.8f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    /** Filled bookmark, for a page that is saved. */
    val BookmarkFilled by lazy {
        ImageVector.Builder("bookmark_f", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = PathParser().parsePathString("M7 3.5h10v17l-5-3.6-5 3.6z").toNodes(),
                fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
    }
    val Photo by lazy { line("photo", "M7 3h10a4 4 0 0 1 4 4v10a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V7a4 4 0 0 1 4-4z", "M8.5 6.9a1.6 1.6 0 1 0 0 3.2a1.6 1.6 0 1 0 0-3.2z", "M21 15l-4.5-4.5L6 21") }
    val Camera by lazy { line("camera", "M14.5 4h-5L7.5 6.5H5A2 2 0 0 0 3 8.5v9A2 2 0 0 0 5 19.5h14a2 2 0 0 0 2-2v-9a2 2 0 0 0-2-2h-2.5z", "M12 9.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z") }
    val Screenshot by lazy { line("screenshot", "M9 2.5h6a3 3 0 0 1 3 3v13a3 3 0 0 1-3 3H9a3 3 0 0 1-3-3v-13a3 3 0 0 1 3-3z", "M10.5 5.5h3") }
    val Link by lazy { line("link", "M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7", "M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7") }
    val Video by lazy { line("video", "M5 6h8a2.5 2.5 0 0 1 2.5 2.5v7A2.5 2.5 0 0 1 13 18H5a2.5 2.5 0 0 1-2.5-2.5v-7A2.5 2.5 0 0 1 5 6z", "M15.5 10.5l6-3.5v10l-6-3.5") }
    val Several by lazy {
        line("several",
            "M4.8 3h3.9a1.8 1.8 0 0 1 1.8 1.8v3.9a1.8 1.8 0 0 1-1.8 1.8H4.8A1.8 1.8 0 0 1 3 8.7V4.8A1.8 1.8 0 0 1 4.8 3z",
            "M15.3 3h3.9a1.8 1.8 0 0 1 1.8 1.8v3.9a1.8 1.8 0 0 1-1.8 1.8h-3.9a1.8 1.8 0 0 1-1.8-1.8V4.8A1.8 1.8 0 0 1 15.3 3z",
            "M4.8 13.5h3.9a1.8 1.8 0 0 1 1.8 1.8v3.9a1.8 1.8 0 0 1-1.8 1.8H4.8A1.8 1.8 0 0 1 3 19.2v-3.9a1.8 1.8 0 0 1 1.8-1.8z",
            "M15.3 13.5h3.9a1.8 1.8 0 0 1 1.8 1.8v3.9a1.8 1.8 0 0 1-1.8 1.8h-3.9a1.8 1.8 0 0 1-1.8-1.8v-3.9a1.8 1.8 0 0 1 1.8-1.8z")
    }
    val Lens by lazy { line("lens", "M3 8V6a3 3 0 0 1 3-3h2", "M16 3h2a3 3 0 0 1 3 3v2", "M21 16v2a3 3 0 0 1-3 3h-2", "M8 21H6a3 3 0 0 1-3-3v-2", "M12 8.8a3.2 3.2 0 1 0 0 6.4a3.2 3.2 0 1 0 0-6.4z") }
    val History by lazy { line("history", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M12 7v5l3.5 2") }
    val Bookmark by lazy { line("bookmark", "M6 3.5h12v17l-6-4-6 4z") }

    // UI glyphs
    val Menu by lazy { line("menu", "M4 8.5h16", "M4 15.5h10") }
    val Plus by lazy { line("plus", "M12 5v14", "M5 12h14") }
    val Close by lazy { line("close", "M6.5 6.5l11 11", "M17.5 6.5l-11 11") }
    val Search by lazy { line("search", "M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13z", "M15.5 15.5L20 20") }
    val Back by lazy { line("back", "M19 12H5", "M11 6l-6 6 6 6") }
    val ChevronRight by lazy { line("chev_r", "M9.5 6l6 6-6 6") }
    val ChevronLeft by lazy { line("chev_l", "M14.5 6l-6 6 6 6") }
    val ChevronUp by lazy { line("chev_u", "M6 14.5l6-6 6 6") }
    val ChevronDown by lazy { line("chev_d", "M6 9.5l6 6 6-6") }
    /** Rename: a pencil. */
    val Edit by lazy { line("edit", "M4 20h4L18.5 9.5a2.1 2.1 0 0 0-4-4L4 16z", "M13.5 6.5l4 4") }
    /** No ads: a small "AD" tag with a slash through it. */
    val NoAds by lazy { line("noads", "M6.5 6.5h11a3 3 0 0 1 3 3v5a3 3 0 0 1-3 3h-11a3 3 0 0 1-3-3v-5a3 3 0 0 1 3-3z", "M7.6 14.6l1.6-5.2 1.6 5.2", "M8.1 13.1h2.2", "M13.3 9.4v5.2h1.3a2.6 2.6 0 0 0 0-5.2z", "M4 4l16 16") }
    val Play by lazy { line("play", "M8 5.5v13l10.5-6.5z") }
    val Check by lazy { line("check", "M5 12.5l4.5 4.5L19 7.5") }
    val Trash by lazy { line("trash", "M4 7h16", "M9.5 7V4.5h5V7", "M6.5 7l1 13h9l1-13", "M10 11v5.5", "M14 11v5.5") }
    val Share by lazy { line("share", "M12 3v12", "M7.5 7.5L12 3l4.5 4.5", "M5 13v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5") }
    val Refresh by lazy { line("refresh", "M20 12a8 8 0 1 1-2.3-5.6", "M20 4v4.5h-4.5") }
    /** Incognito: a little ghost, as in Claude's top bar. */
    val Incognito by lazy { line("incognito", "M5.5 20V11a6.5 6.5 0 0 1 13 0v9l-2.2-1.6-2.1 1.6-2.2-1.6-2.2 1.6-2.1-1.6z", "M9.6 10.5v1.2", "M14.4 10.5v1.2") }
    val Palette by lazy { line("palette", "M12 3a9 9 0 0 0 0 18c1 0 1.6-.7 1.6-1.5 0-.4-.2-.8-.4-1.1-.3-.3-.4-.7-.4-1.1 0-.9.7-1.6 1.6-1.6H16a5 5 0 0 0 5-5C21 6.6 17 3 12 3z", "M7.5 11.5h.01", "M9.5 7.5h.01", "M14.5 7.5h.01") }
    val Shield by lazy { line("shield", "M12 3l7 3v5.5c0 4.3-3 7.7-7 9.5-4-1.8-7-5.2-7-9.5V6z", "M9.5 12.5h5v3.5h-5z", "M10.5 12.5V11a1.5 1.5 0 0 1 3 0v1.5") }
    val Phone by lazy { line("phone", "M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2z", "M11 18.5h2") }
    val Info by lazy { line("info", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z", "M12 11v5", "M12 7.8h.01") }
    val Lock by lazy { line("lock", "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z", "M8 11V7.5a4 4 0 0 1 8 0V11") }
    val More by lazy { line("more", "M12 4.2a1 1 0 1 0 0 2a1 1 0 1 0 0-2z", "M12 11a1 1 0 1 0 0 2a1 1 0 1 0 0-2z", "M12 17.8a1 1 0 1 0 0 2a1 1 0 1 0 0-2z") }
    val Settings by lazy {
        line("settings",
            "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
            "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z")
    }
    val Text by lazy { line("text", "M5 6.5V4.5h14v2", "M12 4.5v15", "M9.5 19.5h5") }
    val Crop by lazy { line("crop", "M6 2.5V16a2 2 0 0 0 2 2h13.5", "M18 21.5V8a2 2 0 0 0-2-2H2.5") }
    val Translate by lazy { line("translate", "M4 5.5h9", "M8.5 3v2.5", "M6.5 5.5c.5 3.5 3 6.5 6 7.5", "M10.5 5.5c-.8 3.6-3.4 6.6-6.5 7.6", "M13 21l4-9 4 9", "M14.6 17.6h4.8") }
}

package com.lahcen.trace

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Thin, rounded line icons (iOS SF Symbols feel) for the Glass styles' menus and lists. */
object LineIcons {
    private fun line(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach { d ->
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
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
}

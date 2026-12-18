package com.lahcen.trace

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The app's own icon set (Material-style, 24dp), so we don't ship the huge extended icon library. */
object TraceIcons {
    private fun icon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { addPath(PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black)) }
        }.build()

    // Every app icon is the thin line set now (Claude-app feel).
    val Gallery get() = LineIcons.Photo
    val Camera get() = LineIcons.Camera
    val Video get() = LineIcons.Video
    val Batch get() = LineIcons.Several
    val History get() = LineIcons.History
    val Bookmark get() = LineIcons.Bookmark
    val Crop get() = LineIcons.Crop
    val Text get() = LineIcons.Text
    val Lens get() = LineIcons.Lens
    val Link get() = LineIcons.Link
    val Translate get() = LineIcons.Translate
    val Screenshot get() = LineIcons.Screenshot
}

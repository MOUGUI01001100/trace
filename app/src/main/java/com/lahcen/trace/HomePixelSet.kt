package com.lahcen.trace

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Pixel · Material 3 Expressive — styles 17–22 (P1–P6).

/** P3 · Settings style: everything is a clear row in a segmented list. */
@Composable
fun HomePxSettings(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    PxHome(s, act) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PxTop("Trace", act, subtitle = null, saved = false, size = 40)
            Text("Find where any image comes from", color = cs.onSurfaceVariant, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                    .clickable(onClickLabel = "Paste an image link") { haptics.tap(); ui.askLink() }.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(14.dp))
                Text("Paste an image link", color = cs.onSurfaceVariant, fontSize = 16.sp)
            }
            HomeNotices(s, act)
            PxSection("Start a search")
            SegmentGroup {
                SegmentRow(TraceIcons.Camera, "Camera", "Point at anything", 0, 5, act.camera)
                SegmentRow(TraceIcons.Gallery, "Gallery", "Pick a photo, then circle it", 1, 5, act.gallery)
                SegmentRow(TraceIcons.Screenshot, "Screenshot", "Your latest one, ready to crop", 2, 5, act.screenshot,
                    iconColor = cs.onTertiaryContainer, iconBg = cs.tertiaryContainer)
                SegmentRow(TraceIcons.Video, "Video frame", "Scrub to a moment", 3, 5, act.video,
                    iconColor = cs.onSecondaryContainer, iconBg = cs.secondaryContainer)
                SegmentRow(TraceIcons.Batch, "Several photos", "Up to 10 at once", 4, 5, act.batch,
                    iconColor = cs.onSecondaryContainer, iconBg = cs.secondaryContainer)
            }
            PxSection("Your finds")
            SegmentGroup {
                val today = todayCount()
                SegmentRow(TraceIcons.History, "History",
                    if (today > 0) "$today searches today" else "${Store.history.size} searches", 0, 2, act.history)
                SegmentRow(TraceIcons.Bookmark, "Saved",
                    "${Store.favorites.size} saved · ${Store.favorites.map { it.collection }.distinct().size} collections", 1, 2, act.favorites,
                    iconColor = cs.onTertiaryContainer, iconBg = cs.tertiaryContainer)
            }
        }
    }
}

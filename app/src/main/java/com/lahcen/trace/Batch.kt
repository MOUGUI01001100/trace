package com.lahcen.trace

import android.graphics.RectF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Several photos picked at once. They all wait on the circle screen in a strip; each can be cropped
 * or circled (the circled part is kept per photo), and the results screen has the same strip to switch.
 */
/** Lets Batch free cached result pages without seeing the private cache. Set by Results.kt. */
object ResultsCacheHook { var drop: (Query) -> Unit = {} }

object Batch {
    val photos = mutableStateListOf<Query.Photo>()
    var index by mutableIntStateOf(0)
    /** The circled part of each photo, by position. */
    val marks = mutableStateMapOf<Int, RectF>()
    /** The circled part already searched for a photo (with the circle it came from), so switching back reuses its results. */
    val parts = mutableMapOf<Int, Pair<RectF, Query.Photo>>()
    /** Set by the app: show photo i (and its circled part) on the circle screen. */
    var select: (Int) -> Unit = {}
    var remove: (Int) -> Unit = {}
    var add: () -> Unit = {}
    /** Set by the app: show the results of photo i. */
    var searchAt: (Int) -> Unit = {}

    val active: Boolean get() = photos.size > 1
    fun clear() {
        photos.forEach { ResultsCacheHook.drop(it) }; parts.values.forEach { ResultsCacheHook.drop(it.second) }
        photos.clear(); marks.clear(); parts.clear(); index = 0; SearchSession.engines = null
    }
    fun contains(q: Query?) = q != null && (photos.any { it === q } || parts.values.any { it.second === q })
}

/**
 * The row of picked photos. The current one has a white frame; a small dot marks photos with a circled part.
 * [onRemove] shows an ✕ on the current photo; [onAdd] adds a "+" tile at the end.
 */
@Composable
fun PhotoStrip(
    thumbs: List<ImageBitmap>, index: Int, onPick: (Int) -> Unit,
    modifier: Modifier = Modifier, size: Dp = 56.dp, marked: Set<Int> = emptySet(),
    onRemove: ((Int) -> Unit)? = null, onAdd: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        thumbs.forEachIndexed { i, t ->
            val on = i == index
            Box(
                Modifier.size(size).clip(RoundedCornerShape(14.dp)).alpha(if (on) 1f else 0.7f)
                    .clickable(onClickLabel = "Photo ${i + 1}") { haptics.tick(); onPick(i) },
            ) {
                Image(t, "Photo ${i + 1}", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                if (on) Box(Modifier.matchParentSize().border(3.dp, Color.White, RoundedCornerShape(14.dp)))
                if (i in marked) Box(Modifier.align(Alignment.BottomStart).padding(5.dp).size(8.dp).clip(CircleShape).background(Color.White))
                if (on && onRemove != null) Box(
                    Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f))
                        .clickable(onClickLabel = "Remove photo ${i + 1}") { haptics.tap(); onRemove(i) },
                    contentAlignment = Alignment.Center,
                ) { Icon(LineIcons.Close, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
            }
        }
        if (onAdd != null) Box(
            Modifier.size(size).clip(RoundedCornerShape(14.dp)).border(1.dp, cs.outlineVariant, RoundedCornerShape(14.dp))
                .clickable(onClickLabel = "Add photos") { haptics.tap(); onAdd() },
            contentAlignment = Alignment.Center,
        ) { Icon(LineIcons.Plus, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
    }
}

/** The same strip on the results screen: tap a photo to see its results. */
@Composable
fun BatchStrip(batch: BatchInfo, modifier: Modifier = Modifier) =
    PhotoStrip(batch.thumbs, batch.index, batch.onPick, modifier, size = 44.dp, marked = Batch.marks.keys)

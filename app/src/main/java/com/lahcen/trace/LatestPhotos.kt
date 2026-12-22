package com.lahcen.trace

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Your newest photos and screenshots, read on the phone (only with photo access), for one-tap searches. */
object LatestPhotos {
    class Item(val uri: Uri, val addedSec: Long)

    fun allowed(ctx: Context): Boolean = listOf(android.Manifest.permission.READ_MEDIA_IMAGES, android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        .any { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    suspend fun load(ctx: Context, n: Int = 8): List<Item> = withContext(Dispatchers.IO) {
        if (!allowed(ctx)) return@withContext emptyList()
        val args = android.os.Bundle().apply {
            putStringArray(android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(android.provider.MediaStore.Images.Media.DATE_ADDED))
            putInt(android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION, android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, n)
        }
        runCatching {
            ctx.contentResolver.query(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(android.provider.MediaStore.Images.Media._ID, android.provider.MediaStore.Images.Media.DATE_ADDED), args, null,
            )?.use { c ->
                buildList {
                    while (c.moveToNext()) add(Item(android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0)), c.getLong(1)))
                }
            }
        }.getOrNull().orEmpty()
    }
}

/** True when the strip may show on home: allowed, switched on in Settings, and not in incognito. */
fun showLatestStrip(ctx: Context) = Prefs(ctx).showLatestPhotos && !Store.incognito && LatestPhotos.allowed(ctx)

/**
 * A row of your newest photos. Tap one = search it (straight to results); long-press = open it to circle or crop.
 * Reloaded each time Trace comes back to the front, so a fresh screenshot is first.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoStrip(
    onPick: (Uri) -> Unit, onEdit: (Uri) -> Unit, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(0.dp),
    width: androidx.compose.ui.unit.Dp = 84.dp, height: androidx.compose.ui.unit.Dp = 118.dp,
) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    // Only photos whose picture actually loads: a cloud-only or unreadable photo is left out, never an empty card.
    var items by remember { mutableStateOf<List<Pair<LatestPhotos.Item, ImageBitmap>>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(tick) {
        items = withContext(Dispatchers.IO) {
            LatestPhotos.load(ctx).mapNotNull { it ->
                runCatching { ctx.contentResolver.loadThumbnail(it.uri, android.util.Size(240, 320), null).asImageBitmap() }.getOrNull()?.let { b -> it to b }
            }
        }
    }
    if (items.isEmpty()) return
    val now = System.currentTimeMillis() / 1000
    Row(modifier.horizontalScroll(rememberScrollState()).padding(contentPadding), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { i, (it, t) ->
            Box(
                Modifier.size(width, height).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .combinedClickable(
                        onClickLabel = str(R.string.search), onClick = { haptics.success(); onPick(it.uri) },
                        onLongClickLabel = str(R.string.crop), onLongClick = { haptics.longPress(); onEdit(it.uri) },
                    ),
            ) {
                Image(t, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (i == 0 && now - it.addedSec < 600) Text(
                    str(R.string.just_now_short), color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CircleShape).background(Color(0xC8141414)).padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/**
 * "New" from the results: your latest photos (tap = search right away), Camera and All photos. No ads in here:
 * an ad next to your own photos would look like one of them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSearchSheet(
    onDismiss: () -> Unit, onPhoto: (Uri) -> Unit, onEditPhoto: (Uri) -> Unit, onCamera: (() -> Unit)?, onGallery: () -> Unit,
    onVideo: (() -> Unit)? = null, onLink: (() -> Unit)? = null, onSeveral: (() -> Unit)? = null, onScreenshot: (() -> Unit)? = null,
    title: String? = str(R.string.new_search),
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = cs.surfaceContainer) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            // No title when it would only repeat the button that opened it (home's "Choose a photo").
            if (title != null) SheetHeader(title, onDismiss) else Spacer(Modifier.height(6.dp))
            val strip = remember { showLatestStrip(ctx) }
            if (strip) {
                Text(str(R.string.tap_a_photo_to_search_it), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp))
                PhotoStrip(onPhoto, onEditPhoto, contentPadding = PaddingValues(horizontal = 20.dp))
            }
            // Every way in, two per row: All photos first (the main one), then the others that were behind "+".
            data class Way(val text: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val go: () -> Unit, val main: Boolean = false)
            // All photos is the most used: always on the right of the first row, where the thumb rests.
            val ways = listOfNotNull(
                onCamera?.let { Way(str(R.string.camera), LineIcons.Camera, it) },
                onVideo?.let { Way(str(R.string.video), LineIcons.Video, it) },
                Way(str(R.string.all_photos), LineIcons.Photo, onGallery, main = true),
                onLink?.let { Way(str(R.string.image_link), LineIcons.Link, it) },
                onSeveral?.let { Way(str(R.string.several_photos), LineIcons.Several, it) },
            ).let { w ->
                // Camera and video both present (results' New search): camera + gallery first, then video.
                if (onCamera != null && onVideo != null) listOfNotNull(w[0], w[2], w[1]) + w.drop(3) else w
            }
            ways.chunked(2).forEachIndexed { i, row ->
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = if (i == 0) 18.dp else 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { w -> ClaudeButton(w.text, { haptics.tap(); w.go() }, Modifier.weight(1f), true, w.icon, w.main) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

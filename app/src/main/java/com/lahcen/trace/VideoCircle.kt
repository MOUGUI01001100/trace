package com.lahcen.trace

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import android.graphics.Bitmap
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * A video on the circle screen. Playing: pause button, filmstrip, drag on the video to seek.
 * Paused: ‹ › frame steps, "Clear moments" (the sharpest frames), object dots, and circling,
 * exactly like a photo. Search sends the whole paused frame or just the circled part.
 */
@Composable
fun VideoCircleScreen(uri: Uri, onCancel: () -> Unit, onSearch: (Bitmap) -> Unit, onFrames: ((List<Bitmap>) -> Unit)? = null) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val lock = remember { Mutex() }
    val retriever = remember(uri) { MediaMetadataRetriever() }
    val failed = remember(retriever) { runCatching { retriever.setDataSource(ctx, uri) }.isFailure }
    DisposableEffect(retriever) { onDispose { runCatching { retriever.release() } } }
    val durationMs = remember(retriever) {
        runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() }.getOrNull() ?: 0L
    }
    // One frame's length, for the ‹ › buttons (falls back to 30 fps).
    val stepMs = remember(retriever) {
        val count = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLong() }.getOrNull()
        if (count != null && count > 0 && durationMs > 0) (durationMs / count).coerceIn(10, 200) else 33L
    }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    // The video's shape (after rotation), so the box matches it exactly.
    val videoRatio = remember(retriever) {
        runCatching {
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)!!.toFloat()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)!!.toFloat()
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot % 180 != 0) h / w else w / h
        }.getOrNull()?.takeIf { it > 0f } ?: (9f / 16f)
    }
    // Played on a TextureView (not a VideoView): it is clipped and layered like any other view.
    val texture = remember { android.view.TextureView(ctx) }
    DisposableEffect(uri) {
        val mp = MediaPlayer()
        var surface: android.view.Surface? = null
        fun attach(st: android.graphics.SurfaceTexture) {
            surface?.release()
            surface = android.view.Surface(st).also { runCatching { mp.setSurface(it) } }
        }
        texture.surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, w: Int, h: Int) = attach(st)
            override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                runCatching { mp.setSurface(null) }; surface?.release(); surface = null; return true
            }
            override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
        }
        texture.surfaceTexture?.let { attach(it) }
        runCatching {
            mp.setDataSource(ctx, uri)
            mp.setOnPreparedListener { it.seekTo(0, MediaPlayer.SEEK_CLOSEST); player = it }
            // Some phones hand a TextureView the frames unrotated (sideways video). The player reports the
            // decoded size: if it's the "wrong way round" for the video's rotation, turn the view ourselves.
            // OTA texts.videoRotate: "off" (default), "auto" (only when the size looks sideways), "force".
            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                val mode = Remote.config.text("videoRotate", "off")
                val rot = runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() }.getOrNull() ?: 0
                val sideways = rot % 180 != 0 && ((vw > vh) == (videoRatio > 1f))
                if (mode == "off" || rot == 0 || !(sideways || mode == "force")) return@setOnVideoSizeChangedListener
                texture.post {
                    val w = texture.width.toFloat(); val h = texture.height.toFloat()
                    if (w <= 0f || h <= 0f) return@post
                    texture.setTransform(android.graphics.Matrix().apply {
                        postRotate(rot.toFloat(), w / 2f, h / 2f)
                        postScale(w / h, h / w, w / 2f, h / 2f)
                    })
                }
            }
            mp.setOnCompletionListener { playing = false }
            mp.prepareAsync()
        }
        onDispose { player = null; runCatching { mp.release() }; surface?.release() }
    }
    // Turning the whole video: quarter turns clockwise and a left-right mirror. The playing video turns live,
    // and every frame taken from it (paused frame, filmstrip, search) is turned the same way.
    var turns by remember(uri) { mutableIntStateOf(0) }
    var mirrored by remember(uri) { mutableStateOf(false) }
    val quarter = ((turns % 4) + 4) % 4
    val turnedRatio = if (quarter % 2 == 1) 1f / videoRatio else videoRatio
    val spin by androidx.compose.animation.core.animateFloatAsState(turns * 90f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 400f), label = "spin")
    val mirror by androidx.compose.animation.core.animateFloatAsState(if (mirrored) -1f else 1f, androidx.compose.animation.core.tween(260), label = "mirror")
    var posMs by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableStateOf<Query.Photo?>(null) }
    var found by remember { mutableStateOf<List<Found>>(emptyList()) }
    var highlight by remember { mutableStateOf<RectF?>(null) }
    var strip by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var moments by remember { mutableStateOf<List<Long>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    // Frames kept with "Add frame": searched one by one afterwards, like several photos.
    val kept = remember { androidx.compose.runtime.mutableStateListOf<Bitmap>() }
    // Dragging along the filmstrip: a quick preview of the frame under your finger, updated as you move.
    var scrubbing by remember { mutableStateOf(false) }
    var frameAt by remember { mutableFloatStateOf(-1f) } // the time of the frame now shown as a photo

    suspend fun grab(ms: Long, maxSide: Int = 1600, option: Int = MediaMetadataRetriever.OPTION_CLOSEST): Bitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching { retriever.getScaledFrameAtTime(ms * 1000, option, maxSide, maxSide) }.getOrNull()
        }
    }
    // A second reader just for the filmstrip and clear moments, so the paused frame never waits behind them.
    val bg = remember(uri) { MediaMetadataRetriever().also { r -> runCatching { r.setDataSource(ctx, uri) } } }
    DisposableEffect(bg) { onDispose { runCatching { bg.release() } } }
    val bgLock = remember { Mutex() }
    suspend fun grabBg(ms: Long, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        bgLock.withLock { runCatching { bg.getScaledFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxSide, maxSide) }.getOrNull() }
    }

    // Dragging the filmstrip: the real video seeks to the latest finger position about 20 times a second,
    // so the picture follows smoothly (old requests are skipped, never queued).
    LaunchedEffect(scrubbing) {
        if (!scrubbing) return@LaunchedEffect
        var last = -1f
        while (isActive && scrubbing) {
            val t = posMs
            if (t != last) { last = t; runCatching { player?.seekTo(t.toLong(), MediaPlayer.SEEK_CLOSEST) } }
            delay(50)
        }
    }

    // The paused frame: shown as a photo you can circle, with object dots.
    LaunchedEffect(playing, posMs, failed, scrubbing, quarter, mirrored) {
        if (failed || playing || scrubbing) return@LaunchedEffect
        delay(120)
        val at = posMs
        val bmp = grab(at.toLong())?.let { turnFrame(it, quarter, mirrored) } ?: return@LaunchedEffect
        val p = withContext(Dispatchers.Default) { photoFromBitmap(bmp) }
        frame = p
        frameAt = at
        highlight = null
        found = if (Flags.objectDots) runCatching { detectObjects(p.bitmap) }.getOrDefault(emptyList()).take(5) else emptyList()
    }
    // Filmstrip thumbnails, then the clearest moments (sharpest frames, spread out over the video).
    LaunchedEffect(failed, durationMs) {
        if (failed || durationMs <= 0) return@LaunchedEffect
        val thumbs = (0 until 8).mapNotNull { i -> grabBg(durationMs * (2 * i + 1) / 16, 160)?.asImageBitmap() }
        strip = thumbs
        val samples = (0 until 16).mapNotNull { i ->
            val t = durationMs * (2 * i + 1) / 32
            grabBg(t, 120)?.let { t to sharpness(it) }
        }
        val picked = mutableListOf<Long>()
        samples.sortedByDescending { it.second }.forEach { (t, _) ->
            if (picked.size < 4 && picked.none { kotlin.math.abs(it - t) < durationMs / 8 }) picked.add(t)
        }
        moments = picked.sorted()
    }
    // Keep the time in step while the video plays.
    LaunchedEffect(playing) {
        while (playing && isActive) {
            player?.let { runCatching { posMs = it.currentPosition.toFloat() } }
            delay(100)
        }
    }

    fun seekTo(ms: Float, pause: Boolean = true) {
        val v = ms.coerceIn(0f, durationMs.toFloat())
        posMs = v
        if (!scrubbing) runCatching { player?.seekTo(v.toLong(), MediaPlayer.SEEK_CLOSEST) } // while scrubbing the loop above seeks
        if (pause && playing) { runCatching { player?.pause() }; playing = false }
    }
    fun togglePlay() {
        val p = player ?: return
        haptics.tap()
        if (playing) { runCatching { p.pause() }; playing = false; posMs = p.currentPosition.toFloat() }
        else { highlight = null; runCatching { p.start() }; playing = true }
    }

    Column(Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding()) {
        ScreenBar(str(R.string.circle_what_to_search), onCancel)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            when {
                failed -> Text(str(R.string.couldn_t_open_this_video), color = cs.onSurfaceVariant)
                else -> Box(
                    // One box with the video's exact shape: the playing video, the scrub preview and the paused
                    // frame all fill it, so nothing jumps or peeks out at the sides.
                    Modifier.aspectRatio(turnedRatio, matchHeightConstraintsFirst = turnedRatio < 1f).clip(RoundedCornerShape(22.dp)).background(Color.Black),
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .pointerInput(Unit) {
                                // Playing: drag left/right on the video to move in time; tap to pause.
                                detectHorizontalDragGestures { change, dx ->
                                    change.consume()
                                    if (durationMs > 0) seekTo(posMs + dx / size.width * durationMs * 0.5f, pause = false)
                                }
                            }
                            .pointerInput(Unit) { detectTapGestures { togglePlay() } },
                    ) {
                        // The video keeps its own shape inside the box (sides swapped when it's turned a quarter),
                        // then turns and mirrors around its centre.
                        AndroidView(
                            factory = { texture },
                            modifier = Modifier
                                .layout { m, c ->
                                    val swap = quarter % 2 == 1
                                    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(if (swap) c.maxHeight else c.maxWidth, if (swap) c.maxWidth else c.maxHeight))
                                    layout(c.maxWidth, c.maxHeight) { p.place((c.maxWidth - p.width) / 2, (c.maxHeight - p.height) / 2) }
                                }
                                .graphicsLayer { rotationZ = spin; scaleX = mirror },
                        )
                    }
                    // Paused: the exact frame as a photo, with dots and circling.
                    val f = frame
                    if (!playing && !scrubbing && f != null && frameAt == posMs) Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                        PhotoWithDots(f, found, highlight, onClearHighlight = { highlight = null }, maxHeight = 2000.dp) { box -> haptics.success(); highlight = box }
                    }
                    if (quarter != 0 || mirrored) Text(
                        listOfNotNull(if (quarter != 0) "${quarter * 90}°" else null, if (mirrored) str(R.string.video_mirrored) else null).joinToString(" · "),
                        color = Color.White, fontSize = TextSize.Footnote,
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                    Text(
                        when { playing -> str(R.string.drag_on_the_video_to_seek); highlight != null -> str(R.string.circled_part_tap_the_photo_to); found.isNotEmpty() -> str(R.string.paused_tap_a_dot_or_circle); else -> str(R.string.paused_circle_anything) },
                        color = Color.White, fontSize = TextSize.Footnote,
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        if (!failed) Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
            // Turn the whole video: rotate a quarter turn, mirror, and undo both.
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoTool(IconRotate, str(R.string.rotate), quarter != 0) { haptics.tick(); turns++; highlight = null }
                VideoTool(IconFlipH, str(R.string.flip), mirrored) { haptics.tick(); mirrored = !mirrored; highlight = null }
                if (quarter != 0 || mirrored) VideoTool(IconUndo, str(R.string.reset), false) {
                    haptics.tap(); turns = 0; mirrored = false; highlight = null
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoundIcon(LineIcons.ChevronLeft, str(R.string.back_one_frame)) { haptics.tick(); seekTo(posMs - stepMs) }
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(cs.surfaceContainerHighest).clickable(onClickLabel = if (playing) str(R.string.pause) else str(R.string.play)) { togglePlay() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (playing) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.width(4.dp).height(18.dp).clip(CircleShape).background(cs.onSurface))
                        Box(Modifier.width(4.dp).height(18.dp).clip(CircleShape).background(cs.onSurface))
                    } else Icon(LineIcons.Play, str(R.string.play), tint = cs.onSurface, modifier = Modifier.size(22.dp))
                }
                RoundIcon(LineIcons.ChevronRight, str(R.string.forward_one_frame)) { haptics.tick(); seekTo(posMs + stepMs) }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(timeLabel(posMs.toLong(), precise = true), color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold)
                    Text(str(R.string.of_duration, timeLabel(durationMs, precise = false)), color = cs.onSurfaceVariant, fontSize = TextSize.Caption)
                }
            }
            // Filmstrip: tap or drag along it; the white frame shows where you are. Dots mark the clear moments.
            val turnedStrip = remember(strip, quarter, mirrored) {
                if (quarter == 0 && !mirrored) strip else strip.map { turnFrame(it.asAndroidBitmap(), quarter, mirrored).asImageBitmap() }
            }
            BoxWithConstraints(Modifier.padding(top = 18.dp).fillMaxWidth().height(64.dp)) {
                val w = constraints.maxWidth.toFloat()
                val density = LocalDensity.current
                fun at(x: Float) { if (durationMs > 0) seekTo(x / w * durationMs) }
                Row(
                    Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHigh)
                        .pointerInput(w) { detectTapGestures { haptics.tick(); at(it.x) } }
                        .pointerInput(w) {
                            detectHorizontalDragGestures(
                                onDragStart = { scrubbing = true; at(it.x) },
                                onDragEnd = { scrubbing = false },
                                onDragCancel = { scrubbing = false },
                            ) { change, _ -> change.consume(); at(change.position.x) }
                        },
                ) {
                    turnedStrip.forEach { t -> Image(t, null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight()) }
                }
                val fx = with(density) { ((posMs / durationMs.coerceAtLeast(1)) * w).toDp() }
                Box(
                    Modifier.offset(x = (fx - 22.dp).coerceAtLeast(0.dp), y = 2.dp).width(44.dp).height(62.dp)
                        .clip(RoundedCornerShape(12.dp)).border(3.dp, Color.White, RoundedCornerShape(12.dp)),
                )
            }
            // Clear moments: jump to the sharpest frames (only while paused).
            if (moments.isNotEmpty()) Row(
                Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(str(R.string.clear_moments), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote)
                moments.forEach { m ->
                    val on = kotlin.math.abs(m - posMs.toLong()) < stepMs * 2
                    Box(
                        Modifier.height(32.dp).clip(CircleShape)
                            .then(if (on) Modifier.background(cs.onSurface) else Modifier.border(1.dp, cs.outlineVariant, CircleShape))
                            .clickable(onClickLabel = str(R.string.go_to_x, timeLabel(m, false))) { haptics.tick(); seekTo(m.toFloat()) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(timeLabel(m, false), color = if (on) cs.surface else cs.onSurface, fontSize = TextSize.Footnote) }
                }
            }
        }
        // The white button: pause first, then search the frame or the circled part.
        val f = frame
        // Kept frames: small pictures with × to remove; the white button then searches them one by one.
        if (kept.isNotEmpty()) Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            kept.forEachIndexed { i, b ->
                Box(Modifier.size(52.dp)) {
                    Image(remember(b) { b.asImageBitmap() }, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)))
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.7f))
                            .clickable(onClickLabel = str(R.string.remove)) { haptics.tick(); kept.removeAt(i) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(LineIcons.Close, str(R.string.remove), tint = Color.White, modifier = Modifier.size(12.dp)) }
                }
            }
        }
        Row(Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // "Add frame": keep this frame (or its circled part) and carry on through the video.
        if (onFrames != null) Row(
            Modifier.height(56.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                .clickable(enabled = !failed && !busy, onClickLabel = str(R.string.add_frame)) {
                    if (playing || f == null) { togglePlay(); return@clickable }
                    haptics.success()
                    scope.launch {
                        val bmp = withContext(Dispatchers.Default) { highlight?.let { cropTo(f.bitmap, it) } ?: f.bitmap }
                        if (kept.size < 10) kept.add(bmp)
                        highlight = null
                    }
                }.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Plus, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
            Text(str(R.string.add_frame), color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
        }
        Row(
            Modifier.weight(1f).height(56.dp).clip(CircleShape)
                .background(if (failed || busy) cs.surfaceContainerHighest else cs.onSurface)
                .clickable(enabled = !failed && !busy) {
                    if (kept.isNotEmpty() && onFrames != null) { haptics.success(); onFrames(kept.toList()); return@clickable }
                    if (playing || f == null) { togglePlay(); return@clickable }
                    haptics.success()
                    busy = true
                    scope.launch {
                        val bmp = withContext(Dispatchers.Default) { highlight?.let { cropTo(f.bitmap, it) } ?: f.bitmap }
                        busy = false
                        onSearch(bmp)
                    }
                },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            Icon(LineIcons.Search, null, tint = cs.surface, modifier = Modifier.size(20.dp))
            Text(
                when {
                    kept.isNotEmpty() && onFrames != null -> plural(R.plurals.search_frames, kept.size)
                    playing -> str(R.string.pause_to_circle); highlight != null -> str(R.string.search_circled_part); else -> str(R.string.search_whole_frame)
                },
                color = cs.surface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp), maxLines = 1,
            )
        }
        }
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(44.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = cs.onSurface, modifier = Modifier.size(18.dp)) }
}

private fun timeLabel(ms: Long, precise: Boolean): String {
    val s = ms / 1000
    val base = "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    return if (precise) base + "." + ((ms % 1000) / 10).toString().padStart(2, '0') else base
}

/** How sharp a small frame is (variance of a simple edge filter); blurry frames score low. */
private fun sharpness(b: Bitmap): Double {
    val w = b.width
    val h = b.height
    if (w < 3 || h < 3) return 0.0
    val px = IntArray(w * h)
    b.getPixels(px, 0, w, 0, 0, w, h)
    val g = IntArray(px.size) { val c = px[it]; ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10 }
    var sum = 0.0
    var sq = 0.0
    var n = 0
    for (y in 1 until h - 1) for (x in 1 until w - 1) {
        val i = y * w + x
        val l = 4 * g[i] - g[i - 1] - g[i + 1] - g[i - w] - g[i + w]
        sum += l; sq += l.toDouble() * l; n++
    }
    val mean = sum / n
    return sq / n - mean * mean
}


/** A frame turned like the video: [quarter] quarter turns clockwise, then mirrored left-right if asked. */
internal fun turnFrame(src: Bitmap, quarter: Int, mirrored: Boolean): Bitmap {
    if (quarter == 0 && !mirrored) return src
    val m = android.graphics.Matrix().apply {
        postRotate(quarter * 90f)
        if (mirrored) postScale(-1f, 1f)
    }
    return runCatching { Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true) }.getOrDefault(src)
}

/** A pill under the video: icon and label, filled while its change is applied. */
@Composable
private fun VideoTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.height(40.dp).clip(CircleShape)
            .background(if (on) cs.onSurface else cs.surfaceContainerHighest)
            .clickable(onClickLabel = label, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (on) cs.surface else cs.onSurface, modifier = Modifier.size(18.dp))
        Text(label, color = if (on) cs.surface else cs.onSurface, fontSize = TextSize.Subhead, fontWeight = FontWeight.Medium)
    }
}

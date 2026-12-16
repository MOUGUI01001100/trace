package com.lahcen.trace

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.graphics.RectF
import androidx.camera.core.ImageAnalysis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Scrub through a video and pick one frame to search. */
@Composable
fun VideoFrameScreen(uri: Uri, onCancel: () -> Unit, onDone: (Bitmap) -> Unit) {
    val ctx = LocalContext.current
    val lock = remember { Mutex() }
    val retriever = remember(uri) { MediaMetadataRetriever() }
    val failed = remember(retriever) { runCatching { retriever.setDataSource(ctx, uri) }.isFailure }
    DisposableEffect(retriever) { onDispose { runCatching { retriever.release() } } }

    val durationMs = remember(retriever) {
        runCatching { retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() }
            .getOrNull() ?: 0L
    }
    var posMs by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(posMs, failed) {
        if (failed) return@LaunchedEffect
        delay(120) // wait for the slider to settle
        val bmp = withContext(Dispatchers.IO) {
            lock.withLock {
                runCatching {
                    retriever.getScaledFrameAtTime(
                        (posMs * 1000).toLong(), MediaMetadataRetriever.OPTION_CLOSEST, 1600, 1600,
                    )
                }.getOrNull()
            }
        }
        if (bmp != null) frame = bmp
    }

    Column(Modifier.fillMaxSize().background(Bg).navigationBarsPadding()) {
        ScreenBar("Pick a frame", onCancel)
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val f = frame
            when {
                failed -> Text("Couldn't open this video", color = Muted)
                f == null -> CircularProgressIndicator(color = Accent)
                else -> Image(
                    bitmap = f.asImageBitmap(),
                    contentDescription = "Video frame",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(formatTime(posMs.toLong()) + " / " + formatTime(durationMs), color = Muted, fontSize = 13.sp)
            Slider(
                value = posMs,
                onValueChange = { posMs = it },
                valueRange = 0f..maxOf(1f, durationMs.toFloat()),
                enabled = !failed && durationMs > 0,
                colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Line),
            )
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Search this frame",
                onClick = { frame?.let(onDone) },
                enabled = frame != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

/**
 * In-app viewfinder. Objects are spotted live (on the phone) and marked with dots:
 * tap a dot to search just that object, or tap the shutter to search the whole view.
 * Nothing is saved to the gallery.
 */
@Composable
fun CameraScreen(
    onCancel: () -> Unit,
    onCaptured: (Bitmap) -> Unit,
    /** Replaces the back button and shutter (used by the camera-first home). Gets "shoot whole view". */
    chrome: (@Composable androidx.compose.foundation.layout.BoxScope.(shoot: () -> Unit, busy: Boolean) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) Toast.makeText(ctx, "Camera permission is needed for the viewfinder", Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }

    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val capture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    val analysis = remember {
        ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    }
    val detector = remember { liveObjectDetector() }
    val analyzerThread = remember { Executors.newSingleThreadExecutor() }
    var found by remember { mutableStateOf<List<Found>>(emptyList()) }
    var frameSize by remember { mutableStateOf(IntSize(3, 4)) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        analysis.setAnalyzer(analyzerThread) { proxy ->
            val rotation = proxy.imageInfo.rotationDegrees
            val bmp = runCatching { rotate(proxy.toBitmap(), rotation) }.getOrNull()
            if (bmp == null) { proxy.close(); return@setAnalyzer }
            detector.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { list ->
                    frameSize = IntSize(bmp.width, bmp.height)
                    found = toFound(list, bmp.width, bmp.height).take(4)
                }
                .addOnCompleteListener { proxy.close() }
        }
        onDispose {
            analysis.clearAnalyzer()
            detector.close()
            analyzerThread.shutdown()
        }
    }

    DisposableEffect(granted) {
        if (!granted) return@DisposableEffect onDispose { }
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture, analysis)
            }.onFailure {
                Toast.makeText(ctx, "Couldn't start the camera", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { runCatching { future.get().unbindAll() } }
    }

    /** Where a fraction-of-frame point lands on screen (the preview fills and centre-crops). */
    fun toScreen(fx: Float, fy: Float): Offset {
        val fw = frameSize.width.toFloat()
        val fh = frameSize.height.toFloat()
        val s = maxOf(viewSize.width / fw, viewSize.height / fh)
        val dx = (viewSize.width - fw * s) / 2f
        val dy = (viewSize.height - fh * s) / 2f
        return Offset(fx * fw * s + dx, fy * fh * s + dy)
    }

    fun shoot(region: RectF?) {
        if (busy) return
        busy = true
        if (region != null) haptics.success() else haptics.tap()
        capture.takePicture(
            ContextCompat.getMainExecutor(ctx),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotation = image.imageInfo.rotationDegrees
                    val bmp = runCatching { rotate(image.toBitmap(), rotation) }.getOrNull()
                    image.close()
                    busy = false
                    if (bmp != null) onCaptured(if (region != null) cropTo(bmp, region) else bmp)
                }

                override fun onError(exception: ImageCaptureException) {
                    busy = false
                    haptics.reject()
                    Toast.makeText(ctx, "Capture failed", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            val dotRadius = with(LocalDensity.current) { 11.dp.toPx() }
            val hit = with(LocalDensity.current) { 36.dp.toPx() }
            val accent = Accent
            Canvas(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewSize = it }
                    .pointerInput(Unit) {
                        detectTapGestures { p ->
                            val target = found.minByOrNull { f ->
                                (toScreen(f.box.centerX(), f.box.centerY()) - p).getDistance()
                            }
                            if (target != null && (toScreen(target.box.centerX(), target.box.centerY()) - p).getDistance() < hit) {
                                shoot(target.box)
                            }
                        }
                    }
                    .semantics { contentDescription = "Camera view. Tap a dot to search that object." },
            ) {
                found.forEach { f ->
                    val c = toScreen(f.box.centerX(), f.box.centerY())
                    drawCircle(Color.Black.copy(alpha = 0.25f), radius = dotRadius * 1.9f, center = c)
                    drawCircle(Color.White, radius = dotRadius, center = c)
                    drawCircle(accent, radius = dotRadius * 1.6f, center = c, style = Stroke(width = 2.dp.toPx()))
                }
            }
        } else {
            Text(
                "Allow camera access to use the viewfinder",
                color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }
        if (chrome != null) chrome({ if (granted) shoot(null) }, busy) else {
        IconButton(
            onClick = { haptics.tap(); onCancel() },
            modifier = Modifier.statusBarsPadding().padding(8.dp).background(Color(0x66000000), CircleShape),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (found.isNotEmpty()) "Tap a dot to search that object" else "Tap to search",
                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                modifier = Modifier.background(Color(0x55000000), CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
            )
            Box(
                Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(if (busy) Color.Gray else Color.White)
                    .semantics { contentDescription = "Shutter: search the whole view" }
                    .clickable(enabled = granted && !busy) { shoot(null) },
            )
        }
        }
    }
}

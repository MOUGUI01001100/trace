package com.lahcen.trace

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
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

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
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

/** In-app viewfinder: point the camera, tap the shutter, search. Nothing is saved to the gallery. */
@Composable
fun CameraScreen(onCancel: () -> Unit, onCaptured: (Bitmap) -> Unit) {
    val ctx = LocalContext.current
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
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(granted) {
        if (!granted) return@DisposableEffect onDispose { }
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            }.onFailure {
                Toast.makeText(ctx, "Couldn't start the camera", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { runCatching { future.get().unbindAll() } }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                "Allow camera access to use the viewfinder",
                color = Muted, modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }
        IconButton(
            onClick = onCancel,
            modifier = Modifier.statusBarsPadding().padding(8.dp).background(Color(0x66000000), CircleShape),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White) }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Tap to search", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            Box(
                Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(if (busy) Muted else Color.White)
                    .clickable(enabled = granted && !busy) {
                        busy = true
                        capture.takePicture(
                            ContextCompat.getMainExecutor(ctx),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val rotation = image.imageInfo.rotationDegrees
                                    val bmp = runCatching { image.toBitmap() }.getOrNull()
                                    image.close()
                                    busy = false
                                    if (bmp != null) onCaptured(rotate(bmp, rotation))
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    busy = false
                                    Toast.makeText(ctx, "Capture failed", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    },
            )
        }
    }
}

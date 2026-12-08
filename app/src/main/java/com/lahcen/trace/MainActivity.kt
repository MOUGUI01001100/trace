package com.lahcen.trace

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File

val Bg = Color(0xFF0A0B0E)
val Card = Color(0xFF14161C)
val Line = Color(0x14FFFFFF)
val Ink = Color(0xFFF2F4F8)
val Muted = Color(0xFF8A93A6)
val Accent = Color(0xFF9DB8FF)

sealed interface SharedInput {
    class Image(val uri: Uri) : SharedInput
    class Text(val text: String) : SharedInput
}

class MainActivity : ComponentActivity() {
    private val shared = mutableStateOf<SharedInput?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent, onPrimary = Bg,
                    secondaryContainer = Card, onSecondaryContainer = Ink,
                    background = Bg, surface = Bg, onSurface = Ink, onSurfaceVariant = Muted,
                ),
            ) { TraceApp(shared) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND) return
        val uri = i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        val text = i.getStringExtra(Intent.EXTRA_TEXT)
        shared.value = when {
            uri != null -> SharedInput.Image(uri)
            text != null -> SharedInput.Text(text)
            else -> null
        }
    }
}

@Composable
fun TraceApp(shared: MutableState<SharedInput?>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf<Query?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showResults by remember { mutableStateOf(false) }

    fun usePhoto(uri: Uri, search: Boolean) {
        busy = true
        scope.launch {
            try {
                query = loadPhoto(ctx, uri)
                if (search) showResults = true
            } catch (e: Exception) {
                Toast.makeText(ctx, "Couldn't open that image", Toast.LENGTH_SHORT).show()
            } finally {
                busy = false
            }
        }
    }

    fun useLink(text: String, search: Boolean) {
        val url = extractUrl(text.trim())
        if (url == null) {
            Toast.makeText(ctx, "That isn't an image link", Toast.LENGTH_SHORT).show()
            return
        }
        query = Query.Link(url)
        if (search) showResults = true
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) usePhoto(uri, search = false)
    }
    val shotFile = remember { File(ctx.cacheDir, "camera/shot.jpg").also { it.parentFile?.mkdirs() } }
    val shotUri = remember { FileProvider.getUriForFile(ctx, ctx.packageName + ".files", shotFile) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) usePhoto(shotUri, search = false)
    }

    // Something was shared to Trace from another app: search it straight away.
    LaunchedEffect(shared.value) {
        when (val s = shared.value) {
            is SharedInput.Image -> { showResults = false; usePhoto(s.uri, search = true) }
            is SharedInput.Text -> { showResults = false; useLink(s.text, search = true) }
            null -> Unit
        }
        shared.value = null
    }

    val q = query
    if (showResults && q != null) {
        key(q) { ResultsScreen(q, onClose = { showResults = false }) }
    } else {
        HomeScreen(
            query = q,
            busy = busy,
            onGallery = {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onCamera = { runCatching { camera.launch(shotUri) } },
            onLink = { useLink(it, search = true) },
            onClear = { query = null },
            onSearch = { showResults = true },
        )
    }
}

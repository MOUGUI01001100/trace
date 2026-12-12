package com.lahcen.trace

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Bg = Color(0xFF0A0B0E)
val Card = Color(0xFF14161C)
val Line = Color(0x14FFFFFF)
val Ink = Color(0xFFF2F4F8)
val Muted = Color(0xFF8A93A6)
val Accent = Color(0xFF9DB8FF)

sealed interface SharedInput {
    class Image(val uri: Uri) : SharedInput
    class Text(val text: String) : SharedInput
    /** Opened from the widget or the Quick Settings tile. */
    class Action(val name: String) : SharedInput
}

/** The app's screens. The last one in the stack is the one showing. */
sealed interface Screen {
    data object Home : Screen
    class Results(val query: Query) : Screen
    class Crop(val bitmap: Bitmap, val thenSearch: Boolean) : Screen
    class VideoFrame(val uri: Uri) : Screen
    data object Camera : Screen
    class Ocr(val photo: Query.Photo) : Screen
    data object History : Screen
    data object Favorites : Screen
    data object Settings : Screen
}

private val IMAGE_LINK = Regex("""\.(jpe?g|png|webp|gif|bmp|heic|avif)(\?.*)?$""", RegexOption.IGNORE_CASE)

class MainActivity : ComponentActivity() {
    private val shared = mutableStateOf<SharedInput?>(null)
    private val clip = mutableStateOf<ClipOffer?>(null)
    private var lastClipStamp = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent, onPrimary = Bg,
                    secondaryContainer = Card, onSecondaryContainer = Ink,
                    background = Bg, surface = Bg, onSurface = Ink, onSurfaceVariant = Muted,
                    surfaceContainer = Card,
                ),
            ) { TraceApp(shared, clip) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Offer to search an image or image link the user just copied (checked when Trace comes to the front). */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) runCatching { checkClipboard() }
    }

    private fun checkClipboard() {
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        val desc = cm.primaryClipDescription ?: return
        if (desc.timestamp == lastClipStamp) return // nothing new since last time
        lastClipStamp = desc.timestamp
        val item = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return
        clip.value = when {
            desc.hasMimeType("image/*") && item.uri != null -> ClipOffer.Image(item.uri)
            else -> item.coerceToText(this)?.toString()?.trim()
                ?.let { extractUrl(it) }
                ?.takeIf { IMAGE_LINK.containsMatchIn(it) }
                ?.let { ClipOffer.Link(it) }
        }
    }

    private fun handle(i: Intent?) {
        when (i?.action) {
            Intent.ACTION_SEND -> {
                val uri = i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                val text = i.getStringExtra(Intent.EXTRA_TEXT)
                shared.value = when {
                    uri != null -> SharedInput.Image(uri)
                    text != null -> SharedInput.Text(text)
                    else -> null
                }
            }
            ACTION_PICK_PHOTO, ACTION_SEARCH_SCREENSHOT -> shared.value = SharedInput.Action(i.action!!)
        }
    }
}

private enum class After { NOTHING, SEARCH, CROP }

@Composable
fun TraceApp(shared: MutableState<SharedInput?>, clip: MutableState<ClipOffer?>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    var query by remember { mutableStateOf<Query?>(null) }
    var busy by remember { mutableStateOf(false) }
    var batchUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var batchIndex by remember { mutableIntStateOf(0) }
    var cropAfterPick by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }

    /** Show results for [q] (replacing results already on screen) and record it in history. */
    fun openResults(q: Query, fromBatch: Boolean = false) {
        if (!fromBatch) batchUris = emptyList()
        Store.addHistory(q)
        if (stack.last() is Screen.Results) stack[stack.lastIndex] = Screen.Results(q) else push(Screen.Results(q))
    }

    fun usePhoto(uri: Uri, after: After) {
        busy = true
        scope.launch {
            try {
                val p = loadPhoto(ctx, uri)
                query = p
                when (after) {
                    After.SEARCH -> openResults(p)
                    After.CROP -> push(Screen.Crop(p.bitmap, thenSearch = true))
                    After.NOTHING -> Unit
                }
            } catch (e: Exception) {
                toast("Couldn't open that image")
            } finally {
                busy = false
            }
        }
    }

    /** Camera shots, video frames, crops: turn the bitmap into a photo off the main thread, then search. */
    fun searchBitmap(bmp: Bitmap) {
        busy = true
        scope.launch {
            val p = withContext(Dispatchers.Default) { photoFromBitmap(bmp) }
            query = p
            busy = false
            pop()
            openResults(p)
        }
    }

    fun useLink(text: String) {
        val url = extractUrl(text.trim())
        if (url == null) { toast("That isn't an image link"); return }
        val q = Query.Link(url)
        query = q
        openResults(q)
    }

    fun loadBatch(i: Int) {
        val uri = batchUris.getOrNull(i) ?: return
        batchIndex = i
        busy = true
        scope.launch {
            try {
                val p = loadPhoto(ctx, uri)
                query = p
                openResults(p, fromBatch = true)
            } catch (e: Exception) {
                toast("Couldn't open photo ${i + 1}")
            } finally {
                busy = false
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val crop = cropAfterPick
        cropAfterPick = false
        if (uri != null) usePhoto(uri, if (crop) After.CROP else After.NOTHING)
    }
    val several = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        batchUris = uris
        loadBatch(0)
    }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) push(Screen.VideoFrame(uri))
    }
    fun pickImage() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    // Something arrived from outside: a share, the widget, or the Quick Settings tile.
    LaunchedEffect(shared.value) {
        val s = shared.value ?: return@LaunchedEffect
        shared.value = null
        home()
        batchUris = emptyList()
        when (s) {
            is SharedInput.Image -> usePhoto(s.uri, After.SEARCH)
            is SharedInput.Text -> useLink(s.text)
            is SharedInput.Action -> {
                cropAfterPick = s.name == ACTION_SEARCH_SCREENSHOT
                pickImage()
            }
        }
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    when (val screen = stack.last()) {
        Screen.Home -> HomeScreen(
            query = query,
            busy = busy,
            clip = clip.value,
            act = HomeActions(
                gallery = { pickImage() },
                camera = { push(Screen.Camera) },
                video = { video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                batch = { several.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                link = { useLink(it) },
                clear = { query = null },
                search = { query?.let { openResults(it) } },
                crop = { (query as? Query.Photo)?.let { push(Screen.Crop(it.bitmap, thenSearch = false)) } },
                ocr = { (query as? Query.Photo)?.let { push(Screen.Ocr(it)) } },
                clipSearch = {
                    when (val c = clip.value) {
                        is ClipOffer.Image -> usePhoto(c.uri, After.SEARCH)
                        is ClipOffer.Link -> useLink(c.url)
                        null -> Unit
                    }
                    clip.value = null
                },
                clipDismiss = { clip.value = null },
                history = { push(Screen.History) },
                favorites = { push(Screen.Favorites) },
                settings = { push(Screen.Settings) },
            ),
        )
        is Screen.Results -> key(screen) {
            val total = batchUris.size
            ResultsScreen(
                query = screen.query,
                onClose = { pop() },
                onOcr = { push(Screen.Ocr(it)) },
                batch = if (total > 1) BatchInfo(batchIndex, total) { if (!busy) loadBatch(batchIndex + 1) } else null,
            )
        }
        is Screen.Crop -> CropScreen(
            bitmap = screen.bitmap,
            onCancel = { pop() },
            onDone = { bmp ->
                if (screen.thenSearch) {
                    searchBitmap(bmp)
                } else {
                    query = photoFromBitmap(bmp)
                    pop()
                }
            },
        )
        is Screen.VideoFrame -> VideoFrameScreen(screen.uri, onCancel = { pop() }, onDone = { searchBitmap(it) })
        Screen.Camera -> CameraScreen(onCancel = { pop() }, onCaptured = { searchBitmap(it) })
        is Screen.Ocr -> OcrScreen(screen.photo, onBack = { pop() })
        Screen.History -> HistoryScreen(
            onBack = { pop() },
            onOpen = { item ->
                val q = Store.queryOf(item)
                if (q == null) toast("That search is no longer available")
                else { query = q; batchUris = emptyList(); push(Screen.Results(q)) }
            },
        )
        Screen.Favorites -> FavoritesScreen(onBack = { pop() })
        Screen.Settings -> SettingsScreen(onBack = { pop() })
    }
}

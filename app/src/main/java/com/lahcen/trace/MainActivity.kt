package com.lahcen.trace

import android.content.ClipboardManager
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.lifecycle.lifecycleScope
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


sealed interface SharedInput {
    class Image(val uri: Uri) : SharedInput
    class Text(val text: String) : SharedInput
    /** Opened from the widget or the Quick Settings tile. */
    class Action(val name: String) : SharedInput
}

/** The app's screens. The last one in the stack is the one showing. */
sealed interface Screen {
    data object Home : Screen
    /** [source] + [region]: when only a circled part is searched, the whole photo and where the part is. */
    class Results(val query: Query, val source: Query.Photo? = null, val region: RectF? = null) : Screen
    class Crop(val bitmap: Bitmap, val thenSearch: Boolean) : Screen
    class VideoFrame(val uri: Uri) : Screen
    data object Camera : Screen
    class Ocr(val photo: Query.Photo) : Screen
    data object History : Screen
    data object Favorites : Screen
    data object Settings : Screen
    class Saved(val fav: Favorite) : Screen
}

private val IMAGE_LINK = Regex("""\.(jpe?g|png|webp|gif|bmp|heic|avif)(\?.*)?$""", RegexOption.IGNORE_CASE)

class MainActivity : ComponentActivity() {
    private val shared = mutableStateOf<SharedInput?>(null)
    private val clip = mutableStateOf<ClipOffer?>(null)
    private var lastClipStamp = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReports.install(this)
        publishShareShortcut(this)
        Store.init(this)
        Remote.load(this)
        Prefs(this).applyNewDefaults()
        Store.incognito = Prefs(this).incognito
        HapticsPref.on = Prefs(this).haptics
        locked.value = Prefs(this).appLock
        // With App lock on, Recent apps shows a blank card instead of the last screen.
        setRecentsScreenshotEnabled(!Prefs(this).appLock)
        Palette.load(Prefs(this))
        Palette.refresh(this)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val dark = Palette.dark
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val surface = CardSolid
            val scheme = Palette.pixelScheme ?: if (dark) {
                darkColorScheme(
                    primary = Accent, onPrimary = OnAccent,
                    secondaryContainer = surface, onSecondaryContainer = Ink,
                    background = Bg, surface = Bg, onSurface = Ink, onSurfaceVariant = Muted, outline = Line,
                    surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = surface,
                    inverseSurface = Ink, inverseOnSurface = Bg, inversePrimary = Accent,
                )
            } else {
                lightColorScheme(
                    primary = Accent, onPrimary = OnAccent,
                    secondaryContainer = surface, onSecondaryContainer = Ink,
                    background = Bg, surface = Bg, onSurface = Ink, onSurfaceVariant = Muted, outline = Line,
                    surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = surface,
                    inverseSurface = Ink, inverseOnSurface = Bg, inversePrimary = Accent,
                )
            }
            // The style's font for all text, and its corner radius for dialogs, menus, chips and fields.
            val style = Palette.style
            val typography = remember(style) {
                val base = androidx.compose.material3.Typography()
                val f = style.bodyFont
                base.copy(
                    displayLarge = base.displayLarge.copy(fontFamily = style.headFont),
                    displayMedium = base.displayMedium.copy(fontFamily = style.headFont),
                    displaySmall = base.displaySmall.copy(fontFamily = style.headFont),
                    headlineLarge = base.headlineLarge.copy(fontFamily = style.headFont),
                    headlineMedium = base.headlineMedium.copy(fontFamily = style.headFont),
                    headlineSmall = base.headlineSmall.copy(fontFamily = style.headFont),
                    titleLarge = base.titleLarge.copy(fontFamily = style.headFont),
                    titleMedium = base.titleMedium.copy(fontFamily = f),
                    titleSmall = base.titleSmall.copy(fontFamily = f),
                    bodyLarge = base.bodyLarge.copy(fontFamily = f),
                    bodyMedium = base.bodyMedium.copy(fontFamily = f),
                    bodySmall = base.bodySmall.copy(fontFamily = f),
                    labelLarge = base.labelLarge.copy(fontFamily = f),
                    labelMedium = base.labelMedium.copy(fontFamily = f),
                    labelSmall = base.labelSmall.copy(fontFamily = f),
                )
            }
            val shapes = remember(style) {
                val r = style.cardRadius
                fun sh(max: Int) = androidx.compose.foundation.shape.RoundedCornerShape(minOf(r, max).dp)
                androidx.compose.material3.Shapes(
                    extraSmall = sh(4), small = sh(8), medium = sh(12), large = sh(16), extraLarge = sh(28),
                )
            }
            MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes) {
                if (locked.value) LockScreen(onUnlock = ::unlock) else TraceApp(shared, clip)
            }
        }
    }

    // ---- App lock: fingerprint / face / screen lock, asked when Trace opens or comes back after a minute ----
    private val locked = mutableStateOf(false)
    private var leftAt = 0L
    private var asking = false

    override fun onStop() { super.onStop(); leftAt = System.currentTimeMillis() }

    override fun onStart() {
        super.onStart()
        if (Prefs(this).appLock && leftAt > 0 && System.currentTimeMillis() - leftAt > 60_000) locked.value = true
    }

    fun unlock() {
        if (asking) return
        if (!canLock(this)) { locked.value = false; return } // the lock was removed from the phone: don't trap the user
        asking = true
        val auth = android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        runCatching {
            android.hardware.biometrics.BiometricPrompt.Builder(this)
                .setTitle("Unlock Trace").setAllowedAuthenticators(auth).build()
                .authenticate(android.os.CancellationSignal(), mainExecutor, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) { asking = false; locked.value = false }
                    override fun onAuthenticationError(code: Int, msg: CharSequence) { asking = false }
                })
        }.onFailure { asking = false; locked.value = false }
    }

    override fun onResume() {
        super.onResume()
        if (locked.value) window.decorView.post { unlock() }
        lifecycleScope.launch {
            Remote.refresh(this@MainActivity)
            // The remote default style applies right away to anyone who hasn't picked a style.
            val p = Prefs(this@MainActivity)
            if (!p.choseStyle) Palette.style = p.appStyle
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        Palette.refresh(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Offer to search an image or image link the user just copied (checked when Trace comes to the front). */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) { runCatching { checkClipboard() }; runCatching { checkScreenshot() } }
    }

    /**
     * A screenshot taken in the last 3 minutes (newest picture in a Screenshots folder) opens by itself.
     * Needs photo access (asked once from home). Works on phones that don't copy screenshots to the clipboard.
     */
    private fun checkScreenshot() {
        if (checkSelfPermission(android.Manifest.permission.READ_MEDIA_IMAGES) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val sp = getSharedPreferences("clip", MODE_PRIVATE)
        val args = Bundle().apply {
            putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, "${android.provider.MediaStore.Images.Media.RELATIVE_PATH} LIKE ?")
            putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf("%Screenshot%"))
            putStringArray(android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(android.provider.MediaStore.Images.Media.DATE_ADDED))
            putInt(android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION, android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, 1)
        }
        // The photo library is asked on a background thread, so coming back to Trace never stutters.
        Thread {
            val found = runCatching {
                contentResolver.query(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    arrayOf(android.provider.MediaStore.Images.Media._ID, android.provider.MediaStore.Images.Media.DATE_ADDED), args, null,
                )?.use { c -> if (c.moveToFirst()) c.getLong(0) to c.getLong(1) else null }
            }.getOrNull() ?: return@Thread
            val (id, added) = found // added: seconds
            if (id == sp.getLong("shotId", -1L)) return@Thread
            sp.edit().putLong("shotId", id).apply()
            if (System.currentTimeMillis() / 1000 - added > 60) return@Thread // only fresh screenshots (last minute)
            val uri = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            runOnUiThread { clip.value = ClipOffer.Image(uri, screenshot = true) }
        }.start()
    }

    private fun checkClipboard() {
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        val desc = cm.primaryClipDescription ?: return
        // Remember the last clip across launches, so an old screenshot isn't offered again every time Trace opens.
        val sp = getSharedPreferences("clip", MODE_PRIVATE)
        if (lastClipStamp == 0L) lastClipStamp = sp.getLong("stamp", 0L)
        if (desc.timestamp == lastClipStamp) return // nothing new since last time
        lastClipStamp = desc.timestamp
        sp.edit().putLong("stamp", desc.timestamp).apply()
        // Only fresh clips (copied in the last minute) count; the timestamp is time since boot.
        if (android.os.SystemClock.elapsedRealtime() - desc.timestamp > 60_000L) return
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
                // Only content:// shares: a file:// address could point Trace at its own private files.
                val uri = i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)?.takeIf { it.scheme == "content" }
                val text = i.getStringExtra(Intent.EXTRA_TEXT)
                shared.value = when {
                    uri != null -> SharedInput.Image(uri)
                    text != null -> SharedInput.Text(text)
                    else -> null
                }
            }
            ACTION_PICK_PHOTO, ACTION_SEARCH_SCREENSHOT, ACTION_OPEN_CAMERA, ACTION_LAST_SEARCH ->
                shared.value = SharedInput.Action(i.action!!)
        }
    }
}

private enum class After { NOTHING, SEARCH, CROP }

@Composable
fun TraceApp(shared: MutableState<SharedInput?>, clip: MutableState<ClipOffer?>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { Prefs(ctx) }
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    var query by remember { mutableStateOf<Query?>(null) }
    var found by remember { mutableStateOf<List<Found>>(emptyList()) }
    /** The part of the photo last circled or tapped. The photo itself stays whole. */
    var highlight by remember { mutableStateOf<RectF?>(null) }
    var busy by remember { mutableStateOf(false) }
    var batchAppend by remember { mutableStateOf(false) }
    var cropAfterPick by remember { mutableStateOf(false) }
    // Name older photo searches once, in the background, so Recent never shows "Photo search" twice.
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            Store.unnamedPhotos().forEach { item ->
                val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(item.photoPath, opts) }.getOrNull() ?: return@forEach
                val name = runCatching { labelImage(bmp) }.getOrNull()?.firstOrNull()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Store.setLabel(item.id, name?.replaceFirstChar { it.uppercase() } ?: "-")
                }
            }
        }
    }
    // The welcome screen is for brand-new users only: anyone with searches or saved pages has used Trace already.
    var onboarding by remember {
        val used = Store.history.isNotEmpty() || Store.favorites.isNotEmpty()
        if (used && !prefs.onboarded) prefs.onboarded = true
        mutableStateOf(!prefs.onboarded)
    }
    var crash by remember { mutableStateOf(CrashReports.pending(ctx)) }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }

    // A new photo: find its objects on the phone, and (if allowed) start uploading straight away.
    LaunchedEffect(query) {
        found = emptyList()
        highlight = if (Batch.photos.getOrNull(Batch.index) === query) Batch.marks[Batch.index] else null
        val p = query as? Query.Photo ?: return@LaunchedEffect
        // Only engines that use the Yandex upload (Yandex itself, and Bing through its copy) need it.
        val needsYandex = listOf(Engine.YANDEX, Engine.BING).any { it !in prefs.hidden && it !in Remote.config.hiddenEngines }
        if (prefs.instantUpload && needsYandex) Uploads.prefetch(p, browserUserAgent(ctx))
        if (!Remote.config.feature("objectDots")) return@LaunchedEffect
        found = runCatching { detectObjects(p.bitmap) }.getOrDefault(emptyList()).take(5)
    }

    /** Show results for [q] (replacing results already on screen) and record it in history. */
    fun openResults(q: Query, fromBatch: Boolean = false, source: Query.Photo? = null, region: RectF? = null) {
        if (!fromBatch && !Batch.contains(q) && !Batch.contains(source)) Batch.clear()
        val id = Store.addHistory(q)
        // Name the photo on the phone ("Cat", "Cup"…) so Recent shows what was searched.
        if (q is Query.Photo) scope.launch {
            runCatching { labelImage(q.bitmap) }.getOrNull()?.firstOrNull()?.let { name ->
                Store.setLabel(id, name.replaceFirstChar { it.uppercase() })
            }
        }
        val s = Screen.Results(q, source, region)
        if (stack.last() is Screen.Results) stack[stack.lastIndex] = s else push(s)
    }

    /** Search only [box] of [photo], keeping the whole photo on the home screen with that part highlighted. */
    fun searchRegion(photo: Query.Photo, box: RectF) {
        highlight = box
        scope.launch {
            val part = withContext(Dispatchers.Default) { photoFromBitmap(cropTo(photo.bitmap, box)) }
            Batch.photos.indexOfFirst { it === photo }.takeIf { it >= 0 }?.let { Batch.parts[it] = RectF(box) to part }
            openResults(part, source = photo, region = box)
        }
    }

    /** Search a past entry again (from History or a recent thumbnail on home). */
    fun openHistoryItem(item: HistoryItem, engine: Engine? = null) {
        val q = Store.queryOf(item)
        if (q == null) toast("That search is no longer available")
        else {
            Batch.clear(); query = q
            SearchSession.engines = engine?.let { listOf(it) } // "Search on…" one engine only
            val s = Screen.Results(q)
            if (stack.last() is Screen.Results) stack[stack.lastIndex] = s else push(s)
        }
    }
    HistoryNav.open = { item, engine -> openHistoryItem(item, engine) }

    fun usePhoto(uri: Uri, after: After, quiet: Boolean = false) {
        Batch.clear() // a single new photo replaces a set of several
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
                if (!quiet) toast("Couldn't open that image")
            } finally {
                busy = false
            }
        }
    }

    /** Camera shots, video frames, crops, tapped objects: make a photo off the main thread, then search. */
    fun searchBitmap(bmp: Bitmap, popFirst: Boolean = true) {
        busy = true
        scope.launch {
            val p = withContext(Dispatchers.Default) { photoFromBitmap(bmp) }
            query = p
            busy = false
            if (popFirst) pop()
            openResults(p)
        }
    }

    /** A photo taken with the camera inside the bar: show it to circle, like a picked photo (no instant search). */
    fun stageBitmap(bmp: Bitmap) {
        Batch.clear()
        busy = true
        scope.launch {
            val p = withContext(Dispatchers.Default) { photoFromBitmap(bmp) }
            query = p
            busy = false
        }
    }

    // A new screenshot or copied image: open it straight on "Circle what to search" (features.clipAutoOpen).
    LaunchedEffect(clip.value) {
        val c = clip.value as? ClipOffer.Image ?: return@LaunchedEffect
        if (!Remote.config.feature("clipAutoOpen", true)) return@LaunchedEffect
        // Screenshots show a small card on home instead ("You took a screenshot · Search"), like a copied link.
        if (c.screenshot) { if (stack.lastOrNull() != Screen.Home) home(); return@LaunchedEffect }
        // Coming back to Trace with a fresh screenshot opens it wherever you were (before, it was skipped unless
        // Trace was on home — e.g. still on a results page — and that screenshot was then forgotten).
        if (stack.lastOrNull() != Screen.Home) home()
        clip.value = null
        Finder.open = false
        usePhoto(c.uri, After.NOTHING, quiet = true)
    }

    // Saved pages reopen inside the app: the saved photo is searched again on the same engine.
    fun searchFavoriteAgain(fav: Favorite) {
        scope.launch {
            val bmp = withContext(Dispatchers.IO) { runCatching { android.graphics.BitmapFactory.decodeFile(fav.thumbPath) }.getOrNull() }
            if (bmp == null) openInBrowser(ctx, fav.url)
            else {
                SearchSession.engines = Engine.values().filter { it.title == fav.engine }.ifEmpty { null }
                home()
                searchBitmap(bmp, popFirst = false)
            }
        }
    }
    // Saved pages open inside the app on the exact address they were saved at.
    Favorites.reopen = { fav -> stack.add(Screen.Saved(fav)) }

    fun useLink(text: String) {
        val url = extractUrl(text.trim())
        if (url == null) { toast("That isn't an image link"); return }
        val q = Query.Link(url)
        query = q
        openResults(q)
    }

    // Several photos: switch, remove, add, and search one of them (keeping each photo's circled part).
    Batch.select = { i ->
        if (i in Batch.photos.indices) {
            highlight?.let { Batch.marks[Batch.index] = it } ?: Batch.marks.remove(Batch.index)
            Batch.index = i
            query = Batch.photos[i]
        }
    }
    Batch.remove = { i ->
        if (i in Batch.photos.indices) {
            // Free the removed photo's result pages, then shift everything after it down by one.
            ResultsCacheHook.drop(Batch.photos[i]); Batch.parts[i]?.let { ResultsCacheHook.drop(it.second) }
            fun <V> shift(m: Map<Int, V>): Map<Int, V> = m.filterKeys { it != i }.mapKeys { (k, _) -> if (k > i) k - 1 else k }
            val marks = shift(Batch.marks.toMap()); val parts = shift(Batch.parts.toMap())
            Batch.photos.removeAt(i)
            Batch.marks.clear(); Batch.marks.putAll(marks)
            Batch.parts.clear(); Batch.parts.putAll(parts)
            if (Batch.photos.isEmpty()) { Batch.clear(); query = null }
            else {
                Batch.index = when {
                    Batch.index > i -> Batch.index - 1
                    else -> Batch.index.coerceAtMost(Batch.photos.lastIndex)
                }
                query = Batch.photos[Batch.index]
            }
        }
    }
    Batch.searchAt = { i ->
        if (i in Batch.photos.indices) {
            highlight?.let { Batch.marks[Batch.index] = it }
            Batch.index = i
            val p = Batch.photos[i]
            query = p
            val m = Batch.marks[i]
            val part = Batch.parts[i]?.takeIf { it.first == m }?.second
            if (m != null && part != null) { highlight = m; openResults(part, fromBatch = true, source = p, region = m) }
            else if (m != null) searchRegion(p, m) else openResults(p, fromBatch = true)
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val crop = cropAfterPick
        cropAfterPick = false
        if (uri != null) usePhoto(uri, if (crop) After.CROP else After.NOTHING)
    }
    val several = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        val append = batchAppend
        batchAppend = false
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        // "Choose a photo" lets you pick one or several: one goes straight to the circle screen.
        if (uris.size == 1 && !append) { usePhoto(uris[0], After.NOTHING); return@rememberLauncherForActivityResult }
        busy = true
        scope.launch {
            val photos = uris.mapNotNull { u -> runCatching { loadPhoto(ctx, u) }.getOrNull() }
            busy = false
            if (photos.isEmpty()) { toast("Couldn't open those photos"); return@launch }
            if (!append) {
                Batch.clear()
                // A lone current photo joins the strip when adding more.
            }
            val wasEmpty = Batch.photos.isEmpty()
            if (append && wasEmpty) (query as? Query.Photo)?.let { Batch.photos.add(it) }
            Batch.photos.addAll(photos)
            if (!append) { Batch.index = 0; query = Batch.photos[0] }
            else { Batch.select(Batch.photos.size - photos.size) }
        }
    }
    Batch.add = { batchAppend = true; several.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) push(Screen.VideoFrame(uri))
    }
    fun pickImage() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    // Something arrived from outside: a share, the widget, the Quick Settings tile, or an icon shortcut.
    LaunchedEffect(shared.value) {
        val s = shared.value ?: return@LaunchedEffect
        shared.value = null
        home()
        Batch.clear()
        when (s) {
            is SharedInput.Image -> usePhoto(s.uri, After.SEARCH)
            is SharedInput.Text -> useLink(s.text)
            is SharedInput.Action -> when (s.name) {
                ACTION_OPEN_CAMERA -> push(Screen.Camera)
                ACTION_LAST_SEARCH -> {
                    val q = Store.lastQuery()
                    if (q == null) toast("No searches yet") else { query = q; push(Screen.Results(q)) }
                }
                else -> {
                    cropAfterPick = s.name == ACTION_SEARCH_SCREENSHOT
                    pickImage()
                }
            }
        }
    }

    if (onboarding) {
        OnboardingScreen(onDone = { prefs.onboarded = true; onboarding = false })
        return
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    // Screens slide in from the right going forward, and back out to the right going back.
    AnimatedContent(
        targetState = stack.last() to stack.size,
        transitionSpec = {
            val forward = targetState.second >= initialState.second
            val dir = if (forward) 1 else -1
            // Claude-like: a short slide with a soft ease, the new screen fading in over the old one fading out.
            val ease = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)
            (slideInHorizontally(tween(300, easing = ease)) { w -> dir * w / 10 } + fadeIn(tween(220, delayMillis = 40, easing = ease)))
                .togetherWith(slideOutHorizontally(tween(300, easing = ease)) { w -> -dir * w / 16 } + fadeOut(tween(150)))
        },
        contentKey = { it.first },
        label = "screens",
    ) { (screen, _) ->
        when (screen) {
            Screen.Home -> HomeScreen(
                query = query,
                busy = busy,
                found = found,
                highlight = highlight,
                clip = clip.value,
                act = HomeActions(
                    gallery = { several.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    camera = { push(Screen.Camera) },
                    video = { video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    batch = { several.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    link = { useLink(it) },
                    clear = { query = null; Batch.clear() },
                    search = {
                        val q = query
                        val h = highlight
                        if (q is Query.Photo && h != null) searchRegion(q, h) else q?.let { openResults(it) }
                    },
                    crop = { (query as? Query.Photo)?.let { push(Screen.Crop(it.bitmap, thenSearch = false)) } },
                    ocr = { (query as? Query.Photo)?.let { push(Screen.Ocr(it)) } },
                    // Circling (or tapping a dot) only selects that part; the Search button then searches it.
                    // Set features.circleAutoSearch = true in config/remote.json to search straight away instead.
                    searchObject = { box ->
                        if (Remote.config.feature("circleAutoSearch", false)) (query as? Query.Photo)?.let { searchRegion(it, box) }
                        else highlight = box
                    },
                    clearHighlight = { highlight = null },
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
                    openHistory = { item -> openHistoryItem(item) },
                    screenshot = { cropAfterPick = true; pickImage() },
                    captured = { if (Remote.config.feature("cameraSearchNow", false)) searchBitmap(it, popFirst = false) else stageBitmap(it) },
                ),
            )
            is Screen.Results -> {
                // A new photo (e.g. "Next photo" in a batch) gets a fresh results screen, not the old pages.
                androidx.compose.runtime.key(screen) { ResultsScreen(
                    query = screen.query,
                    source = screen.source,
                    region = screen.region,
                    onClose = { pop() },
                    onOcr = { push(Screen.Ocr(it)) },
                    batch = if (Batch.active && (Batch.contains(screen.query) || Batch.contains(screen.source)))
                        BatchInfo(Batch.index, Batch.photos.map { it.preview }) { i -> if (!busy && i != Batch.index) Batch.searchAt(i) } else null,
                ) }
            }
            is Screen.Crop -> CropScreen(
                bitmap = screen.bitmap,
                actionLabel = if (screen.thenSearch) "Search this part" else "Done",
                onCancel = { pop() },
                onDone = { bmp ->
                    if (screen.thenSearch) {
                        searchBitmap(bmp)
                    } else {
                        val old = query
                        val p = photoFromBitmap(bmp)
                        // A cropped photo from the strip replaces that photo in the strip.
                        Batch.photos.indexOfFirst { it === old }.takeIf { it >= 0 }?.let { Batch.photos[it] = p; Batch.marks.remove(it) }
                        query = p
                        pop()
                    }
                },
            )
            is Screen.VideoFrame -> if (Remote.config.feature("videoAllInOne", true)) VideoCircleScreen(screen.uri, onCancel = { pop() }, onSearch = { searchBitmap(it) })
                else VideoFrameScreen(screen.uri, onCancel = { pop() }, onDone = { searchBitmap(it) })
            Screen.Camera -> CameraScreen(onCancel = { pop() }, onCaptured = { searchBitmap(it) })
            is Screen.Ocr -> OcrScreen(screen.photo, onBack = { pop() })
            Screen.History -> HistoryScreen(
                onBack = { pop() },
                onOpen = { item -> openHistoryItem(item) },
            )
            Screen.Favorites -> FavoritesScreen(onBack = { pop() })
            is Screen.Saved -> SavedPageScreen(
                screen.fav, onBack = { pop() },
                onSearchAgain = if (screen.fav.thumbPath != null) ({ searchFavoriteAgain(screen.fav) }) else null,
            )
            Screen.Settings -> SettingsScreen(onBack = { pop() }, onShowWelcome = { home(); onboarding = true })
        }
    }

    // Trace crashed last time: offer to send the report.
    val report = crash
    if (report != null) {
        AppDialog(
            onDismiss = { CrashReports.clear(ctx); crash = null },
            title = "Trace closed unexpectedly",
            message = "Send a short error report so the problem can be fixed? It opens as a public GitHub issue you can read before sending. Links and search details are removed, and it contains no photos.",
            confirm = "Send report", onConfirm = { CrashReports.send(ctx, report); crash = null },
            dismiss = "Not now",
        )
    }
}

/**
 * Puts "Search with Trace" in the top row of Android's share menu: a long-lived shortcut in the share-target
 * category declared in res/xml/shortcuts.xml. Shares through it arrive as a normal ACTION_SEND.
 */
fun publishShareShortcut(ctx: Context) {
    runCatching {
        val sm = ctx.getSystemService(android.content.pm.ShortcutManager::class.java) ?: return
        val info = android.content.pm.ShortcutInfo.Builder(ctx, "share_search")
            .setShortLabel("Search with Trace")
            .setLongLabel("Search this picture with Trace")
            .setIcon(android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_sc_gallery))
            .setCategories(setOf("com.lahcen.trace.SHARE_TARGET"))
            .setLongLived(true)
            .setIntent(Intent(Intent.ACTION_VIEW).setClass(ctx, MainActivity::class.java))
            .build()
        sm.pushDynamicShortcut(info)
    }
}

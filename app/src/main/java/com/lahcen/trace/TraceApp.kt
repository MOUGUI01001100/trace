package com.lahcen.trace

import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import android.content.ClipboardManager
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key

/* The whole app below the activity: the screen stack, the photo being worked on, and every hand-off between screens. */

/** What happens after a photo is picked. SMART: search its main object right away (or open it first, if set so). */
internal enum class After { NOTHING, SEARCH, CROP, SMART }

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
    var newSheet by remember { mutableStateOf(false) }
    // Name older photo searches once, in the background, so Recent never shows "Photo search" twice.
    LaunchedEffect(Unit) {
        withContext(kotlinx.coroutines.Dispatchers.Default) {
            Store.unnamedPhotos().forEach { item ->
                val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }
                val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(item.photoPath, opts) }.getOrNull() ?: return@forEach
                val name = runCatching { labelImage(bmp) }.getOrNull()?.firstOrNull()
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    Store.setLabel(item.id, name?.replaceFirstChar { it.uppercase() } ?: "-")
                }
            }
        }
    }
    // The welcome screen is for brand-new users only: anyone with searches or saved pages has used Trace already.
    var onboarding by remember {
        val used = Store.history.isNotEmpty() || Store.favorites.isNotEmpty()
        if (used && !prefs.onboarded) prefs.onboarded = true
        // Opened by sharing something to Trace: the person already knows what they want, so their photo or link
        // comes first (the welcome screens would hide it). The welcome can still be seen from Settings.
        if (!prefs.onboarded && shared.value != null) { prefs.onboarded = true; FirstUse.skipWhatsNew(ctx) }
        mutableStateOf(!prefs.onboarded)
    }
    var crash by remember { mutableStateOf(CrashReports.pending(ctx)) }

    fun toast(msg: String) = Notice.show(msg)
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }

    // A new photo: find its objects on the phone, and (if allowed) start uploading straight away.
    LaunchedEffect(query) {
        found = emptyList()
        highlight = if (Batch.photos.getOrNull(Batch.index) === query) Batch.marks[Batch.index] else null
        val p = query as? Query.Photo ?: return@LaunchedEffect
        // Only engines that use the Yandex upload (Yandex itself, and Bing through its copy) need it.
        val needsYandex = listOf(Engine.YANDEX, Engine.BING, Engine.TINEYE).any { it !in prefs.hidden && it !in Remote.config.hiddenEngines }
        if (prefs.instantUpload && needsYandex) Uploads.prefetch(p, browserUserAgent(ctx))
        // Keep the engines' connections open while the photo waits for Search (up to about a minute).
        launch { repeat(7) { Warmup.connect(ctx); kotlinx.coroutines.delay(9_000) } }
        if (!Flags.objectDots) return@LaunchedEffect
        found = runCatching { detectObjects(p.bitmap) }.getOrDefault(emptyList()).take(5)
    }

    /** Show results for [q] (replacing results already on screen) and record it in history. */
    fun openResults(q: Query, fromBatch: Boolean = false, source: Query.Photo? = null, region: RectF? = null) {
        if (!fromBatch && !Batch.contains(q) && !Batch.contains(source)) Batch.clear()
        val id = Store.addHistory(q)
        Ads.searched()
        // Name the photo on the phone ("Cat", "Cup"…) so Recent shows what was searched.
        if (q is Query.Photo) scope.launch {
            // The phone's own name for the photo, only when it says something ("Cat", "Cup"), not "Product".
            runCatching { labelImage(q.bitmap) }.getOrNull()?.firstOrNull { goodName(it) }?.let { name ->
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
    fun openHistoryItem(item: HistoryItem, engine: Engine? = null) = scope.launch {
        // The saved photo is read and decoded off the main thread, so a big photo never makes the screen stutter.
        val q = withContext(Dispatchers.IO) { runCatching { Store.queryOf(item) }.getOrNull() }
        if (q == null) toast(str(R.string.that_search_is_no_longer_available))
        else {
            Batch.clear(); query = q
            SearchSession.engines = engine?.let { listOf(it) } // str(R.string.search_on) one engine only
            val s = Screen.Results(q)
            if (stack.last() is Screen.Results) stack[stack.lastIndex] = s else push(s)
        }
    }

    /**
     * Search first: the photo's main object (the one Trace finds, if clear) is searched straight away; you change
     * what's searched afterwards by tapping your photo in the results. "Edit before searching" keeps the old way.
     */
    fun searchSmart(p: Query.Photo) {
        if (prefs.editFirst) { home(); return }
        scope.launch {
            // The whole photo by default (no part picked for you); circle a part afterwards if you want.
            openResults(p)
        }
    }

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
                    After.SMART -> searchSmart(p)
                    After.NOTHING -> Unit
                }
            } catch (e: Exception) {
                if (!quiet) toast(str(R.string.couldn_t_open_that_image))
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
        if (!Flags.clipAutoOpen) return@LaunchedEffect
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

    // Translations open inside Trace (its website view), not in another browser app.
    androidx.compose.runtime.SideEffect { OpenInTrace.go = { u -> push(Screen.Web(u)) } }

    fun useLink(text: String) {
        val url = extractUrl(text.trim())
        if (url == null) { toast(str(R.string.that_isn_t_an_image_link)); return }
        // Trace fetches the picture itself and searches it as a photo: many picture sites (Wikipedia, CDNs) refuse
        // the engines' own downloaders, which then return unrelated pictures. Only if Trace can't fetch it either
        // do the engines get the link.
        busy = true
        scope.launch {
            val p = fetchLinkPhoto(url, browserUserAgent(ctx))
            busy = false
            val q: Query = p ?: Query.Link(url)
            query = q
            openResults(q)
        }
    }

    // Several photos: switch, remove, add, and search one of them (keeping each photo's circled part).
    val batchSelect: (Int) -> Unit = { i ->
        if (i in Batch.photos.indices) {
            highlight?.let { Batch.marks[Batch.index] = it } ?: Batch.marks.remove(Batch.index)
            Batch.index = i
            query = Batch.photos[i]
        }
    }
    val batchRemove: (Int) -> Unit = { i ->
        if (i in Batch.photos.indices) {
            // Free the removed photo's result pages, then shift everything after it down by one.
            dropCachedResults(Batch.photos[i]); Batch.parts[i]?.let { dropCachedResults(it.second) }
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
    val batchSearchAt: (Int) -> Unit = { i ->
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
        if (uri != null) usePhoto(uri, if (crop) After.CROP else After.SMART)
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
            if (photos.isEmpty()) { toast(str(R.string.couldn_t_open_those_photos)); return@launch }
            if (!append) {
                Batch.clear()
                // A lone current photo joins the strip when adding more.
            }
            val wasEmpty = Batch.photos.isEmpty()
            if (append && wasEmpty) (query as? Query.Photo)?.let { Batch.photos.add(it) }
            Batch.photos.addAll(photos)
            if (!append) { Batch.index = 0; query = Batch.photos[0] }
            else { batchSelect(Batch.photos.size - photos.size) }
        }
    }
    val batchAdd: () -> Unit = { batchAppend = true; several.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    // Saved pages open inside the app on the exact address they were saved at.
    val nav = remember { AppNav(
        openHistory = { item, engine -> openHistoryItem(item, engine) },
        openSaved = { fav -> stack.add(Screen.Saved(fav)) },
        batchSelect = { batchSelect(it) }, batchRemove = { batchRemove(it) }, batchAdd = { batchAdd() },
    ) }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) push(Screen.VideoFrame(uri))
    }
    fun pickImage() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    // Something arrived from outside: a share, the widget, the Quick Settings tile, or an icon shortcut.
    LaunchedEffect(shared.value) {
        val s = shared.value ?: return@LaunchedEffect
        shared.value = null
        clip.value = null // already searching something: no "You took a screenshot" card on top
        home()
        Batch.clear()
        when (s) {
            // Shared photos open on home to circle (not searched straight away); videos on the frame picker.
            is SharedInput.Image -> usePhoto(s.uri, After.NOTHING)
            is SharedInput.Video -> push(Screen.VideoFrame(s.uri))
            // A shared link: a picture's address is searched; any other page opens in Trace's website view
            // (where a video on it can be searched frame by frame).
            is SharedInput.Text -> extractUrl(s.text.trim()).let { u ->
                if (u != null && !looksLikeImageUrl(u)) push(Screen.WebVideo(u)) else useLink(s.text)
            }
            is SharedInput.History -> Store.history.firstOrNull { it.id == s.id }?.let { openHistoryItem(it) }
                ?: toast(str(R.string.that_search_is_no_longer_available))
            is SharedInput.Action -> when (s.name) {
                ACTION_OPEN_CAMERA -> push(Screen.Camera)
                ACTION_LAST_SEARCH -> {
                    // In incognito the last search is never reopened (another app could send this action).
                    val last = if (Store.incognito) null else Store.history.firstOrNull()
                    if (last == null) toast(str(R.string.no_searches_yet)) else openHistoryItem(last)
                }
                else -> {
                    cropAfterPick = s.name == ACTION_SEARCH_SCREENSHOT
                    pickImage()
                }
            }
        }
    }

    if (onboarding) {
        OnboardingScreen(onDone = { prefs.onboarded = true; FirstUse.skipWhatsNew(ctx); onboarding = false })
        return
    }

    // Back gesture preview (Android 14+): the screen shrinks a little, rounds its corners and follows the finger;
    // letting go goes back, swiping back out restores it. Screens with their own Back (sheets, pages) still win.
    val backP = remember { androidx.compose.animation.core.Animatable(0f) }
    var backEdge by remember { mutableStateOf(androidx.activity.BackEventCompat.EDGE_LEFT) }
    androidx.activity.compose.PredictiveBackHandler(enabled = stack.size > 1) { events ->
        try {
            events.collect { e -> backEdge = e.swipeEdge; backP.snapTo(e.progress) }
            pop()
            scope.launch { backP.animateTo(0f, androidx.compose.animation.core.tween(220)) }
        } catch (c: kotlin.coroutines.cancellation.CancellationException) {
            scope.launch { backP.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f)) }
            throw c
        }
    }

    // Screens slide in from the right going forward, and back out to the right going back.
    CompositionLocalProvider(LocalAppNav provides nav) {
    AnimatedContent(
        modifier = Modifier.graphicsLayer {
            val p = backP.value
            if (p > 0f) {
                val k = 1f - 0.1f * p; scaleX = k; scaleY = k
                translationX = (if (backEdge == androidx.activity.BackEventCompat.EDGE_LEFT) 1f else -1f) * 28.dp.toPx() * p
                shape = RoundedCornerShape(32.dp * p); this.clip = true
            }
        },
        targetState = stack.last() to stack.size,
        transitionSpec = {
            val forward = targetState.second >= initialState.second
            val dir = if (forward) 1 else -1
            // Claude-like: a short slide with a soft ease, the new screen fading in over the old one fading out.
            val ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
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
                    // One tap in the picker: a single photo comes straight back and is searched (no Done, no edit).
                    gallery = { pickImage() },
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
                    searchObject = { box -> highlight = box },
                    clearHighlight = { highlight = null },
                    clipSearch = {
                        when (val c = clip.value) {
                            is ClipOffer.Image -> usePhoto(c.uri, After.SMART)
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
                    photoSearch = { usePhoto(it, After.SMART) },
                    photoEdit = { usePhoto(it, After.NOTHING) },
                    captured = { stageBitmap(it) },
                ),
            )
            is Screen.Results -> {
                // A new photo (e.g. "Next photo" in a batch) gets a fresh results screen, not the old pages.
                key(screen) { ResultsScreen(
                    query = screen.query,
                    source = screen.source,
                    region = screen.region,
                    // Back to home is a natural break: the rare full-screen ad may show there (never over results).
                    onClose = { pop(); Ads.atBreak(ctx as? android.app.Activity) {} },
                    onOcr = { push(Screen.Ocr(it)) },
                    // Your photo in the top bar: back to it to change what's searched (no ad on the way).
                    onEdit = { pop() },
                    // "New": leaving these results is a natural break, so the rare full-screen ad may show first.
                    onNew = { Ads.atBreak(ctx as? android.app.Activity) { newSheet = true } },
                    batch = if (Batch.active && (Batch.contains(screen.query) || Batch.contains(screen.source)))
                        BatchInfo(Batch.index, Batch.photos.map { it.preview }) { i -> if (!busy && i != Batch.index) batchSearchAt(i) } else null,
                ) }
            }
            is Screen.Crop -> CropScreen(
                bitmap = screen.bitmap,
                actionLabel = if (screen.thenSearch) str(R.string.search_this_part) else str(R.string.done),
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
            is Screen.VideoFrame -> if (Flags.videoAllInOne) VideoCircleScreen(
                screen.uri, onCancel = { pop() }, onSearch = { searchBitmap(it) },
                // Several frames: they become a set of photos on home, searched one by one (like several photos).
                onFrames = { frames ->
                    busy = true
                    scope.launch {
                        val photos = withContext(Dispatchers.Default) { frames.map { photoFromBitmap(it) } }
                        busy = false
                        Batch.clear(); Batch.photos.addAll(photos); Batch.index = 0; query = Batch.photos[0]
                        pop()
                    }
                },
            )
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
            is Screen.WebVideo -> WebVideoScreen(
                screen.url, onCancel = { pop() }, onDone = { searchBitmap(it) },
                onOpenPage = { pop(); push(Screen.Web(screen.url)) },
            )
            is Screen.Web -> SavedPageScreen(
                Favorite("", System.currentTimeMillis(), android.net.Uri.parse(screen.url).host?.removePrefix("www.") ?: screen.url, screen.url, "", "", null),
                onBack = { pop() }, onSearchAgain = null, fromResults = true, fromShare = true,
            )
            Screen.Settings -> SettingsScreen(onBack = { pop() }, onShowWelcome = { home(); onboarding = true })
        }
    }
    }

    // The app-wide Undo pill (deleting from home's Recent or the drawer), above the bottom bar.
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
        androidx.compose.material3.SnackbarHost(
            UndoBar.host,
            androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 76.dp),
        ) { ClaudeSnackbar(it) }
        RewardOffer(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 76.dp))
        // Short messages ("Link copied"…): Claude's small card at the top, not Android's toast.
        NoticeHost(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.TopCenter))
    }

    if (newSheet) NewSearchSheet(
        onDismiss = { newSheet = false },
        onPhoto = { uri -> newSheet = false; Batch.clear(); usePhoto(uri, After.SMART) },
        onEditPhoto = { uri -> newSheet = false; home(); usePhoto(uri, After.NOTHING) },
        onCamera = { newSheet = false; push(Screen.Camera) },
        onGallery = { newSheet = false; pickImage() },
        onVideo = { newSheet = false; video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
        onSeveral = { newSheet = false; several.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        title = null, // like home's sheet: straight to your photos, two even rows of buttons
    )

    // Trace crashed last time: offer to send the report.
    val report = crash
    if (report != null) {
        AppDialog(
            onDismiss = { CrashReports.clear(ctx); crash = null },
            title = str(R.string.trace_closed_unexpectedly),
            message = str(R.string.send_a_short_error_report_so),
            confirm = str(R.string.send_report), onConfirm = { CrashReports.send(ctx, report); crash = null },
            dismiss = str(R.string.not_now),
        )
    }
}


/** Right after a full-screen ad (once a day): "Tired of ads? Watch one video, no ads for 24 h", for 10 seconds. */
@Composable
internal fun RewardOffer(modifier: androidx.compose.ui.Modifier, inline: Boolean = false) {
    // On the photo screen the offer sits in the free space under the tools (RewardSlot.inline); elsewhere above the bar.
    if (!inline && RewardSlot.inline) return
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val show = Ads.offerReward
    androidx.compose.runtime.LaunchedEffect(show) { if (show) { kotlinx.coroutines.delay(15_000); Ads.offerReward = false } }
    androidx.compose.animation.AnimatedVisibility(
        visible = show, modifier = modifier,
        enter = androidx.compose.animation.expandVertically(expandFrom = androidx.compose.ui.Alignment.Top) + androidx.compose.animation.fadeIn() +
            androidx.compose.animation.scaleIn(initialScale = 0.92f),
        exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically(shrinkTowards = androidx.compose.ui.Alignment.Top),
        content = {
        val shape = androidx.compose.foundation.shape.CircleShape
        val white = androidx.compose.ui.graphics.Color.White
        fun watch() {
            haptics.tap(); Ads.offerReward = false
            (ctx as? android.app.Activity)?.let { act ->
                Ads.watchForAdFree(act) { ok -> Notice.show(str(if (ok) R.string.ads_thanks else R.string.ads_unavailable)) }
            }
        }
        // The orange pill: the one coloured thing on screen, so it's noticed without covering anything.
        androidx.compose.foundation.layout.Row(
            androidx.compose.ui.Modifier.padding(horizontal = if (inline) 0.dp else 14.dp).fillMaxWidth().height(56.dp)
                .shadow(12.dp, shape, ambientColor = androidx.compose.ui.graphics.Color(0x59C9603F), spotColor = androidx.compose.ui.graphics.Color(0x59C9603F))
                .clip(shape)
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.Color(0xFFE0805F), androidx.compose.ui.graphics.Color(0xFFC9603F))))
                .border(1.dp, white.copy(alpha = 0.16f), shape)
                .clickable(onClickLabel = str(R.string.reward_watch)) { watch() }
                .padding(start = 7.dp, end = 4.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.size(42.dp).clip(shape).background(white.copy(alpha = 0.2f)).border(1.dp, white.copy(alpha = 0.25f), shape),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { androidx.compose.material3.Icon(LineIcons.Play, null, tint = white, modifier = androidx.compose.ui.Modifier.size(17.dp)) }
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.weight(1f).padding(start = 10.dp)) {
                androidx.compose.material3.Text(str(R.string.no_ads_24h), color = white, fontSize = TextSize.Callout, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                androidx.compose.material3.Text(str(R.string.no_ads_24h_sub), color = white.copy(alpha = 0.88f), fontSize = TextSize.Footnote, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.padding(start = 8.dp).height(42.dp).clip(shape).background(white)
                    .clickable(onClickLabel = str(R.string.reward_watch)) { watch() }.padding(horizontal = 18.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { androidx.compose.material3.Text(str(R.string.reward_watch), color = androidx.compose.ui.graphics.Color(0xFF2A1A14), fontSize = TextSize.Subhead, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1) }
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.size(40.dp).clip(shape).clickable(onClickLabel = str(R.string.close)) { haptics.tap(); Ads.offerReward = false },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { androidx.compose.material3.Icon(LineIcons.Close, str(R.string.close), tint = white.copy(alpha = 0.9f), modifier = androidx.compose.ui.Modifier.size(16.dp)) }
        }
    })
}

/** True while the photo screen shows the no-ads offer in its own free space (under the tools). */
internal object RewardSlot { var inline by androidx.compose.runtime.mutableStateOf(false) }

/** A link straight to a picture (searched as an image link) rather than a web page. */
private fun looksLikeImageUrl(u: String): Boolean {
    val path = android.net.Uri.parse(u).path?.lowercase() ?: return false
    return Regex("\\.(jpe?g|png|webp|gif|bmp|avif|heic)$").containsMatchIn(path)
}

/** Opens a web page inside Trace's website view (set by the app). */
object OpenInTrace { var go: ((String) -> Unit)? = null }

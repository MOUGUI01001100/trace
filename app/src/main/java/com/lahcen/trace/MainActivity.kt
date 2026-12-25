package com.lahcen.trace

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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
    /** A video shared to Trace: opens on the frame picker. */
    class Video(val uri: Uri) : SharedInput
    class Text(val text: String) : SharedInput
    /** Opened from the widget or the Quick Settings tile. */
    class Action(val name: String) : SharedInput
    /** A recent search tapped on the home screen widget. */
    class History(val id: String) : SharedInput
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
    /** A web page shared to Trace (a link that isn't a picture): opened in the website view. */
    class Web(val url: String) : Screen
    /** A page shared to Trace: its video alone, to pick a frame. */
    class WebVideo(val url: String) : Screen
}

private val IMAGE_LINK = Regex("""\.(jpe?g|png|webp|gif|bmp|heic|avif)(\?.*)?$""", RegexOption.IGNORE_CASE)

class MainActivity : ComponentActivity() {
    private val shared = mutableStateOf<SharedInput?>(null)
    private val clip = mutableStateOf<ClipOffer?>(null)
    private var lastClipStamp = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash icon grows a little and fades while home fades in under it (instead of a hard cut).
        installSplashScreen().setOnExitAnimationListener { sp ->
            // The icon isn't always there (reopening, some launchers): then only the background fades.
            runCatching {
                val ease = android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f)
                runCatching { sp.iconView }.getOrNull()?.animate()?.scaleX(1.35f)?.scaleY(1.35f)?.alpha(0f)?.setDuration(320)?.setInterpolator(ease)?.start()
                sp.view.animate().alpha(0f).setStartDelay(80).setDuration(300).setInterpolator(ease)
                    .withEndAction { runCatching { sp.remove() } }.start()
            }.onFailure { runCatching { sp.remove() } }
        }
        super.onCreate(savedInstanceState)
        // Debug builds log how long each start-up step takes on the main thread (tag TraceStart), so slow ones show.
        val debug = isDebugBuild(this)
        var t0 = android.os.SystemClock.elapsedRealtime()
        fun step(name: String) { if (debug) { val now = android.os.SystemClock.elapsedRealtime(); android.util.Log.i("TraceStart", "$name ${now - t0} ms"); t0 = now } }
        CrashReports.install(this); step("crashReports")
        publishShareShortcut(this); step("shareShortcut")
        Store.init(this); step("store")
        Strings.res = resources
        Remote.load(this); step("remote")
        // After the saved config is loaded (before, features.webDebug always read as its default, off), and again
        // after each fetch below, so turning the switch on over the air works without restarting twice.
        // Only when it's on: calling it at all loads the whole WebView engine on the main thread (~0.1 s at start).
        if (Flags.webDebug && isDebugBuild(this)) runCatching { android.webkit.WebView.setWebContentsDebuggingEnabled(true) }
        Prefs(this).applyNewDefaults()
        Store.incognito = Prefs(this).incognito
        HapticsPref.on = Prefs(this).haptics
        locked.value = Prefs(this).appLock
        // With App lock on, Recent apps shows a blank card instead of the last screen.
        setRecentsScreenshotEnabled(!Prefs(this).appLock)
        step("prefs")
        Palette.load(Prefs(this)); step("paletteLoad")
        Palette.refresh(this); step("paletteRefresh")
        enableEdgeToEdge()
        handle(intent); step("intent")
        Ads.start(this); step("ads")
        setContent {
            LaunchedEffect(Unit) { androidx.compose.runtime.withFrameNanos { }; step("firstFrame") }
            val dark = Palette.dark
            LaunchedEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val scheme = Palette.pixelScheme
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

    override fun onStop() { super.onStop(); leftAt = System.currentTimeMillis(); wentAway = true; Thread { publishRecentShortcuts(applicationContext) }.start()
        // Keep the engines' cookies (a robot check you passed is remembered by them), even if Android closes Trace.
        runCatching { android.webkit.CookieManager.getInstance().flush() } }

    /** Short on memory: free the result pages no screen is showing (kept searches you flipped away from), so
     *  Android doesn't close Trace in the background. The search on screen is never touched. */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        ) runCatching { ResultsCache.dropAllHidden() }
    }
    /** Trace went to the background since the last check (a screenshot taken inside Trace doesn't count). */
    private var wentAway = true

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
                .setTitle(str(R.string.unlock_trace)).setAllowedAuthenticators(auth).build()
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
            if (Flags.webDebug && isDebugBuild(this@MainActivity)) runCatching { android.webkit.WebView.setWebContentsDebuggingEnabled(true) }
            // The public ad lists: loaded from the phone, refreshed in the background about once a week.
            launch { runCatching { FilterLists.start(applicationContext) } }
            // Get the engines ready on the first idle moment, so the first search starts faster.
            Warmup.onAppOpen(applicationContext)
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
        // A screenshot taken while using Trace only takes the focus away for a moment: never jump home for it
        // (it was opening "Circle what to search" over your results). Only after you were in another app.
        if (hasFocus) { runCatching { checkClipboard() }; runCatching { checkScreenshot(silent = !wentAway) }; wentAway = false }
    }

    /**
     * A screenshot taken in the last 3 minutes (newest picture in a Screenshots folder) opens by itself.
     * Needs photo access (asked once from home). Works on phones that don't copy screenshots to the clipboard.
     */
    private fun checkScreenshot(silent: Boolean = false) {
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
            if (silent) return@Thread // taken inside Trace: remembered as seen, not offered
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
                    uri != null && (i.type ?: contentResolver.getType(uri) ?: "").startsWith("video/") -> SharedInput.Video(uri)
                    uri != null -> SharedInput.Image(uri)
                    text != null -> SharedInput.Text(text)
                    else -> null
                }
            }
            // The floating bubble's screen picture: only Trace's own file of it is accepted.
            ACTION_BUBBLE_SHOT -> i.data?.takeIf { it.authority == "$packageName.files" && it.path?.startsWith("/bubble/") == true }
                ?.let { shared.value = SharedInput.Image(it) }
            ACTION_OPEN_HISTORY -> i.getStringExtra(EXTRA_HISTORY_ID)?.let { shared.value = SharedInput.History(it) }
            ACTION_PICK_PHOTO, ACTION_SEARCH_SCREENSHOT, ACTION_OPEN_CAMERA, ACTION_LAST_SEARCH ->
                shared.value = SharedInput.Action(i.action!!)
        }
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
            .setShortLabel(str(R.string.search_with_trace))
            .setLongLabel(str(R.string.search_this_picture_with_trace))
            .setIcon(android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_sc_gallery))
            .setCategories(setOf("com.lahcen.trace.SHARE_TARGET"))
            .setLongLived(true)
            // Share menu only: on the app icon's long-press menu it did nothing useful.
            .setExcludedFromSurfaces(android.content.pm.ShortcutInfo.SURFACE_LAUNCHER)
            .setIntent(Intent(Intent.ACTION_VIEW).setClass(ctx, MainActivity::class.java))
            .build()
        sm.pushDynamicShortcut(info)
    }
}

/**
 * Your last searches on the app icon's long-press menu (like Chrome's recent tabs): their photo as the icon,
 * their name as the label. Updated when you leave Trace. Nothing with App lock or Private mode on.
 */
fun publishRecentShortcuts(ctx: Context) {
    runCatching {
        val sm = ctx.getSystemService(android.content.pm.ShortcutManager::class.java) ?: return
        val old = sm.dynamicShortcuts.filter { it.id.startsWith("recent_") }.map { it.id }
        if (Prefs(ctx).appLock || Store.incognito) { sm.removeDynamicShortcuts(old); return }
        // Room left beside the fixed shortcuts (launchers show about 4 in all).
        val room = (4 - sm.manifestShortcuts.size).coerceIn(0, 2)
        val items = Store.history.toList().take(room)
        val infos = items.mapIndexed { rank, item ->
            val icon = item.photoPath?.let { path ->
                runCatching {
                    val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 8 }
                    val b = android.graphics.BitmapFactory.decodeFile(path, o) ?: return@runCatching null
                    val side = minOf(b.width, b.height)
                    val sq = android.graphics.Bitmap.createBitmap(b, (b.width - side) / 2, (b.height - side) / 2, side, side)
                    android.graphics.drawable.Icon.createWithAdaptiveBitmap(android.graphics.Bitmap.createScaledBitmap(sq, 216, 216, true))
                }.getOrNull()
            } ?: android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_sc_history)
            val title = itemTitle(item).take(24).ifBlank { str(R.string.search_with_trace) }
            android.content.pm.ShortcutInfo.Builder(ctx, "recent_" + item.id)
                .setShortLabel(title).setLongLabel(title).setIcon(icon).setRank(rank)
                .setIntent(Intent(ACTION_OPEN_HISTORY).setClass(ctx, MainActivity::class.java).putExtra(EXTRA_HISTORY_ID, item.id))
                .build()
        }
        val keep = infos.map { it.id }.toSet()
        sm.removeDynamicShortcuts(old.filter { it !in keep })
        if (infos.isNotEmpty()) sm.addDynamicShortcuts(infos.filter { i -> sm.dynamicShortcuts.none { it.id == i.id } })
        infos.filter { i -> sm.dynamicShortcuts.any { it.id == i.id } }.let { if (it.isNotEmpty()) sm.updateShortcuts(it) }
    }
}

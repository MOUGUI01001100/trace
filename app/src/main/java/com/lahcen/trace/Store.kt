package com.lahcen.trace
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** One past search. Photo searches keep their JPEG so they can be searched again. */
class HistoryItem(
    val id: String,
    val time: Long,
    val photoPath: String?,
    val link: String?,
    /** What's in the photo, named on the phone (e.g. "Cat"), shown instead of "Photo search". */
    val label: String? = null,
    /** SHA-256 of the saved photo, so a repeat search is found without reading files. */
    val hash: String? = null,
)

/** A saved results page, filed under a collection name. */
class Favorite(
    val id: String,
    val time: Long,
    val title: String,
    val url: String,
    val engine: String,
    val collection: String,
    val thumbPath: String?,
)

/** History and favorites, stored as small JSON files in the app's private storage. */
object Store {
    private const val MAX_HISTORY = 100

    private lateinit var dir: File
    private val historyFile get() = File(dir, "history.json")
    private val favoritesFile get() = File(dir, "favorites.json")

    /** One background thread for every disk write, so saves never block the screen and always land in order. */
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "trace-store").apply { isDaemon = true } }

    /** Writes [text] safely: a copy is written first and swapped in, and the previous file is kept as a backup. */
    private fun writeSafely(file: File, text: String) {
        io.execute {
            runCatching {
                if (file.exists()) file.copyTo(File(file.path + ".prev"), overwrite = true)
                val af = android.util.AtomicFile(file)
                val out = af.startWrite()
                try { out.write(text.toByteArray()); af.finishWrite(out) } catch (e: Exception) { af.failWrite(out); throw e }
            }
        }
    }

    /** Reads [file]; if it is missing or broken, falls back to the backup copy. */
    private fun <T> readSafely(file: File, parse: (String) -> List<T>): List<T> {
        val main = runCatching { parse(String(android.util.AtomicFile(file).readFully())) }.getOrNull()
        if (main != null) return main
        return runCatching { parse(File(file.path + ".prev").readText()) }.getOrDefault(emptyList())
    }

    private fun sha(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    val history = mutableStateListOf<HistoryItem>()
    val favorites = mutableStateListOf<Favorite>()

    private var appCtx: Context? = null

    fun init(ctx: Context) {
        if (::dir.isInitialized) return
        appCtx = ctx.applicationContext
        dir = File(ctx.filesDir, "store").apply { mkdirs() }
        history.clear(); history.addAll(readHistory())
        favorites.clear(); favorites.addAll(readFavorites())
        cleanOrphans()
    }

    /** Photos left behind (Trace closed during a 5-second undo, an old crash): any h_/f_ photo that no history
     *  entry or saved page uses is deleted, on the background thread. */
    private fun cleanOrphans() {
        val used = (history.mapNotNull { it.photoPath } + favorites.mapNotNull { it.thumbPath }).toSet()
        io.execute {
            runCatching {
                dir.listFiles()?.filter { f ->
                    f.isFile && (f.name.startsWith("h_") || f.name.startsWith("f_")) && f.name.endsWith(".jpg") &&
                        f.absolutePath !in used && System.currentTimeMillis() - f.lastModified() > 60_000
                }?.forEach { it.delete() }
            }
        }
    }

    // ---- History ----

    /** Records [q] and returns the new entry's id. */
    /** Incognito mode (mirrors Prefs.incognito): nothing is written to history. */
    var incognito by androidx.compose.runtime.mutableStateOf(false)
    /** Searches made since incognito was turned on (shown in the banner). */
    var incognitoCount by androidx.compose.runtime.mutableIntStateOf(0)

    fun addHistory(q: Query): String {
        if (incognito) { incognitoCount++; return "incognito-" + UUID.randomUUID() }
        val id = UUID.randomUUID().toString()
        val item = when (q) {
            is Query.Photo -> {
                // The same photo searched again moves its old entry to the top instead of adding a copy.
                val hash = sha(q.jpeg)
                sameHistoryPhoto(q.jpeg, hash)?.let { old ->
                    history.remove(old)
                    val moved = HistoryItem(old.id, System.currentTimeMillis(), old.photoPath, null, old.label, hash)
                    history.add(0, moved); saveHistory(); ids[q] = old.id
                    return old.id
                }
                val f = File(dir, "h_$id.jpg")
                val bytes = q.jpeg
                io.execute { runCatching { f.writeBytes(bytes) } }
                HistoryItem(id, System.currentTimeMillis(), f.absolutePath, null, null, hash)
            }
            is Query.Link -> {
                history.firstOrNull { it.link == q.url }?.let { removeHistory(it.id) }
                HistoryItem(id, System.currentTimeMillis(), null, q.url)
            }
        }
        history.add(0, item)
        ids[q] = id
        while (history.size > MAX_HISTORY) {
            val old = history.removeAt(history.lastIndex)
            old.photoPath?.let { path -> io.execute { File(path).delete() } }
        }
        saveHistory()
        return id
    }

    /** History id of a query searched in this run (to name it later from the results page). */
    private val ids = java.util.WeakHashMap<Query, String>()
    fun idOf(q: Query): String? = ids[q]

    /** An entry whose saved photo has exactly these bytes. Newer entries carry a hash; older ones fall back to a size + bytes check. */
    private fun sameHistoryPhoto(jpeg: ByteArray, hash: String): HistoryItem? = history.firstOrNull { h ->
        if (h.photoPath == null) return@firstOrNull false
        if (h.hash != null) return@firstOrNull h.hash == hash
        val f = File(h.photoPath)
        f.length() == jpeg.size.toLong() && runCatching { f.readBytes().contentEquals(jpeg) }.getOrDefault(false)
    }

    /** Photo searches that still have no name (made before naming existed). */
    fun unnamedPhotos(): List<HistoryItem> = history.filter { it.photoPath != null && it.label == null }.take(40)

    /** Give a photo search its on-device name. */
    fun setLabel(id: String, label: String) {
        val i = history.indexOfFirst { it.id == id }
        if (i < 0) return
        val h = history[i]
        history[i] = HistoryItem(h.id, h.time, h.photoPath, h.link, label, h.hash)
        saveHistory()
    }

    fun removeHistory(id: String) {
        val item = history.firstOrNull { it.id == id } ?: return
        history.remove(item)
        item.photoPath?.let { path -> io.execute { File(path).delete() } }
        saveHistory()
    }

    /** Remove an entry but keep its photo for a few seconds, so the deletion can be undone. */
    fun takeHistory(id: String): Pair<Int, HistoryItem>? {
        val i = history.indexOfFirst { it.id == id }
        if (i < 0) return null
        val item = history.removeAt(i)
        saveHistory()
        return i to item
    }

    fun putBackHistory(index: Int, item: HistoryItem) {
        history.add(index.coerceIn(0, history.size), item)
        saveHistory()
    }

    /** Delete the leftover photo of an entry whose removal was not undone. */
    fun dropFile(path: String?) {
        if (path == null) return
        if (history.none { it.photoPath == path } && favorites.none { it.thumbPath == path }) File(path).delete()
    }

    fun clearHistory() {
        val paths = history.mapNotNull { it.photoPath }
        io.execute { paths.forEach { File(it).delete() } }
        history.clear()
        saveHistory()
    }

    /** Rebuild the search from a history entry. */
    fun queryOf(item: HistoryItem): Query? {
        item.link?.let { return Query.Link(it) }
        val path = item.photoPath ?: return null
        val f = File(path)
        if (!f.exists()) return null
        val bytes = f.readBytes()
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        return Query.Photo(bytes, bmp.asImageBitmap())
    }

    // ---- Favorites ----

    fun collections(): List<String> = favorites.map { it.collection }.distinct()

    fun addFavorite(title: String, url: String, engine: Engine, collection: String, photo: Query.Photo?) {
        val id = UUID.randomUUID().toString()
        val thumb = photo?.let { p ->
            val f = File(dir, "f_$id.jpg")
            io.execute {
                runCatching {
                    val src = p.bitmap
                    val s = minOf(1f, 1280f / maxOf(src.width, src.height)) // big enough to search again later
                    val small = Bitmap.createScaledBitmap(src, (src.width * s).toInt().coerceAtLeast(1), (src.height * s).toInt().coerceAtLeast(1), true)
                    FileOutputStream(f).use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                }
            }
            f.absolutePath
        }
        favorites.add(0, Favorite(id, System.currentTimeMillis(), title, url, engine.title, collection, thumb))
        saveFavorites()
    }

    fun removeFavorite(id: String) {
        val fav = favorites.firstOrNull { it.id == id } ?: return
        favorites.remove(fav)
        fav.thumbPath?.let { File(it).delete() }
        saveFavorites()
    }

    /** Move a saved page into another collection (a new name makes a new collection). */
    fun moveFavorite(id: String, collection: String) {
        val i = favorites.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return
        val f = favorites[i]
        favorites[i] = Favorite(f.id, f.time, f.title, f.url, f.engine, collection.trim().ifEmpty { "Saved" }, f.thumbPath)
        saveFavorites()
    }

    /** Rename a whole collection. */
    fun renameCollection(old: String, new: String) {
        val n = new.trim().ifEmpty { return }
        favorites.forEachIndexed { i, f -> if (f.collection == old) favorites[i] = Favorite(f.id, f.time, f.title, f.url, f.engine, n, f.thumbPath) }
        saveFavorites()
    }

    fun takeFavorite(id: String): Pair<Int, Favorite>? {
        val i = favorites.indexOfFirst { it.id == id }
        if (i < 0) return null
        val fav = favorites.removeAt(i)
        saveFavorites()
        return i to fav
    }

    fun putBackFavorite(index: Int, fav: Favorite) {
        favorites.add(index.coerceIn(0, favorites.size), fav)
        saveFavorites()
    }

    /** The most recent search, for the "Last search" app shortcut. */
    fun lastQuery(): Query? = history.firstOrNull()?.let { queryOf(it) }

    // ---- Files ----

    private fun saveHistory() {
        val arr = JSONArray()
        history.forEach { h ->
            arr.put(JSONObject().put("id", h.id).put("time", h.time).put("photo", h.photoPath ?: "").put("link", h.link ?: "").put("label", h.label ?: "").put("hash", h.hash ?: ""))
        }
        writeSafely(historyFile, arr.toString())
        // The recent-searches widget redraws after the save (same background thread, so the photo is on disk).
        appCtx?.let { c -> io.execute { runCatching { RecentWidget.refresh(c) } } }
    }

    private fun readHistory(): List<HistoryItem> = readSafely(historyFile) { text ->
        val arr = JSONArray(text)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            HistoryItem(
                o.getString("id"), o.getLong("time"),
                o.optString("photo").ifEmpty { null }, o.optString("link").ifEmpty { null },
                o.optString("label").ifEmpty { null }, o.optString("hash").ifEmpty { null },
            )
        }
    }

    private fun saveFavorites() {
        val arr = JSONArray()
        favorites.forEach { f ->
            arr.put(
                JSONObject().put("id", f.id).put("time", f.time).put("title", f.title).put("url", f.url)
                    .put("engine", f.engine).put("collection", f.collection).put("thumb", f.thumbPath ?: "")
            )
        }
        writeSafely(favoritesFile, arr.toString())
    }

    private fun readFavorites(): List<Favorite> = readSafely(favoritesFile) { text ->
        val arr = JSONArray(text)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Favorite(
                o.getString("id"), o.getLong("time"), o.optString("title"), o.getString("url"),
                o.optString("engine"), o.optString("collection").ifEmpty { "Saved" }, o.optString("thumb").ifEmpty { null },
            )
        }
    }
}


/**
 * Opening a saved page. Engine result pages (Google Lens above all) only live inside the app's own session,
 * so a saved link opened in the browser shows an empty page. Instead the saved photo is searched again on
 * the same engine, inside the app. features.favoritesInApp = false goes back to opening the link.
 */
fun openFavorite(ctx: android.content.Context, fav: Favorite, nav: AppNav) {
    if (Flags.favoritesInApp) nav.openSaved(fav) else openInBrowser(ctx, fav.url)
}

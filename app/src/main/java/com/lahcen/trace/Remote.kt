package com.lahcen.trace

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A message shown on the home screen until dismissed (changed from the remote file). */
class Banner(val id: String, val text: String, val url: String?)

/** Everything that can be changed from config/remote.json, without a new APK. */
class RemoteConfig(
    val texts: Map<String, String> = emptyMap(),
    val engineOrder: List<Engine> = emptyList(),
    val hiddenEngines: Set<Engine> = emptySet(),
    /** Per engine: "upload" and/or "byUrl" address templates. {url} = image link, {ts} = time. */
    val engineUrls: Map<Engine, Map<String, String>> = emptyMap(),
    val features: Map<String, Boolean> = emptyMap(),
    val banner: Banner? = null,
    val latestBuild: Int = 0,
    val updateUrl: String? = null,
) {
    fun text(key: String, fallback: String): String = texts[key]?.takeIf { it.isNotBlank() } ?: fallback
    /** Read switches through [Flags], which holds every name and its default. */
    fun feature(key: String, default: Boolean): Boolean = features[key] ?: default
}

/**
 * Remote settings ("OTA"): the app reads config/remote.json from the GitHub repo on start and
 * when it comes back to the front, keeps the last copy for offline use, and applies changes live.
 */
object Remote {
    private const val URL_RAW = "https://raw.githubusercontent.com/MOUGUI01001100/trace/main/config/remote.json"
    private const val CACHE = "remote.json"
    private const val MIN_GAP_MS = 10 * 60 * 1000L

    var config by mutableStateOf(RemoteConfig())
        private set
    private var lastFetch = 0L

    /** Load the saved copy (instant, works offline). */
    fun load(ctx: Context) {
        runCatching { File(ctx.filesDir, CACHE).takeIf { it.exists() }?.readText()?.let { config = parse(it) } }
    }

    /** Fetch the latest file if it's been a while. Safe to call often. */
    suspend fun refresh(ctx: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastFetch < MIN_GAP_MS) return
        lastFetch = now
        val text = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL("$URL_RAW?t=${now / 60000}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    useCaches = false
                }
                try {
                    if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        } ?: return
        // A file written for newer builds ("minBuild" above this install) is ignored: the last good copy stays.
        val minBuild = runCatching { JSONObject(text).optInt("minBuild", 0) }.getOrDefault(0)
        if (minBuild > installedBuild(ctx)) return
        val parsed = runCatching { parse(text) }.getOrNull() ?: return
        config = parsed
        withContext(Dispatchers.IO) { runCatching { File(ctx.filesDir, CACHE).writeText(text) } }
    }

    private fun engine(name: String) = Engine.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }


    internal fun parse(text: String): RemoteConfig {
        val o = JSONObject(text)
        val texts = o.optJSONObject("texts")?.let { t -> t.keys().asSequence().associateWith { t.optString(it) } }.orEmpty()
        val order = o.optJSONArray("engineOrder")?.let { a -> (0 until a.length()).mapNotNull { engine(a.optString(it)) } }.orEmpty()
        val hidden = o.optJSONArray("hiddenEngines")?.let { a -> (0 until a.length()).mapNotNull { engine(a.optString(it)) }.toSet() }.orEmpty()
        val urls = o.optJSONObject("engineUrls")?.let { u ->
            u.keys().asSequence().mapNotNull { k ->
                val e = engine(k) ?: return@mapNotNull null
                val m = u.optJSONObject(k) ?: return@mapNotNull null
                // Only addresses on the engine's own site are accepted, so the file can't send searches elsewhere.
                e to m.keys().asSequence().associateWith { m.optString(it) }.filterValues { it.isNotBlank() && Safe.onHost(it, UrlParams.host(e.origin)) }
            }.toMap()
        }.orEmpty()
        val features = o.optJSONObject("features")?.let { f -> f.keys().asSequence().associateWith { f.optBoolean(it, true) } }.orEmpty()
        val banner = o.optJSONObject("banner")?.let { b ->
            val t = b.optString("text")
            if (t.isBlank()) null else Banner(b.optString("id", t.hashCode().toString()), t, b.optString("url").ifBlank { null }?.takeIf(Safe::isTrusted))
        }
        return RemoteConfig(
            texts = texts,
            engineOrder = order,
            hiddenEngines = hidden,
            engineUrls = urls,
            features = features,
            banner = banner,
            latestBuild = o.optInt("latestBuild", 0),
            updateUrl = o.optString("updateUrl").ifBlank { null }?.takeIf(Safe::isTrusted),
        )
    }
}

/**
 * What the remote file may point to. Links it shows (update, banner, crash report) must lead to Trace's own
 * GitHub pages, and engine addresses must stay on that engine's site, so an edited file can't send people
 * or photos anywhere else. It carries no code: the result readers are built into the app.
 */
object Safe {
    private const val REPO = "https://github.com/MOUGUI01001100/trace"
    fun isTrusted(url: String): Boolean = url == REPO || url.startsWith("$REPO/")
    fun onHost(url: String, host: String?): Boolean {
        if (!url.startsWith("https://") || host == null) return false
        val h = UrlParams.host(url) ?: return false
        val base = host.removePrefix("www.").removePrefix("lens.")
        return h == host || h.endsWith(".$base") || h == base
    }
}

/** This install's build number (GitHub run number), to compare with "latestBuild". */
fun installedBuild(ctx: Context): Int =
    runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode.toInt() }.getOrDefault(0)

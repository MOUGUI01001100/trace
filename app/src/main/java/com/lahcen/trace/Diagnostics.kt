package com.lahcen.trace

import android.content.Context
import android.os.Build
import android.os.SystemClock
import org.json.JSONArray

/**
 * What went wrong lately, and how fast the last searches were, kept on the phone only. Nothing is sent by itself:
 * Settings → "Report a problem" puts it in a ready report (links and long codes removed) the user can send.
 */
object Diagnostics {
    private const val MAX = 40
    private fun sp(ctx: Context) = ctx.getSharedPreferences("diagnostics", Context.MODE_PRIVATE)

    /** The app's context, for problems noted from code that has none (set when the app starts). */
    @Volatile var app: Context? = null

    /**
     * Like runCatching, but a failure isn't silent: it's kept in the problem list ("Report a problem" in
     * Settings), with where it happened and the kind of error, so a bug shows up instead of hiding.
     */
    inline fun <T> guard(where: String, block: () -> T): Result<T> = runCatching(block).onFailure { fail(where, it) }

    fun fail(where: String, e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) return
        app?.let { note(it, "$where: ${e.javaClass.simpleName}${e.message?.take(80)?.let { m -> " ($m)" } ?: ""}") }
    }

    /** Something didn't work: an engine showed no results, a site didn't open, a capture failed… */
    fun note(ctx: Context, what: String) = runCatching {
        val arr = JSONArray(sp(ctx).getString("problems", "[]"))
        val list = (0 until arr.length()).map { arr.getString(it) }.takeLast(MAX - 1) + "${java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.ROOT).format(java.util.Date())} $what"
        sp(ctx).edit().putString("problems", JSONArray(list).toString()).apply()
    }

    // ---- Speed of the last search: from Search to the first results of each engine ----
    private var started = 0L
    private val firsts = LinkedHashMap<String, Long>()
    fun searchStarted() { started = SystemClock.elapsedRealtime(); synchronized(firsts) { firsts.clear() } }
    fun firstResults(ctx: Context, engine: String) {
        if (started == 0L) return
        val ms = SystemClock.elapsedRealtime() - started
        val all = synchronized(firsts) { if (engine in firsts) return; firsts[engine] = ms; firsts.toMap() }
        sp(ctx).edit().putString("lastSpeed", all.entries.joinToString(", ") { "${it.key} ${"%.1f".format(it.value / 1000f)} s" }).apply()
        // Keep a short history of the fastest engine per search, to see trends.
        if (all.size == 1) {
            val h = JSONArray(sp(ctx).getString("speeds", "[]"))
            val l = (0 until h.length()).map { h.getLong(it) }.takeLast(19) + ms
            sp(ctx).edit().putString("speeds", JSONArray(l).toString()).apply()
        }
    }

    /** "1.8 s (last), 2.4 s (typical)" for Settings, or null before the first search. */
    fun speedSummary(ctx: Context): String? {
        val h = JSONArray(sp(ctx).getString("speeds", "[]"))
        if (h.length() == 0) return null
        val l = (0 until h.length()).map { h.getLong(it) }.sorted()
        val median = l[l.size / 2]
        return "%.1f s".format(median / 1000f)
    }

    fun report(ctx: Context): String = buildString {
        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        appendLine("Trace $version — problem report")
        appendLine("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Low-end mode: ${Perf.light(ctx)}")
        appendLine("Last search: ${sp(ctx).getString("lastSpeed", "—")}")
        appendLine()
        appendLine("Recent problems:")
        val arr = JSONArray(sp(ctx).getString("problems", "[]"))
        if (arr.length() == 0) appendLine("(none)") else for (i in arr.length() - 1 downTo 0) appendLine(arr.getString(i))
        CrashReports.pending(ctx)?.let { appendLine(); appendLine("Last crash:"); append(it.take(4000)) }
    }
}

/** Lighter work on low-end phones (little memory): fewer pictures compared, smaller previews. */
object Perf {
    @Volatile private var cached: Boolean? = null
    fun light(ctx: Context): Boolean = cached ?: run {
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val mem = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        (am.isLowRamDevice || mem.totalMem < 4L * 1024 * 1024 * 1024 || Runtime.getRuntime().availableProcessors() <= 4).also { cached = it }
    }
}

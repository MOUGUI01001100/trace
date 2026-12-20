package com.lahcen.trace

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The big public ad-blocking lists (EasyList, EasyPrivacy and AdGuard's base list, the same lists AdGuard and uBlock
 * Origin use), downloaded by the phone about once a week and kept as plain files. Only two kinds of rule are used,
 * because they are fast and safe:
 *  - "||ads.example.com^" (block that server, optionally only on other sites), checked with a hash lookup;
 *  - "site.com##.selector" (hide that box on that site only), added as CSS only on that site.
 * "@@||…" exceptions are honoured. Everything is data: nothing from a list ever runs as code.
 * features.filterLists = false turns it off; texts.filterListUrls (comma-separated) replaces the list addresses.
 */
object FilterLists {
    private val DEFAULT_URLS = listOf(
        "https://easylist.to/easylist/easylist.txt",
        "https://easylist.to/easylist/easyprivacy.txt",
        "https://filters.adtidy.org/extension/ublock/filters/2_without_easylist.txt",
    )
    private const val REFRESH_MS = 7L * 24 * 3600_000L
    private const val MAX_LIST_BYTES = 8 * 1024 * 1024

    @Volatile private var block: Set<String> = emptySet()
    @Volatile private var blockThird: Set<String> = emptySet()
    @Volatile private var allow: Set<String> = emptySet()
    @Volatile private var css: Map<String, String> = emptyMap()
    @Volatile var ruleCount = 0
        private set

    private fun dir(ctx: Context) = File(ctx.filesDir, "filters").apply { mkdirs() }

    /** Loads the saved lists (fast), then refreshes them in the background if they are a week old. Call off the main thread. */
    suspend fun start(ctx: Context) = withContext(Dispatchers.IO) {
        if (!Flags.filterLists) return@withContext
        runCatching { load(ctx) }
        val stamp = File(dir(ctx), "stamp")
        val age = System.currentTimeMillis() - (stamp.takeIf { it.exists() }?.lastModified() ?: 0L)
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        val unmetered = cm?.let { !it.isActiveNetworkMetered } ?: false
        if ((age > REFRESH_MS || block.isEmpty()) && unmetered) runCatching { refresh(ctx); load(ctx) }
    }

    private fun urls(): List<String> =
        Remote.config.text("filterListUrls", "").split(',').map { it.trim() }.filter { it.startsWith("https://") }.ifEmpty { DEFAULT_URLS }

    private fun download(url: String): String? {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000 }
        return try {
            if (c.responseCode != 200) null
            else c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    out.write(buf, 0, n); if (out.size() > MAX_LIST_BYTES) return null
                }
                out.toString("UTF-8")
            }
        } finally { c.disconnect() }
    }

    /** Downloads every list and boils it down to four small files. */
    private fun refresh(ctx: Context) {
        val b = HashSet<String>(); val t = HashSet<String>(); val a = HashSet<String>(); val c = HashMap<String, StringBuilder>()
        var any = false
        for (u in urls()) {
            val text = runCatching { download(u) }.getOrNull() ?: continue
            any = true
            parse(text, b, t, a, c)
        }
        if (!any) return
        val d = dir(ctx)
        File(d, "block.txt").writeText(b.joinToString("\n"))
        File(d, "third.txt").writeText(t.joinToString("\n"))
        File(d, "allow.txt").writeText(a.joinToString("\n"))
        File(d, "css.txt").writeText(c.entries.joinToString("\n") { (k, v) -> k + "\t" + v })
        File(d, "stamp").writeText(System.currentTimeMillis().toString())
    }

    private val HOST = Regex("""^[a-z0-9.-]+\.[a-z]{2,}$""")

    /** Picks the fast, safe rules out of a list's text (see the class comment). */
    internal fun parse(text: String, b: MutableSet<String>, t: MutableSet<String>, a: MutableSet<String>, c: MutableMap<String, StringBuilder>) {
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line[0] == '!' || line[0] == '[') return@forEach
            val cos = line.indexOf("##")
            if (cos > 0) {
                // Site-specific hiding only ("site.com,other.com##.ad-box"); no generic, scriptlet or "except" rules.
                val sel = line.substring(cos + 2)
                if (sel.isEmpty() || sel.startsWith("+js") || sel.contains(":-abp") || sel.contains(":has-text") || sel.contains("{") || sel.contains("}") || sel.contains("<")) return@forEach
                line.substring(0, cos).split(',').forEach { dom ->
                    val d = dom.trim().lowercase()
                    if (d.isNotEmpty() && !d.startsWith("~") && HOST.matches(d)) {
                        val sb = c.getOrPut(d) { StringBuilder() }
                        if (sb.length < 6000) { if (sb.isNotEmpty()) sb.append(','); sb.append(sel) }
                    }
                }
                return@forEach
            }
            if (line.contains("#@#") || line.contains("#?#") || line.contains("#$#")) return@forEach
            val exception = line.startsWith("@@")
            val rule = if (exception) line.substring(2) else line
            if (!rule.startsWith("||")) return@forEach
            val caret = rule.indexOf('^')
            if (caret < 0) return@forEach
            val host = rule.substring(2, caret).lowercase()
            if (!HOST.matches(host)) return@forEach
            val opts = rule.substring(caret + 1).removePrefix("|")
            when {
                exception -> if (opts.isEmpty() || opts.startsWith("$")) a += host
                opts.isEmpty() -> b += host
                opts == "\$third-party" || opts == "\$3p" -> t += host
                // Rules limited to some sites or file types are skipped: they need the full engine to be right.
            }
        }
    }

    private fun load(ctx: Context) {
        val d = dir(ctx)
        fun set(name: String) = File(d, name).takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }?.toHashSet() ?: emptySet<String>()
        val b = set("block.txt"); val t = set("third.txt"); val a = set("allow.txt")
        val c = File(d, "css.txt").takeIf { it.exists() }?.readLines()?.mapNotNull { l ->
            val i = l.indexOf('\t'); if (i <= 0) null else l.substring(0, i) to l.substring(i + 1)
        }?.toMap() ?: emptyMap()
        block = b; blockThird = t; allow = a; css = c
        ruleCount = b.size + t.size + c.size
    }

    /** Walks "a.b.example.com" → "b.example.com" → "example.com" against a set. */
    private fun hit(host: String, set: Set<String>): Boolean {
        if (set.isEmpty()) return false
        var h = host
        while (true) {
            if (h in set) return true
            val dot = h.indexOf('.')
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) return false
            h = h.substring(dot + 1)
        }
    }

    /** Whether a file from [host], asked for by a page of [pageSite], is an ad or tracker by these lists. */
    fun blocks(host: String, thirdParty: Boolean): Boolean {
        if (!Flags.filterLists) return false
        val h = host.lowercase().removePrefix("www.")
        if (hit(h, allow)) return false
        return hit(h, block) || (thirdParty && hit(h, blockThird))
    }

    /** CSS that hides this site's own ad boxes (from the lists' site rules), or null. */
    fun cssFor(site: String): String? {
        if (!Flags.filterLists || css.isEmpty()) return null
        val parts = ArrayList<String>()
        var h = site.lowercase().removePrefix("www.")
        while (true) {
            css[h]?.let { parts += it }
            val dot = h.indexOf('.')
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) break
            h = h.substring(dot + 1)
        }
        return if (parts.isEmpty()) null else parts.joinToString(",") + "{display:none!important}"
    }

    /** A script that adds [cssText] to the page as a style (the CSS goes in as a quoted string, never as code). */
    fun injectJs(cssText: String): String =
        "(function(){try{if(document.getElementById('trace-lists'))return;var s=document.createElement('style');s.id='trace-lists';" +
            "s.textContent=" + org.json.JSONObject.quote(cssText) + ";(document.head||document.documentElement).appendChild(s);}catch(e){}})()"
}

package com.lahcen.trace

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Page titles under each result, like Google Lens: the engine's own card text cleaned up, and when that is empty
 * or only noise ("Visit", the site's name...), the web page's real title read from the page itself.
 */
object PageTitles {
    private val cache = LruCache<String, String>(300)
    private val NOISE = Regex("^(log ?in|sign ?up|login.*|visit( site)?|visiter|image|images|photo|similar images|related|voir|more|plus|открыть|подробнее|перейти|زيارة|صورة)$", RegexOption.IGNORE_CASE)
    private val SIZE = Regex("""^\d{2,5}\s*[×xX]\s*\d{2,5}$""")
    private val PRICE = Regex("""(?:[$€£¥₹₽]|MAD|DH|Dhs|USD|EUR)\s?\d[\d\s.,]{0,9}\d|\d[\d\s.,]{0,9}\s?(?:€|\$|MAD|DH|Dhs|руб\.?|₽|zł|TL)""", RegexOption.IGNORE_CASE)

    /** The card's text without the site name, prices, "Visit" and leftovers; "" when nothing real is left. */
    fun clean(raw: String, site: String): String {
        var t = raw.replace(Regex("\\s+"), " ").trim()
        val bare = site.removePrefix("www.")
        val name = bare.substringBeforeLast('.').substringAfterLast('.')
        for (s in listOf(site, bare)) if (s.isNotBlank()) t = t.replace(s, "", ignoreCase = true)
        t = t.replace(PRICE, "").replace(Regex("^(visit|visiter)\\s+", RegexOption.IGNORE_CASE), "")
        t = t.trim(' ', '·', '|', '-', '–', '—', ':', '•', ',').trim()
        if (t.length < 4 || NOISE.matches(t) || SIZE.matches(t) || (name.length > 2 && t.equals(name, true))) return ""
        return t.take(140)
    }

    fun known(href: String): String? = cache.get(href)

    /** The page's own title (og:title, else <title>) from the first part of the page; "" when none. */
    suspend fun fetch(href: String, ua: String): String {
        cache.get(href)?.let { return it }
        val t = withContext(Dispatchers.IO) {
            runCatching {
                val c = (URL(href).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6_000; readTimeout = 8_000; instanceFollowRedirects = true
                    setRequestProperty("User-Agent", ua); setRequestProperty("Accept", "text/html")
                }
                if (c.contentType?.contains("html", true) == false) return@runCatching ""
                val head = c.inputStream.use { s ->
                    val buf = java.io.ByteArrayOutputStream(); val b = ByteArray(8192)
                    while (buf.size() < 96_000) { val n = s.read(b); if (n < 0) break; buf.write(b, 0, n); if (buf.toString().contains("</head>", true)) break }
                    buf.toString(Charsets.UTF_8.name())
                }
                // The page's own title can be just the site's name ("Instagram") or a login wall: none then.
                clean(fromHtml(head), URL(href).host)
            }.getOrDefault("")
        }
        cache.put(href, t)
        return t
    }

    internal fun fromHtml(html: String): String {
        val og = Regex("""<meta[^>]+(?:property|name)=["'](?:og:title|twitter:title)["'][^>]*content=["']([^"']+)""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
            ?: Regex("""<meta[^>]+content=["']([^"']+)["'][^>]*(?:property|name)=["']og:title""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1)
        val title = og ?: Regex("<title[^>]*>([^<]{2,300})</title>", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1) ?: return ""
        return unescape(title).replace(Regex("\\s+"), " ").trim().take(140)
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#039;", "'")
        .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: "" }
        .replace(Regex("&#x([0-9a-fA-F]+);")) { m -> m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: "" }
}

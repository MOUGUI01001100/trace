package com.lahcen.trace

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Small address helpers written without Android classes, so they run in plain unit tests.
 * They work on the text of the address and leave every other parameter exactly as it was.
 */
object UrlParams {
    private fun afterScheme(url: String) = url.substringAfter("://", url)

    /** "www.google.com" from "https://www.google.com/search?q=x" (lower case), or null. */
    fun host(url: String): String? {
        if (!url.contains("://")) return null
        return afterScheme(url).takeWhile { it != '/' && it != '?' && it != '#' }
            .substringAfterLast('@').substringBefore(':').lowercase().ifEmpty { null }
    }

    /** "/search" from "https://www.google.com/search?q=x". */
    fun path(url: String): String {
        val rest = afterScheme(url)
        val start = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (start < 0 || rest[start] != '/') return ""
        return rest.substring(start).takeWhile { it != '?' && it != '#' }
    }

    private fun split(url: String): Triple<String, List<String>, String> {
        val frag = url.substringAfter('#', "").let { if (it.isEmpty() && !url.contains('#')) "" else "#$it" }
        val noFrag = url.substringBefore('#')
        val base = noFrag.substringBefore('?')
        val query = noFrag.substringAfter('?', "")
        return Triple(base, query.split('&').filter { it.isNotEmpty() }, frag)
    }

    private fun dec(t: String) = runCatching { URLDecoder.decode(t, "UTF-8") }.getOrDefault(t)

    /** The decoded value of [key], or null when it isn't there. */
    fun get(url: String, key: String): String? =
        split(url).second.firstOrNull { dec(it.substringBefore('=')) == key }?.let { dec(it.substringAfter('=', "")) }

    /** [url] with [key] set to [value] (added at the end), or removed when [value] is null. */
    fun set(url: String, key: String, value: String?): String {
        val (base, params, frag) = split(url)
        val kept = params.filter { dec(it.substringBefore('=')) != key }
        val all = if (value == null) kept else kept + (URLEncoder.encode(key, "UTF-8") + "=" + URLEncoder.encode(value, "UTF-8"))
        return base + (if (all.isEmpty()) "" else "?" + all.joinToString("&")) + frag
    }
}

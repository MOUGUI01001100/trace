package com.lahcen.trace

/** One result in the "All" list, with the engines that found it (in the order they're shown). */
class Merged(val item: NativeItem, val engines: List<String>)

/**
 * Builds the "All" list from each engine's own list (plain Kotlin, unit-tested): the same page found by
 * several engines appears once, results found by more engines come first, and otherwise the engines take
 * turns (1st of each, then 2nd of each…) so no single engine fills the top.
 */
object Merge {
    /** Same page = same site and path (no "www.", query, fragment or trailing slash). */
    fun key(href: String): String {
        val host = UrlParams.host(href)?.removePrefix("www.")?.removePrefix("m.") ?: return href
        return host + UrlParams.path(href).trimEnd('/').lowercase()
    }

    /** A link straight to a picture file (…/photo.jpg) rather than a web page: tapping it would open only the image. */
    /** Hosts that only serve picture files (a "page" there opens just the image). */
    private val PICTURE_HOSTS = listOf("nocookie.net", "pinimg.com", "twimg.com", "fbcdn.net", "cdninstagram.com", "redd.it", "imgur.com",
        "googleusercontent.com", "ytimg.com", "tiktokcdn.com", "staticflickr.com", "media.tumblr.com", "wp.com", "cloudfront.net")
    private val PICTURE_HOST_START = Regex("^(static|media|img|images|image|cdn|pics?|photos?|thumbs?|i|pbs|preview)\\d*\\.")

    fun isPicture(href: String): Boolean {
        val p = UrlParams.path(href).lowercase()
        if (listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".avif", ".bmp", ".heic").any { p.endsWith(it) }) return true
        val host = runCatching { java.net.URI(href).host }.getOrNull()?.lowercase()?.removePrefix("www.") ?: return false
        if (PICTURE_HOSTS.any { host == it || host.endsWith(".$it") }) return true
        // media.shop.com/…, static.site.net/… with no web page in the path
        return PICTURE_HOST_START.containsMatchIn(host) && !p.endsWith(".html") && !p.endsWith(".htm") && !p.endsWith(".php")
    }

    /** "All" lists web pages only: results that are just a picture file are left out (they stay on the engine's page). */
    // Results with no web site (they link back into the engine itself, shown as "Image") are left out too.
    fun merge(lists: List<Pair<String, List<NativeItem>>>): List<Merged> = mergeAll(lists.map { (e, l) -> e to l.filterNot { isPicture(it.href) || it.site.isBlank() } })

    private fun mergeAll(lists: List<Pair<String, List<NativeItem>>>): List<Merged> {
        val order = LinkedHashMap<String, Pair<NativeItem, MutableList<String>>>()
        val firstSeen = HashMap<String, Int>()
        val longest = lists.maxOfOrNull { it.second.size } ?: 0
        var turn = 0
        for (rank in 0 until longest) for ((engine, list) in lists) {
            val item = list.getOrNull(rank) ?: continue
            val k = key(item.href)
            val hit = order[k]
            if (hit == null) { order[k] = item to mutableListOf(engine); firstSeen[k] = turn++ }
            else if (engine !in hit.second) {
                hit.second += engine
                // Keep the entry with a price or a title if the first one lacked it.
                if ((hit.first.price.isBlank() && item.price.isNotBlank()) || (hit.first.title.isBlank() && item.title.isNotBlank()))
                    order[k] = item to hit.second
            }
        }
        return order.entries
            .sortedWith(compareByDescending<Map.Entry<String, Pair<NativeItem, MutableList<String>>>> { it.value.second.size }.thenBy { firstSeen[it.key] })
            .map { e -> Merged(e.value.first, e.value.second.sortedBy { name -> lists.indexOfFirst { it.first == name } }) }
    }

    /**
     * "All" sorted by likeness to your photo. [sim]: picture address → similarity (0…1, from [Similar]);
     * [same]: addresses that are copies of your photo. Copies first, then the most alike (a result found by
     * several engines gets a small push); results not compared yet keep their place after those.
     * Returns the list and how many at its top count as close matches: similarity ≥ [threshold], or copies,
     * but at least [minClose] (so a picture with few close matches still shows a page of results).
     * With nothing compared (no model), the list is unchanged and every result counts as close.
     */
    /**
     * "All" by likeness to your photo. Exact copies first; then a blend of how alike the picture is *compared with
     * the other results* (the picture model scores most pictures fairly high, so the raw number alone lifts flyers
     * and screenshots) and where the engines themselves placed it (Lens's own order is good), plus a little for
     * results several engines agree on. Gives the order and the pictures that count as close matches
     * (copies, plus clearly-above-average likeness; at least [minClose]); all of them when nothing could be compared.
     */
    fun rank(merged: List<Merged>, sim: Map<String, Float>, same: Set<String>, threshold: Float, minClose: Int = 12, engineTop: Map<String, Int> = emptyMap()): Pair<List<Merged>, Set<String>> {
        val vals = merged.mapNotNull { sim[it.item.img] }
        if (vals.isEmpty() && merged.none { it.item.img in same }) return merged to merged.map { it.item.img }.toSet()
        val lo = vals.minOrNull() ?: 0f; val hi = vals.maxOrNull() ?: 1f
        val n = merged.size.coerceAtLeast(1)
        fun rel(img: String) = sim[img]?.let { if (hi - lo < 0.02f) 0.5f else (it - lo) / (hi - lo) } ?: 0f
        // Looks most like your photo first. Each engine's own best matches (its top 3) get a push, so the best
        // result of every engine sits near the top; the engines' mixed-up order matters only a little.
        fun top(img: String) = when (engineTop[img]) { 0 -> 1f; 1 -> 0.7f; 2 -> 0.45f; else -> 0f }
        val score = merged.withIndex().associate { (i, m) ->
            m to (if (m.item.img in same) 2f else 0f) + 0.72f * rel(m.item.img) + 0.10f * (1f - i.toFloat() / n) +
                0.14f * top(m.item.img) + 0.04f * minOf(m.engines.size - 1, 2)
        }
        val order = merged.sortedByDescending { score[it] }
        val mean = if (vals.isEmpty()) 1f else vals.average().toFloat()
        val sd = if (vals.size < 2) 0f else kotlin.math.sqrt(vals.map { (it - mean) * (it - mean) }.average()).toFloat()
        val cut = maxOf(threshold, mean + 0.25f * sd)
        val close = order.filter { it.item.img in same || (sim[it.item.img] ?: -1f) >= cut }.map { it.item.img }.toMutableSet()
        order.take(minClose).forEach { close += it.item.img }
        return order to close
    }
}

/** Prices read from shop results ("4,95 €", "$12.99", "MAD 1 250,00"), to put the cheapest first. */
object Prices {
    /** The currency (the non-digit part, e.g. "€", "$", "MAD") and the amount, or null if there is no number. */
    fun parse(text: String): Pair<String, Double>? {
        val m = Regex("""\d[\d\s.,\u00A0\u202F']*""").find(text) ?: return null
        var n = m.value.replace(Regex("""[\s\u00A0\u202F']"""), "").trimEnd('.', ',')
        val lastDot = n.lastIndexOf('.'); val lastComma = n.lastIndexOf(',')
        n = when {
            lastDot >= 0 && lastComma >= 0 -> if (lastComma > lastDot) n.replace(".", "").replace(',', '.') else n.replace(",", "")
            // "4,95" is a decimal comma; "1,250" (three digits after) is a thousands separator.
            lastComma >= 0 -> if (n.length - lastComma - 1 == 3 && n.count { it == ',' } >= 1 && !n.startsWith("0,")) n.replace(",", "") else n.replace(',', '.')
            lastDot >= 0 && n.count { it == '.' } > 1 -> n.replace(".", "")
            else -> n
        }
        val amount = n.toDoubleOrNull() ?: return null
        val currency = text.replace(m.value, " ").replace(Regex("""[\s\u00A0\u202F]+"""), " ").trim().uppercase()
        return currency to amount
    }

    /** Cheapest first: the most common currency leads (sorted by amount), then the others; unreadable prices last. */
    fun <T> cheapestFirst(items: List<T>, price: (T) -> String): List<T> {
        val parsed = items.map { it to parse(price(it)) }
        val main = parsed.mapNotNull { it.second?.first }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        return parsed.sortedWith(compareBy<Pair<T, Pair<String, Double>?>>(
            { if (it.second == null) 2 else if (it.second!!.first == main) 0 else 1 },
            { it.second?.second ?: Double.MAX_VALUE },
        )).map { it.first }
    }
}

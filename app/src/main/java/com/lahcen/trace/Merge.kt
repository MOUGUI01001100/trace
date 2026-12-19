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
    fun isPicture(href: String): Boolean =
        UrlParams.path(href).lowercase().let { p -> listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".avif", ".bmp", ".heic").any { p.endsWith(it) } }

    /** "All" lists web pages only: results that are just a picture file are left out (they stay on the engine's page). */
    fun merge(lists: List<Pair<String, List<NativeItem>>>): List<Merged> = mergeAll(lists.map { (e, l) -> e to l.filterNot { isPicture(it.href) } })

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
    fun rank(merged: List<Merged>, sim: Map<String, Float>, same: Set<String>, threshold: Float, minClose: Int = 12): Pair<List<Merged>, Int> {
        val scored = merged.filter { it.item.img in sim || it.item.img in same }
        if (scored.isEmpty()) return merged to merged.size
        fun score(m: Merged) = (sim[m.item.img] ?: 0f) + 0.03f * (m.engines.size - 1) + if (m.item.img in same) 1f else 0f
        val sorted = scored.sortedByDescending { score(it) }
        val rest = merged.filter { it.item.img !in sim && it.item.img !in same }
        val close = sorted.count { it.item.img in same || (sim[it.item.img] ?: 0f) >= threshold }
        return (sorted + rest) to maxOf(close, minOf(minClose, sorted.size))
    }
}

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

    fun merge(lists: List<Pair<String, List<NativeItem>>>): List<Merged> {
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
}

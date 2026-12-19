package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Test

class MergeTest {
    private fun r(href: String, price: String = "") = NativeItem(href, "img:$href", "t", UrlParams.host(href) ?: "", price)

    @Test fun samePageOnceAndFirst() {
        val out = Merge.merge(listOf(
            "Google" to listOf(r("https://a.com/x"), r("https://shop.ma/p/1?ref=g")),
            "Bing" to listOf(r("https://www.shop.ma/p/1/", "99 MAD"), r("https://b.com/y")),
        ))
        assertEquals(3, out.size)
        assertEquals("shop.ma/p/1", Merge.key(out[0].item.href))
        assertEquals(listOf("Google", "Bing"), out[0].engines)
        assertEquals("99 MAD", out[0].item.price) // the copy with a price is kept
    }

    @Test fun enginesTakeTurns() {
        val out = Merge.merge(listOf(
            "Google" to listOf(r("https://g1.com/"), r("https://g2.com/")),
            "Bing" to listOf(r("https://b1.com/")),
        ))
        assertEquals(listOf("g1.com", "b1.com", "g2.com"), out.map { Merge.key(it.item.href) })
    }
}

class KeepOrderTest {
    private fun r(h: String) = NativeItem(h, "i$h", "", "")
    @Test fun shownResultsKeepTheirPlace() {
        val out = keepOrder(listOf(r("a"), r("b")), listOf(r("c"), r("b"), r("a"), r("d")))
        assertEquals(listOf("a", "b", "c", "d"), out.map { it.href })
    }
}

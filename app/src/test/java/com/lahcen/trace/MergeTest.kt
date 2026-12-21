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

class RankTest {
    private fun m(img: String, vararg engines: String) = Merged(NativeItem(img = img, href = "https://$img.com/p", title = img, site = "$img.com"), engines.toList())

    @Test fun mostAlikeFirstAndCloseCount() {
        val list = listOf(m("a", "Bing"), m("b", "Google"), m("c", "Yandex"), m("d", "Google"))
        val (order, close) = Merge.rank(list, mapOf("a" to 0.2f, "b" to 0.9f, "c" to 0.7f), emptySet(), threshold = 0.6f, minClose = 1)
        org.junit.Assert.assertEquals(listOf("b", "c", "a", "d"), order.map { it.item.img })
        org.junit.Assert.assertEquals(setOf("b", "c"), close)
    }

    @Test fun copiesOnTopAndNoModelKeepsOrder() {
        val list = listOf(m("a", "Bing"), m("b", "Google"))
        org.junit.Assert.assertEquals("a", Merge.rank(list, mapOf("a" to 0.1f, "b" to 0.9f), setOf("a"), 0.6f).first.first().item.img)
        val (same, close) = Merge.rank(list, emptyMap(), emptySet(), 0.6f)
        org.junit.Assert.assertEquals(list, same); org.junit.Assert.assertEquals(setOf("a", "b"), close)
    }
}

class RankPriorTest {
    private fun m(img: String) = Merged(NativeItem(img = img, href = "https://$img.com/p", title = img, site = "$img.com"), listOf("Google"))
    @Test fun flyerDoesNotJumpTheEnginesBestMatch() {
        // Raw scores all high and close together: the engine's own first result keeps its place.
        val list = listOf(m("jar"), m("x1"), m("x2"), m("flyer"))
        val (order, _) = Merge.rank(list, mapOf("jar" to 0.80f, "x1" to 0.70f, "x2" to 0.70f, "flyer" to 0.81f), emptySet(), 0.62f)
        org.junit.Assert.assertEquals("jar", order.first().item.img)
    }
}

class PictureLinkTest {
    @Test fun pictureFilesLeftOut() {
        val page = NativeItem("https://www.dm.de/p/1635250", "https://i/1", "t", "dm.de")
        val pic = NativeItem("https://media.dm-static.com/images/a.JPG?w=600", "https://i/2", "t", "media.dm-static.com")
        org.junit.Assert.assertTrue(Merge.isPicture(pic.href))
        org.junit.Assert.assertFalse(Merge.isPicture(page.href))
        org.junit.Assert.assertEquals(listOf(page.href), Merge.merge(listOf("Yandex" to listOf(pic, page))).map { it.item.href })
    }
}

class AdBlockTest {
    @Test fun blocksAdServersNotSites() {
        org.junit.Assert.assertTrue(AdBlock.blocks("securepubads.g.doubleclick.net"))
        org.junit.Assert.assertFalse(AdBlock.blocks("www.googletagmanager.com")) // sites load their own features through it
        org.junit.Assert.assertTrue(AdBlock.blocks("cdn.taboola.com"))
        org.junit.Assert.assertFalse(AdBlock.blocks("www.jumia.ma"))
        org.junit.Assert.assertFalse(AdBlock.blocks("fonts.googleapis.com"))
        org.junit.Assert.assertFalse(AdBlock.blocks("www.google.com"))
        org.junit.Assert.assertFalse(AdBlock.blocks("net"))
        org.junit.Assert.assertFalse(AdBlock.blocks(null))
    }
}


class PageTitleTest {
    @org.junit.Test fun cleansCardText() {
        org.junit.Assert.assertEquals("Nike Air Max 90 Sneakers", PageTitles.clean("Nike Air Max 90 Sneakers · nike.com $120", "nike.com"))
        org.junit.Assert.assertEquals("", PageTitles.clean("Visit", "example.com"))
        org.junit.Assert.assertEquals("", PageTitles.clean("example.com", "example.com"))
    }
    @org.junit.Test fun readsPageTitle() {
        org.junit.Assert.assertEquals("Tom & Jerry", PageTitles.fromHtml("<head><title>Tom &amp; Jerry</title></head>"))
        org.junit.Assert.assertEquals("OG one", PageTitles.fromHtml("<meta property=\"og:title\" content=\"OG one\"><title>x</title>"))
    }
}

class PictureHostTest {
    @Test fun pictureHostsLeftOut() {
        org.junit.Assert.assertTrue(Merge.isPicture("https://static.wikia.nocookie.net/x/images/a/ab/Dream/revision/latest?cb=1"))
        org.junit.Assert.assertTrue(Merge.isPicture("https://media.neimanmarcus.com/f_auto/01/abc"))
        org.junit.Assert.assertFalse(Merge.isPicture("https://www.telanganatoday.com/opinion-achieving-self-sufficiency"))
        org.junit.Assert.assertFalse(Merge.isPicture("https://www.instagram.com/p/abc/"))
        org.junit.Assert.assertEquals("", PageTitles.clean("1080×1920", "tiktok.com"))
    }
}

class PricesTest {
    @org.junit.Test fun parsesCommonFormats() {
        org.junit.Assert.assertEquals(4.95, Prices.parse("4,95 €")!!.second, 0.001)
        org.junit.Assert.assertEquals(12.99, Prices.parse("$12.99")!!.second, 0.001)
        org.junit.Assert.assertEquals(1250.0, Prices.parse("MAD 1 250,00")!!.second, 0.001)
        org.junit.Assert.assertEquals(1250.0, Prices.parse("$1,250")!!.second, 0.001)
        org.junit.Assert.assertEquals(1234.5, Prices.parse("1.234,50 €")!!.second, 0.001)
        org.junit.Assert.assertNull(Prices.parse("Free"))
    }
    @org.junit.Test fun cheapestFirstKeepsMainCurrencyFirst() {
        val sorted = Prices.cheapestFirst(listOf("9,99 €", "$3.00", "4,95 €", "", "5 €")) { it }
        org.junit.Assert.assertEquals(listOf("4,95 €", "5 €", "9,99 €", "$3.00", ""), sorted)
    }
}

class NameFromTitlesTest {
    @org.junit.Test
    fun sharedPhraseBecomesTheName() {
        val titles = listOf(
            "Char-Griller Super Pro® Charcoal Grill", "33 Best Charcoal Grills From 2025: Buying Guide",
            "KEYO GRILL 537 SQ in Charcoal Grill with Adjustable Height", "Royal Gourmet 30 Barrel Charcoal Grill with Wood",
            "Types Of Grills - Pizza Oven", "Dakota Fields 90cm W Charcoal Grill",
        )
        org.junit.Assert.assertEquals("Charcoal Grill", nameFromTitles(titles))
    }

    @org.junit.Test
    fun tooFewPagesGivesNoName() {
        org.junit.Assert.assertNull(nameFromTitles(listOf("Red shoe", "Blue car")))
    }
}

class NameFromWordTest {
    @org.junit.Test
    fun sharedBrandWordBecomesTheName() {
        val titles = listOf("Say Goodbye to Unpleasant Body Odor with MYCODERME", "IBERMA – MYCODERME", "Mycoderme poudre 30g",
            "MYCODERME 1% nitrate", "Sudocrem cream")
        org.junit.Assert.assertEquals("Mycoderme", nameFromTitles(titles))
    }
}

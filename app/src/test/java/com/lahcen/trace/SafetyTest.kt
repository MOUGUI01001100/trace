package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The rules that keep config/remote.json harmless, and the cookie-banner script's modes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafetyTest {
    @Test fun onlyTraceRepoLinksAreTrusted() {
        assertTrue(Safe.isTrusted("https://github.com/MOUGUI01001100/trace"))
        assertTrue(Safe.isTrusted("https://github.com/MOUGUI01001100/trace/releases"))
        assertFalse(Safe.isTrusted("https://github.com/MOUGUI01001100/trace-evil"))
        assertFalse(Safe.isTrusted("https://evil.example/https://github.com/MOUGUI01001100/trace"))
    }

    @Test fun engineAddressesStayOnTheirSite() {
        assertTrue(Safe.onHost("https://www.bing.com/images/search?q=1", "www.bing.com"))
        assertTrue(Safe.onHost("https://lens.google.com/upload", "lens.google.com"))
        assertFalse(Safe.onHost("http://www.bing.com/images", "www.bing.com")) // not https
        assertFalse(Safe.onHost("https://bing.com.evil.example/", "www.bing.com"))
    }

    @Test fun remoteFileCantSendSearchesOrPeopleElsewhere() {
        val c = Remote.parse(
            """{"engineUrls":{"BING":{"upload":"https://evil.example/u","byUrl":"https://www.bing.com/images/search?q={url}"}},
               "banner":{"id":"b","text":"Hi","url":"https://evil.example"},"updateUrl":"https://evil.example/apk",
               "features":{"ads":false},"texts":{"copyMatch":"0.9"}}""",
        )
        assertEquals(setOf("byUrl"), c.engineUrls[Engine.BING]?.keys)
        assertNull(c.banner?.url)
        assertNull(c.updateUrl)
        assertFalse(c.feature("ads", true))
        assertEquals("0.9", c.text("copyMatch", "0.88"))
    }

    @Test fun cookieScriptModes() {
        assertTrue(unlockPageJs("refuse").contains("var mode='refuse'"))
        assertTrue(unlockPageJs("leave").contains("var mode='leave'"))
        // Nothing but letters reaches the script.
        assertTrue(unlockPageJs("x';alert(1);'").contains("var mode='xalert'"))
    }

    @Test fun adPathsOnlyForOtherSites() {
        fun u(x: String) = android.net.Uri.parse(x)
        assertTrue(AdBlock.blocksUrl(u("https://cdn.example-ads.io/pagead/show.js"), "news.example.com"))
        assertFalse(AdBlock.blocksUrl(u("https://www.avito.ma/ads/12345"), "avito.ma")) // a site's own "ads" pages
        assertFalse(AdBlock.blocksUrl(u("https://static.avito.ma/pagead/x.js"), "avito.ma"))
        assertTrue(AdBlock.blocksUrl(u("https://c.amazon-adsystem.com/aax2/apstag.js"), "jumia.ma"))
        assertFalse(AdBlock.blocksUrl(u("https://fonts.gstatic.com/s/inter.woff2"), "jumia.ma"))
    }

    @Test fun redirectAdsAreCaught() {
        assertEquals("shop.co.uk", AdBlock.siteKey("m.shop.co.uk"))
        assertEquals("dm.de", AdBlock.siteKey("img.dm.de"))
        assertEquals("jumia.com.ma", AdBlock.siteKey("www.jumia.com.ma"))
        assertTrue(AdBlock.isHijack("news.example.com", "win-prize.xyz", hasGesture = false, isRedirect = false))
        assertFalse(AdBlock.isHijack("news.example.com", "www.example.com", hasGesture = false, isRedirect = false))
        assertFalse(AdBlock.isHijack("news.example.com", "other.org", hasGesture = true, isRedirect = false)) // your tap
        assertFalse(AdBlock.isHijack("t.co", "site.com", hasGesture = false, isRedirect = true)) // a server redirect
    }

    @Test fun filterListParsingKeepsOnlySafeRules() {
        val b = HashSet<String>(); val t = HashSet<String>(); val a = HashSet<String>(); val c = HashMap<String, StringBuilder>()
        FilterLists.parse("""
            ! comment
            ||ads.example.net^
            ||tracker.example.org^${'$'}third-party
            ||cdn.example.com^${'$'}script,domain=foo.com
            @@||good.example.net^
            news.example.com##.ad-box
            ~other.com##.x
            example.com##+js(nobab)
            ##.generic-ad
            evil.com##a{background:url(x)}
        """.trimIndent(), b, t, a, c)
        assertEquals(setOf("ads.example.net"), b)
        assertEquals(setOf("tracker.example.org"), t)
        assertEquals(setOf("good.example.net"), a)
        assertEquals(".ad-box", c["news.example.com"].toString())
        assertFalse(c.containsKey("evil.com"))
        assertFalse(c.containsKey("example.com"))
    }
}

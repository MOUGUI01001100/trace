package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SafeSearchTest {
    private fun safe(url: String, level: Int) = safeSearchUrl(url, level, ::defaultSafeSpec)

    @Test fun googleStrictAndOff() {
        assertEquals("https://www.google.com/search?q=cat&safe=active", safe("https://www.google.com/search?q=cat", 0))
        assertEquals("https://www.google.com/search?q=cat&safe=off", safe("https://www.google.com/search?q=cat&safe=active", 2))
    }

    @Test fun moderateAddsNothing() {
        assertNull(safe("https://www.google.com/search?q=cat", 1))
        assertNull(safe("https://www.bing.com/images/search?q=cat", 1))
    }

    @Test fun alreadySetMeansNoReload() {
        assertNull(safe("https://www.bing.com/images/search?q=cat&adlt=strict", 0))
        assertNull(safe("https://yandex.com/images/search?rpt=imageview&family=no", 2))
    }

    @Test fun otherSitesAreLeftAlone() {
        assertNull(safe("https://www.jumia.ma/catalog/?q=shoe", 0))
        assertNull(safe("https://www.google.com/maps?q=cat", 0))
    }
}

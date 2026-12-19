package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlParamsTest {
    @Test fun hostAndPath() {
        assertEquals("www.google.com", UrlParams.host("https://www.google.com/search?q=cat"))
        assertEquals("/search", UrlParams.path("https://www.google.com/search?q=cat"))
        assertEquals("yandex.com", UrlParams.host("https://Yandex.com:443/images/search"))
        assertEquals("", UrlParams.path("https://bing.com?q=1"))
        assertNull(UrlParams.host("not a link"))
    }

    @Test fun getDecodes() {
        assertEquals("red shoe", UrlParams.get("https://a.com/s?q=red+shoe&x=1", "q"))
        assertEquals("1", UrlParams.get("https://a.com/s?q=a&x=1#top", "x"))
        assertNull(UrlParams.get("https://a.com/s?q=a", "safe"))
    }

    @Test fun setReplacesAndKeepsTheRest() {
        assertEquals("https://a.com/s?q=a&safe=active", UrlParams.set("https://a.com/s?safe=off&q=a", "safe", "active"))
        assertEquals("https://a.com/s?safe=active", UrlParams.set("https://a.com/s", "safe", "active"))
        assertEquals("https://a.com/s?q=a#frag", UrlParams.set("https://a.com/s?q=a&udm=48#frag", "udm", null))
        assertEquals("https://a.com/s", UrlParams.set("https://a.com/s?udm=48", "udm", null))
    }
}

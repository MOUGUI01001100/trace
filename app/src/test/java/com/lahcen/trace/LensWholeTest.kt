package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LensWholeTest {
    private val whole = "CAIqDAoCCAcSAggiGAAgATojChYNAAAAPxUAAAA_HQAAgD8lAACAPzABEIAIGL0FJQAAgD8"
    private val part = "CAIqDAoCCAcSAggiGAAgATojChYNMzMzPxWamZk-HZqZGT8lAAAAPzABEIAIGL0FJQAAgD8"
    private fun url(v: String) = "https://www.google.com/search?lns_surface=26&hl=en&udm=26&vsint=$v&vsrid=abc&lns_mode=un&vsdim=1024,701#frag"

    @Test fun wholeStaysAsIs() {
        assertTrue(LensWhole.isWhole(url(whole)))
        assertNull(LensWhole.rewrite(url(whole)))
    }

    @Test fun partBecomesWhole() {
        assertFalse(LensWhole.isWhole(url(part)))
        val r = LensWhole.rewrite(url(part))
        assertNotNull(r)
        assertTrue(LensWhole.isWhole(r!!))
        // Everything else in the message and the address is kept: it becomes exactly the whole-photo form.
        assertEquals(url(whole), r)
    }

    @Test fun otherPagesUntouched() {
        assertNull(LensWhole.rewrite("https://www.google.com/search?q=cats"))
        assertNull(LensWhole.rewrite("https://www.bing.com/images/search?vsint=$part"))
        assertNull(LensWhole.rewrite(url("!!notbase64")))
        assertEquals("abc", LensWhole.searchId(url(part)))
    }
}

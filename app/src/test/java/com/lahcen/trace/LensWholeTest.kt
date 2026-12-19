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

    // Real vsrid values from one Lens search (Dec 2026): the first results page (step 2) and the page after
    // Lens's box drag (step 4, new request id). Same search, so the same key.
    private val rid2 = "CPKBrfTcjumDtgEQAhgBIiQ0MjQ4OTYxMS1mNDExLTQ1YzctYmJiZS1iZWUwY2QyYzI5Y2EyggEiAnJhKBhCdAoubGZlLWR1bW15OjEzZDQ0ZTM4LTRjOGUtNDEzMS1iNjdjLTY0NmExZTEyZDBkMxJCCkAvYm5zL3JhL2JvcmcvcmEvYm5zL2xlbnMtZnJvbnRlbmQtYXBpL3Byb2QubGVucy1mcm9udGVuZC1hcGkvMjc0WgQKAnJhOLvr-oWr4JgD"
    private val rid4 = "CPKBrfTcjumDtgEQBBgBIiQ2OTE4RTNGOS00MTBCLTQ4NUMtQjU4My1FMUQzNEJDRTM2QTAyggEiAnJhKBhCdAoubGZlLWR1bW15OjEzZDQ0ZTM4LTRjOGUtNDEzMS1iNjdjLTY0NmExZTEyZDBkMxJCCkAvYm5zL3JhL2JvcmcvcmEvYm5zL2xlbnMtZnJvbnRlbmQtYXBpL3Byb2QubGVucy1mcm9udGVuZC1hcGkvMjc0WgQKAnJhOLvr-oWr4JgD"
    private fun lens(rid: String) = "https://www.google.com/search?vsrid=$rid&vsint=$whole&udm=26&lns_mode=un&vsdim=800,600&lsessionid=x&hl=en"

    @Test fun stepAndSearchOfLensAddress() {
        assertEquals(2L, LensWhole.step(lens(rid2)))
        assertEquals(4L, LensWhole.step(lens(rid4)))
        assertNotNull(LensWhole.searchKey(lens(rid2)))
        assertEquals(LensWhole.searchKey(lens(rid2)), LensWhole.searchKey(lens(rid4)))
        assertNull(LensWhole.step("https://www.google.com/search?q=cats"))
        assertNull(LensWhole.searchKey("https://www.bing.com/images/search?vsrid=$rid2&vsint=$whole"))
        assertNull(LensWhole.step(lens("!!notbase64")))
    }

    @Test fun pageScriptAsksOnlyOnFirstStep() {
        // The script itself checks the step and answers at once; it must not contain Kotlin templates gone wrong.
        assertTrue(LensWhole.JS.contains("stepF.v!==2n"))
        assertTrue(LensWhole.JS.contains("lens.google.com/processimage"))
        assertFalse(Regex("""\$\{|\$[A-Za-z]""").containsMatchIn(LensWhole.JS))
    }

    @Test fun otherPagesUntouched() {
        assertNull(LensWhole.rewrite("https://www.google.com/search?q=cats"))
        assertNull(LensWhole.rewrite("https://www.bing.com/images/search?vsint=$part"))
        assertNull(LensWhole.rewrite(url("!!notbase64")))
        assertEquals("abc", LensWhole.searchId(url(part)))
    }
}

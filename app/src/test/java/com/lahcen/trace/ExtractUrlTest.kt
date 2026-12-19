package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExtractUrlTest {
    @Test fun findsTheLink() {
        assertEquals("https://x.com/a.jpg", extractUrl("look at this https://x.com/a.jpg nice"))
        assertNull(extractUrl("no link here"))
    }
}

package com.lahcen.trace

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReportsTest {
    @Test fun scrubRemovesLinksAndQueries() {
        val raw = "java.lang.IllegalStateException: failed https://lens.google.com/search?vsrid=abc123&q=secret\n" +
            "  at com.lahcen.trace.Results.start(Results.kt:12)\n  content://media/external/images/media/42"
        val out = CrashReports.scrub(raw)
        assertFalse(out.contains("secret"))
        assertFalse(out.contains("lens.google.com"))
        assertFalse(out.contains("media/42"))
        assertTrue(out.contains("Results.kt:12"))
    }
}

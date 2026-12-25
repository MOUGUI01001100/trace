package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Test

class CleanTitleTest {
    @Test fun serverErrorsAreDropped() {
        assertEquals("", cleanTitle("307 Temporary Redirect"))
        assertEquals("", cleanTitle("403 Forbidden"))
        assertEquals("", cleanTitle("HTTP/1.1 404 Not Found"))
        assertEquals("", cleanTitle("Just a moment..."))
    }

    @Test fun realTitlesStay() {
        assertEquals("Meta Quest 3 512 Go Blanc | UltraPC", cleanTitle("Meta Quest 3 512 Go Blanc | UltraPC"))
        assertEquals("2024 Olympics", cleanTitle("2024 Olympics"))
        assertEquals("404 Shoes", cleanTitle("404 Shoes"))
    }
}

package com.lahcen.trace

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoodNameTest {
    @Test fun keepsRealNames() {
        assertTrue(goodName("Medicube TXA Serum"))
        assertTrue(goodName("LU Petit Écolier"))
    }
    @Test fun dropsSizesAndGenericWords() {
        assertFalse(goodName("(30 ml)"))
        assertFalse(goodName("15%"))
        assertFalse(goodName("30 ml"))
        assertFalse(goodName("Product"))
    }
}

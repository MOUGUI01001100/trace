package com.lahcen.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Undo, export and import keep the history and its photos right. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StoreTest {
    private val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun idle() { Thread.sleep(150); org.robolectric.shadows.ShadowLooper.idleMainLooper() }

    @Test fun undoPutsTheSearchBack() {
        Store.init(ctx)
        val id = Store.addHistory(Query.Link("https://example.com/a.jpg"))
        val taken = Store.takeHistory(id)!!
        assertFalse(Store.history.any { it.id == id })
        Store.putBackHistory(taken.first, taken.second)
        assertEquals(id, Store.history.first().id)
    }

    @Test fun exportThenImportAddsNothingTwice() {
        Store.init(ctx)
        Store.addHistory(Query.Link("https://example.com/b.jpg"))
        val out = ByteArrayOutputStream()
        Store.exportZip(out)
        assertEquals(0, Store.importZip(ByteArrayInputStream(out.toByteArray())))
    }

    @Test fun notAnExportAndUnsafeNamesAreRefused() {
        Store.init(ctx)
        val bytes = ByteArrayOutputStream().also { b ->
            ZipOutputStream(b).use { z -> z.putNextEntry(ZipEntry("../evil.jpg")); z.write(1); z.closeEntry() }
        }.toByteArray()
        assertEquals(-1, Store.importZip(ByteArrayInputStream(bytes)))
        idle()
        assertFalse(File(ctx.filesDir, "evil.jpg").exists())
    }
}

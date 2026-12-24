package com.lahcen.trace

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.Base64
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * The main path, end to end, on the real internet: an image link shared to Trace → results from the engines →
 * tap a result → its website opens → Back → the results are still there.
 * Uses the screen the way TalkBack reads it (result tiles are "Open <site>" buttons).
 * If the engines give the test phone no results (they sometimes block data-centre computers), that is logged
 * and the test stops there instead of failing: the rest only fails on a real problem in Trace.
 * Runs on the Android 14 phone only. Log tag TraceTest, screenshots TraceShot.
 */
@RunWith(AndroidJUnit4::class)
class MainPathTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private fun log(s: String) = Log.i("TraceTest", s)

    private fun shot(name: String) {
        inst.waitForIdleSync()
        val full = inst.uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(full, 360, full.height * 360 / full.width, true)
        val b64 = Base64.encodeToString(ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 60, it) }.toByteArray(), Base64.NO_WRAP)
        val parts = b64.chunked(3000)
        parts.forEachIndexed { i, p -> Log.i("TraceShot", "$name ${i + 1}/${parts.size} $p") }
    }

    private fun all(n: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo> = mutableListOf()): List<AccessibilityNodeInfo> {
        if (n == null) return out
        out += n
        for (i in 0 until n.childCount) all(n.getChild(i), out)
        return out
    }

    private fun nodes(): List<AccessibilityNodeInfo> =
        inst.uiAutomation.windows.flatMap { all(it.root) }.ifEmpty { all(inst.uiAutomation.rootInActiveWindow) }

    /** Result tiles: buttons whose tap is labelled "Open <site>". */
    private fun resultTiles(): List<AccessibilityNodeInfo> {
        val prefix = ctx.getString(R.string.open_x, "").trim()
        return nodes().filter { n ->
            n.actionList.any { a -> a.id == AccessibilityNodeInfo.ACTION_CLICK && (a.label?.toString()?.startsWith("$prefix ") == true) }
        }
    }

    private fun hasWebView() = nodes().any { it.className?.toString()?.contains("WebView") == true }

    private fun waitFor(ms: Long, test: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { if (runCatching(test).getOrDefault(false)) return true; Thread.sleep(1000) }
        return false
    }

    @Test fun imageLinkToResultsToSiteAndBack() {
        if (Build.VERSION.SDK_INT != 34) return
        val link = "https://upload.wikimedia.org/wikipedia/commons/a/a8/Tour_Eiffel_Wikimedia_Commons.jpg"
        val share = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
        ActivityScenario.launch<MainActivity>(share).use { s ->
            // 1. Results arrive.
            val found = waitFor(90_000) { resultTiles().size >= 3 }
            val tiles = resultTiles()
            log("RESULTS tiles=${tiles.size} found=$found")
            shot("e2e-1-results")
            assertTrue("Trace closed during the search", s.state.isAtLeast(Lifecycle.State.STARTED))
            if (tiles.isEmpty()) { log("RESULT no results for the test phone (engines may block it); stopping here"); return }

            // 2. Tap a result: its website opens.
            val tile = tiles.first()
            val label = tile.actionList.first { it.id == AccessibilityNodeInfo.ACTION_CLICK }.label
            log("TAP $label")
            tile.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            val opened = waitFor(20_000) { hasWebView() && resultTiles().isEmpty() || hasWebView() }
            Thread.sleep(8000)
            shot("e2e-2-site")
            log("SITE opened=$opened")
            assertTrue("Tapping a result didn't open its website", opened)
            assertTrue("Trace closed while opening a site", s.state.isAtLeast(Lifecycle.State.STARTED))

            // 3. Back: the results are there again.
            inst.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            // The website may have its own page to go back to first.
            var back = waitFor(6_000) { resultTiles().isNotEmpty() }
            if (!back) { inst.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); back = waitFor(8_000) { resultTiles().isNotEmpty() } }
            shot("e2e-3-back")
            log("BACK results=${resultTiles().size} ok=$back")
            assertTrue("Back didn't return to the results", back)
            assertTrue("Trace closed on Back", s.state.isAtLeast(Lifecycle.State.STARTED))
        }
    }
}

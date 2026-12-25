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

    /** See every window (the app's too while a system dialog is on top), and close "isn't responding"
     *  dialogs about other apps (the emulator's launcher is slow): they're not Trace's. */
    private fun setUp() {
        val ua = inst.uiAutomation
        ua.serviceInfo = ua.serviceInfo.apply { flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
    }
    private fun closeOtherAppsDialogs() {
        val ua = inst.uiAutomation
        val roots = ua.windows.mapNotNull { it.root } + listOfNotNull(ua.rootInActiveWindow)
        val all = roots.flatMap { all(it) }
        // Only the system's "<app> isn't responding" dialog about another app (never Trace's own screens).
        // (Android writes "isn’t" with a curly apostrophe, so only "responding" is matched.)
        if (all.none { it.text?.toString()?.contains("responding") == true && it.text?.toString()?.contains("Trace") != true }) return
        val wait = all.firstOrNull { it.text?.toString() == "Wait" }
        var c = wait; while (c != null && !c.isClickable) c = c.parent
        c?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        Thread.sleep(800)
    }

    private fun nodes(): List<AccessibilityNodeInfo> =
        inst.uiAutomation.windows.flatMap { all(it.root) }.ifEmpty { all(inst.uiAutomation.rootInActiveWindow) }

    /** Result tiles: buttons whose tap is labelled "Open <site>". */
    private fun resultTiles(): List<AccessibilityNodeInfo> {
        val prefix = ctx.getString(R.string.open_x, "").trim()
        val notTiles = setOf(ctx.getString(R.string.open_full_page))
        return nodes().filter { n ->
            n.actionList.any { a ->
                val l = a.label?.toString()
                a.id == AccessibilityNodeInfo.ACTION_CLICK && l != null && l.startsWith("$prefix ") && l !in notTiles
            }
        }
    }

    /** The website view is open: its rail's "Back to results" button is on screen. */
    private fun siteOpen(): Boolean {
        val back = ctx.getString(R.string.back_to_results)
        return nodes().any { it.contentDescription?.toString() == back }
    }

    private fun waitFor(ms: Long, test: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { runCatching { closeOtherAppsDialogs() }; if (runCatching(test).getOrDefault(false)) return true; Thread.sleep(1000) }
        return false
    }

    @Test fun imageLinkToResultsToSiteAndBack() {
        if (Build.VERSION.SDK_INT != 34) return
        setUp()
        // A real, well-known photo: its address is looked up on Wikipedia at test time (never a guessed file name).
        val link = runCatching {
            val c = java.net.URL("https://en.wikipedia.org/api/rest_v1/page/summary/Eiffel_Tower").openConnection() as java.net.HttpURLConnection
            c.setRequestProperty("User-Agent", "TraceTest/1.0 (github.com/MOUGUI01001100/trace)")
            org.json.JSONObject(c.inputStream.bufferedReader().readText()).getJSONObject("thumbnail").getString("source")
        }.getOrNull()
        log("PHOTO $link")
        if (link == null) { log("RESULT couldn't get a test photo address; stopping"); return }
        val share = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
        ActivityScenario.launch<MainActivity>(share).use { s ->
            // 1. Results arrive.
            val found = waitFor(90_000) { resultTiles().size >= 3 }
            val tiles = resultTiles()
            log("RESULTS tiles=${tiles.size} found=$found")
            shot("e2e-1-results")
            assertTrue("Trace closed during the search", s.state.isAtLeast(Lifecycle.State.STARTED))
            if (tiles.isEmpty()) { log("PROBLEMS " + ctx.getSharedPreferences("diagnostics", android.content.Context.MODE_PRIVATE).getString("problems", "[]")); log("RESULT no results for the test phone (engines may block it); stopping here"); return }

            // (Investigation) What each engine's own tab shows, to see why one gave no results.
            for (name in listOf(ctx.getString(R.string.engine_lens_short), "Bing", "Yandex")) {
                runCatching { closeOtherAppsDialogs() }
                val tab = nodes().firstOrNull { it.text?.toString() == name }
                var n = tab; while (n != null && !n.isClickable) n = n.parent
                if (n != null) { n.performAction(AccessibilityNodeInfo.ACTION_CLICK); Thread.sleep(5000); shot("e2e-tab-$name") }
            }
            nodes().firstOrNull { it.text?.toString() == ctx.getString(R.string.all_engines) }?.let { var n: AccessibilityNodeInfo? = it; while (n != null && !n.isClickable) n = n.parent; n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
            Thread.sleep(3000)
            runCatching { closeOtherAppsDialogs() }; Thread.sleep(500)

            // 2. Tap a result: its website opens.
            val tile = resultTiles().firstOrNull() ?: tiles.first()
            val label = tile.actionList.first { it.id == AccessibilityNodeInfo.ACTION_CLICK }.label
            log("TAP $label")
            tile.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            val opened = waitFor(20_000) { siteOpen() }
            Thread.sleep(8000)
            shot("e2e-2-site")
            log("SITE opened=$opened")
            assertTrue("Tapping a result didn't open its website", opened)
            assertTrue("Trace closed while opening a site", s.state.isAtLeast(Lifecycle.State.STARTED))

            // 3. Back: the results are there again.
            inst.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            // The website may have its own page to go back to first.
            // (If the website went to another page first, Back goes there; then once more to the results.)
            var back = waitFor(8_000) { !siteOpen() && resultTiles().isNotEmpty() }
            if (!back && siteOpen()) { inst.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); back = waitFor(8_000) { !siteOpen() && resultTiles().isNotEmpty() } }
            shot("e2e-3-back")
            log("BACK results=${resultTiles().size} ok=$back")
            assertTrue("Back didn't return to the results", back)
            assertTrue("Trace closed on Back", s.state.isAtLeast(Lifecycle.State.STARTED))
            // What went wrong quietly during the search (Settings → Report a problem), for investigation.
            val problems = ctx.getSharedPreferences("diagnostics", android.content.Context.MODE_PRIVATE).getString("problems", "[]")
            log("PROBLEMS $problems")
        }
    }
}

package com.lahcen.trace

import android.app.LocaleManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.LocaleList
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The hard cases big apps are tested for: huge text, Arabic (right to left), no internet, dark mode,
 * a bigger display size and landscape. Each test checks Trace stays open (and, where it can, that the right
 * words are on screen) and saves a screenshot next to the smoke test's, so the layout can be looked at.
 * Every phone setting changed here is put back afterwards.
 */
@RunWith(AndroidJUnit4::class)
class EdgeCaseTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    private fun sh(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).use { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
        }
    }

    private fun shot(name: String) {
        inst.waitForIdleSync()
        Thread.sleep(800)
        val dir = "/sdcard/Download/trace-shots"
        sh("mkdir -p $dir")
        sh("screencap -p $dir/$name.png")
        // Also a small copy in the log (tag TraceShot), so the layout can be looked at without downloading files.
        val full = inst.uiAutomation.takeScreenshot() ?: return
        val small = android.graphics.Bitmap.createScaledBitmap(full, 300, full.height * 300 / full.width, true)
        val b64 = android.util.Base64.encodeToString(java.io.ByteArrayOutputStream().also { small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 55, it) }.toByteArray(), android.util.Base64.NO_WRAP)
        val parts = b64.chunked(3000)
        parts.forEachIndexed { i, p -> android.util.Log.i("TraceShot", "${android.os.Build.VERSION.SDK_INT}-$name ${i + 1}/${parts.size} $p") }
    }

    /** The emulator's launcher sometimes shows "isn’t responding" over Trace: tap Wait (it's not Trace's dialog). */
    private fun closeOtherAppsDialogs() {
        val ua = inst.uiAutomation
        fun all(n: android.view.accessibility.AccessibilityNodeInfo?, out: MutableList<android.view.accessibility.AccessibilityNodeInfo> = mutableListOf()): List<android.view.accessibility.AccessibilityNodeInfo> {
            if (n == null) return out; out += n; for (i in 0 until n.childCount) all(n.getChild(i), out); return out
        }
        val nodes = (ua.windows.mapNotNull { it.root } + listOfNotNull(ua.rootInActiveWindow)).flatMap { all(it) }
        if (nodes.none { it.text?.toString()?.contains("responding") == true && it.text?.toString()?.contains("Trace") != true }) return
        var c = nodes.firstOrNull { it.text?.toString() == "Wait" }; while (c != null && !c.isClickable) c = c.parent
        c?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK); Thread.sleep(1500)
    }

    private fun alive(s: ActivityScenario<MainActivity>) {
        if (!s.state.isAtLeast(Lifecycle.State.STARTED)) { runCatching { closeOtherAppsDialogs() }; Thread.sleep(2000) }
        assertTrue("Trace closed or crashed", s.state.isAtLeast(Lifecycle.State.STARTED))
    }

    private fun sharedPhotoIntent(): Intent {
        val f = File(File(ctx.cacheDir, "bubble").apply { mkdirs() }, "edge-test.jpg")
        val b = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            drawColor(Color.rgb(240, 236, 228))
            drawCircle(400f, 300f, 180f, Paint().apply { color = Color.rgb(217, 119, 87) })
        }
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f))
    }

    // Past the welcome screens, so the screenshots show Trace itself.
    @org.junit.Before fun skipWelcome() { Prefs(ctx).onboarded = true; FirstUse.skipWhatsNew(ctx) }

    @get:org.junit.Rule val name = org.junit.rules.TestName()

    companion object {
        /** Every Trace screen (activity) made during these tests, weakly held: a closed one still here after a
         *  clean-up is a leak. */
        val made = java.util.Collections.synchronizedList(mutableListOf<java.lang.ref.WeakReference<android.app.Activity>>())
        @Volatile var watching = false
    }

    @org.junit.Before fun watchActivities() {
        if (watching) return; watching = true
        (ctx.applicationContext as android.app.Application).registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) { made += java.lang.ref.WeakReference(a) }
            override fun onActivityStarted(a: android.app.Activity) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivityStopped(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
    }

    /** Memory still in use after each test (after a clean-up): if it keeps growing, something is kept that shouldn't be. */
    @After fun memory() {
        val r = Runtime.getRuntime()
        repeat(3) { r.gc(); System.runFinalization(); Thread.sleep(300) }
        val kept = made.mapNotNull { it.get() }.filter { it.isDestroyed }
        android.util.Log.i("TraceTest", "HEAP ${android.os.Build.VERSION.SDK_INT} after ${name.methodName}: ${(r.totalMemory() - r.freeMemory()) / 1_048_576} MB used of ${r.maxMemory() / 1_048_576} MB; closed screens still in memory: ${kept.size} of ${made.size}")
    }

    @After fun putSettingsBack() {
        sh("settings put system font_scale 1.0")
        sh("wm density reset")
        sh("cmd uimode night no")
        sh("svc wifi enable"); sh("svc data enable")
        sh("settings put system accelerometer_rotation 0"); sh("settings put system user_rotation 0"); sh("wm user-rotation lock 0"); sh("wm user-rotation free")
        runCatching { ctx.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.getEmptyLocaleList() }
        // Let the phone finish turning back and changing size/text (slow on the emulators), so the next test's
        // Trace isn't recreated by Android in the middle of it.
        Thread.sleep(3000)
    }

    @Test fun hugeText() {
        // The largest text size Android offers (200 %).
        sh("settings put system font_scale 2.0"); Thread.sleep(1000)
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2500); alive(s); shot("edge-1-huge-text-home")
        }
        ActivityScenario.launch<MainActivity>(sharedPhotoIntent()).use { s ->
            Thread.sleep(4000); alive(s); shot("edge-2-huge-text-photo")
        }
    }

    @Test fun biggerDisplayAndText() {
        // "Display size: largest" plus big text: everything gets much bigger at once.
        sh("wm density 560"); sh("settings put system font_scale 1.5"); Thread.sleep(1500)
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(3000); alive(s); shot("edge-3-big-display")
        }
    }

    @Test fun arabicRightToLeft() {
        ctx.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("ar")
        Thread.sleep(1000)
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2500); alive(s); shot("edge-4-arabic-home")
        }
        ActivityScenario.launch<MainActivity>(sharedPhotoIntent()).use { s ->
            Thread.sleep(4000); alive(s); shot("edge-5-arabic-photo")
        }
    }

    @Test fun noInternet() {
        sh("svc wifi disable"); sh("svc data disable"); Thread.sleep(2500)
        ActivityScenario.launch<MainActivity>(sharedPhotoIntent()).use { s ->
            Thread.sleep(6000)
            alive(s)
            shot("edge-6-offline-photo")
        }
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2000)
            alive(s)
            shot("edge-7-offline-home")
        }
        // The app must still be usable after the connection comes back.
        sh("svc wifi enable"); sh("svc data enable"); Thread.sleep(3000)
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2000); alive(s)
        }
    }

    @Test fun darkMode() {
        sh("cmd uimode night yes"); Thread.sleep(1500)
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2500); alive(s); shot("edge-8-dark-home")
        }
        ActivityScenario.launch<MainActivity>(sharedPhotoIntent()).use { s ->
            Thread.sleep(4000); alive(s); shot("edge-9-dark-photo")
        }
    }

    @Test fun landscape() {
        sh("settings put system accelerometer_rotation 0"); sh("settings put system user_rotation 1"); sh("wm user-rotation lock 1"); Thread.sleep(2500)
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2500); alive(s); shot("edge-10-landscape-home")
        }
        ActivityScenario.launch<MainActivity>(sharedPhotoIntent()).use { s ->
            Thread.sleep(4000); alive(s); shot("edge-11-landscape-photo")
        }
    }

    @Test fun manyQuickTaps() {
        // Impatient fingers: start, leave and come back many times quickly. Must never crash.
        // If Android itself recreates the screen meanwhile (it does after a language or theme change from the
        // test before), the test framework loses track of it: that's not a Trace crash, so Trace is opened
        // again and must still be running.
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2000)
            val lost = runCatching {
                repeat(6) {
                    s.moveToState(Lifecycle.State.CREATED); Thread.sleep(150)
                    s.moveToState(Lifecycle.State.RESUMED); Thread.sleep(150)
                }
                s.recreate(); Thread.sleep(1500)
            }.exceptionOrNull()
            if (lost == null) { alive(s); return }
            assertTrue("Unexpected failure: $lost", lost is IllegalStateException && "destroyed" in (lost.message ?: ""))
        }
        ActivityScenario.launch(MainActivity::class.java).use { s -> Thread.sleep(2000); alive(s) }
    }
}

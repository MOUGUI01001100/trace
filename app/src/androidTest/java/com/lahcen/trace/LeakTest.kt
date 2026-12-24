package com.lahcen.trace

import android.app.LocaleManager
import android.os.LocaleList
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Investigation: closed Trace screens stayed in memory for a while on the big Android 15 phone (about 50 MB
 * each). This opens and closes a few screens the way the edge-case tests do, then asks LeakCanary what still
 * holds them, and writes its answer to the log (tag TraceTest). It never fails the build.
 */
@RunWith(AndroidJUnit4::class)
class LeakTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    @Test fun whatKeepsClosedScreens() {
        if (android.os.Build.VERSION.SDK_INT != 35) return
        Prefs(ctx).onboarded = true; FirstUse.skipWhatsNew(ctx)
        repeat(2) { ActivityScenario.launch(MainActivity::class.java).use { Thread.sleep(2500) } }
        ctx.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags("ar")
        Thread.sleep(1000)
        ActivityScenario.launch(MainActivity::class.java).use { Thread.sleep(2500) }
        ctx.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.getEmptyLocaleList()
        Thread.sleep(2000)
        val result = runCatching { leakcanary.LeakAssertions.assertNoLeaks() }.exceptionOrNull()
        if (result == null) Log.i("TraceTest", "LEAKS none found")
        else (result.message ?: result.toString()).lines().take(120).forEach { Log.i("TraceTest", "LEAKS $it") }
    }
}

package com.lahcen.trace

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How long Trace takes to start from cold (as Android measures it: "TotalTime"), three times, plus the
 * time of each start-up step that the debug build logs (tag TraceStart). Written to the log (tag TraceTest),
 * nothing is asserted: emulators are slow, the numbers are for comparing builds.
 */
@RunWith(AndroidJUnit4::class)
class StartupTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private fun sh(cmd: String): String = inst.uiAutomation.executeShellCommand(cmd).use { fd ->
        android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    @Test fun coldStartTimes() {
        val pkg = inst.targetContext.packageName
        // Past the welcome screens, so this measures home.
        Prefs(inst.targetContext).onboarded = true; FirstUse.skipWhatsNew(inst.targetContext)
        val times = mutableListOf<String>()
        repeat(3) { i ->
            sh("am force-stop $pkg"); Thread.sleep(1500)
            sh("logcat -c")
            val out = sh("am start -W -n $pkg/.MainActivity")
            val total = Regex("TotalTime: (\\d+)").find(out)?.groupValues?.get(1) ?: "?"
            Thread.sleep(4000)
            val steps = sh("logcat -d -s TraceStart:I").lines().filter { "TraceStart" in it }.joinToString(" | ") { it.substringAfter("TraceStart: ") }
            Log.i("TraceTest", "START ${android.os.Build.VERSION.SDK_INT} run ${i + 1}: total ${total} ms; $steps")
            times += total
        }
        sh("am force-stop $pkg")
        Log.i("TraceTest", "START ${android.os.Build.VERSION.SDK_INT} cold starts: ${times.joinToString(", ")} ms")
    }
}

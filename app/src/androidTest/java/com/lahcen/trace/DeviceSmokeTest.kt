package com.lahcen.trace

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The real app on emulated phones (small, normal, large; several Android versions), run by devices.yml.
 * Each test also saves a screenshot to /sdcard/Download/trace-shots, which the workflow attaches, so every
 * screen can be checked on every phone size without having those phones.
 */
@RunWith(AndroidJUnit4::class)
class DeviceSmokeTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext

    private fun shot(name: String) {
        inst.waitForIdleSync()
        Thread.sleep(800)
        val dir = "/sdcard/Download/trace-shots"
        inst.uiAutomation.executeShellCommand("mkdir -p $dir").close()
        inst.uiAutomation.executeShellCommand("screencap -p $dir/$name.png").close()
        Thread.sleep(500)
    }

    private fun alive(s: ActivityScenario<MainActivity>) =
        assertTrue("Trace closed or crashed", s.state.isAtLeast(Lifecycle.State.STARTED))

    @Test fun startsAndShowsFirstScreen() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2500)
            alive(s)
            shot("1-start")
        }
    }

    @Test fun survivesTurningAndComingBack() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(1500)
            s.recreate(); Thread.sleep(1000)
            s.moveToState(Lifecycle.State.CREATED); s.moveToState(Lifecycle.State.RESUMED)
            Thread.sleep(1000)
            alive(s)
            shot("2-after-recreate")
        }
    }

    @Test fun opensASharedPhoto() {
        // A simple colourful test picture, shared to Trace like from the gallery.
        val f = File(File(ctx.cacheDir, "bubble").apply { mkdirs() }, "shared-test.jpg")
        val b = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            drawColor(Color.rgb(240, 236, 228))
            drawCircle(400f, 300f, 180f, Paint().apply { color = Color.rgb(217, 119, 87) })
            drawRect(120f, 420f, 680f, 500f, Paint().apply { color = Color.rgb(40, 40, 40) })
        }
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        val i = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f))
        ActivityScenario.launch<MainActivity>(i).use { s ->
            Thread.sleep(4000)
            alive(s)
            shot("3-shared-photo")
        }
    }
}

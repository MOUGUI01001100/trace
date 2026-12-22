package com.lahcen.trace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Pictures of the main screens at 100 %, 150 % and 200 % text, in English and Arabic (right to left), saved to
 * app/build/screens and kept by CI as the "screens" artifact, so cut-off words and wrong-way layouts are seen
 * without a phone. A screen that crashes fails the check.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @After fun reset() { Locale.setDefault(Locale.ENGLISH) }

    private fun shot(name: String, scale: Float, arabic: Boolean, onboarded: Boolean, night: Boolean = false) {
        RuntimeEnvironment.setFontScale(scale)
        if (arabic) { Locale.setDefault(Locale("ar")); RuntimeEnvironment.setQualifiers("+ar-ldrtl") }
        if (night) RuntimeEnvironment.setQualifiers("+night")
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("trace_prefs", Context.MODE_PRIVATE).edit().putBoolean("onboarded", onboarded).commit()
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        repeat(6) { ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS) } // let springs and fades settle
        val v = c.get().window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // A small copy for a quick look in the CI log.
        val small = Bitmap.createScaledBitmap(b, 411, b.height * 411 / b.width, true)
        File(dir, "small").mkdirs()
        File(dir, "small/$name.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }
        c.pause().stop().destroy()
    }

    @Test fun welcome_en_100() = shot("welcome_en_100", 1f, false, false)
    @Test fun welcome_en_200() = shot("welcome_en_200", 2f, false, false)
    @Test fun welcome_ar_150() = shot("welcome_ar_150", 1.5f, true, false)
    @Test fun home_en_100() = shot("home_en_100", 1f, false, true)
    @Test fun home_en_100_dark() = shot("home_en_100_dark", 1f, false, true, night = true)
    @Test fun home_en_150() = shot("home_en_150", 1.5f, false, true)
    @Test fun home_en_200() = shot("home_en_200", 2f, false, true)
    @Test fun home_ar_100() = shot("home_ar_100", 1f, true, true)
    @Test fun home_ar_200() = shot("home_ar_200", 2f, true, true)
}

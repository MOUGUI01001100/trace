package com.lahcen.trace

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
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

/** Trace's results list with sample results (pictures made in the test), at 100 % and 200 % text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ResultsScreensTest {
    private fun pic(i: Int): String {
        val b = Bitmap.createBitmap(120, 90 + (i % 3) * 40, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); val p = android.graphics.Paint()
        p.shader = android.graphics.LinearGradient(0f, 0f, 120f, 160f, 0xFF000000.toInt() or (i * 0x3355AA and 0xFFFFFF), 0xFFF4F1EA.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 120f, 200f, p)
        val out = java.io.ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
    }

    private fun shot(name: String, scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("trace_prefs", Context.MODE_PRIVATE).edit().putBoolean("onboarded", true).commit()
        val sites = listOf("amazon.com", "pinterest.com", "reddit.com", "etsy.com", "ebay.com", "lu.fr", "walmart.com", "instagram.com")
        val items = (0 until 8).map { i -> NativeItem("https://${sites[i]}/item/$i", pic(i), "Sample result title number ${i + 1} with a longer name", sites[i], if (i % 3 == 0) "$${19 + i}.99" else "") }
        // Trace's start-up sets up its stores and style; then a plain activity shows only the results list.
        Robolectric.buildActivity(MainActivity::class.java).setup().also { ShadowLooper.idleMainLooper() }.pause().stop().destroy()
        val c = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup()
        c.get().setContent {
            androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme()) {
                Box(Modifier.fillMaxSize()) {
                    NativeResultsView(Engine.BING, items, "test", onOpenFull = {}, onOpenItem = {})
                }
            }
        }
        repeat(10) { ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); Thread.sleep(150) } // pictures decode off the main thread
        val v = c.get().window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        val dir = File("build/screens/small").apply { mkdirs() }
        File(dir.parentFile, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val small = Bitmap.createScaledBitmap(b, 411, b.height * 411 / b.width, true)
        File(dir, "$name.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }
        c.pause().stop().destroy()
    }

    @Test fun results_en_100() = shot("results_en_100", 1f)
    @Test fun results_en_200() = shot("results_en_200", 2f)
}


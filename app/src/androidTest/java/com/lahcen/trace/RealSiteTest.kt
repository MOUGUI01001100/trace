package com.lahcen.trace

import android.graphics.Bitmap
import android.os.Build
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * A real Pinterest pin, opened the way Trace's website view opens it (same browser settings and page cleaner),
 * and once without the cleaner to compare. Checks no dark see-through layer is left over the page.
 * Results and small screenshots are written to the log (tag TraceTest), which devices.yml prints.
 * Runs on the Android 14 phone only (one run is enough; it needs the internet).
 */
@RunWith(AndroidJUnit4::class)
class RealSiteTest {
    private val inst = InstrumentationRegistry.getInstrumentation()

    private fun log(s: String) = Log.i("TraceTest", s)

    private fun js(wv: WebView, code: String): String {
        val done = CountDownLatch(1); var out = ""
        inst.runOnMainSync { wv.evaluateJavascript(code) { r -> out = r ?: ""; done.countDown() } }
        done.await(10, TimeUnit.SECONDS)
        return out
    }

    private fun load(wv: WebView, url: String, waitMs: Long) {
        inst.runOnMainSync { wv.loadUrl(url) }
        Thread.sleep(waitMs)
    }

    /** A small screenshot, printed to the log in pieces (TraceShot name i/n data). */
    private fun shot(name: String) {
        inst.waitForIdleSync()
        val full = inst.uiAutomation.takeScreenshot() ?: return
        val w = 360; val h = full.height * w / full.width
        val small = Bitmap.createScaledBitmap(full, w, h, true)
        val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 60, it) }.toByteArray()
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val parts = b64.chunked(3000)
        parts.forEachIndexed { i, p -> Log.i("TraceShot", "$name ${i + 1}/${parts.size} $p") }
    }

    /** What covers the middle of the screen: full-screen see-through layers, and whether the page can scroll. */
    private val VEIL_CHECK = """(function(){var vw=innerWidth,vh=innerHeight,veils=[];
      [[0.5,0.5],[0.25,0.3],[0.75,0.7],[0.5,0.85]].forEach(function(p){var st=document.elementsFromPoint(vw*p[0],vh*p[1]);
        for(var i=0;i<st.length&&i<10;i++){var e=st[i];if(e===document.body||e===document.documentElement)break;
          var s=getComputedStyle(e);if(s.position!=='fixed'&&s.position!=='absolute')continue;
          var r=e.getBoundingClientRect();if(r.width<vw*0.9||r.height<vh*0.85)continue;
          var m=/rgba?\(([^)]+)\)/.exec(s.backgroundColor||''),a=0;if(m){var q=m[1].split(',');a=q.length>3?parseFloat(q[3]):1;}
          if((a>0.02&&a<0.97)||parseFloat(s.opacity)<0.97){var d=(e.tagName+'.'+(e.className||'')).slice(0,60);if(veils.indexOf(d)<0)veils.push(d);}}});
      var b=getComputedStyle(document.body).overflowY,h=getComputedStyle(document.documentElement).overflowY;
      var dlg=[].slice.call(document.querySelectorAll('[role=dialog],[aria-modal=true]')).filter(function(e){return e.offsetParent!==null||getComputedStyle(e).position==='fixed'&&getComputedStyle(e).display!=='none';}).length;
      return JSON.stringify({url:location.href.slice(0,80),veils:veils,bodyOverflow:b,htmlOverflow:h,dialogs:dlg,wall:!!window.__traceWall});})()"""

    @Test fun pinterestPinHasNoDarkVeil() {
        if (Build.VERSION.SDK_INT != 34) return
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            Thread.sleep(2000)
            lateinit var wv: WebView
            var clean = false
            s.onActivity { a ->
                wv = WebView(webContext(a)).apply {
                    setBackgroundColor(android.graphics.Color.WHITE)
                    useBrowserSettings(a, android.graphics.Color.WHITE, thirdPartyCookies = false)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            if (clean && url != null) view.evaluateJavascript(unlockPageJs("refuse"), null)
                        }
                    }
                }
                a.addContentView(wv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
            // Find a real pin from a public Pinterest page.
            var pin = ""
            for (start in listOf("https://www.pinterest.com/ideas/chocolate/", "https://www.pinterest.com/search/pins/?q=chocolate%20bar", "https://www.pinterest.com/")) {
                load(wv, start, 12_000)
                pin = js(wv, "(function(){var a=[].slice.call(document.querySelectorAll('a[href*=\"/pin/\"]')).map(function(x){return x.href}).filter(function(h){return /\\/pin\\/\\d+/.test(h)});return a[0]||'';})()").trim('"')
                log("start $start -> pin '$pin'")
                if (pin.isNotEmpty()) break
            }
            if (pin.isEmpty()) { log("RESULT no pin found (Pinterest gave the emulator no pins)"); shot("no-pin"); return }

            // 1. Without Trace's cleaner: what Pinterest shows.
            clean = false
            load(wv, pin, 14_000)
            val before = js(wv, VEIL_CHECK)
            log("BEFORE $before"); shot("before")

            // 2. With Trace's cleaner, like the website view.
            clean = true
            load(wv, pin, 14_000)
            // A scroll, like a person browsing (Pinterest brings its sign-up box back on scroll).
            inst.runOnMainSync { wv.scrollBy(0, 600) }; Thread.sleep(4000)
            inst.runOnMainSync { wv.scrollBy(0, -600) }; Thread.sleep(3000)
            val after = js(wv, VEIL_CHECK)
            log("AFTER $after"); shot("after")

            assertFalse("A dark layer is still over the page: $after", after.contains("veils\\\":[\\\""))
        }
    }
}

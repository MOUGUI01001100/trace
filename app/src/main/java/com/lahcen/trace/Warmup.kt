package com.lahcen.trace

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.WebView

/**
 * Gets the engines ready before Search is tapped:
 *  - loads the phone's web engine once while Trace is idle (the first WebView otherwise costs 0.3–1 s on the
 *    results screen), and
 *  - opens connections to the engines' sites (DNS + secure handshake) with <link rel=preconnect>.
 * The connections are shared by every WebView in Trace, so the results pages start on an already-open line.
 * Nothing is sent to the engines: no photo, no cookies, no page is loaded from them.
 */
object Warmup {
    private val main = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var last = 0L

    /** Origins worth connecting to for the engines that are switched on. */
    private fun origins(prefs: Prefs): List<String> {
        val on = Engine.entries.filter { it !in prefs.hidden && it !in Remote.config.hiddenEngines }
        val extra = buildList {
            if (Engine.GOOGLE in on) { add("https://www.google.com"); add("https://lens.gstatic.com"); add("https://encrypted-tbn0.gstatic.com") }
            if (on.any { it == Engine.YANDEX || it == Engine.SOURCES || it == Engine.BING || it == Engine.TINEYE }) { add("https://yandex.com"); add("https://avatars.mds.yandex.net") }
            if (Engine.BING in on) add("https://th.bing.com")
        }
        return (on.map { it.origin.trimEnd('/') } + extra).distinct()
    }

    /** Call when Trace opens: loads the web engine on the first idle moment, then connects. */
    fun onAppOpen(ctx: Context) {
        if (!Flags.warmUp) return
        Looper.myQueue().addIdleHandler { connect(ctx); false }
    }

    /**
     * Call when a photo is picked (and again every few seconds while it waits): browsers close unused
     * connections after about 10 s, so this keeps them open until Search is tapped.
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun connect(ctx: Context) {
        if (!Flags.warmUp) return
        val now = SystemClock.elapsedRealtime()
        if (now - last < 8_000) return
        last = now
        main.post {
            runCatching {
                val wv = web ?: WebView(ctx.applicationContext).also {
                    web = it
                    it.settings.javaScriptEnabled = false
                    it.settings.blockNetworkImage = true
                }
                val links = origins(Prefs(ctx)).joinToString("") {
                    "<link rel=\"preconnect\" href=\"$it\"><link rel=\"preconnect\" href=\"$it\" crossorigin>"
                }
                wv.loadDataWithBaseURL("https://warmup.trace.invalid/", "<!doctype html><html><head>$links</head><body></body></html>", "text/html", "utf-8", null)
            }
            // The hidden page isn't needed once the connections are open; the web engine stays loaded.
            main.removeCallbacks(release)
            main.postDelayed(release, 30_000)
        }
    }

    private val release = Runnable { runCatching { web?.destroy() }; web = null }
}

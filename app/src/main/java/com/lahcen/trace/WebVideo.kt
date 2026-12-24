package com.lahcen.trace

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A page shared to Trace from a browser or another app: Trace finds the video on it and shows only that video,
 * with a timeline to pick the moment, like a video from the gallery ("Pick a frame"). The picture searched is the
 * video exactly as it shows on screen, so it works with streamed videos too. With no video on the page, it offers
 * to open the page instead.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebVideoScreen(url: String, onCancel: () -> Unit, onDone: (Bitmap) -> Unit, onOpenPage: () -> Unit) {
    val ctx = LocalContext.current
    val act = androidx.activity.compose.LocalActivity.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val web = remember {
        WebView(webContext(ctx)).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            webViewClient = object : WebViewClient() {
                // Stay on the web: app links (intent://, market://…) are ignored here.
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme != "http" && request.url.scheme != "https"
            }
            loadUrl(url)
        }
    }
    DisposableEffect(web) { onDispose { runCatching { web.stopLoading(); web.destroy() } } }

    var found by remember { mutableStateOf(false) }
    var gaveUp by remember { mutableStateOf(false) }
    var durationS by remember { mutableFloatStateOf(0f) }
    var posS by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(0 to 0) }
    // Find the video, show it alone, then keep its time, length and state up to date.
    LaunchedEffect(web) {
        var waited = 0
        while (true) {
            delay(if (found) 250 else 500)
            val f = CompletableDeferred<String?>()
            web.evaluateJavascript(ISOLATE_VIDEO_JS) { f.complete(it) }
            val p = f.await()?.trim('"')?.split(',')?.mapNotNull { it.toFloatOrNull() }
            if (p != null && p.size >= 5) {
                found = true; gaveUp = false
                durationS = p[1]; paused = p[2] > 0f; size = p[3].toInt() to p[4].toInt()
                if (!dragging) posS = p[0]
            } else if (!found) {
                waited += 500
                if (waited >= 15_000 && !gaveUp) { gaveUp = true; Diagnostics.note(ctx, "no video found on a shared page") }
            }
        }
    }
    fun seek(t: Float) = web.evaluateJavascript("(function(){var v=document.getElementById('__tv');if(v){try{v.pause();v.currentTime=$t}catch(e){}}})()", null)

    Column(Modifier.fillMaxSize().background(Bg).navigationBarsPadding()) {
        ScreenBar(str(R.string.pick_a_frame), onCancel)
        Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            AndroidView(factory = { web }, modifier = Modifier.fillMaxSize())
            if (!found) Column(
                Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                if (!gaveUp) {
                    AppSpinner()
                    Text(str(R.string.finding_the_video), color = Color.White.copy(alpha = 0.7f), fontSize = TextSize.Subhead, modifier = Modifier.padding(top = 14.dp))
                } else {
                    Text(str(R.string.no_video_on_this_page), color = Color.White, fontSize = TextSize.Body, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(str(R.string.open_the_page), onClick = { haptics.tap(); onOpenPage() })
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .semantics { contentDescription = str(if (paused) R.string.play else R.string.pause) }
                        .clickable(enabled = found) {
                        haptics.tap()
                        web.evaluateJavascript("(function(){var v=document.getElementById('__tv');if(v){if(v.paused)v.play();else v.pause()}})()", null)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (paused) Icon(LineIcons.Play, null, tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    else Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(2) { Box(Modifier.size(4.dp, 14.dp).clip(RoundedCornerShape(1.dp)).background(androidx.compose.material3.MaterialTheme.colorScheme.onSurface)) }
                    }
                }
                Text(clock(posS) + " / " + clock(durationS), color = Muted, fontSize = TextSize.Footnote, modifier = Modifier.padding(start = 6.dp))
            }
            AppSlider(
                value = posS.coerceIn(0f, maxOf(1f, durationS)),
                onValueChange = { dragging = true; posS = it; seek(it) },
                valueRange = 0f..maxOf(1f, durationS),
                enabled = found && durationS > 0f,
            )
            LaunchedEffect(posS, dragging) { if (dragging) { delay(400); dragging = false } }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                str(R.string.search_this_frame),
                onClick = {
                    val a = act ?: return@PrimaryButton
                    scope.launch {
                        haptics.tap()
                        web.evaluateJavascript("(function(){var v=document.getElementById('__tv');if(v)v.pause()})()", null)
                        delay(150)
                        val b = captureWebVideo(a, web, size.first, size.second)
                        if (b == null || isBlackFrame(b)) { Notice.show(str(R.string.this_video_can_t_be_captured)); Diagnostics.note(ctx, "video frame couldn't be captured") } else { haptics.success(); onDone(b) }
                    }
                },
                enabled = found,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun clock(s: Float): String {
    val t = s.toInt().coerceAtLeast(0)
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

/** The video as shown: the window's pixels over the video view, without the black bars around it. */
private suspend fun captureWebVideo(a: android.app.Activity, w: WebView, vw: Int, vh: Int): Bitmap? {
    if (w.width <= 0 || w.height <= 0) return null
    val loc = IntArray(2); w.getLocationInWindow(loc)
    var x = 0f; var y = 0f; var cw = w.width.toFloat(); var ch = w.height.toFloat()
    if (vw > 0 && vh > 0) {
        val s = minOf(w.width / vw.toFloat(), w.height / vh.toFloat())
        cw = vw * s; ch = vh * s; x = (w.width - cw) / 2f; y = (w.height - ch) / 2f
    }
    val r = android.graphics.Rect((loc[0] + x).toInt(), (loc[1] + y).toInt(), (loc[0] + x + cw).toInt(), (loc[1] + y + ch).toInt())
    if (r.width() < 40 || r.height() < 30) return null
    val bmp = Bitmap.createBitmap(r.width(), r.height(), Bitmap.Config.ARGB_8888)
    val ok = kotlinx.coroutines.suspendCancellableCoroutine<Boolean> { c ->
        runCatching {
            android.view.PixelCopy.request(a.window, r, bmp, { res -> if (c.isActive) c.resumeWith(Result.success(res == android.view.PixelCopy.SUCCESS)) },
                android.os.Handler(android.os.Looper.getMainLooper()))
        }.onFailure { if (c.isActive) c.resumeWith(Result.success(false)) }
    }
    return if (ok) bmp else { bmp.recycle(); null }
}

/** Protected videos come out black. */
private fun isBlackFrame(b: Bitmap): Boolean {
    var dark = 0; var n = 0
    val sx = (b.width / 12).coerceAtLeast(1); val sy = (b.height / 12).coerceAtLeast(1)
    var yy = sy / 2
    while (yy < b.height) { var xx = sx / 2; while (xx < b.width) { val c = b.getPixel(xx, yy); if (((c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) < 30) dark++; n++; xx += sx }; yy += sy }
    return n > 0 && dark > n * 0.97
}

/** Finds the page's biggest video once, moves it out of the page and hides the page itself (sign-in walls, "open
 *  the app" sheets and pop-ups go with it), so it plays alone on black, filling the view, muted;
 *  each call returns "time,duration,paused,videoWidth,videoHeight", or "" while there's no video. */
private const val ISOLATE_VIDEO_JS = """(function(){try{var v=document.getElementById('__tv');
if(!v){var vs=document.querySelectorAll('video'),b=null,ba=-1;for(var i=0;i<vs.length;i++){var r=vs[i].getBoundingClientRect();var a=r.width*r.height+(vs[i].readyState>=1?1e7:0);if(a>ba){ba=a;b=vs[i]}}
if(!b)return '';v=b;v.id='__tv';
var st=document.createElement('style');st.textContent='html{overflow:hidden!important;background:#000!important}body{display:none!important}#__tv{position:fixed!important;left:0!important;top:0!important;right:auto!important;bottom:auto!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;min-width:0!important;min-height:0!important;object-fit:contain!important;background:#000!important;z-index:2147483647!important;transform:none!important;margin:0!important;padding:0!important;border:0!important;opacity:1!important;visibility:visible!important;display:block!important}';
document.documentElement.appendChild(st);
var c=document.createElement('div');c.style.cssText='position:fixed;left:0;top:0;width:100vw;height:100vh;background:#000;z-index:2147483646';document.documentElement.appendChild(c);
document.documentElement.appendChild(v);v.controls=false;v.muted=true;v.playsInline=true;v.setAttribute('playsinline','');try{var p=v.play();if(p&&p.catch)p.catch(function(){})}catch(e){}}
var d=isFinite(v.duration)?v.duration:0;return [v.currentTime||0,d,v.paused?1:0,v.videoWidth||0,v.videoHeight||0].join(',')}catch(e){return ''}})()"""

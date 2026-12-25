package com.lahcen.trace
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues

import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.URLEncoder

/* The engine web pages behind the results screen: set-up, upload start, errors and helpers. */

/**
 * Google Lens picks the main object and searches only that box. To search the whole photo, Trace finds the
 * photo on the page, then finds Lens's selection box: first from the page's own elements, otherwise from a
 * picture of the page (the four white corner brackets). It then drags the box's corners out to the photo's
 * corners with real touches, and Lens searches again. features.googleWholePhoto = false turns it off;
 * debug builds show a short note of what was found.
 */
internal const val LENS_BOX_JS = """(function(){try{
  var H=window.innerHeight,W=window.innerWidth;
  // Every element, including those inside shadow roots (web components).
  function all(root,out){out=out||[];[].slice.call(root.querySelectorAll('*')).forEach(function(e){out.push(e);if(e.shadowRoot)all(e.shadowRoot,out);});return out;}
  var els=all(document);
  function content(e){
    var r=e.getBoundingClientRect(),nw=e.naturalWidth||e.width,nh=e.naturalHeight||e.height;
    var fit=getComputedStyle(e).objectFit;
    if(!nw||!nh||(fit!='contain'&&fit!='scale-down'))return r;
    var k=Math.min(r.width/nw,r.height/nh),w=nw*k,h=nh*k;
    return {left:r.left+(r.width-w)/2,top:r.top+(r.height-h)/2,width:w,height:h,right:r.left+(r.width+w)/2,bottom:r.top+(r.height+h)/2};
  }
  function big(r){return r.width>120&&r.height>120&&r.top<H*0.75&&r.bottom>0;}
  // The photo is an <img>; a canvas (Lens draws its glow on one, bigger than the photo) only if there's no <img>.
  function pick(tag){return els.filter(function(e){return e.tagName==tag}).map(function(e){return {e:e,r:content(e)}}).filter(function(o){return big(o.r)});}
  var pics=pick('IMG');if(!pics.length)pics=pick('CANVAS');
  if(!pics.length)return JSON.stringify({vw:W,why:'no photo'});
  pics.sort(function(a,b){return b.r.width*b.r.height-a.r.width*a.r.height});
  var ph=pics[0],im=ph.r,A=im.width*im.height;
  function on(r,m){return r.left>=im.left-m&&r.top>=im.top-m&&r.right<=im.right+m&&r.bottom<=im.bottom+m;}
  // 1) Lens's white corner brackets: small white shapes on the photo; the box is the space they surround.
  function white(c){return /rgba?\(\s*2[45]\d\s*,\s*2[45]\d\s*,\s*2[45]\d/.test(c||'');}
  var marks=[];
  els.forEach(function(e){
    var r=e.getBoundingClientRect();if(r.width<6||r.height<6||r.width>110||r.height>110||!on(r,30))return;
    var s=getComputedStyle(e);
    if(white(s.stroke)||white(s.fill)&&e.tagName.toLowerCase()=='path'||white(s.borderTopColor)&&parseFloat(s.borderTopWidth)>=2||white(s.borderLeftColor)&&parseFloat(s.borderLeftWidth)>=2)marks.push(r);
  });
  var best=null,how='';
  if(marks.length>=2){
    var l=1e9,t=1e9,rr=-1e9,bb=-1e9;
    marks.forEach(function(r){l=Math.min(l,r.left);t=Math.min(t,r.top);rr=Math.max(rr,r.right);bb=Math.max(bb,r.bottom);});
    if((rr-l)>30&&(bb-t)>30){best={left:l,top:t,right:rr,bottom:bb};how='brackets';}
  }
  // 2) Otherwise the largest positioned element (or cut-out picture) lying on the photo.
  var n=0;
  if(!best){var bA=0;els.forEach(function(e){
    if(e===ph.e)return;var tg=e.tagName;
    var s=getComputedStyle(e);if(tg!='IMG'&&tg!='CANVAS'&&s.position!='absolute'&&s.position!='fixed')return;
    var r=e.getBoundingClientRect();if(r.width<30||r.height<30||!on(r,8))return;
    var a=r.width*r.height;if(a<A*0.01||a>A*0.9)return;
    n++;if(a>bA){bA=a;best=r;how='element';}
  });}
  function handle(cx,cy){
    var h=null,hd=1e9;
    els.forEach(function(e){
      var r=e.getBoundingClientRect();if(r.width<6||r.height<6||r.width>110||r.height>110)return;
      var x=(r.left+r.right)/2,y=(r.top+r.bottom)/2,d=Math.hypot(x-cx,y-cy);
      if(d<45&&d<hd){hd=d;h={x:x,y:y};}
    });
    return h;
  }
  var o={vw:W,il:im.left,it:im.top,ir:im.right,ib:im.bottom,tag:ph.e.tagName,n:n,m:marks.length,how:how,pw:Math.round(im.width),ph:Math.round(im.height)};
  if(best){o.bl=best.left;o.bt=best.top;o.br=best.right;o.bb=best.bottom;
    var tl=handle(best.left,best.top),br=handle(best.right,best.bottom);
    if(tl){o.tlx=tl.x;o.tly=tl.y;} if(br){o.brx=br.x;o.bry=br.y;}}
  return JSON.stringify(o);
}catch(err){return JSON.stringify({vw:window.innerWidth,why:'script error: '+(err&&err.message)});}})()"""

/**
 * Lens was asked for the whole photo (LensWhole.JS), but it still draws its own pick: white corner brackets around
 * part of the photo. That box is only a picture now and would make the whole-photo results look wrong, so hide
 * the brackets (same detection as LENS_BOX_JS), and keep doing it for a few seconds while Lens redraws.
 */
internal const val HIDE_LENS_BOX_JS = """(function(){try{
  if(window.__traceHideBox)return;window.__traceHideBox=1;
  function all(root,out){out=out||[];[].slice.call(root.querySelectorAll('*')).forEach(function(e){out.push(e);if(e.shadowRoot)all(e.shadowRoot,out);});return out;}
  function white(c){return /rgba?\(\s*2[45]\d\s*,\s*2[45]\d\s*,\s*2[45]\d/.test(c||'');}
  function hide(){
    var H=window.innerHeight,els=all(document),pic=null,pa=0;
    els.forEach(function(e){if(e.tagName!='IMG')return;var r=e.getBoundingClientRect();var a=r.width*r.height;if(r.width>120&&r.height>120&&r.top<H*0.75&&a>pa){pa=a;pic=r;}});
    if(!pic)return;
    els.forEach(function(e){
      var r=e.getBoundingClientRect();if(r.width<6||r.height<6||r.width>110||r.height>110)return;
      if(r.left<pic.left-30||r.top<pic.top-30||r.right>pic.right+30||r.bottom>pic.bottom+30)return;
      var s=getComputedStyle(e),tag=e.tagName.toLowerCase();
      if(white(s.stroke)||white(s.fill)&&tag=='path'||white(s.borderTopColor)&&parseFloat(s.borderTopWidth)>=2||white(s.borderLeftColor)&&parseFloat(s.borderLeftWidth)>=2){
        var t=(tag=='path'&&e.ownerSVGElement)?e.ownerSVGElement:e;t.style.setProperty('visibility','hidden','important');
      }
    });
  }
  hide();var n=0,id=setInterval(function(){hide();if(++n>=12)clearInterval(id);},500);
}catch(e){}})()"""

/**
 * Real engine pages: close the common cookie / app prompts by choosing the most private answer (reject, not now),
 * by the engines' own button ids or exact labels only. Runs a few times while the page settles.
 */
internal const val TIDY_PAGE_JS = """(function(){try{
  if(window.__traceTidy)return;window.__traceTidy=1;
  var ids=['bnp_btn_reject','W0wltc'];
  var words=['reject all','reject','decline','not now','allow essential cookies','essential cookies only','only necessary','necessary only','only essential','tout refuser','refuser','plus tard','\u0440\u0435\u0448\u0438\u0442\u044c \u043f\u043e\u0437\u0436\u0435','\u0440\u0435\u0444\u0443\u0437','\u0631\u0641\u0636 \u0627\u0644\u0643\u0644','\u0644\u064a\u0633 \u0627\u0644\u0622\u0646'];
  function hide(e){if(e&&e.style)e.style.setProperty('display','none','important');}
  function tidy(){
    ids.forEach(function(i){var b=document.getElementById(i);if(b&&b.offsetParent)b.click();});
    // Inside Trace the engine's page is a view, not an account: no "Sign in" button, no "Allow location" prompt.
    [].slice.call(document.querySelectorAll('a[href*="ServiceLogin"],a[href*="accounts.google.com"],a[href*="/fd/auth/signin"],#id_l,#id_a')).forEach(function(a){
      var r=a.getBoundingClientRect();if(r.top<160)hide(a);});
    [].slice.call(document.querySelectorAll('a,button,span,div')).forEach(function(e){
      if(e.children.length>3)return;var t=(e.innerText||'').trim();
      if(/^allow location access$|^autoriser l.acc.s . la position$/i.test(t)){var row=e.parentElement;for(var k=0;k<3&&row&&row.getBoundingClientRect().height<30;k++)row=row.parentElement;hide(row&&row.getBoundingClientRect().height<90?row:e);}
    });
    [].slice.call(document.querySelectorAll('[role=dialog] button,[aria-modal=true] button,#bnp_container button')).forEach(function(b){
      var t=(b.innerText||'').trim().toLowerCase();if(t&&words.indexOf(t)>=0&&b.offsetParent)b.click();
    });
  }
  tidy();var n=0,id=setInterval(function(){tidy();if(++n>=12)clearInterval(id);},750);
}catch(e){}})()"""

/** Photo and selection box on the Lens page, in view pixels (box null when it can't be found). */
internal class LensRects(
    val photo: android.graphics.RectF, val box: android.graphics.RectF?, val fromPage: Boolean, val info: String,
    val topLeft: android.graphics.PointF?, val bottomRight: android.graphics.PointF?,
)

/** Why the last [readLens] found nothing (for the test note). */
internal var lastWhy = ""

internal suspend fun readLens(wv: WebView): LensRects? = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
    wv.evaluateJavascript(LENS_BOX_JS) { raw ->
        val o = runCatching { org.json.JSONObject(org.json.JSONTokener(raw).nextValue() as String) }.getOrNull()
        if (o == null || wv.width <= 0 || !o.has("il")) {
            lastWhy = o?.optString("why")?.takeIf { it.isNotEmpty() } ?: if (o == null) "no answer from page" else "view not laid out"
            if (cont.isActive) cont.resumeWith(Result.success(null)); return@evaluateJavascript
        }
        val k = wv.width / o.getDouble("vw").toFloat() // page pixels → view pixels
        fun p(key: String) = o.getDouble(key).toFloat() * k
        val photo = android.graphics.RectF(p("il"), p("it"), p("ir"), p("ib"))
        val box = if (o.has("bl")) android.graphics.RectF(p("bl"), p("bt"), p("br"), p("bb")) else bracketsIn(wv, photo)
        val info = "${o.optString("tag")} ${o.optInt("pw")}×${o.optInt("ph")}, ${o.optInt("m")} marks, ${o.optInt("n")} boxes${o.optString("how").let { if (it.isEmpty()) "" else ", by $it" }}"
        val tl = if (o.has("tlx")) android.graphics.PointF(p("tlx"), p("tly")) else null
        val br = if (o.has("brx")) android.graphics.PointF(p("brx"), p("bry")) else null
        if (cont.isActive) cont.resumeWith(Result.success(LensRects(photo, box, o.has("bl"), info, tl, br)))
    }
}

/** The last thing the Lens widening did (shown above the list in debug builds). */
val lensNote = androidx.compose.runtime.mutableStateOf<String?>(null)
/** Test note: the area Lens's address asked for, and whether Trace sent the whole photo instead. */
val lensAddr = androidx.compose.runtime.mutableStateOf<String?>(null)
/** Pages where Lens was asked for the whole photo by request (LensWhole.JS). Lens still draws its own box there
 *  after the reload, but only as a picture: dragging it would search a part again, so the touches are skipped. */
internal val lensWholeAsked: MutableSet<WebView> = java.util.Collections.newSetFromMap(java.util.WeakHashMap())

internal fun expandLensBox(wv: WebView, scope: CoroutineScope, done: (Boolean) -> Unit) {
    val debug = isDebugBuild(wv.context)
    val log = StringBuilder()
    fun note(t: String) {
        if (!debug) return
        log.append(if (log.isEmpty()) t else " → $t")
        lensNote.value = "Lens: $log"
    }
    lensNote.value = null
    val k = wv.resources.displayMetrics.density
    scope.launch {
        // Lens may still be drawing: look often (every 0.4 s, up to about 6 s) so we start as soon as the box shows.
        var first = readLens(wv)
        var tries = 1
        var told = false
        while ((first == null || first.box == null) && tries < 15) {
            if (!told) { note(if (first == null) lastWhy else "no box yet (${first.info})"); told = true }
            kotlinx.coroutines.delay(400); first = readLens(wv); tries++
        }
        if (first == null) { note(lastWhy); done(false); return@launch }
        val photo = first.photo
        if (first.box == null) { note("no box (photo ${first.info})"); done(false); return@launch }
        fun whole(b: android.graphics.RectF) = b.width() >= photo.width() * 0.93f && b.height() >= photo.height() * 0.93f
        if (whole(first.box)) { note("already whole${if (LensWhole.isWhole(currentUrl(wv) ?: "")) " (by address)" else ""}"); done(false); return@launch }
        note("photo ${first.info}, handles ${if (first.bottomRight != null) "found" else "guessed"}")
        // Pull one corner to the photo's corner: touch the handle itself if it was found, else a point just inside
        // the box's corner (several tries). After each pull, look again: stop once that side reached the photo.
        // After a touch Lens may redraw or search again, so the box can vanish for a moment: keep looking.
        suspend fun readSoon(): LensRects? {
            repeat(12) { i ->
                val r = readLens(wv)
                if (r?.box != null) return r
                if (i == 0) note("box gone, waiting")
                kotlinx.coroutines.delay(350)
            }
            return null
        }
        suspend fun pull(bottomRight: Boolean): Boolean {
            for (attempt in 0 until 4) {
                val now = readSoon() ?: run { note("box lost"); return false }
                val b = now.box ?: return false
                val reached = if (bottomRight) b.right >= photo.right - 6 * k && b.bottom >= photo.bottom - 6 * k
                    else b.left <= photo.left + 6 * k && b.top <= photo.top + 6 * k
                if (reached) return true
                val h = if (bottomRight) now.bottomRight else now.topLeft
                // Bottom-right: the found handle works first time. Top-left: a point just inside the corner works best.
                val useHandle = if (bottomRight) attempt == 0 else attempt == 1
                val inset = (if (bottomRight) listOf(0f, 9f, 14f, 5f) else listOf(9f, 0f, 14f, 5f))[attempt] * k
                val (sx, sy) = when {
                    h != null && useHandle -> h.x to h.y
                    bottomRight -> (b.right - inset) to (b.bottom - inset)
                    else -> (b.left + inset) to (b.top + inset)
                }
                val tx = if (bottomRight) photo.right else photo.left
                val ty = if (bottomRight) photo.bottom else photo.top
                drag(wv, sx, sy, sx + (tx - (if (bottomRight) b.right else b.left)), sy + (ty - (if (bottomRight) b.bottom else b.top)))
                // Look right away and stop as soon as the box changed (up to about 1 s).
                var after = readSoon()?.box ?: run { note("box lost"); return false }
                repeat(4) {
                    if (kotlin.math.abs(after.width() - b.width()) > 3 * k || kotlin.math.abs(after.height() - b.height()) > 3 * k ||
                        kotlin.math.abs(after.left - b.left) > 3 * k || kotlin.math.abs(after.top - b.top) > 3 * k) return@repeat
                    kotlinx.coroutines.delay(250)
                    after = readSoon()?.box ?: run { note("box lost"); return false }
                }
                val moved = kotlin.math.abs(after.width() - b.width()) < 3 * k && kotlin.math.abs(after.height() - b.height()) < 3 * k &&
                    (kotlin.math.abs(after.left - b.left) > 3 * k || kotlin.math.abs(after.top - b.top) > 3 * k)
                note("${if (bottomRight) "BR" else "TL"}${attempt + 1} ${if (moved) "moved" else if (after.width() > b.width() + 3 * k || after.height() > b.height() + 3 * k) "grew" else "no change"}")
                if (moved) {
                    // That touch moved the whole box: put it back where it was before trying another point.
                    drag(wv, after.centerX(), after.centerY(), after.centerX() + (b.left - after.left), after.centerY() + (b.top - after.top))
                    kotlinx.coroutines.delay(300)
                }
            }
            return false
        }
        val br = pull(bottomRight = true)
        val tl = pull(bottomRight = false)
        val end = readSoon()?.box
        note(if (end != null && whole(end)) "whole photo" else "partly (BR ${if (br) "ok" else "no"}, TL ${if (tl) "ok" else "no"})")
        done(br || tl)
    }
}

/**
 * Finds Lens's selection box in a picture of the page: the bounding box of the bright white corner brackets
 * inside the photo area (thick pure-white strokes; single white specks in the photo are ignored).
 */
internal fun bracketsIn(wv: WebView, photo: android.graphics.RectF): android.graphics.RectF? = runCatching {
    val scale = 0.5f
    val bw = (wv.width * scale).toInt().coerceAtLeast(1); val bh = (photo.bottom * scale + 8).toInt().coerceIn(1, (wv.height * scale).toInt().coerceAtLeast(1))
    val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp); c.scale(scale, scale); wv.draw(c)
    val x0 = (photo.left * scale).toInt().coerceIn(1, bw - 2); val x1 = (photo.right * scale).toInt().coerceIn(1, bw - 2)
    val y0 = (photo.top * scale).toInt().coerceIn(1, bh - 2); val y1 = (photo.bottom * scale).toInt().coerceIn(1, bh - 2)
    val w = x1 - x0 + 3; val h = y1 - y0 + 3
    val px = IntArray(w * h); bmp.getPixels(px, 0, w, x0 - 1, y0 - 1, w, h)
    fun white(i: Int): Boolean { val v = px[i]; return (v shr 16 and 255) >= 245 && (v shr 8 and 255) >= 245 && (v and 255) >= 245 }
    var l = Int.MAX_VALUE; var t = Int.MAX_VALUE; var r = -1; var b = -1
    for (y in 1 until h - 1) for (x in 1 until w - 1) {
        val i = y * w + x
        if (!white(i)) continue
        // Part of a thick stroke: most neighbours are white too.
        var n = 0
        for (dy in -1..1) for (dx in -1..1) if (white(i + dy * w + dx)) n++
        if (n < 6) continue
        if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
    }
    bmp.recycle()
    if (r < 0 || r - l < 20 || b - t < 20) null
    else android.graphics.RectF((x0 - 1 + l) / scale, (y0 - 1 + t) / scale, (x0 - 1 + r) / scale, (y0 - 1 + b) / scale)
}.getOrNull()

/** A real finger drag on [wv] from (x1, y1) to (x2, y2), in view pixels. */
internal suspend fun drag(wv: WebView, x1: Float, y1: Float, x2: Float, y2: Float) {
    val t0 = android.os.SystemClock.uptimeMillis()
    fun ev(action: Int, x: Float, y: Float, t: Long) =
        android.view.MotionEvent.obtain(t0, t, action, x, y, 0).apply { source = android.view.InputDevice.SOURCE_TOUCHSCREEN }
    fun send(e: android.view.MotionEvent) { runCatching { wv.dispatchTouchEvent(e) }; e.recycle() }
    send(ev(android.view.MotionEvent.ACTION_DOWN, x1, y1, t0))
    kotlinx.coroutines.delay(80)
    for (i in 1..10) {
        val f = i / 10f
        send(ev(android.view.MotionEvent.ACTION_MOVE, x1 + (x2 - x1) * f, y1 + (y2 - y1) * f, android.os.SystemClock.uptimeMillis()))
        kotlinx.coroutines.delay(24)
    }
    send(ev(android.view.MotionEvent.ACTION_UP, x2, y2, android.os.SystemClock.uptimeMillis()))
}

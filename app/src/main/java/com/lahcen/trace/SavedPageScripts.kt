package com.lahcen.trace

import androidx.compose.animation.animateColorAsState

import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import android.content.Context
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** "empty" when a page has almost no pictures and almost no words (an expired search). */
internal const val EMPTY_JS = """(function(){
  var imgs=[].slice.call(document.images).filter(function(i){return i.naturalWidth>60&&i.naturalHeight>60}).length;
  var words=(document.body&&document.body.innerText||'').trim().length;
  return (imgs<3&&words<400)?'empty':'ok';
})()"""

/**
 * Sites opened from the results: many show a cookie or sign-up wall that stops the page from scrolling.
 * Choose the most private answer when the wall offers one (only buttons inside a cookie / consent box or dialog,
 * by their exact words), and if the page is taller than the screen but its scrolling is switched off,
 * switch it back on. Runs a few times while the page settles.
 */
/**
 * Cookie banners and "open the app" walls on opened websites. mode (Settings → Cookie banners): "refuse" clicks
 * Reject / Necessary only where the banner offers it and accepts only when there is no way to refuse; "accept"
 * accepts; "leave" never touches cookie banners. "Open in the app" walls are always closed with their own ×.
 */
internal fun unlockPageJs(mode: String): String = UNLOCK_PAGE_JS.replace("__MODE__", mode.filter { it.isLetter() })

/**
 * Consent banners that live in a frame from another site (Sourcepoint, TrustArc, Quantcast…) can't be reached
 * from the page, so the same answer runs inside those frames, from the moment they start loading.
 */
internal fun consentFrameJs(mode: String): String =
    "(function(){if(window.top===window)return;if(!/consent|cmp|privacy|cookie|gdpr|privacy-mgmt|sp-prod|trustarc|quantcast|didomi|usercentrics|onetrust|cookiebot|sourcepoint|choice|truste|evidon/i.test(location.hostname+location.pathname))return;window.__traceFrame=1;})();" +
        unlockPageJs(mode).replace("if(window.__traceUnlock)return;", "if(window.__traceUnlock||(window.top!==window&&!window.__traceFrame))return;")

internal const val UNLOCK_PAGE_JS = """(function(){try{
  if(window.__traceUnlock)return;window.__traceUnlock=1;
  var mode='__MODE__';
  // Cookie banners. Known consent tools are pressed by their own buttons; any other banner is found by its
  // words (cookie, consent, privacy…) on a floating box, dialog or consent frame, also inside shadow DOM.
  var known='#onetrust-accept-btn-handler,#accept-recommended-btn-handler,#didomi-notice-agree-button,#CybotCookiebotDialogBodyLevelButtonLevelOptinAllowAll,#CybotCookiebotDialogBodyButtonAccept,.cky-btn-accept,.cmplz-accept,#cookie_action_close_header,.qc-cmp2-summary-buttons button[mode=primary],button[data-testid=uc-accept-all-button],.fc-cta-consent,#L2AGLb,.sp_choice_type_11,#truste-consent-button,.osano-cm-accept-all,#gdpr-banner-accept,.cc-allow,.cc-accept,.cc-btn.cc-dismiss,#tarteaucitronPersonalize2,#tarteaucitronAllAllowed,#axeptio_btn_acceptAll,.iubenda-cs-accept-btn,.cmpboxbtnyes,#cn-accept-cookie,a[data-cookie-accept-all],.cm-btn-accept-all,[data-tid=banner-accept],#_evidon-accept-button,.moove-gdpr-infobar-allow-all,#shopify-pc__banner__btn-accept,#hs-eu-confirmation-button,button[data-hook=consent-banner-apply-button],#ez-accept-all,.sd-cmp-accept,#cookiescript_accept,.cookie-notice-accept,.js-cookie-accept,#wt-cli-accept-all-btn,.cookieconsent-accept,#accept-cookies,#acceptCookies,.accept-cookies';
  var knownReject='#onetrust-reject-all-handler,#didomi-notice-disagree-button,#CybotCookiebotDialogBodyButtonDecline,#CybotCookiebotDialogBodyLevelButtonLevelOptinDeclineAll,.cky-btn-reject,.cmplz-deny,button[data-testid=uc-deny-all-button],.fc-cta-do-not-consent,#W0wltc,.sp_choice_type_13,.osano-cm-denyAll,.cc-deny,#truste-consent-required,#tarteaucitronAllDenied2,#tarteaucitronAllDenied,#axeptio_btn_dismiss,.iubenda-cs-reject-btn,.cmpboxbtnno,#cn-refuse-cookie,a[data-cookie-refuse],.cm-btn-decline,[data-tid=banner-decline],#_evidon-decline-button,.moove-gdpr-infobar-reject-btn,#shopify-pc__banner__btn-decline,#hs-eu-decline-button,button[data-hook=consent-banner-decline-button],#ez-reject-all,.sd-cmp-refuse,#cookiescript_reject,#wt-cli-reject-btn,.qc-cmp2-summary-buttons button[mode=secondary],button[name=reject],button.reject-all';
  var ACC=/^(accept|i accept|agree|i agree|allow( all)?( cookies)?|got it|ok(ay)?|understood|i understand|tout accepter|accepter|j.accepte|oui,? j.accepte|d.accord|alle (akzeptieren|zulassen|erlauben)|akzeptieren|zustimmen|einverstanden|aceptar|acepto|accetta|accetto|aceitar|accepteren|zaakceptuj|kabul et|tamam|قبول|موافق|أوافق|принять|согласен)/i;
  var REJ=/^(reject|decline|deny|refuse|disagree|do not (accept|agree|consent)|don.t (accept|agree)|tout refuser|refuser|continuer sans|je refuse|alle ablehnen|ablehnen|nicht (zustimmen|einverstanden)|rechazar|no acepto|rifiuta|rifiuto|rejeitar|recusar|weigeren|odrzu|reddet|kabul etme|رفض|отклонить|отказаться)|(necessary|essential|required|functional)( cookies)? only|only (the )?(strictly )?(necessary|essential|required)|use (only )?(necessary|essential)|accept (only )?(necessary|essential|required)|without (accepting|agreeing)|nur (notwendige|erforderliche|essenzielle|technisch)|solo (necesarias|esenciales|necessari)|(uniquement|seulement) (les )?(n[ée]cessaires|essentiels)|yaln[ıi]zca (gerekli|zorunlu)|только необходимые/i;
  var COOKIE=/cookie|consent|gdpr|rgpd|privacy|interest-based|personali[sz]ed ads|targeted ads|annonces personnalis|datenschutz|privacidad|privacit|confidentialit|donn[ée]es|traceurs|[çc]erez|ki[şs]isel veri|ملفات تعريف|الكوكيز|الارتباط|الخصوصية|куки/i;
  var box='[id*=cookie i],[class*=cookie i],[id*=consent i],[class*=consent i],[class*=gdpr i],[id*=gdpr i],[id*=didomi],[id*=onetrust],[class*=cmp],[id*=cmp],[id*=tarteaucitron],[id*=axeptio],[class*=iubenda],[class*=privacy i],[id*=privacy i],[role=dialog],[aria-modal=true],[role=alertdialog]';
  var inFrame=!!window.__traceFrame,clicks=0;
  function label(b){return ((b.innerText||b.value||b.getAttribute('aria-label')||'')+'').trim().toLowerCase().replace(/[.!\u2713\u2714]/g,'').replace(/\s+/g,' ').trim();}
  function seen(b){return b.offsetParent!==null||(b.getClientRects&&b.getClientRects().length>0);}
  // Places to look: the page, open shadow DOM (Usercentrics…) and frames of the same site.
  var shadowCache=null,shadowAt=0;
  function roots(){var r=[document];
    // Shadow DOM hosts are looked up at most every 2 s (walking every element is the slow part).
    if(!shadowCache||Date.now()-shadowAt>2000){shadowCache=[];shadowAt=Date.now();
      var all=document.getElementsByTagName('*');for(var i=0;i<all.length&&i<4000;i++)if(all[i].shadowRoot)shadowCache.push(all[i].shadowRoot);}
    r=r.concat(shadowCache);
    [].slice.call(document.querySelectorAll('iframe')).forEach(function(f){try{if(f.contentDocument)r.push(f.contentDocument);}catch(e){}});
    return r;}
  function up(e){return e.parentElement||(e.parentNode&&e.parentNode.host)||null;}
  // A button belongs to a cookie banner when a floating box or dialog around it talks about cookies.
  function inBanner(b){if(inFrame)return true;
    for(var e=up(b),k=0;e&&e!==document.body&&k<16;e=up(e),k++){
      var st=getComputedStyle(e),floaty=st.position==='fixed'||st.position==='sticky'||(e.matches&&e.matches(box));
      if(floaty&&COOKIE.test((e.innerText||'').slice(0,2000)))return true;}
    return false;}
  function press(sel,re,R){
    if(clicks>=3)return false;
    for(var i=0;i<R.length;i++){var k=R[i].querySelectorAll(sel);for(var j=0;j<k.length;j++)if(seen(k[j])){k[j].click();clicks++;return true;}}
    for(var i2=0;i2<R.length;i2++){var bs=R[i2].querySelectorAll('button,a,[role=button],input[type=button],input[type=submit]');
      for(var j2=0;j2<bs.length;j2++){var b=bs[j2],t=label(b);
        if(t&&t.length<50&&re.test(t)&&seen(b)&&inBanner(b)){b.click();clicks++;return true;}}}
    return false;
  }
  // Last resort (after a few seconds): a banner nothing could answer is hidden. Hidden means no consent given.
  function hideBanners(R){var vw=innerWidth;
    R.forEach(function(r){[].slice.call(r.querySelectorAll('div,section,aside,dialog,form,footer,[role=dialog]')).forEach(function(e){
      if(!seen(e))return;var st=getComputedStyle(e);if(st.position!=='fixed'&&st.position!=='sticky'&&e.getAttribute('role')!=='dialog'&&e.getAttribute('aria-modal')!=='true')return;
      var rc=e.getBoundingClientRect();if(rc.width<vw*0.4||rc.height<30)return;
      var t=(e.innerText||'');if(t.length>3000||!COOKIE.test(t.slice(0,1500))||!e.querySelector('button,a,[role=button]'))return;
      e.style.setProperty('display','none','important');window.__traceWall=Date.now();});});
    if(window.__traceWall)cleanBackdrops();
  }
  // Light on the page: the places to look are found once per pass, the work stops once the banner is answered
  // (one more pass for two-step banners), and hiding is tried only twice.
  var cdone=false,after=0;
  function cookies(n){
    if(mode==='leave'||cdone)return;
    var R=roots(),hit=false;
    // Trace never gives consent for you: "Refuse" presses a refuse button, and a banner with none is only
    // hidden (hidden is no consent). Only if you chose "Accept" in Settings does Trace press accept.
    if(mode==='refuse')hit=press(knownReject,REJ,R);
    else if(mode==='accept')hit=press(known,ACC,R);
    if(hit)after=1;else if(after>0&&++after>2)cdone=true;
    if(!hit&&(n===3||n===5||n===7))hideBanners(R);
  }
  // "Open in the app" walls on any site (Instagram, TikTok, Reddit, Pinterest, Quora, news sites…): a floating
  // sheet, bar or dialog asking you to install or open the app. Trace presses its own "Not now" / "Continue in
  // browser" when there is one, else hides it, removes the dark backdrop and blur, and lets the page scroll again.
  var appWord=/open (in )?(the )?app|use (the )?app|get (the )?app|download (the )?app|install (the )?app|continue in (the )?app|see (more|this post|it) (in|on) (the )?(app|instagram|tiktok|reddit|pinterest)|better in the app|log in to (see|continue|view)|sign up to (see|continue|view|save)|welcome to pinterest|log in to pinterest|join pinterest|continue with google|ouvrir (dans )?l.app|télécharger l.app|continuer dans l.app|in der app öffnen|app öffnen|abrir (en )?la app|abrir no app|apri (nell.)?app|افتح التطبيق|حمّل التطبيق|تحميل التطبيق|открыть в приложении|uygulamada aç/i;
  var notNow=/^(not now|no thanks|no, thanks|maybe later|later|continue (in|on|with) (the )?(browser|web|website|mobile web)|stay (in|on) (the )?(browser|web)|use (the )?(website|web|browser)|go to (the )?website|continue to (the )?site|pas maintenant|non merci|plus tard|continuer (dans|sur) le navigateur|rester sur le web|nicht jetzt|später|ahora no|más tarde|agora não|non ora|ليس الآن|لاحقاً|не сейчас|şimdi değil|close|dismiss|fermer|✕|×)$/i;
  var storeLink='a[href*="play.google.com"],a[href*="apps.apple.com"],a[href*="itunes.apple.com"],a[href^="intent:"],a[href^="market:"],a[href*="app.link"],a[href*="onelink.me"],a[href*="adj.st"],a[href*="smart.link"]';
  function appWalls(){
    var vh=innerHeight,vw=innerWidth,all=document.body?document.body.getElementsByTagName('*'):[],hit=false;
    for(var i=0;i<all.length&&i<5000;i++){var e=all[i];if(e.offsetParent!==null)continue;
      var st=getComputedStyle(e);if(st.position!=='fixed'&&st.position!=='sticky'&&e.getAttribute('role')!=='dialog'&&e.getAttribute('aria-modal')!=='true')continue;
      if(st.display==='none'||st.visibility==='hidden')continue;
      var r=e.getBoundingClientRect();if(r.width<vw*0.4||r.height<36)continue;
      var txt=(e.innerText||'').slice(0,600);
      if(!(appWord.test(txt)||e.querySelector(storeLink)))continue;
      // The site's own way out first.
      var out=null;[].slice.call(e.querySelectorAll('button,a,[role=button],div[tabindex],span[tabindex]')).forEach(function(b){
        if(out)return;var t=((b.innerText||b.getAttribute('aria-label')||'')+'').trim();if(t&&t.length<40&&notNow.test(t))out=b;});
      if(!out)out=e.querySelector('[aria-label=Close i],[aria-label=Fermer i],[aria-label=Dismiss i],button[aria-label*=close i]');
      if(out){(out.closest('button,a,[role=button]')||out).click();}
      else e.style.setProperty('display','none','important');
      hit=true;
    }
    if(hit)window.__traceWall=Date.now();
    if(window.__traceWall&&Date.now()-window.__traceWall<30000)cleanBackdrops();
  }
  // What a removed wall leaves behind (checked on every pass for a while, as sites add it back): a see-through
  // grey or dark layer over the whole page (often the wall's own container), a blur or dimming on the page,
  // frozen scrolling, or taps switched off. Anything that covers the screen and shows little of its own goes.
  function alphaOf(c){var m=/rgba?\(([^)]+)\)/.exec(c||'');if(!m)return 0;var p=m[1].split(',');return p.length>3?parseFloat(p[3]):1;}
  function cleanBackdrops(){
    var vh=innerHeight,vw=innerWidth,all=document.body?document.body.getElementsByTagName('*'):[];
    for(var j=0;j<all.length&&j<5000;j++){var b=all[j];
      var bs=getComputedStyle(b);
      if(bs.filter&&/blur|brightness|grayscale/.test(bs.filter))b.style.setProperty('filter','none','important');
      if(bs.position!=='fixed'&&bs.position!=='absolute')continue;
      if(bs.display==='none'||bs.visibility==='hidden')continue;
      var br=b.getBoundingClientRect();if(br.width<vw*0.9||br.height<vh*0.85)continue;
      if(b.querySelector('video,iframe'))continue; // never a player
      var a=alphaOf(bs.backgroundColor),see=(a>0.02&&a<0.97)||parseFloat(bs.opacity)<0.97||(bs.backdropFilter&&bs.backdropFilter!=='none');
      var txt=(b.innerText||'').trim().length;
      // A screen-wide layer that is see-through, or blocks taps while showing almost nothing.
      if((see&&txt<200)||(txt<20&&b.children.length<3&&!b.querySelector('img,video,canvas,iframe')))
        b.style.setProperty('display','none','important');
    }
    // What really sits on top of the screen, at a few points: a see-through layer there (with no dialog left in
    // it) is the dark veil. Found this way even on very big pages.
    [[0.5,0.5],[0.25,0.3],[0.75,0.7],[0.5,0.85]].forEach(function(p){
      var st=document.elementsFromPoint?document.elementsFromPoint(vw*p[0],vh*p[1]):[];
      for(var q=0;q<st.length&&q<8;q++){var v=st[q];if(v===document.body||v===document.documentElement)break;
        var vs=getComputedStyle(v);if(vs.position!=='fixed'&&vs.position!=='absolute')continue;
        var vr=v.getBoundingClientRect();if(vr.width<vw*0.9||vr.height<vh*0.85)continue;
        if(v.querySelector('video,iframe,img,canvas'))continue;
        var va=alphaOf(vs.backgroundColor),vsee=(va>0.02&&va<0.97)||parseFloat(vs.opacity)<0.97||(vs.backdropFilter&&vs.backdropFilter!=='none');
        if(vsee&&(v.innerText||'').trim().length<200)v.style.setProperty('display','none','important');}
    });
    [document.documentElement,document.body].forEach(function(x){if(!x)return;var xs=getComputedStyle(x);
      if(xs.overflow==='hidden'||xs.overflowY==='hidden')x.style.setProperty('overflow','auto','important');
      if(x===document.body&&xs.position==='fixed')x.style.setProperty('position','static','important');
      if(parseFloat(xs.opacity)<1)x.style.setProperty('opacity','1','important');
      x.style.setProperty('pointer-events','auto','important');});
    // The page's main block, if the site switched taps off on it.
    [].slice.call(document.querySelectorAll('body > div, #root, #__next, main')).forEach(function(x){
      if(getComputedStyle(x).pointerEvents==='none')x.style.setProperty('pointer-events','auto','important');});
  }
  var runs=0;
  function run(){
    if(!inFrame&&document.body)appWalls();
    cookies(runs++);
    if(mode==='leave'||inFrame)return;
    var d=document.documentElement,b=document.body;if(!b)return;
    var H=Math.max(d.scrollHeight,b.scrollHeight);
    if(H>innerHeight+50)[d,b].forEach(function(e){
      var s=getComputedStyle(e);
      if(s.overflowY==='hidden'||s.overflow==='hidden')e.style.setProperty('overflow-y','auto','important');
      if(e===b&&s.position==='fixed'){e.style.setProperty('position','static','important');}
      e.style.setProperty('touch-action','auto','important');
    });
  }
  // A few passes spread over ~9 s (not every 450 ms), so the page itself loads and scrolls at full speed.
  run();[400,900,1600,2500,4000,6000,9000].forEach(function(t){setTimeout(run,t);});
  // Walls that show up later (after a few seconds, or on scrolling) are caught too, for 30 s.
  // Cookie banners: watched for the first 30 s. App walls ("Get the app", "More ideas just for you"…): watched for as long
  // as the page is open, and on scroll, since sites like Pinterest and Instagram bring them back while you browse.
  var last=0,lastW=0;try{new MutationObserver(function(){var now=Date.now();
    if(!inFrame&&document.body&&now-lastW>800){lastW=now;appWalls();}
    if(now-last<1500||now-window.__traceT0>30000)return;last=now;cookies(-1);}).observe(document.documentElement,{childList:true,subtree:true});window.__traceT0=Date.now();
    if(!inFrame)addEventListener('scroll',function(){var now=Date.now();if(now-lastW>800&&document.body){lastW=now;appWalls();}},{passive:true,capture:true});}catch(e){}
}catch(e){}})()"""

/** Deep-link redirectors used by "Open in app" buttons; inside a website view they never finish. */
internal fun isDeepLinkHop(host: String?): Boolean {
    val h = host?.lowercase() ?: return false
    return listOf("onelink.me", "app.link", "page.link", "adj.st", "app.adjust.com", "sng.link", "smart.link", "go.link", "applink.tiktok.com")
        .any { h == it || h.endsWith(".$it") }
}

/** The last page in this website view that belongs to an app's site (the TikTok video, the post…), newest first. */
internal fun appPageOf(w: WebView): String? {
    w.url?.takeIf { isAppSite(it) }?.let { return it }
    val list = runCatching { w.copyBackForwardList() }.getOrNull() ?: return null
    for (i in list.currentIndex downTo 0) list.getItemAtIndex(i)?.url?.takeIf { isAppSite(it) }?.let { return it }
    return null
}

/** Every picture on the page big enough to matter, tagged so one can be scrolled to afterwards. */
internal const val PAGE_PICTURES_JS = """(function(){try{var out=[];
  [].slice.call(document.images).forEach(function(im,i){var r=im.getBoundingClientRect();var w=Math.max(r.width,im.naturalWidth||0),h=Math.max(r.height,im.naturalHeight||0);
    var lazy=im.getAttribute('data-src')||im.getAttribute('data-lazy-src')||im.getAttribute('data-original')||((im.getAttribute('data-srcset')||im.getAttribute('srcset')||'').split(' ')[0]);
    var src=im.currentSrc||im.src||'';if(!src||src.indexOf('data:')==0)src=lazy||'';
    if(src&&src.indexOf('//')==0)src=location.protocol+src;else if(src&&src.indexOf('http')!=0){try{src=new URL(src,location.href).href}catch(e){}}
    if(w<90||h<90||!src||src.indexOf('data:')==0)return;im.setAttribute('data-trace-i',String(i));out.push({i:i,src:src,a:r.width*r.height});});
  out.sort(function(a,b){return b.a-a.a});return JSON.stringify(out.slice(0,14));}catch(e){return '[]'}})()"""

/** Your photo as a tiny JPEG data address (44 px), for the tag on the page. */
internal fun tagThumb(photo: androidx.compose.ui.graphics.ImageBitmap): String? = runCatching {
    val b = photo.asAndroidBitmap()
    val s = 44f / maxOf(b.width, b.height)
    val small = android.graphics.Bitmap.createScaledBitmap(
        if (b.config == android.graphics.Bitmap.Config.HARDWARE) b.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else b,
        (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true,
    )
    val out = java.io.ByteArrayOutputStream()
    small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
    "data:image/jpeg;base64," + android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
}.getOrNull()

/**
 * Show my photo (concept E, small tag): scrolls softly to your photo and puts a small white "Your photo" tag with
 * your thumbnail in its corner. The page itself is left exactly as the site made it; the tag fades after 4 s.
 */
@Suppress("UNUSED_PARAMETER")
internal fun scrollToPictureJs(i: Int, thumb: String?, label: String) = """(function(){try{
  // Show my photo: scroll to the picture and draw an orange outline around it (nothing else on top of it).
  var im=document.querySelector('[data-trace-i="$i"]');if(!im)return;
  im.scrollIntoView({behavior:'smooth',block:'center'});
  var old=document.getElementById('__traceTag');if(old)old.remove();
  setTimeout(function(){
    var r=im.getBoundingClientRect(),t=document.createElement('div');t.id='__traceTag';
    var rad=getComputedStyle(im).borderRadius||'0px';
    t.style.cssText='position:absolute;z-index:2147483647;left:'+(r.left+scrollX-4)+'px;top:'+(r.top+scrollY-4)+'px;width:'+(r.width+8)+'px;height:'+(r.height+8)+'px;'+
      'box-sizing:border-box;border:3px solid #D97757;border-radius:calc('+rad+' + 4px);pointer-events:none;opacity:0;'+
      'box-shadow:0 0 0 0 rgba(217,119,87,.55);transition:opacity .3s ease,box-shadow .7s ease';
    document.body.appendChild(t);
    requestAnimationFrame(function(){t.style.opacity='1';t.style.boxShadow='0 0 0 10px rgba(217,119,87,0)';});
    setTimeout(function(){t.style.opacity='0';setTimeout(function(){t.remove();},400);},5000);
  },550);
}catch(e){}})()"""

/**
 * Finds your photo on the page: each picture is compared with the result's picture (and your photo) the same way
 * "All" is sorted, on the phone. Gives the picture's mark only for a real match (near-identical), else null.
 */
internal suspend fun findPhotoOnPage(wv: WebView, pictureUrl: String, photo: androidx.compose.ui.graphics.ImageBitmap?): Int? {
    val ctx = wv.context
    val raw = CompletableDeferred<String?>()
    wv.evaluateJavascript(PAGE_PICTURES_JS) { raw.complete(it) }
    val list = runCatching { org.json.JSONArray(org.json.JSONTokener(raw.await()).nextValue() as String) }.getOrNull() ?: return null
    if (list.length() == 0) return null
    val ua = browserUserAgent(ctx)
    val targets = listOfNotNull(loadThumb(pictureUrl, ua)?.asAndroidBitmap(), photo?.asAndroidBitmap())
    if (targets.isEmpty()) return null
    val tVec = withContext(kotlinx.coroutines.Dispatchers.Default) { targets.map { Similar.embed(ctx, it) } }
    val tHash = withContext(kotlinx.coroutines.Dispatchers.Default) { targets.map { runCatching { ImageHash.of(it) }.getOrNull() } }
    var best: Int? = null; var bestScore = 0f
    for (k in 0 until list.length()) {
        val o = list.getJSONObject(k)
        val bmp = loadThumb(o.getString("src"), ua)?.asAndroidBitmap() ?: continue
        val score = withContext(kotlinx.coroutines.Dispatchers.Default) {
            val v = Similar.embed(ctx, bmp)
            val h = runCatching { ImageHash.of(bmp) }.getOrNull()
            val byVec = tVec.mapNotNull { t -> if (t != null && v != null) Similar.cosine(t, v) else null }.maxOrNull() ?: 0f
            val near = tHash.any { t -> t != null && h != null && ImageHash.distance(t, h) <= ImageHash.SAME }
            // Same picture (copy or resize): hash nearly equal, or the picture model is very sure.
            if (near) 2f + byVec else if (byVec >= 0.86f) byVec else 0f
        }
        if (score > bestScore) { bestScore = score; best = o.getInt("i") }
    }
    return best
}


/** The site's colour: its theme colour if it sets one, else the colour at the top of the page, else the page's. "r,g,b". */
// Fraction of the page height that the site covers at the bottom-right corner with something pinned there
// (fixed or sticky: cookie and ad notices, checkout bars, chat buttons). Looks at a few points only.
internal const val BOTTOM_COVER_JS = """(function(){try{var H=innerHeight,W=innerWidth,top=H;
var xs=[W-12,W-40,W-70];for(var a=0;a<xs.length;a++){for(var y=H-4;y>H*0.4;y-=24){var st=document.elementsFromPoint(xs[a],y),hit=null;
for(var i=0;i<st.length&&!hit;i++){var e=st[i],d=0;while(e&&e!==document.body&&e!==document.documentElement&&d<8){
if(!(e.id&&e.id.indexOf('__trace')===0)){var s=getComputedStyle(e);if((s.position==='fixed'||s.position==='sticky')&&s.visibility!=='hidden'&&+s.opacity>0.05){var r=e.getBoundingClientRect();
if(r.bottom>=H-24&&r.height<H*0.6&&r.height>6){hit=r;break}}}e=e.parentElement;d++}}
if(!hit)break;top=Math.min(top,hit.top);y=Math.min(y,hit.top)}}
return Math.max(0,(H-top)/H)}catch(e){return 0}})()"""

internal const val ALLOW_FULLSCREEN_JS = """(function(){try{function fix(f){try{if(!f.hasAttribute('allowfullscreen'))f.setAttribute('allowfullscreen','');
var a=f.getAttribute('allow')||'';if(a.indexOf('fullscreen')<0)f.setAttribute('allow',(a?a+'; ':'')+'fullscreen')}catch(e){}}
new MutationObserver(function(ms){ms.forEach(function(m){m.addedNodes&&m.addedNodes.forEach(function(n){if(n.tagName==='IFRAME')fix(n);else if(n.querySelectorAll)n.querySelectorAll('iframe').forEach(fix)})})})
.observe(document.documentElement||document,{childList:true,subtree:true})}catch(e){}})()"""

internal const val ROOT_SCROLLS_JS = """(function(){try{var e=document.scrollingElement||document.documentElement;
if(!e||e.scrollHeight<=innerHeight+8)return false;var s=getComputedStyle(document.body||e);var h=getComputedStyle(document.documentElement);
return !(s.overflowY==='hidden'||h.overflowY==='hidden')}catch(x){return true}})()"""

internal const val SITE_COLOR_JS = """(function(){try{
  function rgb(c){var m=/rgba?\(([^)]+)\)/.exec(c||'');if(!m)return null;var p=m[1].split(',').map(parseFloat);if(p.length>3&&p[3]<0.9)return null;return p;}
  var c=null,m=document.querySelector('meta[name="theme-color"]:not([media]),meta[name="theme-color"]');
  if(m&&m.content&&document.body){var d=document.createElement('div');d.style.color=m.content;document.body.appendChild(d);c=rgb(getComputedStyle(d).color);d.remove();}
  if(!c){var e=document.elementFromPoint(innerWidth/2,4);while(e&&!c){c=rgb(getComputedStyle(e).backgroundColor);e=e.parentElement;}}
  if(!c&&document.body)c=rgb(getComputedStyle(document.body).backgroundColor);
  if(!c)c=rgb(getComputedStyle(document.documentElement).backgroundColor)||[255,255,255];
  return c.slice(0,3).map(Math.round).join(',');
}catch(e){return '';}})()"""

/** Whether the page shows something yet: some text, or a picture that has loaded and is on screen. */
internal const val PAGE_HAS_CONTENT_JS = """(function(){try{var b=document.body;if(!b)return false;
  if((b.innerText||'').replace(/\s+/g,'').length>80)return true;
  var im=document.images,h=innerHeight;for(var i=0;i<im.length&&i<60;i++){var r=im[i].getBoundingClientRect();
    if(im[i].complete&&im[i].naturalWidth>40&&r.width>60&&r.bottom>0&&r.top<h)return true;}
  return !!document.querySelector('video,canvas');}catch(e){return true;}})()"""

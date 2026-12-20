package com.lahcen.trace

/**
 * Ad blocking for the sites you open from the results (not the engines' own pages, and not Trace's own ads):
 * requests to known ad and tracking servers get an empty answer, and common ad boxes are hidden.
 * Plain Kotlin for the host check (unit-tested). features.adBlockSites = false turns it off.
 */
object AdBlock {
    /** Ad, pop-up and tracking servers. A host is blocked if it is one of these or ends with "." + one. */
    private val HOSTS = setOf(
        // Google ad serving (not search, maps or fonts)
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com", "pagead2.googlesyndication.com",
        "googletagservices.com", "google-analytics.com", "imasdk.googleapis.com",
        // Ad exchanges and networks
        "adnxs.com", "amazon-adsystem.com", "pubmatic.com", "rubiconproject.com", "openx.net", "adsrvr.org", "casalemedia.com",
        "criteo.com", "criteo.net", "smartadserver.com", "adform.net", "teads.tv", "yieldmo.com", "sharethrough.com", "33across.com",
        "indexww.com", "contextweb.com", "lijit.com", "sovrn.com", "media.net", "bidswitch.net", "adsafeprotected.com", "moatads.com",
        "doubleverify.com", "serving-sys.com", "adroll.com", "taboola.com", "outbrain.com", "mgid.com", "revcontent.com",
        "zemanta.com", "yandexadexchange.net", "an.yandex.ru", "adfox.ru", "ad.mail.ru", "adriver.ru", "betweendigital.com",
        // Pop-ups and push-ad networks
        "popads.net", "popcash.net", "propellerads.com", "adsterra.com", "exoclick.com", "juicyads.com", "trafficjunky.net",
        "hilltopads.net", "onclickads.net", "pushwhy.com", "richpush.co", "admaven.com", "clickadu.com",
        // Trackers
        "scorecardresearch.com", "quantserve.com", "hotjar.com", "mouseflow.com", "clarity.ms", "chartbeat.com", "chartbeat.net",
        "newrelic.com", "nr-data.net", "segment.io", "mixpanel.com", "amplitude.com", "branch.io", "adjust.com", "appsflyer.com",
        "bat.bing.com", "analytics.tiktok.com", "ads-twitter.com", "static.ads-twitter.com", "px.ads.linkedin.com", "snap.licdn.com",
        "connect.facebook.net", "pixel.facebook.com", "an.facebook.com", "tr.snapchat.com", "sc-static.net", "mc.yandex.ru",
    )

    /**
     * Sites where the blocker is off for this session: ones where it broke the page (it came back blank, which
     * happens when a site hides its content until its consent or ad script runs) and ones the person switched off.
     */
    val paused: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())
    fun siteOf(url: String?): String = runCatching { android.net.Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    /** How much readable text the page shows (to spot a page the blocker left blank). */
    const val TEXT_JS = "(function(){try{return String((document.body&&document.body.innerText||'').replace(/\\s+/g,' ').trim().length)}catch(e){return '0'}})()"

    fun blocks(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        var h = host.lowercase().removePrefix("www.")
        while (true) {
            if (h in HOSTS) return true
            val dot = h.indexOf('.')
            if (dot < 0 || h.indexOf('.', dot + 1) < 0) return false
            h = h.substring(dot + 1)
        }
    }

    /** Hides the usual ad boxes (Google ads, ad slots, sponsored widgets) and keeps hiding them for a few seconds. */
    const val HIDE_JS = """(function(){try{
  if(window.__traceAds)return;window.__traceAds=1;
  var css='ins.adsbygoogle,.adsbygoogle,[id^="google_ads"],[id^="div-gpt-ad"],[id*="gpt-ad"],[data-ad-slot],[data-ad-unit],[data-google-query-id],'+
    'iframe[src*="doubleclick"],iframe[src*="googlesyndication"],iframe[id^="google_ads"],[class*="taboola"],[id*="taboola"],[class*="outbrain"],[id*="outbrain"],'+
    '.ad-slot,.ad-container,.ad-wrapper,.ad-banner,.adbox,.advert,.advertisement,[aria-label="Advertisement"],[aria-label="Publicité"]'+
    '{display:none!important}';
  var s=document.createElement('style');s.id='trace-adblock';s.textContent=css;(document.head||document.documentElement).appendChild(s);
  // Empty ad slots leave big blank boxes: hide the "Advertisement" labels and the empty box around them.
  function tidy(){[].slice.call(document.querySelectorAll('div,span,p,section,aside')).forEach(function(e){
    if(e.children.length>2)return;var t=(e.innerText||'').trim().toLowerCase().replace(/[-–—\s]/g,'');
    if(t==='advertisement'||t==='advertisements'||t==='ad'||t==='sponsored'||t==='publicité'||t==='anzeige'||t==='إعلان'){
      var box=e.parentElement&&e.parentElement.innerText.trim().length<40?e.parentElement:e;
      box.style.setProperty('display','none','important');}});}
  tidy();var n=0,id=setInterval(function(){tidy();if(++n>=6)clearInterval(id);},1200);
}catch(e){}})()"""
}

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
        "googletagservices.com", "google-analytics.com",
        // (imasdk.googleapis.com, the video-ad player kit, is allowed: blocking it makes some video players hang. Its ads
        // still come from doubleclick, which is blocked, so the player gives up on the ad and plays the video.)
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
        // More ad networks, video ads and header bidding
        "securepubads.g.doubleclick.net", "adsystem.com", "advertising.com", "ads.yahoo.com", "yieldlab.net", "smartclip.net",
        "spotxchange.com", "springserve.com", "gumgum.com", "kargo.com", "3lift.com", "triplelift.com", "sonobi.com",
        "unrulymedia.com", "inmobi.com", "applovin.com", "vungle.com", "chartboost.com", "ironsrc.com", "liftoff.io",
        "adcolony.com", "vidazoo.com", "connatix.com", "primis.tech", "aniview.com", "ezoic.net", "ezodn.com", "mediavine.com",
        "adthrive.com", "raptive.com", "freestar.com", "pubnation.com", "venatus.com", "nativo.com", "dianomi.com",
        "adskeeper.com", "adskeeper.co.uk", "lockerdome.com", "zergnet.com", "content.ad", "yllix.com", "a-ads.com",
        "adcash.com", "monetag.com", "ad-maven.com", "galaksion.com", "evadav.com", "pushame.com", "notix.io",
        // Redirect and pop-under networks
        "oclasrv.com", "onclkds.com", "onclickalgo.com", "onclickperformance.com", "popmyads.com", "poptm.com", "popunder.net",
        "clickaine.com", "adxpansion.com", "trafficstars.com", "tsyndicate.com", "realsrv.com", "a-mo.net", "highperformanceformat.com",
        "profitablecpmrate.com", "profitablegatecpm.com", "displayvertising.com", "acint.net", "bebi.com", "zeroredirect1.com",
        "redirectvoluum.com", "rdtk.io", "go2cloud.org", "linkvertise.com", "ouo.io", "shrinkme.io", "adf.ly", "exe.io",
        // More trackers
        "googletagservices.com", "stats.g.doubleclick.net", "omtrdc.net", "demdex.net", "everesttech.net", "krxd.net",
        "bluekai.com", "exelator.com", "tapad.com", "agkn.com", "rlcdn.com", "crwdcntrl.net", "mathtag.com", "bidr.io",
        "fullstory.com", "smartlook.com", "luckyorange.com", "inspectlet.com", "heap.io", "heapanalytics.com", "kissmetrics.com",
        "matomo.cloud", "statcounter.com", "histats.com", "top.mail.ru", "counter.yadro.ru", "tns-counter.ru",
    )

    /** Ad addresses on any server ("…/pagead/…", prebid): only blocked for other sites' files, never the site's own. */
    private val AD_PATHS = listOf("/pagead/", "/gampad/", "/adserver", "/ads.js", "/adsbygoogle", "prebid", "/ad-delivery/", "/adsense/")

    /** Extra ad servers added over the air (texts.adHosts in remote.json, comma-separated), no new APK needed. */
    private fun extraHosts(): Set<String> =
        Remote.config.text("adHosts", "").split(',').map { it.trim().lowercase() }.filter { it.contains('.') }.toSet()

    /** Whether a file asked for by [pageSite]'s page should get an empty answer. */
    fun blocksUrl(url: android.net.Uri, pageSite: String): Boolean {
        val host = url.host ?: return false
        if (blocks(host)) return true
        val h = host.lowercase().removePrefix("www.")
        val extra = extraHosts()
        if (extra.isNotEmpty() && (h in extra || extra.any { h.endsWith(".$it") })) return true
        // Path rules only for other sites' files: a classifieds site's own "/ads/" pages must keep working.
        val thirdParty = pageSite.isNotEmpty() && !h.endsWith(pageSite) && !pageSite.endsWith(h)
        val path = (url.encodedPath ?: "").lowercase()
        return thirdParty && AD_PATHS.any { path.contains(it) }
    }

    /**
     * Sites where the blocker is off for this session: ones where it broke the page (it came back blank, which
     * happens when a site hides its content until its consent or ad script runs) and ones the person switched off.
     */
    val paused: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())
    fun siteOf(url: String?): String = runCatching { android.net.Uri.parse(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")

    /** How much readable text the page shows (to spot a page the blocker left blank). */
    const val TEXT_JS = "(function(){try{return String((document.body&&document.body.innerText||'').replace(/\\s+/g,' ').trim().length)}catch(e){return '0'}})()"

    /** The site a host belongs to ("m.shop.co.uk" → "shop.co.uk", "img.dm.de" → "dm.de"), to tell same-site from elsewhere. */
    fun siteKey(host: String?): String {
        val parts = (host ?: return "").lowercase().removePrefix("www.").split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return parts.joinToString(".")
        val sld = parts[parts.size - 2]
        val two = sld in setOf("co", "com", "net", "org", "gov", "ac", "edu") && parts.last().length == 2
        return parts.takeLast(if (two) 3 else 2).joinToString(".")
    }

    /**
     * A jump to another site that the page made by itself (no tap of yours, not a server redirect): this is how
     * redirect ads take over a page. Same-site moves and your own taps on links go through.
     */
    fun isHijack(fromHost: String?, toHost: String?, hasGesture: Boolean, isRedirect: Boolean): Boolean =
        !hasGesture && !isRedirect && fromHost != null && toHost != null && siteKey(fromHost) != siteKey(toHost)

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

    /**
     * Hides the usual ad boxes (Google ads, ad slots, sponsored widgets), sticky ad bars stuck to the top or bottom,
     * and "please turn off your ad blocker" walls (the wall is removed and the page can scroll again). Keeps watching
     * for a few seconds as the page adds more. Returns nothing; window.__traceWall is set when a wall was removed.
     */
    const val HIDE_JS = """(function(){try{
  if(window.__traceAds)return;window.__traceAds=1;
  var css='ins.adsbygoogle,.adsbygoogle,[id^="google_ads"],[id^="div-gpt-ad"],[id*="gpt-ad"],[data-ad-slot],[data-ad-unit],[data-google-query-id],'+
    'iframe[src*="doubleclick"],iframe[src*="googlesyndication"],iframe[id^="google_ads"],[class*="taboola"],[id*="taboola"],[class*="outbrain"],[id*="outbrain"],'+
    '.ad-slot,.ad-container,.ad-wrapper,.ad-banner,.adbox,.adsbox,.ad-unit,.advert,.advertisement,.sponsored-content,amp-ad,amp-embed,amp-sticky-ad,'+
    '[class*="sticky-ad"],[id*="sticky-ad"],[class*="anchor-ad"],[class*="adhesion"],[id*="adhesion"],.trc_related_container,[class*="mgid"],[id*="mgid"],'+
    '[aria-label="Advertisement"],[aria-label="Publicité"],[aria-label="Anzeige"]'+
    '{display:none!important}';
  var s=document.createElement('style');s.id='trace-adblock';s.textContent=css;(document.head||document.documentElement).appendChild(s);
  var wall=/ad ?block|adblock|ad blocker|bloqueur de pub|désactivez votre bloqueur|werbeblocker|bloqueador de anuncios|disattiva.*adblock|مانع الإعلانات|отключите блокировщик|whitelist (us|this site)|allowlist/i;
  function unlock(){[document.documentElement,document.body].forEach(function(e){if(!e)return;
    var st=getComputedStyle(e);if(st.overflow==='hidden'||st.overflowY==='hidden')e.style.setProperty('overflow','auto','important');
    if(e===document.body&&st.position==='fixed')e.style.setProperty('position','static','important');});}
  function tidy(){
    // Empty ad slots leave big blank boxes: hide the "Advertisement" labels and the empty box around them.
    [].slice.call(document.querySelectorAll('div,span,p,section,aside')).forEach(function(e){
      if(e.children.length>2)return;var t=(e.innerText||'').trim().toLowerCase().replace(/[-–—\s]/g,'');
      if(t==='advertisement'||t==='advertisements'||t==='ad'||t==='ads'||t==='sponsored'||t==='publicité'||t==='anzeige'||t==='إعلان'||t==='реклама'){
        var box=e.parentElement&&e.parentElement.innerText.trim().length<40?e.parentElement:e;
        box.style.setProperty('display','none','important');}});
    var vh=innerHeight,vw=innerWidth,all=document.body?document.body.getElementsByTagName('*'):[];
    for(var i=0;i<all.length&&i<5000;i++){var e=all[i];if(e.offsetParent!==null&&e.tagName!=='BODY')continue;
      var st=getComputedStyle(e);if(st.position!=='fixed'&&st.position!=='sticky')continue;
      var r=e.getBoundingClientRect();if(r.width<vw*0.5||r.height<20)continue;
      var txt=(e.innerText||'').slice(0,500);
      // A wall asking to turn the blocker off: remove it (and its dark backdrop) and let the page scroll.
      if(r.height>vh*0.25&&wall.test(txt)){e.style.setProperty('display','none','important');window.__traceWall=1;unlock();continue;}
      // A thin bar stuck to the top or bottom holding an ad frame (sticky/anchor ads).
      var fr=e.querySelector('iframe');
      if(r.height<vh*0.3&&(r.top<=2||r.bottom>=vh-2)&&fr&&!txt.trim()){e.style.setProperty('display','none','important');}
    }
    // Dark full-screen backdrops left behind by a removed wall.
    if(window.__traceWall)for(var j=0;j<all.length&&j<5000;j++){var b=all[j];if(b.offsetParent!==null)continue;
      var bs=getComputedStyle(b);if(bs.position!=='fixed')continue;var br=b.getBoundingClientRect();
      if(br.width>=vw*0.9&&br.height>=vh*0.9&&(b.innerText||'').trim().length<20)b.style.setProperty('display','none','important');}
  }
  tidy();var n=0,id=setInterval(function(){tidy();if(++n>=8)clearInterval(id);},1200);
}catch(e){}})()"""
}

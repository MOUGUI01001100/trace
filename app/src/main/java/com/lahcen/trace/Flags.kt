package com.lahcen.trace

/**
 * Every on/off switch that config/remote.json can flip without a new APK ("features": { "name": true }),
 * with its built-in default. Code reads switches only through here, so each has one name and one default.
 */
object Flags {
    private fun f(key: String, default: Boolean) = Remote.config.feature(key, default)

    // Home and photo
    /** Dots on the objects found in a photo. */
    val objectDots get() = f("objectDots", false)
    /** Draw a circle around a part of the photo to search it. */
    val circleToSearch get() = f("circleToSearch", true)
    /** The camera opens inside Trace's home (instead of its own screen). */
    val inlineCamera get() = f("inlineCamera", true)
    /** Video frames: one screen to scrub, circle and search. */
    val videoAllInOne get() = f("videoAllInOne", true)
    /** A fresh copied image or link goes straight to the photo (instead of only a card). */
    val clipAutoOpen get() = f("clipAutoOpen", true)
    /** Default for Settings → Upload the photo while you circle. */
    val instantUploadDefault get() = f("instantUploadDefault", true)

    // Results
    /** A quick sideways swipe on an engine page changes engine. */
    val swipeEngines get() = f("swipeEngines", true)
    /** Engine pages that aren't on screen pause once they've loaded and been read. */
    val pauseHidden get() = f("pauseHidden", true)
    /** TinEye can be switched on in Settings → Search engines (false hides it everywhere). */
    val tineye get() = f("tineye", true)
    /** Block ads and trackers on sites opened from the results (not engine pages, not Trace's own ads). */
    val adBlockSites get() = f("adBlockSites", true)
    /** The big public ad lists (EasyList, EasyPrivacy, AdGuard base), refreshed weekly, on top of Trace's own list. */
    val filterLists get() = f("filterLists", true)
    /** Load the web engine and open connections to the engines before Search is tapped. */
    val warmUp get() = f("warmUp", true)
    /** One ad, drawn like a history row, every 9 searches in History (not while searching it). */
    val adsHistory get() = f("adsHistory", true)
    /** Real site icons (favicons) next to each result, instead of the coloured letter. */
    val siteIcons get() = f("siteIcons", true)
    /** Result titles come from each page's own title (like Lens) instead of the engine's caption. */
    val pageTitles get() = f("pageTitles", true)
    /** Instagram, Facebook, TikTok… results open in their own app (true) or inside Trace with "Open in app" (false). */
    val socialInApp get() = f("socialInApp", false)
    /** "Find the original" also compares the pictures on the phone and marks the closest copy. */
    val originalOnPhone get() = f("originalOnPhone", true)
    /** Google Lens searches the whole photo (Trace drags Lens's selection box out to the photo's edges). */
    val googleWholePhoto get() = f("googleWholePhoto", true)
    /** Testing only, debug builds only: lets a laptop inspect the result pages over USB (Chrome DevTools). */
    val webDebug get() = f("webDebug", false)
    /** Yandex SafeSearch is also set through its family cookie. */
    val yandexFamilyCookie get() = f("yandexFamilyCookie", true)

    // Ads (Google AdMob)
    /** Every ad (false: no ads anywhere). */
    val ads get() = f("ads", true)
    /** Ad tiles inside result grids. */
    val adsNative get() = f("adsNative", true)
    /** The rare full-screen ad when leaving results. */
    val adsInterstitial get() = f("adsInterstitial", true)
    /** Settings offer: watch a video, no ads for 24 hours. */
    val adsRewarded get() = f("adsRewarded", true)

    // Saved pages
    /** A saved page opens inside Trace (instead of the browser). */
    val favoritesInApp get() = f("favoritesInApp", true)
}

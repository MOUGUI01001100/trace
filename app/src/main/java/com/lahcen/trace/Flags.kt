package com.lahcen.trace

/**
 * Every on/off switch that config/remote.json can flip without a new APK ("features": { "name": true }),
 * with its built-in default. Code reads switches only through here, so each has one name and one default.
 */
object Flags {
    private fun f(key: String, default: Boolean) = Remote.config.feature(key, default)

    // Home and photo
    /** Dots on the objects found in a photo. */
    val objectDots get() = f("objectDots", true)
    /** Draw a circle around a part of the photo to search it. */
    val circleToSearch get() = f("circleToSearch", true)
    /** Search right after the circle is drawn (instead of showing the Search button). */
    val circleAutoSearch get() = f("circleAutoSearch", false)
    /** A "New search" button on home while a photo is open. */
    val newSearchButton get() = f("newSearchButton", false)
    /** The camera opens inside Trace's home (instead of its own screen). */
    val inlineCamera get() = f("inlineCamera", true)
    /** A camera shot searches straight away (instead of opening the circle screen). */
    val cameraSearchNow get() = f("cameraSearchNow", false)
    /** Video frames: one screen to scrub, circle and search. */
    val videoAllInOne get() = f("videoAllInOne", true)
    /** A fresh copied image or link goes straight to the photo (instead of only a card). */
    val clipAutoOpen get() = f("clipAutoOpen", true)
    /** Default for Settings → Upload the photo while you circle. */
    val instantUploadDefault get() = f("instantUploadDefault", true)

    // Results
    /** Swipe the results area left/right to change engine. */
    val swipeTabs get() = f("swipeTabs", false)
    /** A quick sideways swipe on an engine page changes engine. */
    val swipeEngines get() = f("swipeEngines", true)
    /** Pull down on an engine page to reload it. */
    val pullRefresh get() = f("pullRefresh", false)
    /** Engine pages that aren't on screen pause once they've loaded and been read. */
    val pauseHidden get() = f("pauseHidden", true)
    /** Yandex opens on "Sites" and the separate Sources engine is hidden. */
    val mergeSources get() = f("mergeSources", true)
    /** TinEye can be switched on in Settings → Search engines (false hides it everywhere). */
    val tineye get() = f("tineye", true)
    /** The "All" pill: one list merged from every engine. */
    val mergedList get() = f("mergedList", true)
    /** Results open on "All" (Trace's own merged list); each engine's tab shows its real page. Off = the old
     *  per-engine Trace lists with "Open full page". */
    /** Block ads and trackers on sites opened from the results (not engine pages, not Trace's own ads). */
    val adBlockSites get() = f("adBlockSites", true)
    /** Real site icons (favicons) next to each result, instead of the coloured letter. */
    val siteIcons get() = f("siteIcons", true)
    val realPages get() = f("realPages", true)
    val pageTitles get() = f("pageTitles", true)
    /** Instagram, Facebook, TikTok… results open in their own app (true) or inside Trace with "Open in app" (false). */
    val socialInApp get() = f("socialInApp", false)
    /** "Find the original" also compares the pictures on the phone and marks the closest copy. */
    val originalOnPhone get() = f("originalOnPhone", true)
    /** Google Lens searches the whole photo (Trace drags Lens's selection box out to the photo's edges). */
    val googleWholePhoto get() = f("googleWholePhoto", true)
    /** Testing only: lets a laptop inspect the result pages over USB (Chrome DevTools / adb). Off by default. */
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

package com.lahcen.trace

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Ads, placed so they don't get in the way:
 *  - Native: a tile in the results grid that looks like a result, marked "Ad" (best earner, shopping intent).
 *  - Interstitial: at most one full-screen ad when leaving results for home, after a few searches and minutes.
 *  - Rewarded: optional — watch one video, no ads for 24 hours.
 * Never on the circle screen, over a result page, or while a search loads. Each kind has a remote switch,
 * and the ad unit ids can be changed in config/remote.json (texts.ad_native / ad_interstitial / ad_rewarded).
 * The ids below are Google's public TEST ids: they show "Test Ad" and earn nothing.
 */
object Ads {
    private const val TEST_NATIVE = "ca-app-pub-3940256099942544/2247696110"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    private fun unit(key: String, test: String) = Remote.config.text(key, test)

    private var ready = false
    private var consentAsked = false
    // The application context (never an Activity), so keeping it here leaks nothing.
    @android.annotation.SuppressLint("StaticFieldLeak")
    private lateinit var app: Context

    /** Native ads ready to place in result grids (loaded ahead, a few at a time). */
    val natives = mutableStateListOf<NativeAd>()

    private var interstitial: InterstitialAd? = null
    private var searchesSinceAd = 0
    private var lastFullScreen = 0L

    private val robolectric get() = Build.FINGERPRINT == "robolectric"

    /** True right after a full-screen ad closes (once a day): the app shows "Watch one video, no ads for 24 h". */
    var offerReward by androidx.compose.runtime.mutableStateOf(false)

    /** After a full-screen ad: offer the 24 h ad-free video, at most once a day, only when one can be shown. */
    private fun offerAfterAd() {
        if (!Flags.ads || !Flags.adsRewarded || !::app.isInitialized || adFree(app)) return
        val sp = app.getSharedPreferences("ads", Context.MODE_PRIVATE)
        val today = System.currentTimeMillis() / 86_400_000L
        if (sp.getLong("offerDay", -1L) == today) return
        sp.edit().putLong("offerDay", today).apply()
        offerReward = true
    }

    /** Changes when a reward is earned, so screens showing the hours left update at once. */
    var rewardTick by androidx.compose.runtime.mutableIntStateOf(0)

    /** When the ad-free reward ends (0 = none). */
    fun freeUntil(ctx: Context): Long = ctx.getSharedPreferences("ads", Context.MODE_PRIVATE).getLong("freeUntil", 0L)

    /** Hours of the ad-free reward left (nearest hour, at least 1 while it runs), or 0. */
    fun freeHoursLeft(ctx: Context): Int {
        val left = ctx.getSharedPreferences("ads", Context.MODE_PRIVATE).getLong("freeUntil", 0L) - System.currentTimeMillis()
        return hoursOf(left)
    }
    fun hoursOf(leftMs: Long): Int = if (leftMs <= 0) 0 else ((leftMs + 1_800_000L) / 3_600_000L).toInt().coerceAtLeast(1)

    /** Ad-free time can be stacked by watching again, up to this much. */
    const val MAX_FREE_HOURS = 72

    /** No ads at all right now (24 h ad-free reward, or switched off). */
    fun adFree(ctx: Context): Boolean =
        System.currentTimeMillis() < ctx.getSharedPreferences("ads", Context.MODE_PRIVATE).getLong("freeUntil", 0L)

    /** Ask for consent where the law needs it (EU/UK), then start the ads SDK. Call from the activity. */
    fun start(activity: Activity) {
        if (ready || robolectric || !Flags.ads) return
        app = activity.applicationContext
        runCatching {
            val consent = UserMessagingPlatform.getConsentInformation(app)
            if (consent.canRequestAds()) init()
            // Asked once per app run, and the screen is only held weakly: the consent request waits on the
            // network, and holding each screen until it answered kept closed screens (and their pictures) in
            // memory, which ran a phone out of memory in the tests.
            if (consentAsked) return
            consentAsked = true
            val ref = java.lang.ref.WeakReference(activity)
            consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
                val a = ref.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
                if (a != null) UserMessagingPlatform.loadAndShowConsentFormIfRequired(a) { _ -> if (consent.canRequestAds()) init() }
                else if (consent.canRequestAds()) init()
            }, { _ -> if (consent.canRequestAds()) init() })
        }
    }

    private fun init() {
        if (ready) return
        ready = true
        // Google's own advice: start the ads SDK off the main thread (it took up to 0.3 s of the app's start).
        // Ads are only loaded a moment later, so the first screen gets drawn first.
        Thread {
            runCatching {
                MobileAds.initialize(app) {
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { fillNatives(); loadInterstitial() } }, 1500)
                }
            }
        }.start()
    }

    /** Incognito asks for non-personalised ads only. */
    private fun request(): AdRequest {
        val b = AdRequest.Builder()
        if (Store.incognito) b.addNetworkExtrasBundle(com.google.ads.mediation.admob.AdMobAdapter::class.java, Bundle().apply { putString("npa", "1") })
        return b.build()
    }

    fun fillNatives() {
        if (!ready || !Flags.adsNative || adFree(app) || natives.size >= 3) return
        runCatching {
            AdLoader.Builder(app, unit("ad_native", TEST_NATIVE))
                .forNativeAd { ad -> if (natives.size < 3) natives.add(ad) else ad.destroy() }
                .withNativeAdOptions(NativeAdOptions.Builder().setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT).build())
                .withAdListener(object : AdListener() {})
                .build().loadAds(request(), 3 - natives.size)
        }
    }

    /** The native ad for slot [slot] of a results grid (the same ad stays in the same slot). */
    fun nativeFor(slot: Int): NativeAd? = natives.getOrNull(slot % natives.size.coerceAtLeast(1)).takeIf { natives.isNotEmpty() }

    private fun loadInterstitial() {
        if (!ready || !Flags.adsInterstitial || interstitial != null) return
        runCatching {
            InterstitialAd.load(app, unit("ad_interstitial", TEST_INTERSTITIAL), request(), object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                override fun onAdFailedToLoad(e: LoadAdError) { interstitial = null }
            })
        }
    }

    /** A search finished: counts towards the next (rare) full-screen ad. */
    fun searched() { searchesSinceAd++ }

    /**
     * Leaving results for home: a full-screen ad only after 3+ searches and 4+ minutes since the last one,
     * and never in the first 2 minutes of using Trace. Returns right away; [then] runs when it's closed.
     */
    fun atBreak(activity: Activity?, then: () -> Unit) {
        val ad = interstitial
        val now = System.currentTimeMillis()
        val gap = (Remote.config.text("ad_gap_minutes", "4").toLongOrNull() ?: 4L) * 60_000L
        val every = Remote.config.text("ad_every_searches", "3").toIntOrNull() ?: 3
        if (!Flags.adsInterstitial || activity == null || ad == null || adFree(activity) || searchesSinceAd < every || now - lastFullScreen < gap || now - startedAt < 120_000L) { then(); return }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitial = null; loadInterstitial(); then(); offerAfterAd() }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) { interstitial = null; loadInterstitial(); then() }
        }
        searchesSinceAd = 0; lastFullScreen = now
        runCatching { ad.show(activity) }.onFailure { then() }
    }
    private val startedAt = System.currentTimeMillis()

    private var visitsSinceAd = 0
    /**
     * Back from a website to the results: a natural pause. A full-screen ad after every 3rd visit (ad_every_visits),
     * with the same rules as between searches: 4+ minutes since the last full-screen ad, never in the first 2
     * minutes, never when ad-free. [then] runs right away when no ad shows, else when it's closed.
     */
    fun afterVisit(activity: Activity?, then: () -> Unit = {}) {
        visitsSinceAd++
        val ad = interstitial
        val now = System.currentTimeMillis()
        val gap = (Remote.config.text("ad_gap_minutes", "4").toLongOrNull() ?: 4L) * 60_000L
        // Off by default (0): coming back to your results is the worst moment for a full-screen ad. Set
        // texts.ad_every_visits in remote.json (e.g. "3") to bring it back without a new APK.
        val every = Remote.config.text("ad_every_visits", "0").toIntOrNull() ?: 0
        if (every <= 0 || !Flags.adsInterstitial || activity == null || ad == null || adFree(activity) || visitsSinceAd < every || now - lastFullScreen < gap || now - startedAt < 120_000L) { then(); return }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitial = null; loadInterstitial(); then(); offerAfterAd() }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) { interstitial = null; loadInterstitial(); then() }
        }
        visitsSinceAd = 0; lastFullScreen = now
        runCatching { ad.show(activity) }.onFailure { then() }
    }

    /** Settings → "No ads for 24 hours": one rewarded video. [done] gets true if it was watched to the end. */
    fun watchForAdFree(activity: Activity, done: (Boolean) -> Unit) {
        if (!ready) { done(false); return }
        runCatching {
            RewardedAd.load(activity, unit("ad_rewarded", TEST_REWARDED), request(), object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    var earned = false
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdDismissedFullScreenContent() { done(earned) }
                    }
                    ad.show(activity) {
                        earned = true
                        // 24 h more, on top of any time left (up to 72 h in all).
                        val sp = activity.getSharedPreferences("ads", Context.MODE_PRIVATE)
                        val now = System.currentTimeMillis()
                        val base = maxOf(now, sp.getLong("freeUntil", 0L))
                        sp.edit().putLong("freeUntil", minOf(base + 24 * 3600_000L, now + MAX_FREE_HOURS * 3600_000L)).apply()
                        natives.forEach { it.destroy() }; natives.clear()
                        rewardTick++
                    }
                }
                override fun onAdFailedToLoad(e: LoadAdError) { done(false) }
            })
        }.onFailure { done(false) }
    }

    /**
     * A native ad drawn like a Trace result tile: picture, title, advertiser, a small "Ad" tag and the button.
     * Built from plain views because AdMob needs its own NativeAdView.
     */
    /**
     * An ad drawn like one more result in the grid: rounded picture, title (same size and weight as a result's),
     * then a small "Ad" label with the advertiser where a result has its site, and a quiet button.
     * [ink], [muted] and [chip] are the app's own colours, so it follows the theme.
     */
    fun tileView(ctx: Context, ad: NativeAd, ink: Int, muted: Int, chip: Int): View {
        val d = ctx.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val root = NativeAdView(ctx)
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val media = MediaView(ctx).apply {
            setImageScaleType(ImageView.ScaleType.CENTER_CROP)
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, 16 * d) }
            }
        }
        col.addView(media, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(150)))
        val headline = TextView(ctx).apply {
            setTextColor(ink); textSize = 14f; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setPadding(px(2), px(6), px(2), 0)
        }
        col.addView(headline)
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(px(2), px(4), px(2), 0) }
        val tag = TextView(ctx).apply {
            adBadge(this, ctx, d)
        }
        row.addView(tag)
        val advertiser = TextView(ctx).apply { setTextColor(muted); textSize = 12f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(px(6), 0, 0, 0) }
        row.addView(advertiser)
        col.addView(row)
        val cta = TextView(ctx).apply {
            textSize = 13f; setTextColor(ink); gravity = android.view.Gravity.CENTER; maxLines = 1
            minHeight = px(40); setPadding(px(8), px(9), px(8), px(9))
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 99 * d; setColor(chip) }
        }
        col.addView(cta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6) })
        adFrame(col, d, muted, 16f, px(6))
        root.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.mediaView = media
        root.headlineView = headline
        root.advertiserView = advertiser
        root.callToActionView = cta
        headline.text = ad.headline
        advertiser.text = ad.advertiser ?: ad.store ?: ""
        cta.text = ad.callToAction ?: ctx.getString(R.string.open)
        ad.mediaContent?.let { media.mediaContent = it }
        root.setNativeAd(ad)
        return root
    }

    /**
     * An ad drawn like a History row: rounded square picture (the ad's icon), title, a small "Ad" label with
     * the advertiser under it, and a quiet button on the right. [ink], [muted], [chip] are the app's colours.
     */
    fun rowView(ctx: Context, ad: NativeAd, ink: Int, muted: Int, chip: Int): View {
        val d = ctx.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val root = NativeAdView(ctx)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(px(16), px(8), px(16), px(8)); minimumHeight = px(64)
        }
        val round = object : android.view.ViewOutlineProvider() {
            override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, 10 * d) }
        }
        // The icon when the ad has one; otherwise its picture in the same small square (AdMob's MediaView).
        val icon = ad.icon?.drawable
        val pic: View = if (icon != null) ImageView(ctx).apply { setImageDrawable(icon); scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true; outlineProvider = round; setBackgroundColor(chip) }
            else MediaView(ctx).apply { setImageScaleType(ImageView.ScaleType.CENTER_CROP); clipToOutline = true; outlineProvider = round; ad.mediaContent?.let { mediaContent = it } }
        row.addView(pic, LinearLayout.LayoutParams(px(44), px(44)))
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(px(14), 0, px(10), 0) }
        val headline = TextView(ctx).apply {
            setTextColor(ink); textSize = 16f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; text = ad.headline
        }
        col.addView(headline)
        val sub = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(0, px(3), 0, 0) }
        val tag = TextView(ctx).apply {
            adBadge(this, ctx, d)
        }
        sub.addView(tag)
        val advertiser = TextView(ctx).apply {
            setTextColor(muted); textSize = 13f; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(px(6), 0, 0, 0)
            text = ad.advertiser ?: ad.store ?: ""
        }
        sub.addView(advertiser)
        col.addView(sub)
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val cta = TextView(ctx).apply {
            textSize = 13f; setTextColor(ink); gravity = android.view.Gravity.CENTER; maxLines = 1
            minHeight = px(36); setPadding(px(14), px(7), px(14), px(7)); text = ad.callToAction ?: ctx.getString(R.string.open)
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 99 * d; setColor(chip) }
        }
        row.addView(cta)
        adFrame(row, d, muted, 14f, null)
        root.addView(row, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins((8 * d).toInt(), (2 * d).toInt(), (8 * d).toInt(), (2 * d).toInt()) })
        if (pic is MediaView) root.mediaView = pic else root.iconView = pic
        root.headlineView = headline
        root.advertiserView = advertiser
        root.callToActionView = cta
        root.setNativeAd(ad)
        return root
    }

    /**
     * The "Ad" badge: Trace's accent with white bold text, so an ad never passes for a result (AdMob asks that
     * native ads are clearly marked).
     */
    private fun adBadge(t: TextView, ctx: Context, d: Float) {
        t.text = ctx.getString(R.string.ad_label); t.textSize = 11f; t.setTextColor(android.graphics.Color.WHITE)
        t.typeface = android.graphics.Typeface.DEFAULT_BOLD
        t.setPadding((7 * d).toInt(), (1 * d).toInt(), (7 * d).toInt(), (2 * d).toInt())
        t.background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 6 * d; setColor(0xFFD97757.toInt()) }
    }

    /** A thin outline around the whole ad (results have none), with [pad] inside it when given. */
    private fun adFrame(v: View, d: Float, line: Int, radius: Float, pad: Int?) {
        v.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = (radius + 4) * d; setColor(android.graphics.Color.TRANSPARENT)
            setStroke((1 * d).toInt().coerceAtLeast(1), (line and 0x00FFFFFF) or 0x59000000)
        }
        if (pad != null) v.setPadding(pad, pad, pad, pad + (2 * d).toInt())
    }
}

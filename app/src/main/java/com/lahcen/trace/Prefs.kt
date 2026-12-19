package com.lahcen.trace

import android.content.Context

/** Languages offered for translating pages and photo text. */
enum class TranslateLang(val code: String, val label: String) {
    ARABIC("ar", "Arabic"),
    FRENCH("fr", "French"),
    ENGLISH("en", "English"),
}

/** User settings: engine order, hidden engines, first tab, translation language. */
class Prefs(ctx: Context) {
    companion object { const val DEFAULTS = 4 }

    private val sp = ctx.getSharedPreferences("trace_prefs", Context.MODE_PRIVATE)

    var order: List<Engine>
        get() {
            val saved = sp.getString("order", null)?.split(",")
                ?.mapNotNull { name -> Engine.entries.firstOrNull { it.name == name } }
                ?: Remote.config.engineOrder // not customised yet: use the remote default
            return (saved + Engine.entries.filter { it !in saved }).distinct()
        }
        set(value) = sp.edit().putString("order", value.joinToString(",") { it.name }).apply()

    var hidden: Set<Engine>
        get() = if (!sp.contains("hidden")) Remote.config.hiddenEngines
        else sp.getStringSet("hidden", emptySet()).orEmpty()
            .mapNotNull { name -> Engine.entries.firstOrNull { it.name == name } }.toSet()
        set(value) = sp.edit().putStringSet("hidden", value.map { it.name }.toSet()).apply()

    var defaultEngine: Engine
        get() = Engine.entries.firstOrNull { it.name == sp.getString("default", null) } ?: Engine.GOOGLE
        set(value) = sp.edit().putString("default", value.name).apply()

    var translateLang: TranslateLang
        get() = TranslateLang.entries.firstOrNull { it.name == sp.getString("lang", null) } ?: TranslateLang.ARABIC
        set(value) = sp.edit().putString("lang", value.name).apply()

    /** The chosen app style; until the user picks one, the remote default (else One big button). */
    var appStyle: AppStyle
        get() = AppStyle.byName(sp.getString("style", null))
            ?: AppStyle.byName(Remote.config.defaultStyle)
            ?: AppStyle.TRACE
        set(value) = sp.edit().putString("style", value.name).apply()

    /** True once the user picked a style themselves (then the remote default no longer applies). */
    val choseStyle: Boolean get() = sp.contains("style")

    /**
     * One-time reset when the defaults change: forget the saved style and + menu so everyone,
     * testers included, starts on the new defaults (Searches + Classic). Bump DEFAULTS to do it again.
     */
    fun applyNewDefaults() {
        if (sp.getInt("defaultsVersion", 0) >= DEFAULTS) return
        sp.edit().remove("style").remove("plusMenu").putInt("defaultsVersion", DEFAULTS).apply()
    }

    var themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == sp.getString("theme", null) } ?: ThemeMode.SYSTEM
        set(value) = sp.edit().putString("theme", value.name).apply()

    var wallpaperColors: Boolean
        get() = sp.getBoolean("wallpaper", true)
        set(value) = sp.edit().putBoolean("wallpaper", value).apply()

    /** Glass styles: which "+" menu design (0–11). */
    /** Results page style (ResultsStyles.names). */
    var resultsStyle: Int
        get() = sp.getInt("resultsStyle", 0)
        set(value) { sp.edit().putInt("resultsStyle", value).apply(); Palette.resultsStyle = value }

    /** SafeSearch for all engines: 0 Strict, 1 Moderate, 2 Off. */
    var safeSearch: Int
        get() = sp.getInt("safeSearch", 1)
        set(value) { sp.edit().putInt("safeSearch", value).apply(); Palette.safeSearch = value }

    /** Native results layout (NativeLayouts.names). */
    var nativeLayout: Int
        get() = sp.getInt("nativeLayout", 0)
        set(value) { sp.edit().putInt("nativeLayout", value).apply(); Palette.nativeLayout = value }

    /** How the home "+" menu opens (PlusStyles.names). */
    var plusStyle: Int
        get() = sp.getInt("plusStyle", 0)
        set(value) { sp.edit().putInt("plusStyle", value).apply(); Palette.plusStyle = value }

    var plusMenu: Int
        get() = sp.getInt("plusMenu", 0)
        set(value) = sp.edit().putInt("plusMenu", value).apply()

    /** Glass styles: hold "+", slide to an option, let go. */
    var pressSlide: Boolean
        get() = sp.getBoolean("pressSlide", true)
        set(value) = sp.edit().putBoolean("pressSlide", value).apply()

    /** Glass look: 0 Clear, 1 Default, 2 Tinted (more opaque, larger menu text). */
    var glassLook: Int
        get() = sp.getInt("glassLook", 1)
        set(value) = sp.edit().putInt("glassLook", value).apply()

    /** Start uploading as soon as a photo is chosen, so results appear faster. */
    var instantUpload: Boolean
        get() = sp.getBoolean("instant", Remote.config.feature("instantUploadDefault", true))
        set(value) = sp.edit().putBoolean("instant", value).apply()

    /** Beta: show results in Trace's own list (read from the engine pages) before the full page. */
    var nativeResults: Boolean
        get() = sp.getBoolean("nativeResults", false)
        set(value) = sp.edit().putBoolean("nativeResults", value).apply()

    /** Small vibrations on taps and choices. */
    var haptics: Boolean
        get() = sp.getBoolean("haptics", true)
        set(value) { sp.edit().putBoolean("haptics", value).apply(); HapticsPref.on = value }

    /** Ask for fingerprint, face or screen lock when Trace opens. */
    var appLock: Boolean
        get() = sp.getBoolean("appLock", false)
        set(value) = sp.edit().putBoolean("appLock", value).apply()

    /** Incognito: searches aren't kept in history. */
    var incognito: Boolean
        get() = sp.getBoolean("incognito", false)
        set(value) { sp.edit().putBoolean("incognito", value).apply(); if (value && !Store.incognito) Store.incognitoCount = 0; Store.incognito = value }

    /** The remote announcement the user already closed. */
    var dismissedBanner: String
        get() = sp.getString("banner", "").orEmpty()
        set(value) = sp.edit().putString("banner", value).apply()

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(value) { sp.edit().putBoolean("onboarded", value).commit() } // written at once, so it survives the app being closed right away

    /** Engines shown as tabs, in the user's order. Never empty. */
    // Sources is the same Yandex search on its "Sites" view; Yandex now opens there, so Sources is merged in
    // (features.mergeSources = false brings the separate tab back).
    fun visibleEngines(): List<Engine> = order.filter { it !in hidden && it !in Remote.config.hiddenEngines && !(it == Engine.SOURCES && Remote.config.feature("mergeSources", true)) }
        .ifEmpty { listOf(Engine.GOOGLE) }

    /** The tab to open first: the chosen default if visible, otherwise the first visible one. */
    fun firstEngine(): Engine = visibleEngines().let { v -> defaultEngine.takeIf { it in v } ?: v.first() }
}

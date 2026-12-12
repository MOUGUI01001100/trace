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
    private val sp = ctx.getSharedPreferences("trace_prefs", Context.MODE_PRIVATE)

    var order: List<Engine>
        get() {
            val saved = sp.getString("order", null).orEmpty().split(",")
                .mapNotNull { name -> Engine.entries.firstOrNull { it.name == name } }
            return (saved + Engine.entries.filter { it !in saved }).distinct()
        }
        set(value) = sp.edit().putString("order", value.joinToString(",") { it.name }).apply()

    var hidden: Set<Engine>
        get() = sp.getStringSet("hidden", emptySet()).orEmpty()
            .mapNotNull { name -> Engine.entries.firstOrNull { it.name == name } }.toSet()
        set(value) = sp.edit().putStringSet("hidden", value.map { it.name }.toSet()).apply()

    var defaultEngine: Engine
        get() = Engine.entries.firstOrNull { it.name == sp.getString("default", null) } ?: Engine.GOOGLE
        set(value) = sp.edit().putString("default", value.name).apply()

    var translateLang: TranslateLang
        get() = TranslateLang.entries.firstOrNull { it.name == sp.getString("lang", null) } ?: TranslateLang.ARABIC
        set(value) = sp.edit().putString("lang", value.name).apply()

    /** Engines shown as tabs, in the user's order. Never empty. */
    fun visibleEngines(): List<Engine> = order.filter { it !in hidden }.ifEmpty { listOf(Engine.GOOGLE) }

    /** The tab to open first: the chosen default if visible, otherwise the first visible one. */
    fun firstEngine(): Engine = visibleEngines().let { v -> defaultEngine.takeIf { it in v } ?: v.first() }
}

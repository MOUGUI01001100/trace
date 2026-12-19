package com.lahcen.trace

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Navigation and set-of-photos actions that screens deep in the tree need. TraceApp builds one and
 * provides it through [LocalAppNav], so nothing depends on a global function being filled in first.
 */
class AppNav(
    /** Search a past entry again, on one engine or all of them. */
    val openHistory: (HistoryItem, Engine?) -> Unit,
    /** Open a saved page inside Trace. */
    val openSaved: (Favorite) -> Unit,
    /** Several photos: show photo i on the circle screen. */
    val batchSelect: (Int) -> Unit,
    /** Several photos: remove photo i. */
    val batchRemove: (Int) -> Unit,
    /** Several photos: pick more. */
    val batchAdd: () -> Unit,
)

val LocalAppNav = staticCompositionLocalOf<AppNav> { error("LocalAppNav is provided by TraceApp") }

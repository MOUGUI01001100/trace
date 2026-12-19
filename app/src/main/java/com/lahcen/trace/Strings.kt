package com.lahcen.trace

import android.content.res.Resources

/**
 * Text shown to people lives in res/values/strings_ui.xml (and values-fr, values-ar) (English, French, Arabic). [str] reads it
 * anywhere, including outside composables (toasts, menus). MainActivity sets [res] when it starts, and
 * it starts again when the phone's or Trace's language changes, so the text follows.
 */
object Strings { lateinit var res: Resources }

fun str(id: Int): String = Strings.res.getString(id)
fun str(id: Int, vararg args: Any?): String = Strings.res.getString(id, *args)

/** A count in words ("1 result", "3 results"; Arabic has its own forms for 0, 1, 2, few and many). */
fun plural(id: Int, n: Int, vararg args: Any?): String = Strings.res.getQuantityString(id, n, n, *args)

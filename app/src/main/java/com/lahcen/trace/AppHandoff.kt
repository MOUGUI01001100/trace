package com.lahcen.trace

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * "Open in app" buttons on websites (X, Instagram, TikTok, Reddit…). Sites send them to an app link
 * (intent:, twitter://…) or to the app's Play Store page. Inside Trace that used to open the Play Store
 * web page in the website view. Now:
 *  - the app is installed → it opens on the same page you were reading;
 *  - it isn't → the real Play Store app opens on its page (never inside the website view).
 * Only for links you tapped (or the redirects right after a tap): a page can't launch apps by itself.
 */
object AppHandoff {
    /** True when the link was handled here and must not load in the website view. */
    fun handle(ctx: Context, url: Uri, pageUrl: String?, tapped: Boolean): Boolean {
        val scheme = url.scheme?.lowercase() ?: return false
        val storeId = storeAppId(url)
        if ((scheme == "http" || scheme == "https") && storeId == null) return false
        if (!tapped) return true // an app or store link the page opened by itself: dropped
        return runCatching {
            when {
                storeId != null -> openApp(ctx, storeId, pageUrl) || openStore(ctx, storeId)
                scheme == "market" -> url.getQueryParameter("id")?.let { openApp(ctx, it, pageUrl) || openStore(ctx, it) } ?: false
                scheme == "intent" -> openIntent(ctx, url.toString(), pageUrl)
                // twitter://, fb://, instagram://… : the app if it's there; nothing otherwise.
                else -> start(ctx, Intent(Intent.ACTION_VIEW, url))
            }
        }.getOrDefault(false).let { true }
    }

    /** The app's id when the link is a Play Store page: play.google.com/store/apps/details?id=… */
    private fun storeAppId(u: Uri): String? {
        val host = u.host?.lowercase() ?: return null
        if (host != "play.google.com" && host != "market.android.com") return null
        if (u.path?.contains("/store/apps/details") != true && u.path?.contains("/details") != true) return null
        return u.getQueryParameter("id")?.takeIf { it.matches(Regex("[A-Za-z0-9._]+")) }
    }

    /** Opens [pkg] on the page you were reading (falls back to just opening the app). */
    private fun openApp(ctx: Context, pkg: String, pageUrl: String?): Boolean {
        val page = pageUrl?.takeIf { it.startsWith("http") }
        if (page != null && start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(page)).setPackage(pkg))) return true
        val launch = runCatching { ctx.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull() ?: return false
        return start(ctx, launch)
    }

    private fun openStore(ctx: Context, pkg: String): Boolean =
        start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).setPackage("com.android.vending")) ||
            start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))

    /** intent://… links: made safe (browsable only, no direct component), then the app, its store page, or the site's fallback. */
    private fun openIntent(ctx: Context, raw: String, pageUrl: String?): Boolean {
        val i = runCatching { Intent.parseUri(raw, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return false
        i.addCategory(Intent.CATEGORY_BROWSABLE); i.component = null; i.selector = null
        if (start(ctx, i)) return true
        val pkg = i.`package`
        if (pkg != null && (openApp(ctx, pkg, pageUrl) || openStore(ctx, pkg))) return true
        return false
    }

    private fun start(ctx: Context, i: Intent): Boolean = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // Never hand a link back to Trace itself.
        if (i.`package` == ctx.packageName) false else { ctx.startActivity(i); true }
    } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
}

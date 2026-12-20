package com.lahcen.trace

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews

const val ACTION_PICK_PHOTO = "com.lahcen.trace.PICK_PHOTO"
const val ACTION_SEARCH_SCREENSHOT = "com.lahcen.trace.SEARCH_SCREENSHOT"
const val ACTION_OPEN_CAMERA = "com.lahcen.trace.OPEN_CAMERA"
const val ACTION_LAST_SEARCH = "com.lahcen.trace.LAST_SEARCH"
const val ACTION_OPEN_HISTORY = "com.lahcen.trace.OPEN_HISTORY"
const val EXTRA_HISTORY_ID = "history_id"

private fun launchIntent(ctx: Context, action: String) =
    Intent(ctx, MainActivity::class.java)
        .setAction(action)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

/**
 * Quick Settings tile: after taking a screenshot, pull down and tap it. Trace opens the
 * system photo picker (newest first, so the screenshot is right at the top), then the crop box.
 * Uses the picker, so Trace never needs permission to read all your photos.
 */
class ScreenshotTileService : TileService() {
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = launchIntent(this, ACTION_SEARCH_SCREENSHOT)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

/** Home screen widget: one tap to pick a photo and search it. */
class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pi = PendingIntent.getActivity(
            context, 2, launchIntent(context, ACTION_PICK_PHOTO),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_search).apply {
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            manager.updateAppWidget(id, views)
        }
    }
}


/**
 * Bigger home screen widget: "Search an image" plus your last 3 photo searches as thumbnails.
 * Tapping a thumbnail runs that search again. It refreshes whenever History changes.
 */
class RecentWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids)

    companion object {
        private val thumbs = listOf(R.id.recent_1, R.id.recent_2, R.id.recent_3)

        /** Redraws every placed RecentWidget (called by Store after History changes, off the main thread). */
        fun refresh(ctx: Context) {
            val m = AppWidgetManager.getInstance(ctx)
            val ids = runCatching { m.getAppWidgetIds(android.content.ComponentName(ctx, RecentWidget::class.java)) }.getOrNull() ?: return
            if (ids.isNotEmpty()) draw(ctx, m, ids)
        }

        private fun draw(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
            Store.init(ctx)
            val pick = PendingIntent.getActivity(ctx, 3, launchIntent(ctx, ACTION_PICK_PHOTO), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val recent = Store.history.filter { it.photoPath != null }.take(3)
            val bitmaps = recent.map { h ->
                runCatching {
                    val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
                    android.graphics.BitmapFactory.decodeFile(h.photoPath, o)
                }.getOrNull()
            }
            ids.forEach { id ->
                val v = RemoteViews(ctx.packageName, R.layout.widget_recent)
                v.setOnClickPendingIntent(R.id.widget_search_row, pick)
                thumbs.forEachIndexed { i, viewId ->
                    val h = recent.getOrNull(i); val b = bitmaps.getOrNull(i)
                    if (h == null || b == null) { v.setViewVisibility(viewId, android.view.View.INVISIBLE); return@forEachIndexed }
                    v.setViewVisibility(viewId, android.view.View.VISIBLE)
                    v.setImageViewBitmap(viewId, b)
                    v.setContentDescription(viewId, h.label ?: ctx.getString(R.string.past_search))
                    val open = launchIntent(ctx, ACTION_OPEN_HISTORY).putExtra(EXTRA_HISTORY_ID, h.id)
                    v.setOnClickPendingIntent(viewId, PendingIntent.getActivity(ctx, 100 + i, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                }
                v.setViewVisibility(R.id.recent_empty, if (recent.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE)
                manager.updateAppWidget(id, v)
            }
        }
    }
}

/** True only for debug builds (never the APK people install): debug tools stay out of release. */
fun isDebugBuild(ctx: android.content.Context): Boolean =
    (ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0

/** Trace's privacy policy (in the GitHub repo, so it is public and versioned). */
const val PRIVACY_URL = "https://github.com/MOUGUI01001100/trace/blob/main/docs/privacy.md"

fun openPrivacyPolicy(ctx: android.content.Context) {
    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(PRIVACY_URL)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

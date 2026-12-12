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

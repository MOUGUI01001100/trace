package com.lahcen.trace

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

const val ACTION_BUBBLE_SHOT = "com.lahcen.trace.BUBBLE_SHOT"

/**
 * The floating Trace bubble: a small round button over every app. Tap it and Trace takes a picture of the
 * screen (without the bubble) and opens it, ready to circle the part to search — like Circle to Search.
 * Drag it anywhere; it snaps to the side. Drag it onto the × at the bottom to close it.
 *
 * The screen picture uses Android's screen sharing (MediaProjection), which the user allows once per session.
 * Between taps the shared screen goes nowhere (the capture surface is detached), so it costs no battery.
 */
class BubbleService : Service() {
    companion object {
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val ACTION_STOP = "com.lahcen.trace.BUBBLE_STOP"
        private const val CHANNEL = "bubble"

        /** true while the bubble is on screen (Settings shows the switch from this). */
        val on = mutableStateOf(false)

        fun canDrawOverlays(ctx: Context) = android.provider.Settings.canDrawOverlays(ctx)

        fun start(ctx: Context, code: Int, data: Intent) {
            ctx.startForegroundService(Intent(ctx, BubbleService::class.java).putExtra(EXTRA_CODE, code).putExtra(EXTRA_DATA, data))
        }

        fun stop(ctx: Context) { ctx.startService(Intent(ctx, BubbleService::class.java).setAction(ACTION_STOP)) }
    }

    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var thread: HandlerThread? = null
    private var worker: Handler? = null
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var bubble: View? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var closeTarget: View? = null
    private var busy = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        val code = intent?.getIntExtra(EXTRA_CODE, 0) ?: 0
        val data = intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        if (data == null || projection != null) { if (projection == null) stopSelf(); return START_NOT_STICKY }
        // Android 14+: the service must be in the foreground (screen-sharing type) before using the permission.
        startForeground(7, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        val ok = runCatching { setUp(code, data) }.isSuccess
        if (!ok) { stopSelf(); return START_NOT_STICKY }
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, str(R.string.bubble_channel), NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(str(R.string.bubble_on))
            .setContentText(str(R.string.bubble_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, str(R.string.stop), stop).build())
            .build()
    }

    private fun setUp(code: Int, data: Intent) {
        wm = getSystemService(WindowManager::class.java)
        thread = HandlerThread("bubble").also { it.start(); worker = Handler(it.looper) }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = mpm.getMediaProjection(code, data) ?: error("no projection")
        projection = p
        // Stop when the user ends screen sharing from the status bar, or the phone locks.
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { main.post { stopSelf() } }
        }, main)
        val (w, h) = screenSize()
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader = r
        // Created once (Android 14 allows one per permission); the surface is attached only while taking a picture.
        display = p.createVirtualDisplay("trace-bubble", w, h, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, worker)
        showBubble()
        on.value = true
    }

    private fun screenSize(): Pair<Int, Int> {
        val b = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        return b.width() to b.height()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun overlayParams(size: Int) = WindowManager.LayoutParams(
        size, size,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun circle(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color); setStroke(dp(1), 0x33FFFFFF) }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        val size = dp(54)
        val v = FrameLayout(this).apply {
            background = circle(0xF22B2A27.toInt())
            elevation = dp(8).toFloat()
            contentDescription = str(R.string.bubble_search_screen)
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_launcher_fg)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(size, size))
        }
        val (sw, sh) = screenSize()
        val lp = overlayParams(size).apply { x = sw - size - dp(6); y = (sh * 0.35f).toInt() }
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var dragging = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; dragging = false; v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start() }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (!dragging && hypot(dx, dy) > slop) { dragging = true; showClose(true) }
                    if (dragging) {
                        lp.x = startX + dx.toInt(); lp.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(v, lp) }
                        closeTarget?.let { c -> val near = nearClose(lp, size); c.animate().scaleX(if (near) 1.25f else 1f).scaleY(if (near) 1.25f else 1f).setDuration(80).start() }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    if (dragging) {
                        val close = nearClose(lp, size)
                        showClose(false)
                        if (close) stopSelf() else snap(v, lp, size)
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        v.performClick(); capture()
                    }
                }
            }
            true
        }
        runCatching { wm.addView(v, lp) }
        bubble = v; bubbleLp = lp
    }

    /** The bubble glides to the nearest side of the screen. */
    private fun snap(v: View, lp: WindowManager.LayoutParams, size: Int) {
        val (sw, sh) = screenSize()
        val target = if (lp.x + size / 2 < sw / 2) dp(6) else sw - size - dp(6)
        lp.y = lp.y.coerceIn(dp(40), sh - size - dp(80))
        ValueAnimator.ofInt(lp.x, target).apply {
            duration = 220; interpolator = DecelerateInterpolator()
            addUpdateListener { lp.x = it.animatedValue as Int; runCatching { wm.updateViewLayout(v, lp) } }
            start()
        }
    }

    private fun closeCenter(): Pair<Int, Int> { val (sw, sh) = screenSize(); return sw / 2 to sh - dp(110) }

    private fun nearClose(lp: WindowManager.LayoutParams, size: Int): Boolean {
        val (cx, cy) = closeCenter()
        return hypot((lp.x + size / 2 - cx).toFloat(), (lp.y + size / 2 - cy).toFloat()) < dp(70)
    }

    private fun showClose(show: Boolean) {
        if (show && closeTarget == null) {
            val size = dp(56)
            val (cx, cy) = closeCenter()
            val c = ImageView(this).apply {
                background = circle(0xE6000000.toInt())
                setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                setColorFilter(0xFFFFFFFF.toInt())
                setPadding(dp(14), dp(14), dp(14), dp(14))
                alpha = 0f
            }
            val lp = overlayParams(size).apply { x = cx - size / 2; y = cy - size / 2 }
            runCatching { wm.addView(c, lp); c.animate().alpha(1f).setDuration(150).start() }
            closeTarget = c
        } else if (!show) {
            closeTarget?.let { runCatching { wm.removeView(it) } }
            closeTarget = null
        }
    }

    /** Hide the bubble, take one picture of the screen, show the bubble again, and open the picture in Trace. */
    private fun capture() {
        if (busy) return
        val d = display ?: return
        busy = true
        bubble?.visibility = View.INVISIBLE
        // Give the screen a moment to redraw without the bubble.
        main.postDelayed({
            val (w, h) = screenSize()
            var r = reader!!
            if (r.width != w || r.height != h) {
                // The phone was turned: match the new screen shape.
                r.close(); r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2); reader = r
                d.resize(w, h, resources.displayMetrics.densityDpi)
            }
            var done = false
            val timeout = Runnable { if (!done) { done = true; finish(d, r, null) } }
            r.setOnImageAvailableListener({ ir ->
                if (done) { runCatching { ir.acquireLatestImage()?.close() }; return@setOnImageAvailableListener }
                val img = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                done = true
                val bmp = runCatching {
                    val plane = img.planes[0]
                    val rowPx = plane.rowStride / plane.pixelStride
                    val full = Bitmap.createBitmap(rowPx, img.height, Bitmap.Config.ARGB_8888)
                    full.copyPixelsFromBuffer(plane.buffer)
                    if (rowPx == img.width) full else Bitmap.createBitmap(full, 0, 0, img.width, img.height).also { full.recycle() }
                }.getOrNull()
                img.close()
                main.removeCallbacks(timeout)
                main.post { finish(d, r, bmp) }
            }, worker)
            d.surface = r.surface
            main.postDelayed(timeout, 1500)
        }, 140)
    }

    private fun finish(d: VirtualDisplay, r: ImageReader, bmp: Bitmap?) {
        runCatching { d.surface = null }
        r.setOnImageAvailableListener(null, null)
        bubble?.visibility = View.VISIBLE
        busy = false
        if (bmp == null) { android.widget.Toast.makeText(this, str(R.string.bubble_capture_failed), android.widget.Toast.LENGTH_SHORT).show(); return }
        worker?.post {
            val uri = runCatching {
                val dir = File(cacheDir, "bubble").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() } // keep only the newest picture
                val f = File(dir, "screen-${System.currentTimeMillis()}.jpg")
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                bmp.recycle()
                FileProvider.getUriForFile(this, "$packageName.files", f)
            }.getOrNull() ?: return@post
            main.post {
                runCatching {
                    startActivity(Intent(this, MainActivity::class.java).setAction(ACTION_BUBBLE_SHOT).setData(uri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }
            }
        }
    }

    override fun onDestroy() {
        on.value = false
        showClose(false)
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        runCatching { display?.release() }
        runCatching { reader?.close() }
        runCatching { projection?.stop() }
        projection = null
        thread?.quitSafely()
        super.onDestroy()
    }
}

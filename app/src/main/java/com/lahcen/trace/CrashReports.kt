package com.lahcen.trace

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File

/**
 * Simple crash reporting with no third-party service: if Trace crashes, the error is saved,
 * and on the next launch the user is offered to send it (by email or any app).
 */
object CrashReports {
    private const val FILE = "last_crash.txt"
    const val EMAIL = "" // put a support address here to pre-fill the "To" field

    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is Handler) return
        Thread.setDefaultUncaughtExceptionHandler(Handler(app, previous))
    }

    private class Handler(
        private val app: Context,
        private val previous: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            runCatching {
                val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull()
                File(app.filesDir, FILE).writeText(
                    buildString {
                        appendLine("Trace $version")
                        appendLine("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
                        appendLine("Thread: ${t.name}")
                        appendLine()
                        append(e.stackTraceToString().take(12_000))
                    }
                )
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun pending(ctx: Context): String? = File(ctx.filesDir, FILE).takeIf { it.exists() }?.readText()

    fun clear(ctx: Context) { File(ctx.filesDir, FILE).delete() }

    fun send(ctx: Context, report: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("message/rfc822")
            .putExtra(Intent.EXTRA_SUBJECT, "Trace crash report")
            .putExtra(Intent.EXTRA_TEXT, report)
        if (EMAIL.isNotEmpty()) send.putExtra(Intent.EXTRA_EMAIL, arrayOf(EMAIL))
        runCatching {
            ctx.startActivity(Intent.createChooser(send, "Send crash report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        clear(ctx)
    }
}

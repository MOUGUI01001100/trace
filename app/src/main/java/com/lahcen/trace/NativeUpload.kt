package com.lahcen.trace

import android.webkit.CookieManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * One shared upload per photo, kept for the whole app session. Starting it early (as soon as a
 * photo is picked) means the results are often ready the moment Search is tapped.
 */
object Uploads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val byPhoto = java.util.WeakHashMap<Query.Photo, SharedUpload>()

    fun forPhoto(photo: Query.Photo, userAgent: String): SharedUpload =
        byPhoto.getOrPut(photo) { SharedUpload(scope, photo.jpeg, userAgent) }

    fun prefetch(photo: Query.Photo, userAgent: String) {
        val up = forPhoto(photo, userAgent)
        scope.launch { Diagnostics.guard("photo upload") { up.get() } }
    }
}

/** Result of one Yandex upload: its results page, and the public address of the uploaded copy. */
class YandexUpload(val resultsUrl: String, val imageUrl: String?) {
    /** The "sites" view of the same upload: pages where the image appears. */
    val sourcesUrl: String
        get() = resultsUrl.replace("cbir_page=similar", "cbir_page=sites")
            .let { if (it.contains("cbir_page=sites")) it else "$it&cbir_page=sites" }
}

/** Uploads the photo to Yandex once and shares the result between tabs (Yandex and Bing). */
class SharedUpload(private val scope: CoroutineScope, private val jpeg: ByteArray, private val userAgent: String) {
    private var job: Deferred<YandexUpload>? = null

    suspend fun get(): YandexUpload {
        val j = job?.takeUnless { it.isCancelled } ?: scope.async { yandexUpload(jpeg, userAgent) }.also { job = it }
        return j.await()
    }

    /** Forget the previous upload so the next request uploads again. */
    fun reset() { job = null }
}

/** Uploads the photo to Yandex straight from the app and reads back where its results live. */
suspend fun yandexUpload(jpeg: ByteArray, userAgent: String): YandexUpload = withContext(Dispatchers.IO) {
    val endpoint = Engine.YANDEX.uploadEndpoint()
    val boundary = "----TraceBoundary${System.nanoTime()}"
    val cookies = CookieManager.getInstance()

    val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 20_000
        readTimeout = 30_000
        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Origin", "https://yandex.com")
        setRequestProperty("Referer", "https://yandex.com/images/")
        cookies.getCookie("https://yandex.com")?.let { setRequestProperty("Cookie", it) }
    }
    conn.outputStream.use { out ->
        out.write(
            ("--$boundary\r\n" +
                "Content-Disposition: form-data; name=\"upfile\"; filename=\"image.jpg\"\r\n" +
                "Content-Type: image/jpeg\r\n\r\n").toByteArray()
        )
        out.write(jpeg)
        out.write("\r\n--$boundary--\r\n".toByteArray())
    }

    val code = conn.responseCode
    conn.headerFields["Set-Cookie"]?.forEach { cookies.setCookie("https://yandex.com", it) }
    val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
        ?.bufferedReader()?.use { it.readText() }.orEmpty()
    conn.disconnect()

    val params = runCatching {
        JSONObject(body).getJSONArray("blocks").getJSONObject(0).getJSONObject("params")
    }.getOrNull()
    // Older replies carry a ready-made query; newer ones give the upload id and image address.
    val ready = params?.optString("url").orEmpty()
    val cbirId = params?.optString("cbirId").orEmpty()
    val image = params?.optString("originalImageUrl").orEmpty()
    val results = when {
        ready.isNotEmpty() -> "https://yandex.com/images/search?$ready"
        cbirId.isNotEmpty() -> buildString {
            append("https://yandex.com/images/search?rpt=imageview&cbir_page=similar&cbir_id=")
            append(URLEncoder.encode(cbirId, "UTF-8"))
            if (image.isNotEmpty()) append("&url=").append(URLEncoder.encode(image, "UTF-8"))
        }
        else -> throw IllegalStateException(
            "Yandex replied $code: " + body.take(300).replace(Regex("<[^>]*>"), " ").trim()
        )
    }
    YandexUpload(results, image.ifEmpty { null })
}

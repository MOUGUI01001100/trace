package com.lahcen.trace

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Uploads the photo to Yandex straight from the app (not from inside the web page),
 * and returns the address of the results page to open.
 */
suspend fun yandexUpload(jpeg: ByteArray, userAgent: String): String = withContext(Dispatchers.IO) {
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
        JSONObject(body).getJSONArray("blocks").getJSONObject(0)
            .getJSONObject("params").getString("url")
    }.getOrNull()
        ?: throw IllegalStateException(
            "Yandex replied $code: " + body.take(300).replace(Regex("<[^>]*>"), " ").trim()
        )
    "https://yandex.com/images/search?$params"
}

package com.lahcen.trace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** What the user wants to search for. */
sealed interface Query {
    class Photo(val jpeg: ByteArray, val preview: ImageBitmap) : Query
    class Link(val url: String) : Query
}

private const val MAX_SIDE = 1600

/** Decode any picked/shared image, shrink it to a sensible upload size and re-encode as JPEG. */
suspend fun loadPhoto(ctx: Context, uri: Uri): Query.Photo = withContext(Dispatchers.IO) {
    val source = ImageDecoder.createSource(ctx.contentResolver, uri)
    val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(w, h))
        decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
    Query.Photo(out.toByteArray(), bmp.asImageBitmap())
}

/** Pull the first http(s) link out of shared text. */
fun extractUrl(text: String): String? =
    Regex("""https?://\S+""").find(text)?.value

package com.lahcen.trace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** What the user wants to search for. */
sealed interface Query {
    class Photo(val jpeg: ByteArray, val preview: ImageBitmap) : Query {
        val bitmap: Bitmap get() = preview.asAndroidBitmap()
    }
    class Link(val url: String) : Query
}

private const val MAX_SIDE = 1600

/** Decode any picked/shared image, shrunk to at most [maxSide] pixels on its longest side. */
suspend fun loadBitmap(ctx: Context, uri: Uri, maxSide: Int = MAX_SIDE): Bitmap = withContext(Dispatchers.IO) {
    val source = ImageDecoder.createSource(ctx.contentResolver, uri)
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val scale = minOf(1f, maxSide.toFloat() / maxOf(w, h))
        decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}

/**
 * Turn a bitmap into a searchable photo. Re-encoding the pixels as a fresh JPEG means
 * no location, camera or other EXIF metadata from the original file is ever uploaded.
 */
fun photoFromBitmap(src: Bitmap): Query.Photo {
    val scale = minOf(1f, MAX_SIDE.toFloat() / maxOf(src.width, src.height))
    val bmp = if (scale < 1f) {
        Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true)
    } else src
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
    return Query.Photo(out.toByteArray(), bmp.asImageBitmap())
}

suspend fun loadPhoto(ctx: Context, uri: Uri): Query.Photo {
    val bmp = loadBitmap(ctx, uri)
    return withContext(Dispatchers.Default) { photoFromBitmap(bmp) }
}

fun rotate(bmp: Bitmap, degrees: Int): Bitmap {
    if (degrees % 360 == 0) return bmp
    val m = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}

/** Small preview of a saved JPEG file, for lists. */
suspend fun decodeThumb(path: String, target: Int = 240): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val f = File(path)
        if (!f.exists()) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()
}

/** Pull the first http(s) link out of shared text. */
fun extractUrl(text: String): String? =
    Regex("""https?://\S+""").find(text)?.value

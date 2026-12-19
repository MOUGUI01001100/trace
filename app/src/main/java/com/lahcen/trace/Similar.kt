package com.lahcen.trace

import android.content.Context
import android.graphics.Bitmap

/**
 * How much a result's picture looks like your photo, on the phone: a small image-embedding model
 * (MediaPipe, MobileNet V3 small) turns each picture into a list of numbers; similar pictures get similar
 * lists (cosine close to 1). If the model or library is missing, everything returns null and "All" keeps
 * the engines' own order.
 */
object Similar {
    private const val MODEL = "mobilenet_v3_small.tflite"
    @Volatile private var embedder: com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder? = null
    @Volatile private var failed = false
    private val lock = Any()

    private fun get(ctx: Context): com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder? {
        if (failed) return null
        embedder?.let { return it }
        synchronized(lock) {
            embedder?.let { return it }
            return runCatching {
                // No model in this build: don't even try the library.
                ctx.assets.openFd(MODEL).close()
                val opts = com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder.ImageEmbedderOptions.builder()
                    .setBaseOptions(com.google.mediapipe.tasks.core.BaseOptions.builder().setModelAssetPath(MODEL).build())
                    .setL2Normalize(true)
                    .setRunningMode(com.google.mediapipe.tasks.vision.core.RunningMode.IMAGE)
                    .build()
                com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder.createFromOptions(ctx.applicationContext, opts)
            }.onFailure { failed = true }.getOrNull().also { embedder = it }
        }
    }

    /** The picture's numbers, or null (no model, or the picture couldn't be read). Call off the main thread. */
    fun embed(ctx: Context, bmp: Bitmap): FloatArray? {
        val e = get(ctx) ?: return null
        return runCatching {
            val img = com.google.mediapipe.framework.image.BitmapImageBuilder(bmp.copy(Bitmap.Config.ARGB_8888, false)).build()
            synchronized(lock) { e.embed(img) }.embeddingResult().embeddings().firstOrNull()?.floatEmbedding()
        }.getOrNull()
    }

    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0; var na = 0.0; var nb = 0.0
        for (i in a.indices) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i] }
        return if (na == 0.0 || nb == 0.0) 0f else (dot / Math.sqrt(na * nb)).toFloat()
    }
}

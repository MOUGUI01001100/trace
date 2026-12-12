package com.lahcen.trace

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** An object found in a picture. [box] is in fractions of the picture (0..1). */
class Found(val box: RectF, val label: String?)

/** A detector for live camera frames (fast, tracks objects between frames). */
fun liveObjectDetector(): ObjectDetector = ObjectDetection.getClient(
    ObjectDetectorOptions.Builder()
        .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
        .enableMultipleObjects()
        .enableClassification()
        .build()
)

/** Turn ML Kit's pixel boxes into fractions of an image of [w] x [h]. */
fun toFound(objects: List<com.google.mlkit.vision.objects.DetectedObject>, w: Int, h: Int): List<Found> =
    objects.map { o ->
        val b = o.boundingBox
        Found(
            RectF(
                (b.left / w.toFloat()).coerceIn(0f, 1f), (b.top / h.toFloat()).coerceIn(0f, 1f),
                (b.right / w.toFloat()).coerceIn(0f, 1f), (b.bottom / h.toFloat()).coerceIn(0f, 1f),
            ),
            o.labels.maxByOrNull { it.confidence }?.text,
        )
    }.filter { it.box.width() > 0.04f && it.box.height() > 0.04f }

/** Find the main objects in a photo, on the phone (nothing is uploaded). */
suspend fun detectObjects(bitmap: Bitmap): List<Found> = suspendCancellableCoroutine { cont ->
    val detector = ObjectDetection.getClient(
        ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
    )
    detector.process(InputImage.fromBitmap(bitmap, 0))
        .addOnSuccessListener { list ->
            detector.close()
            cont.resume(toFound(list, bitmap.width, bitmap.height))
        }
        .addOnFailureListener { e -> detector.close(); cont.resumeWithException(e) }
}

/** Describe a photo in a few words ("Shoe", "Plant"…), on the phone. */
suspend fun labelImage(bitmap: Bitmap): List<String> = suspendCancellableCoroutine { cont ->
    val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
    labeler.process(InputImage.fromBitmap(bitmap, 0))
        .addOnSuccessListener { labels ->
            labeler.close()
            cont.resume(labels.filter { it.confidence >= 0.6f }.sortedByDescending { it.confidence }.take(5).map { it.text })
        }
        .addOnFailureListener { e -> labeler.close(); cont.resumeWithException(e) }
}

/** Cut [box] (fractions, with a little margin) out of [bitmap]. */
fun cropTo(bitmap: Bitmap, box: RectF, margin: Float = 0.06f): Bitmap {
    val mx = box.width() * margin
    val my = box.height() * margin
    val l = ((box.left - mx).coerceIn(0f, 1f) * bitmap.width).toInt()
    val t = ((box.top - my).coerceIn(0f, 1f) * bitmap.height).toInt()
    val r = ((box.right + mx).coerceIn(0f, 1f) * bitmap.width).toInt()
    val b = ((box.bottom + my).coerceIn(0f, 1f) * bitmap.height).toInt()
    val w = (r - l).coerceAtLeast(1).coerceAtMost(bitmap.width - l)
    val h = (b - t).coerceAtLeast(1).coerceAtMost(bitmap.height - t)
    return Bitmap.createBitmap(bitmap, l.coerceAtMost(bitmap.width - 1), t.coerceAtMost(bitmap.height - 1), w, h)
}

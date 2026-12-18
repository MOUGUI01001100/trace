package com.lahcen.trace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Read the text in a photo, on the phone (no upload). */
suspend fun recognizeText(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    recognizer.process(InputImage.fromBitmap(bitmap, 0))
        .addOnSuccessListener { result -> recognizer.close(); cont.resume(result.text) }
        .addOnFailureListener { e -> recognizer.close(); cont.resumeWithException(e) }
}

/** Shows the text found in the photo, with copy / translate / share. */
@Composable
fun OcrScreen(photo: Query.Photo, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var text by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(photo) {
        try {
            text = recognizeText(photo.bitmap)
        } catch (e: Exception) {
            error = e.message ?: "Couldn't read text"
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).navigationBarsPadding()) {
        ScreenBar("Text in photo", onBack)
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp)
                .clip(CardShape)
                .background(Card),
        ) {
            val t = text
            when {
                error != null -> Text(error.orEmpty(), color = Muted, modifier = Modifier.padding(20.dp))
                t == null -> AppSpinner(modifier = Modifier.align(Alignment.Center))
                t.isBlank() -> Text("No text found in this photo.", color = Muted, modifier = Modifier.padding(20.dp))
                else -> SelectionContainer(Modifier.verticalScroll(rememberScrollState())) {
                    Text(t, color = Ink, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(20.dp))
                }
            }
        }
        val ready = !text.isNullOrBlank()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (IsIos) {
                GlassCapsule("Copy", null, { copyText(ctx, text.orEmpty()) }, Modifier.weight(1f), height = 50.dp, enabled = ready)
                GlassCapsule("Translate", null, { openInBrowser(ctx, translateTextUrl(text.orEmpty(), prefs.translateLang)) }, Modifier.weight(1f), height = 50.dp, enabled = ready)
                GlassCapsule("Share", null, { shareText(ctx, text.orEmpty()) }, Modifier.weight(1f), height = 50.dp, enabled = ready)
            } else {
            OutlinedButton(onClick = { copyText(ctx, text.orEmpty()) }, enabled = ready, modifier = Modifier.weight(1f)) {
                Text("Copy", color = if (ready) Ink else Muted)
            }
            OutlinedButton(
                onClick = { openInBrowser(ctx, translateTextUrl(text.orEmpty(), prefs.translateLang)) },
                enabled = ready, modifier = Modifier.weight(1f),
            ) { Text("Translate", color = if (ready) Ink else Muted) }
            OutlinedButton(onClick = { shareText(ctx, text.orEmpty()) }, enabled = ready, modifier = Modifier.weight(1f)) {
                Text("Share", color = if (ready) Ink else Muted)
            }
            }
        }
    }
}

private fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("Text from photo", text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

private fun shareText(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

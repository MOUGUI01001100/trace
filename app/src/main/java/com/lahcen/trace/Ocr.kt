package com.lahcen.trace

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.border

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
            error = e.message ?: str(R.string.couldn_t_read_text)
        }
    }

    val haptics = rememberHaptics()
    val dark = Palette.dark
    val cardBg = Tok.raised
    val cardLine = Tok.raisedLine
    Column(Modifier.fillMaxSize().background(Bg).navigationBarsPadding()) {
        ScreenBar(str(R.string.copy_text), onBack)
        // The photo it came from, small, with a short summary next to it.
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
                photo.preview, null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
            )
            Column(Modifier.padding(start = 14.dp)) {
                Text(str(R.string.text_in_this_photo), color = Ink, fontSize = TextSize.Callout)
                val t = text
                Text(
                    when { error != null -> str(R.string.couldn_t_read_it); t == null -> str(R.string.reading_on_your_phone); t.isBlank() -> str(R.string.nothing_found); else -> str(R.string.x_lines_select_any_part, t.lines().count { it.isNotBlank() }) },
                    color = Muted, fontSize = TextSize.Footnote,
                )
            }
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(cardBg)
                .border(1.dp, cardLine, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)),
        ) {
            val t = text
            when {
                error != null -> EmptyState(str(R.string.couldn_t_read_the_text), error.orEmpty(), LineIcons.Text)
                t == null -> AppSpinner(modifier = Modifier.align(Alignment.Center))
                t.isBlank() -> EmptyState(str(R.string.no_text_found), str(R.string.try_circling_the_part_with_the), LineIcons.Text)
                else -> SelectionContainer(Modifier.verticalScroll(rememberScrollState())) {
                    Text(t, color = Ink, fontSize = TextSize.Callout, lineHeight = 24.sp, modifier = Modifier.padding(20.dp))
                }
            }
        }
        val ready = !text.isNullOrBlank()
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ClaudeButton(str(R.string.copy), { haptics.success(); copyText(ctx, text.orEmpty()) }, Modifier.weight(1f), ready, null, true)
            ClaudeButton(str(R.string.translate), { haptics.tap(); openInBrowser(ctx, translateTextUrl(text.orEmpty(), prefs.translateLang)) }, Modifier.weight(1f), ready, null, false)
            ClaudeButton(str(R.string.share), { haptics.tap(); shareText(ctx, text.orEmpty()) }, Modifier.weight(1f), ready, null, false)
        }
    }
}

private fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText(str(R.string.text_from_photo), text))
    Toast.makeText(ctx, str(R.string.copied), Toast.LENGTH_SHORT).show()
}

private fun shareText(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

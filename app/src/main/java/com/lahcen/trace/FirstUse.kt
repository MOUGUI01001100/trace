package com.lahcen.trace

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** One-time help for new and updated users: "What's new", the first results' tips, the circled screenshot. */
object FirstUse {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("first_use", Context.MODE_PRIVATE)
    fun seen(ctx: Context, key: String) = sp(ctx).getBoolean(key, false)
    fun mark(ctx: Context, key: String) = sp(ctx).edit().putBoolean(key, true).apply()

    /** Which "What's new" this build shows (changeable over the air with the text). */
    fun whatsNewId(): String = tx("whatsNewId", "131")

    /** The help card on screen now, if any: other tips wait for it (one card at a time). */
    var cardUp by androidx.compose.runtime.mutableStateOf<String?>(null)

    /** A fresh install has nothing "new": the welcome pages already showed it all. */
    fun skipWhatsNew(ctx: Context) = mark(ctx, "whatsNew_" + whatsNewId())
}

/** "What's new": once after an update that brings new features (not after a fresh install). */
@Composable
fun WhatsNewCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val key = "whatsNew_" + FirstUse.whatsNewId()
    var show by remember { mutableStateOf(!FirstUse.seen(ctx, key)) }
    // Waits while the photo-access card is asking (one card at a time).
    val asking = ctx.checkSelfPermission(android.Manifest.permission.READ_MEDIA_IMAGES) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
        run { Tips.init(ctx); !Tips.seen("shotAccess") }
    if (!show || asking) return
    UpWhile(key)
    val lines = tx("whatsNew", str(R.string.whats_new_items)).split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return
    HelpCard(str(R.string.whats_new), lines, modifier) { FirstUse.mark(ctx, key); show = false }
}

/** The first results: what "Exact copies" means, your photo at the edge, press-and-hold. Shown once. */
@Composable
fun FirstResultsTips(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(!FirstUse.seen(ctx, "resultsTips")) }
    if (!show) return
    UpWhile("resultsTips")
    HelpCard(null, listOf(str(R.string.tip_copies), str(R.string.tip_photo_edge), str(R.string.tip_long_press)), modifier) {
        FirstUse.mark(ctx, "resultsTips"); show = false
    }
}

/** Marks [key] as the card on screen while it's shown. */
@Composable
private fun UpWhile(key: String) {
    androidx.compose.runtime.DisposableEffect(key) { FirstUse.cardUp = key; onDispose { if (FirstUse.cardUp == key) FirstUse.cardUp = null } }
}

/** A small card of short points with "Got it"; read out by TalkBack when it appears. */
@Composable
private fun HelpCard(title: String?, lines: List<String>, modifier: Modifier, onDone: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth()
            .shadow(if (title == null) 16.dp else 0.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))
            .clip(shape).background(Cards.solid).border(1.dp, Cards.edge, shape)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 12.dp),
    ) {
        if (title != null) Text(title, color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 8.dp).semantics { heading() })
        lines.forEach { l ->
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 8.dp, end = 10.dp).size(6.dp).clip(CircleShape).background(Color(0xFFD97757)))
                Text(l, color = cs.onSurface, fontSize = TextSize.Subhead)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
            ClaudeButton(str(R.string.got_it), { haptics.tap(); onDone() }, Modifier, true, null, true)
        }
    }
}

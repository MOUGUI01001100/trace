package com.lahcen.trace

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Coral = Ui.Accent
private val CoralLight = Color(0xFFE0805F)
private val CoralDeep = Color(0xFFC9603F)
private val Tick = Color(0xFF7CC59A)

/**
 * The no-ads button on home, beside incognito. Grey like the other top buttons, with an "AD" crossed out;
 * a small orange dot until it's first tapped. While the 24 h reward runs it turns into a soft orange pill
 * with the hours left. Tapping it opens a sheet that explains the offer (or how long is left).
 */
@Composable
fun NoAdsButton() {
    if (!Flags.ads || !Flags.adsRewarded) return
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val prefs = remember { ctx.getSharedPreferences("ads", android.content.Context.MODE_PRIVATE) }
    var seen by remember { mutableStateOf(prefs.getBoolean("noAdsSeen", false)) }
    // The dot asks for attention only for a short while: after the app has been opened 3 times it goes too, tapped or not.
    LaunchedEffect(Unit) {
        if (!seen) {
            val n = prefs.getInt("noAdsDotOpens", 0) + 1
            prefs.edit().putInt("noAdsDotOpens", n).apply()
            if (n >= 3) { seen = true; prefs.edit().putBoolean("noAdsSeen", true).apply() }
        }
    }
    var open by remember { mutableStateOf(false) }
    // The hours left are re-read every minute and right after a reward.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); now = System.currentTimeMillis() } }
    val tick = Ads.rewardTick
    val until = remember(now, tick) { Ads.freeUntil(ctx) }
    val left = if (until > now) Ads.hoursOf(until - now) else 0
    val active = left > 0
    val cs = MaterialTheme.colorScheme
    // While it's new, the button says what it is ("No ads"), so the icon alone isn't a riddle; then just the icon.
    val labelled = !seen && !active
    val width by animateDpAsState(if (active) 74.dp else if (labelled) 98.dp else 40.dp, spring(dampingRatio = 0.75f, stiffness = 420f), label = "noAdsW")
    val bg by animateColorAsState(if (active) Coral.copy(alpha = 0.16f) else ClaudeFill, tween(260), label = "noAdsBg")
    val ink = if (active) (if (Palette.dark) Color(0xFFF0A88E) else CoralDeep) else cs.onSurface
    Box(
        Modifier.padding(end = 8.dp).springPress(0.92f).height(40.dp).width(width).clip(CircleShape).background(bg)
            .then(if (active) Modifier.border(1.dp, Coral.copy(alpha = 0.45f), CircleShape) else Modifier)
            .clickable(onClickLabel = str(R.string.no_ads_24h)) {
                haptics.tap(); open = true
                if (!seen) { seen = true; prefs.edit().putBoolean("noAdsSeen", true).apply() }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(LineIcons.NoAds, str(R.string.no_ads_24h), tint = ink, modifier = Modifier.size(20.dp))
            if (active) Text(str(R.string.hours_short, left), color = ink, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            else if (labelled) Text(str(R.string.no_ads_short), color = ink, fontSize = TextSize.Footnote.barCapped(), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        if (!seen && !active) Box(
            Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp).size(9.dp).clip(CircleShape)
                .background(ClaudeFill).padding(1.5.dp).clip(CircleShape).background(Coral),
        )
    }
    if (open) NoAdsSheet(active, left, until) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoAdsSheet(active: Boolean, left: Int, until: Long, close: () -> Unit) {
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = close, sheetState = state, containerColor = cs.surfaceContainer) {
        SheetHeader(str(R.string.no_ads_24h), close)
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 20.dp)) {
            if (!active) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(CoralLight, CoralDeep))),
                    contentAlignment = Alignment.Center,
                ) { Icon(LineIcons.NoAds, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                Text(str(R.string.no_ads_sheet_body), color = cs.onSurfaceVariant, fontSize = TextSize.Callout, lineHeight = 21.sp, modifier = Modifier.padding(top = 16.dp))
                Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(R.string.no_ads_tick_free, R.string.no_ads_tick_same, R.string.no_ads_tick_tomorrow).forEach { id ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(Tick.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(LineIcons.Check, null, tint = Tick, modifier = Modifier.size(14.dp))
                            }
                            Text(str(id), color = cs.onSurface, fontSize = TextSize.Subhead, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                SheetButton(str(R.string.watch_video), primary = true, icon = true) {
                    haptics.tap(); close()
                    (ctx as? Activity)?.let { act ->
                        Ads.watchForAdFree(act) { ok -> Notice.show(str(if (ok) R.string.ads_thanks else R.string.ads_unavailable)) }
                    }
                }
                SheetButton(str(R.string.keep_ads), primary = false) { close() }
            } else {
                // While ad-free: a ring of the time left, and until when.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                        val track = cs.onSurface.copy(alpha = 0.1f)
                        Canvas(Modifier.size(60.dp)) {
                            val w = 5.dp.toPx()
                            val sz = Size(size.width - w, size.height - w)
                            val tl = Offset(w / 2, w / 2)
                            drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w))
                            drawArc(Coral, -90f, 360f * (left / 24f).coerceIn(0f, 1f), false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                        }
                        Text(str(R.string.hours_short, left), color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(str(R.string.ad_free_title), color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 23.sp)
                        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(until))
                        Text(str(R.string.ad_free_left, left, time), color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                // A friendly, fair way to support Trace: one more video = 24 h more ad-free (a real reward, as AdMob wants).
                if (left <= Ads.MAX_FREE_HOURS - 24) {
                    Row(
                        Modifier.padding(top = 22.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Coral.copy(alpha = 0.10f)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CuteFace(Modifier.size(52.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(str(R.string.love_trace), color = cs.onSurface, fontSize = TextSize.Callout, fontWeight = FontWeight.SemiBold)
                            Text(str(R.string.watch_one_more_24h), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, lineHeight = 17.sp)
                        }
                        Box(
                            Modifier.height(40.dp).clip(CircleShape).background(Coral).clickable {
                                haptics.tap(); close()
                                (ctx as? Activity)?.let { act -> Ads.watchForAdFree(act) { ok -> Notice.show(str(if (ok) R.string.ads_thanks else R.string.ads_unavailable)) } }
                            }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) { Text(str(R.string.add_24h), color = Color.White, fontSize = TextSize.Subhead, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Spacer(Modifier.height(20.dp))
                SheetButton(str(R.string.great), primary = true) { haptics.tap(); close() }
            }
        }
    }
}

@Composable
private fun SheetButton(text: String, primary: Boolean, icon: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(top = if (primary) 0.dp else 6.dp).height(if (primary) 52.dp else 46.dp).clip(CircleShape)
            .then(if (primary) Modifier.background(cs.onSurface) else Modifier)
            .clickable(onClickLabel = text, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon) Icon(LineIcons.Play, null, tint = cs.surface, modifier = Modifier.size(16.dp).padding(end = 0.dp))
        if (icon) Spacer(Modifier.width(8.dp))
        Text(text, color = if (primary) cs.surface else cs.onSurfaceVariant, fontSize = TextSize.Callout, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** A little happy face (round, coral) that bobs and winks now and then. */
@Composable
private fun CuteFace(modifier: Modifier) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "face")
    val bob by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "bob")
    val wink by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(3200)), label = "wink")
    Canvas(modifier.graphicsLayer { translationY = -3.dp.toPx() * bob; rotationZ = (bob - 0.5f) * 6f }) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(Brush.linearGradient(listOf(CoralLight, CoralDeep), Offset(0f, 0f), Offset(size.width, size.height)), r, c)
        val eyeY = c.y - r * 0.15f
        val ink = Color(0xFF2A1A14)
        drawCircle(ink, r * 0.11f, Offset(c.x - r * 0.33f, eyeY))
        // Right eye winks for a moment every few seconds.
        if (wink in 0.9f..0.96f) drawLine(ink, Offset(c.x + r * 0.22f, eyeY), Offset(c.x + r * 0.44f, eyeY), strokeWidth = r * 0.09f, cap = StrokeCap.Round)
        else drawCircle(ink, r * 0.11f, Offset(c.x + r * 0.33f, eyeY))
        drawArc(ink, 20f, 140f, false, Offset(c.x - r * 0.38f, c.y - r * 0.12f), Size(r * 0.76f, r * 0.62f), style = Stroke(r * 0.09f, cap = StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.35f), r * 0.1f, Offset(c.x - r * 0.55f, c.y + r * 0.2f))
        drawCircle(Color.White.copy(alpha = 0.35f), r * 0.1f, Offset(c.x + r * 0.55f, c.y + r * 0.2f))
    }
}

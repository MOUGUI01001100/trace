package com.lahcen.trace

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private class Page(val title: String, val body: String, val art: DrawScope.(Color, Color, Color) -> Unit)

private fun pages() = listOf(
    Page(
        str(R.string.find_where_any_image_comes_from),
        str(R.string.pick_a_photo_take_one_or),
    ) { accent, card, line -> artPhoto(accent, card, line) },
    Page(
        str(R.string.onb_copies_title),
        str(R.string.onb_copies_body),
    ) { accent, card, line -> artCopies(accent, card, line) },
    Page(
        str(R.string.onb_sites_title),
        str(R.string.onb_sites_body),
    ) { accent, card, line -> artRail(accent, card, line) },
    Page(
        str(R.string.search_from_anywhere),
        str(R.string.onb_share_body),
    ) { accent, card, line -> artTiles(accent, card, line) },
)

/** Four short welcome screens shown on first launch: search, exact copies, sites and the rail, sharing. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    // Built here (not once at start-up) so the pages follow the app's current language.
    val pages = remember { pages() }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val last = pager.currentPage == pages.lastIndex

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
            AppTextButton(onClick = onDone) { Text(str(R.string.skip), color = Muted) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
            val p = pages[i]
            // Claude-style art: white lines on soft dark cards.
            val accent = Ink
            val card = Tok.raised
            val line = Tok.raisedLine
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Canvas(Modifier.size(240.dp)) { p.art(this, accent, card, line) }
                Spacer(Modifier.height(36.dp))
                Text(p.title, color = Ink, fontSize = TextSize.LargeTitle, fontFamily = HeadFont, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(p.body, color = Muted, fontSize = TextSize.Body, lineHeight = 22.sp, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages.size) { i ->
                val selected = i == pager.currentPage
                val w by animateDpAsState(if (selected) 22.dp else 8.dp, label = "dotWidth")
                val c by animateColorAsState(if (selected) Ink else Muted.copy(alpha = 0.35f), label = "dotColor")
                Box(Modifier.padding(horizontal = 4.dp).height(8.dp).width(w).clip(CircleShape).background(c))
            }
        }
        // Before the first search: where the photo goes, with the full policy one tap away.
        if (last) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Text(
                str(R.string.photos_go_to_engines), color = Muted, fontSize = TextSize.Footnote, lineHeight = 18.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = str(R.string.privacy_policy)) { openPrivacyPolicy(ctx) }.padding(vertical = 6.dp),
            )
        }
        ClaudeButton(
            if (last) str(R.string.get_started) else str(R.string.next),
            {
                if (last) { haptics.success(); onDone() } else { haptics.tap(); scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
            },
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), true, null, true,
        )
    }
}

// ---- Simple illustrations, drawn in code so they follow the theme ----

private fun DrawScope.brackets(c: Color, l: Float, t: Float, r: Float, b: Float, arm: Float, sw: Float) {
    val st = Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
        val p = androidx.compose.ui.graphics.Path().apply { moveTo(x, y + dy * arm); lineTo(x, y); lineTo(x + dx * arm, y) }
        drawPath(p, c, style = st)
    }
    corner(l, t, 1f, 1f); corner(r, t, -1f, 1f); corner(l, b, 1f, -1f); corner(r, b, -1f, -1f)
}

private fun DrawScope.artPhoto(accent: Color, card: Color, line: Color) {
    val w = size.width
    drawRoundRect(card, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.62f), CornerRadius(40f))
    drawRoundRect(line, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.62f), CornerRadius(40f), style = Stroke(3f))
    drawCircle(accent.copy(alpha = 0.18f), w * 0.07f, Offset(w * 0.3f, w * 0.27f))
    drawRoundRect(accent.copy(alpha = 0.10f), Offset(w * 0.16f, w * 0.46f), Size(w * 0.68f, w * 0.2f), CornerRadius(24f))
    // the Search pill
    drawRoundRect(accent, Offset(w * 0.26f, w * 0.8f), Size(w * 0.48f, w * 0.13f), CornerRadius(w * 0.065f))
    drawCircle(card, w * 0.025f, Offset(w * 0.36f, w * 0.865f), style = Stroke(w * 0.012f))
    drawRoundRect(card, Offset(w * 0.42f, w * 0.855f), Size(w * 0.22f, w * 0.02f), CornerRadius(8f))
}

private fun DrawScope.artDots(accent: Color, card: Color, line: Color) {
    // The photo card with an object in it, and a hand-drawn circle around the object (circle to search).
    val w = size.width
    drawRoundRect(card, Offset(w * 0.08f, w * 0.08f), Size(w * 0.84f, w * 0.84f), CornerRadius(40f))
    drawRoundRect(line, Offset(w * 0.08f, w * 0.08f), Size(w * 0.84f, w * 0.84f), CornerRadius(40f), style = Stroke(3f))
    drawRoundRect(accent.copy(alpha = 0.10f), Offset(w * 0.32f, w * 0.3f), Size(w * 0.36f, w * 0.4f), CornerRadius(30f))
    val k = w / 240f
    val loop = androidx.compose.ui.graphics.Path().apply {
        moveTo(120f * k, 52f * k)
        cubicTo(160f * k, 52f * k, 182f * k, 82f * k, 180f * k, 116f * k)
        cubicTo(178f * k, 152f * k, 152f * k, 176f * k, 118f * k, 176f * k)
        cubicTo(82f * k, 176f * k, 60f * k, 150f * k, 60f * k, 116f * k)
        cubicTo(60f * k, 82f * k, 84f * k, 54f * k, 116f * k, 53f * k)
    }
    drawPath(loop, accent, style = Stroke(w * 0.016f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(accent, w * 0.025f, Offset(116f * k, 53f * k))
}

private fun DrawScope.artTiles(accent: Color, card: Color, line: Color) {
    val w = size.width
    val tile = w * 0.3f
    for (r in 0..1) for (c in 0..1) {
        val o = Offset(w * 0.17f + c * (tile + w * 0.06f), w * 0.17f + r * (tile + w * 0.06f))
        val on = r == 0 && c == 0
        drawRoundRect(if (on) accent else card, o, Size(tile, tile), CornerRadius(36f))
        if (!on) drawRoundRect(line, o, Size(tile, tile), CornerRadius(36f), style = Stroke(3f))
    }
    val center = Offset(w * 0.17f + tile / 2, w * 0.17f + tile / 2)
    brackets(card, center.x - tile * 0.22f, center.y - tile * 0.22f, center.x + tile * 0.22f, center.y + tile * 0.22f, tile * 0.12f, tile * 0.06f)
}

private fun DrawScope.artCopies(accent: Color, card: Color, line: Color) {
    // Your photo, and a result that is the same picture: bigger, tilted, with the orange "copy" mark.
    val w = size.width
    drawRoundRect(card, Offset(w * 0.08f, w * 0.3f), Size(w * 0.34f, w * 0.42f), CornerRadius(26f))
    drawRoundRect(line, Offset(w * 0.08f, w * 0.3f), Size(w * 0.34f, w * 0.42f), CornerRadius(26f), style = Stroke(3f))
    drawCircle(accent.copy(alpha = 0.22f), w * 0.07f, Offset(w * 0.25f, w * 0.47f))
    rotate(8f, Offset(w * 0.68f, w * 0.5f)) {
        drawRoundRect(card, Offset(w * 0.46f, w * 0.18f), Size(w * 0.44f, w * 0.6f), CornerRadius(30f))
        drawRoundRect(line, Offset(w * 0.46f, w * 0.18f), Size(w * 0.44f, w * 0.6f), CornerRadius(30f), style = Stroke(3f))
        drawCircle(accent.copy(alpha = 0.22f), w * 0.1f, Offset(w * 0.68f, w * 0.42f))
    }
    drawCircle(Color(0xFFD97757), w * 0.065f, Offset(w * 0.86f, w * 0.2f))
    val tick = androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.83f, w * 0.2f); lineTo(w * 0.855f, w * 0.225f); lineTo(w * 0.895f, w * 0.175f) }
    drawPath(tick, Color.White, style = Stroke(w * 0.014f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

private fun DrawScope.artRail(accent: Color, card: Color, line: Color) {
    // A website page, and the small rail in its corner: results above, your photo (orange ring) below.
    val w = size.width
    drawRoundRect(card, Offset(w * 0.12f, w * 0.06f), Size(w * 0.76f, w * 0.88f), CornerRadius(34f))
    drawRoundRect(line, Offset(w * 0.12f, w * 0.06f), Size(w * 0.76f, w * 0.88f), CornerRadius(34f), style = Stroke(3f))
    for (i in 0..3) drawRoundRect(accent.copy(alpha = 0.10f), Offset(w * 0.2f, w * (0.16f + i * 0.13f)), Size(w * (if (i % 2 == 0) 0.5f else 0.36f), w * 0.06f), CornerRadius(12f))
    drawRoundRect(accent, Offset(w * 0.66f, w * 0.56f), Size(w * 0.16f, w * 0.32f), CornerRadius(w * 0.08f))
    for (r in 0..1) for (c in 0..1) drawRoundRect(card, Offset(w * (0.695f + c * 0.05f), w * (0.6f + r * 0.05f)), Size(w * 0.042f, w * 0.042f), CornerRadius(5f))
    drawCircle(Color(0xFFD97757), w * 0.05f, Offset(w * 0.74f, w * 0.8f))
    drawCircle(card, w * 0.036f, Offset(w * 0.74f, w * 0.8f))
}

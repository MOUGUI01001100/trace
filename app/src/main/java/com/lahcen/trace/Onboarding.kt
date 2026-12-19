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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private class Page(val title: String, val body: String, val art: DrawScope.(Color, Color, Color) -> Unit)

private val pages = listOf(
    Page(
        "Find where any image comes from",
        "Pick a photo, take one, or share an image to Trace from any app. Google Lens, Bing and Yandex search it at once.",
    ) { accent, card, line -> artPhoto(accent, card, line) },
    Page(
        "Circle what you want",
        "Draw around any part of the photo, or tap one of the small dots, to search just that shoe, plant or bag.",
    ) { accent, card, line -> artDots(accent, card, line) },
    Page(
        "Search from anywhere",
        "Add the \"Search screenshot\" tile to Quick Settings, put the widget on your home screen, or long-press the Trace icon.",
    ) { accent, card, line -> artTiles(accent, card, line) },
)

/** Three short welcome screens shown on first launch. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val last = pager.currentPage == pages.lastIndex

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.End) {
            AppTextButton(onClick = onDone) { Text("Skip", color = Muted) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
            val p = pages[i]
            // Claude-style art: white lines on soft dark cards.
            val accent = Ink
            val card = if (Palette.dark) Color(0xFF1C1C1C) else Card
            val line = if (Palette.dark) Color(0xFF2E2E2E) else Line
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Canvas(Modifier.size(240.dp)) { p.art(this, accent, card, line) }
                Spacer(Modifier.height(36.dp))
                Text(p.title, color = Ink, fontSize = 26.sp, fontFamily = HeadFont, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(p.body, color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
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
        ClaudeButton(
            if (last) "Get started" else "Next",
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
    val w = size.width
    drawRoundRect(card, Offset(w * 0.08f, w * 0.08f), Size(w * 0.84f, w * 0.84f), CornerRadius(40f))
    drawRoundRect(line, Offset(w * 0.08f, w * 0.08f), Size(w * 0.84f, w * 0.84f), CornerRadius(40f), style = Stroke(3f))
    drawRoundRect(accent.copy(alpha = 0.10f), Offset(w * 0.3f, w * 0.3f), Size(w * 0.4f, w * 0.36f), CornerRadius(30f))
    brackets(accent, w * 0.26f, w * 0.26f, w * 0.74f, w * 0.7f, w * 0.08f, w * 0.018f)
    listOf(Offset(0.22f, 0.8f), Offset(0.8f, 0.2f)).forEach { o ->
        val c = Offset(o.x * w, o.y * w)
        drawCircle(accent.copy(alpha = 0.22f), w * 0.04f, c)
        drawCircle(accent, w * 0.018f, c)
    }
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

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
        "Tap to search one object",
        "Trace spots the objects in your photo and in the camera. Tap a dot to search just that shoe, plant or bag.",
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
            val accent = Accent
            val card = Card
            val line = Line
            Column(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Canvas(Modifier.size(240.dp)) { p.art(this, accent, card, line) }
                Spacer(Modifier.height(36.dp))
                Text(p.title, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(p.body, color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages.size) { i ->
                val selected = i == pager.currentPage
                val w by animateDpAsState(if (selected) 22.dp else 8.dp, label = "dotWidth")
                val c by animateColorAsState(if (selected) Accent else Line, label = "dotColor")
                Box(Modifier.padding(horizontal = 4.dp).height(8.dp).width(w).clip(CircleShape).background(c))
            }
        }
        PrimaryButton(
            if (last) "Get started" else "Next",
            onClick = {
                if (last) { haptics.success(); onDone() } else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}

// ---- Simple illustrations, drawn in code so they follow the theme ----

private fun DrawScope.artPhoto(accent: Color, card: Color, line: Color) {
    val w = size.width
    drawRoundRect(card, Offset(w * 0.12f, w * 0.18f), Size(w * 0.62f, w * 0.5f), CornerRadius(28f))
    drawRoundRect(line, Offset(w * 0.12f, w * 0.18f), Size(w * 0.62f, w * 0.5f), CornerRadius(28f), style = Stroke(3f))
    drawCircle(accent.copy(alpha = 0.35f), w * 0.07f, Offset(w * 0.3f, w * 0.34f))
    drawRoundRect(accent.copy(alpha = 0.18f), Offset(w * 0.18f, w * 0.48f), Size(w * 0.5f, w * 0.14f), CornerRadius(14f))
    drawCircle(accent, w * 0.14f, Offset(w * 0.66f, w * 0.66f), style = Stroke(w * 0.035f))
    drawLine(accent, Offset(w * 0.76f, w * 0.76f), Offset(w * 0.88f, w * 0.88f), strokeWidth = w * 0.045f)
}

private fun DrawScope.artDots(accent: Color, card: Color, line: Color) {
    val w = size.width
    drawRoundRect(card, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.8f), CornerRadius(32f))
    drawRoundRect(line, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.8f), CornerRadius(32f), style = Stroke(3f))
    listOf(Offset(0.35f, 0.38f), Offset(0.64f, 0.55f), Offset(0.42f, 0.7f)).forEachIndexed { i, o ->
        val c = Offset(o.x * w, o.y * w)
        drawCircle(accent.copy(alpha = if (i == 1) 0.25f else 0.12f), w * 0.09f, c)
        drawCircle(Color.White, w * 0.035f, c)
        drawCircle(accent, w * 0.055f, c, style = Stroke(4f))
    }
}

private fun DrawScope.artTiles(accent: Color, card: Color, line: Color) {
    val w = size.width
    val tile = w * 0.3f
    for (r in 0..1) for (c in 0..1) {
        val o = Offset(w * 0.17f + c * (tile + w * 0.06f), w * 0.17f + r * (tile + w * 0.06f))
        val on = r == 0 && c == 0
        drawRoundRect(if (on) accent else card, o, Size(tile, tile), CornerRadius(30f))
        if (!on) drawRoundRect(line, o, Size(tile, tile), CornerRadius(30f), style = Stroke(3f))
    }
    val center = Offset(w * 0.17f + tile / 2, w * 0.17f + tile / 2)
    drawCircle(card, tile * 0.18f, center, style = Stroke(tile * 0.06f))
}

@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lahcen.trace

import androidx.compose.ui.draw.drawWithContent

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.combinedClickable

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Calendar
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import kotlinx.coroutines.withContext

/*
 * Trace's one look, inspired by the Claude Android app: warm greys, serif headings, a ☰ drawer,
 * and a dock at the bottom made for pictures (Photos, Camera, more ways, paste a link).
 * Built from plain Material 3 parts so it feels at home on Android.
 */

@Composable
internal fun ComposerTool(icon: ImageVector, label: String, modifier: Modifier, selected: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    // Claude-style pill: round ends, soft fill, no outline; the chosen one is white like Claude's main button.
    Row(
        modifier.springPress().height(44.dp).clip(CircleShape).background(if (selected) cs.onSurface else Cards.button)
            .clickable(enabled = !selected, onClickLabel = label, onClick = onClick)
            .semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        val c = if (selected) cs.surface else cs.onSurface
        Icon(icon, null, tint = c, modifier = Modifier.size(18.dp))
        Text(label, color = c, fontSize = TextSize.Subhead.barCapped(), modifier = Modifier.padding(start = 8.dp), maxLines = 1)
    }
}

internal val DockShape = Ui.BarShape

@Composable
internal fun Modifier.dock(): Modifier {
    val cs = MaterialTheme.colorScheme
    // Same floating card as the results and website bars.
    return this.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 12.dp).fillMaxWidth()
        .shadow(14.dp, DockShape, ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f), spotColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
        .clip(DockShape).background(Cards.bg)
        .border(1.dp, Cards.edge, DockShape)
}

/** The dock once a photo or link is chosen: which engines will run, and one big Search button. */
@Composable
internal fun ComposerReadyDock(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val ctx = LocalContext.current
    val all = remember { Prefs(ctx).visibleEngines() }
    // Tap an engine to leave it out of this search (at least one stays on). Settings sets the defaults.
    var off by remember(s.query) { mutableStateOf(emptySet<Engine>()) }
    val engines = all.filter { it !in off }
    var picker by remember { mutableStateOf(false) }
    // Concept 2: an engine stack ("G B Y S · 3 of 4 ⌄") that opens the engine picker, and a white Search pill.
    Row(Modifier.dock().padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            Row(
                Modifier.heightIn(min = 50.dp).clip(CircleShape).border(1.dp, cs.outlineVariant, CircleShape)
                    .clickable(onClickLabel = str(R.string.choose_engines)) { haptics.tick(); picker = true }
                    .padding(start = 12.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Overlapping round badges, each 21dp to the right of the one before; left ones sit on top.
                Box(Modifier.width((30 + 21 * (all.size - 1)).dp).height(30.dp)) {
                    all.forEachIndexed { i, e ->
                        val on = e !in off
                        Box(
                            Modifier.offset(x = (21 * i).dp).zIndex((all.size - i).toFloat())
                                .size(30.dp).clip(CircleShape).background(cs.surfaceContainerHigh).padding(2.dp).clip(CircleShape)
                                .background(if (on) androidx.compose.ui.graphics.Color.White else cs.surfaceContainerHigh)
                                .then(if (on) Modifier else Modifier.border(1.dp, cs.outline, CircleShape)),
                            contentAlignment = Alignment.Center,
                        ) {
                            // The engine's real icon (left out of this search: faded).
                            Box(Modifier.graphicsLayer { alpha = if (on) 1f else 0.35f }) { SiteDot(UrlParams.host(e.origin) ?: e.title, 18) }
                        }
                    }
                }
                Text(plural(R.plurals.x_engines, engines.size), color = cs.onSurface, fontSize = TextSize.Subhead.barCapped(), modifier = Modifier.padding(start = 10.dp))
                Icon(LineIcons.ChevronDown, null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp).size(14.dp))
            }
            if (picker) {
                val d = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.ui.window.Popup(
                    alignment = Alignment.BottomStart,
                    offset = with(d) { androidx.compose.ui.unit.IntOffset(2.dp.roundToPx(), -69.dp.roundToPx()) },
                    onDismissRequest = { picker = false },
                    properties = androidx.compose.ui.window.PopupProperties(focusable = true),
                ) {
                    // Matches Claude's "+" menu: 220dp card, 28dp corners, #303030 with a #393939 hairline,
                    // 48dp rows, 20dp icon then 17sp label, no title, no shadow.
                    val dark = cs.surface.luminance() < 0.5f
                    val cardBg = Tok.popup
                    val cardLine = Tok.popupLine
                    Column(
                        Modifier.width(220.dp).clip(RoundedCornerShape(28.dp))
                            .background(cardBg).border(1.dp, cardLine, RoundedCornerShape(28.dp)).padding(vertical = 8.dp),
                    ) {
                        all.forEach { e ->
                            val on = e !in off
                            Row(
                                Modifier.fillMaxWidth().height(48.dp)
                                    .clickable(onClickLabel = if (on) str(R.string.leave_out_x, e.title) else str(R.string.use_x, e.title)) {
                                        if (on && engines.size == 1) return@clickable // keep at least one
                                        haptics.tick(); off = if (on) off + e else off - e
                                    }
                                    .padding(start = 20.dp, end = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EngineBadge(e, 20.dp)
                                Text(e.title, color = if (on) cs.onSurface else cs.onSurfaceVariant, fontSize = TextSize.Headline.barCapped(), maxLines = 1, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                if (on) Icon(LineIcons.Check, null, tint = cs.onSurface, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.weight(1f).heightIn(min = 50.dp).clip(CircleShape)
                .background(if (s.ready) cs.onSurface else Cards.button)
                .clickable(enabled = s.ready, onClickLabel = str(R.string.search)) {
                    haptics.success(); SearchSession.engines = engines.takeIf { off.isNotEmpty() }; act.search()
                },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            val c = if (s.ready) cs.surface else cs.onSurfaceVariant
            if (s.busy) Text(str(R.string.getting_ready), color = c, fontSize = TextSize.Callout.barCapped(), fontWeight = FontWeight.SemiBold, maxLines = 1)
            else {
                Icon(LineIcons.Search, null, tint = c, modifier = Modifier.size(20.dp))
                Text(if (s.highlight != null) tx("searchPart", str(R.string.search_circled_part)) else str(R.string.search_whole_photo), color = c, fontSize = TextSize.Headline.barCapped(), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp), maxLines = 1)
            }
        }
    }
}

/** Engines chosen on the home screen for the next search only (null = the usual ones from Settings). */
object SearchSession {
    var engines: List<Engine>? = null
    // With several photos the chosen engines stay for every photo in the set; otherwise they're used once.
    fun take(): List<Engine>? = engines.also { if (!Batch.active) engines = null }
}

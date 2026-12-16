package com.lahcen.trace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onShowWelcome: () -> Unit = {}) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var order by remember { mutableStateOf(prefs.order) }
    var hidden by remember { mutableStateOf(prefs.hidden) }
    var first by remember { mutableStateOf(prefs.defaultEngine) }
    var lang by remember { mutableStateOf(prefs.translateLang) }
    var instant by remember { mutableStateOf(prefs.instantUpload) }
    val haptics = rememberHaptics()

    fun move(e: Engine, by: Int) {
        val list = order.toMutableList()
        val i = list.indexOf(e)
        val j = (i + by).coerceIn(0, list.lastIndex)
        if (i == j) return
        list.removeAt(i); list.add(j, e)
        order = list; prefs.order = list
    }

    Column(Modifier.fillMaxSize().background(Bg).navigationBarsPadding()) {
        ScreenBar("Settings", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            if (Fam == Family.IOS) {
                // App card, as at the top of an iOS app's settings.
                val build = remember { installedBuild(ctx) }
                val upToDate = Remote.config.latestBuild <= build
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 22.dp).clip(RoundedCornerShape(26.dp)).background(Card).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(60.dp).clip(RoundedCornerShape(15.dp))
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFF0A84FF), androidx.compose.ui.graphics.Color(0xFFBF5AF2)))),
                        contentAlignment = Alignment.Center,
                    ) { Icon(TraceIcons.Lens, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(32.dp)) }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Trace", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text("Version 0.$build · " + if (upToDate) "Up to date" else "Update available", color = if (upToDate) Muted else Accent, fontSize = 14.sp)
                    }
                }
            }
            Section("App style")
            Text(
                "Changes the whole app: home layout, bars, tabs, lists, buttons, fonts and colours.",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp),
            )
            AppStyle.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { st ->
                        StylePreview(st, Palette.style == st, onClick = {
                            haptics.success(); Palette.style = st; prefs.appStyle = st
                        }, modifier = Modifier.weight(1f))
                    }
                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (Palette.style.alwaysDark) {
                Text("This style is always dark.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            }

            Spacer(Modifier.height(20.dp))
            if (Fam == Family.IOS) {
                Section("Glass")
                Text("Glass look", color = Ink, fontSize = 15.sp, modifier = Modifier.padding(bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Clear", "Default", "Tinted").forEachIndexed { i, l ->
                        FilterChip(
                            selected = Palette.glassLook == i,
                            onClick = { haptics.tick(); Palette.glassLook = i; prefs.glassLook = i },
                            label = { Text(l) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent, selectedLabelColor = OnAccent, labelColor = Ink),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow("Press and slide", "Hold +, slide to an option and let go", Palette.pressSlide) { on ->
                    haptics.tick(); Palette.pressSlide = on; prefs.pressSlide = on
                }
                Text("+ menu", color = Ink, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card)) {
                    PlusMenus.forEachIndexed { i, (name, sub) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { haptics.tick(); Palette.plusMenu = i; prefs.plusMenu = i }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(name, color = Ink, fontSize = 16.sp)
                                Text(sub, color = Muted, fontSize = 13.sp)
                            }
                            if (Palette.plusMenu == i) Icon(Icons.Default.Check, null, tint = Accent)
                        }
                        if (i < PlusMenus.lastIndex) Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(Line))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Section("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(
                        selected = Palette.mode == m,
                        onClick = { haptics.tick(); Palette.mode = m; prefs.themeMode = m },
                        label = { Text(m.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent, selectedLabelColor = OnAccent, labelColor = Ink,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SwitchRow(
                "Wallpaper colours",
                if (Palette.style.seed != null) "Use your wallpaper colours instead of this style's own" else "Match Trace's accent colour to your wallpaper",
                Palette.useWallpaper,
            ) { on -> haptics.tick(); Palette.useWallpaper = on; prefs.wallpaperColors = on }

            Spacer(Modifier.height(26.dp))
            Section("Speed")
            SwitchRow(
                "Start uploading right away",
                "Begin searching as soon as you pick a photo, so results appear faster",
                instant,
            ) { on -> haptics.tick(); instant = on; prefs.instantUpload = on }

            Spacer(Modifier.height(26.dp))
            Section("Search engines")
            Text(
                "Tick the tabs to show, use the arrows to reorder them, and pick which one opens first.",
                color = Muted, fontSize = 13.sp,
            )
            Spacer(Modifier.height(10.dp))
            StyledBox {
                order.forEachIndexed { i, e ->
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = e !in hidden,
                            onCheckedChange = { show ->
                                val next = if (show) hidden - e else hidden + e
                                // Keep at least one engine visible.
                                if (next.size < Engine.entries.size) { hidden = next; prefs.hidden = next }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = OnAccent, uncheckedColor = Muted),
                        )
                        Text(e.title, color = Ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        RadioButton(
                            selected = first == e,
                            onClick = { first = e; prefs.defaultEngine = e },
                            colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Muted),
                        )
                        IconButton(onClick = { move(e, -1) }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, "Move up", tint = if (i > 0) Ink else Line)
                        }
                        IconButton(onClick = { move(e, 1) }, enabled = i < order.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, "Move down", tint = if (i < order.lastIndex) Ink else Line)
                        }
                    }
                }
            }
            Text("The round button marks the tab that opens first.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))

            Spacer(Modifier.height(26.dp))
            Section("Translate into")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TranslateLang.entries.forEach { l ->
                    FilterChip(
                        selected = lang == l,
                        onClick = { lang = l; prefs.translateLang = l },
                        label = { Text(l.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent, selectedLabelColor = OnAccent, labelColor = Ink,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(26.dp))
            Section("Privacy")
            Text(
                "Before any upload, Trace redraws your photo as a new image. Location, camera model, " +
                    "date and all other hidden file details are left behind, so only the pixels are sent.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
            )

            Spacer(Modifier.height(26.dp))
            TextButton(onClick = { prefs.onboarded = false; onShowWelcome() }) {
                Text("Show welcome screens again", color = Accent)
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    StyledBox(Modifier.fillMaxWidth()) { Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 15.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            thumbContent = if (Pixel && checked) {
                { Icon(Icons.Default.Check, null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
            } else null,
            colors = if (Fam == Family.IOS) SwitchDefaults.colors(
                checkedTrackColor = androidx.compose.ui.graphics.Color(0xFF30D158), checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                checkedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                uncheckedTrackColor = Muted.copy(alpha = 0.3f), uncheckedThumbColor = androidx.compose.ui.graphics.Color.White,
                uncheckedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
            ) else SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = OnAccent, checkedIconColor = Accent),
        )
    }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        if (Fam == Family.TERMINAL) "## " + title.lowercase() else if (Fam == Family.IOS) title.uppercase() else title,
        color = if (Fam == Family.TERMINAL || Fam == Family.RADAR) Accent else if (Fam == Family.IOS) Muted else Ink,
        fontSize = if (Fam == Family.EDITORIAL || Fam == Family.SCRAPBOOK) 22.sp else if (Fam == Family.IOS) 13.sp else 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = if (Fam == Family.EDITORIAL || Fam == Family.SCRAPBOOK) HeadFont else LabelFont,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** A small picture of each style, drawn from its own colours, font and shapes. */
@Composable
private fun StylePreview(style: AppStyle, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = style.colors(Palette.dark)
    val r = style.cardRadius.coerceAtMost(14)
    val shape = if (r == 0) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(r.dp)
    val btn = when (style.buttonRadius) { 0 -> androidx.compose.ui.graphics.RectangleShape; 999 -> androidx.compose.foundation.shape.CircleShape; else -> RoundedCornerShape(6.dp) }
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) Accent else Line, RoundedCornerShape(16.dp))
            .clickable(onClickLabel = "Use ${style.label} style") { onClick() }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().height(118.dp).clip(RoundedCornerShape(12.dp)).background(c.bg).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                if (style.family == Family.TERMINAL) "TRACE_" else "Trace",
                color = if (style.family == Family.TERMINAL || style.family == Family.SCRAPBOOK) c.accent else c.ink,
                fontFamily = style.headFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1,
            )
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(shape).background(if (style.glass) c.ink.copy(alpha = 0.12f) else c.card)
                    .then(if (style.family == Family.TERMINAL || style.family == Family.RADAR) Modifier.border(1.dp, c.line, shape) else Modifier),
            )
            Box(Modifier.fillMaxWidth().height(16.dp).clip(btn).background(c.accent))
        }
        Text("${style.number}. ${style.label}", color = Ink, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        Text(style.group, color = Muted, fontSize = 10.sp, maxLines = 1)
    }
}

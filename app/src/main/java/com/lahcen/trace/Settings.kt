package com.lahcen.trace

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
                "Match Trace's accent colour to your wallpaper",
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
            Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Card)) {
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
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).padding(horizontal = 16.dp, vertical = 10.dp),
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
            colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = OnAccent),
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
}

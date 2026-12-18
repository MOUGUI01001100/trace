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
    var native by remember { mutableStateOf(prefs.nativeResults) }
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
            Section("Home bar")
            Text("Pick the bottom bar of the home screen.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
            DockStyles.names.forEachIndexed { i, name ->
                val on = DockStyles.current == i
                val shape = RoundedCornerShape(24.dp)
                Box(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Column(
                        Modifier.fillMaxWidth().clip(shape).border(if (on) 2.dp else 1.dp, if (on) FocusBlue else Line, shape).padding(top = 14.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}. $name", color = Ink, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            if (on) Icon(LineIcons.Check, null, tint = FocusBlue, modifier = Modifier.size(20.dp))
                        }
                        if (i == 0) Text("Camera · Photos · + in a row, as before", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 18.dp, top = 4.dp, bottom = 16.dp))
                        else TraceDock(i, {}, {}, {}, {}, preview = true)
                    }
                    // One tap anywhere on the card picks it (the preview buttons don't react).
                    Box(Modifier.matchParentSize().clip(shape).clickable(onClickLabel = "Use $name") { haptics.tick(); DockStyles.current = i; prefs.dockStyle = i })
                }
            }
            Spacer(Modifier.height(16.dp))
            Section("Appearance")
            AppSegmented(ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(Palette.mode), { i ->
                val m = ThemeMode.entries[i]; haptics.tick(); Palette.mode = m; prefs.themeMode = m
            })

            Spacer(Modifier.height(26.dp))
            Section("Speed")
            SwitchRow(
                "Start uploading right away",
                "Begin searching as soon as you pick a photo, so results appear faster",
                instant,
            ) { on -> haptics.tick(); instant = on; prefs.instantUpload = on }
            SwitchRow(
                "Native results (beta)",
                "Show results in Trace's own list first, with Open full page for the engine's page",
                native,
            ) { on -> haptics.tick(); native = on; prefs.nativeResults = on }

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
                        if (IsIos) IosCheck(e !in hidden, { show ->
                            val next = if (show) hidden - e else hidden + e
                            if (next.size < Engine.entries.size) { hidden = next; prefs.hidden = next }
                        }) else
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
                        if (IsIos) AppChip(first == e, { first = e; prefs.defaultEngine = e }, "First") else
                        RadioButton(
                            selected = first == e,
                            onClick = { first = e; prefs.defaultEngine = e },
                            colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Muted),
                        )
                        AppIconButton(onClick = { move(e, -1) }, enabled = i > 0) {
                            Icon(LineIcons.ChevronUp, "Move up", tint = if (i > 0) Ink else Line)
                        }
                        AppIconButton(onClick = { move(e, 1) }, enabled = i < order.lastIndex) {
                            Icon(LineIcons.ChevronDown, "Move down", tint = if (i < order.lastIndex) Ink else Line)
                        }
                    }
                }
            }
            Text(if (IsIos) "“First” marks the tab that opens first." else "The round button marks the tab that opens first.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))

            Spacer(Modifier.height(26.dp))
            Section("Translate into")
            AppSegmented(TranslateLang.entries.map { it.label }, TranslateLang.entries.indexOf(lang), { i ->
                val l = TranslateLang.entries[i]; lang = l; prefs.translateLang = l
            })

            Spacer(Modifier.height(26.dp))
            Section("Privacy")
            Text(
                "Before any upload, Trace redraws your photo as a new image. Location, camera model, " +
                    "date and all other hidden file details are left behind, so only the pixels are sent.",
                color = Muted, fontSize = 13.sp, lineHeight = 19.sp,
            )

            Spacer(Modifier.height(26.dp))
            AppTextButton(onClick = { prefs.onboarded = false; onShowWelcome() }) {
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
        if (IsIos) IosSwitch(checked, onChange) else Switch(
            checked = checked,
            onCheckedChange = onChange,
            thumbContent = null,
            colors = if (Fam == Family.IOS) SwitchDefaults.colors(
                checkedTrackColor = androidx.compose.ui.graphics.Color(0xFF30D158), checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                checkedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                uncheckedTrackColor = Muted.copy(alpha = 0.3f), uncheckedThumbColor = androidx.compose.ui.graphics.Color.White,
                uncheckedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
            ) else SwitchDefaults.colors(
                checkedTrackColor = FocusBlue, checkedThumbColor = androidx.compose.ui.graphics.Color.White, checkedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                uncheckedTrackColor = Muted.copy(alpha = 0.25f), uncheckedThumbColor = Muted, uncheckedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
        )
    }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        if (Fam == Family.TERMINAL) "## " + title.lowercase() else if (Fam == Family.IOS) title.uppercase() else title,
        color = if (Fam == Family.TERMINAL || Fam == Family.RADAR) Accent else if (Fam == Family.IOS || Pixel) Muted else Ink,
        fontSize = if (Fam == Family.EDITORIAL || Fam == Family.SCRAPBOOK) 22.sp else if (Fam == Family.IOS) 13.sp else 15.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = if (Fam == Family.EDITORIAL || Fam == Family.SCRAPBOOK) HeadFont else LabelFont,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** A small picture of each style, drawn from its own colours, font and shapes. */

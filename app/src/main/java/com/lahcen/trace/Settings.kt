package com.lahcen.trace
import android.widget.Toast

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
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
    var appLock by remember { mutableStateOf(prefs.appLock) }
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

    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(cs.surface).navigationBarsPadding()) {
        ScreenBar("Settings", onBack, height = 52.dp)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Section("Appearance")
            AppSegmented(ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(Palette.mode), { i ->
                val m = ThemeMode.entries[i]; haptics.tick(); Palette.mode = m; prefs.themeMode = m
            })

            Section("Searching")
            Group {
                SwitchRow("Start uploading right away", "Results appear faster after you pick a photo", instant) { on -> haptics.tick(); instant = on; prefs.instantUpload = on }
                GroupLine()
                SwitchRow("Native results (beta)", "Trace's own list first, with Open full page", native) { on -> haptics.tick(); native = on; prefs.nativeResults = on }
            }

            Section("Search engines")
            Group {
                // Engines turned off remotely (e.g. Sources, now inside Yandex) aren't offered here.
                order.filter { it !in Remote.config.hiddenEngines }.forEachIndexed { i, e ->
                    if (i > 0) GroupLine()
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = e !in hidden,
                            onCheckedChange = { show ->
                                val next = if (show) hidden - e else hidden + e
                                // Keep at least one engine visible.
                                if (next.size < Engine.entries.size) { hidden = next; prefs.hidden = next }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = cs.onSurface, checkmarkColor = cs.surface, uncheckedColor = cs.onSurfaceVariant),
                        )
                        Text(e.title, color = cs.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (first == e) Text("Opens first", color = cs.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(end = 4.dp))
                        RadioButton(
                            selected = first == e,
                            onClick = { haptics.tick(); first = e; prefs.defaultEngine = e },
                            colors = RadioButtonDefaults.colors(selectedColor = cs.onSurface, unselectedColor = cs.onSurfaceVariant),
                        )
                        AppIconButton(onClick = { move(e, -1) }, enabled = i > 0) {
                            Icon(LineIcons.ChevronUp, "Move up", tint = if (i > 0) cs.onSurface else cs.outlineVariant, modifier = Modifier.size(20.dp))
                        }
                        AppIconButton(onClick = { move(e, 1) }, enabled = i < order.lastIndex) {
                            Icon(LineIcons.ChevronDown, "Move down", tint = if (i < order.lastIndex) cs.onSurface else cs.outlineVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Hint("Tick the tabs to show, the round button picks the one that opens first, arrows reorder.")

            Section("Translate into")
            AppSegmented(TranslateLang.entries.map { it.label }, TranslateLang.entries.indexOf(lang), { i ->
                val l = TranslateLang.entries[i]; haptics.tick(); lang = l; prefs.translateLang = l
            })

            Section("Privacy")
            Group {
                SwitchRow("Lock Trace", "Ask for fingerprint, face or screen lock when it opens", appLock) { on ->
                    haptics.tick()
                    if (on && !canLock(ctx)) Toast.makeText(ctx, "Set up a screen lock on your phone first", Toast.LENGTH_SHORT).show()
                    else { appLock = on; prefs.appLock = on }
                }
                GroupLine()
                SwitchRow("Incognito", "Don't keep searches in history (the ghost at the top of home)", Store.incognito) { on -> haptics.tick(); prefs.incognito = on }
                GroupLine()
                Text(
                    "Before any upload, Trace redraws your photo as a new image. Location, camera model, " +
                        "date and all other hidden file details are left behind, so only the pixels are sent.",
                    color = cs.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(16.dp),
                )
                GroupLine()
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clickable(onClickLabel = "Show welcome screens again") { haptics.tap(); prefs.onboarded = false; onShowWelcome() }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show welcome screens again", color = cs.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Icon(LineIcons.ChevronRight, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** Claude-style settings group: one rounded card with hairline dividers between rows. */
@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(groupBg()).border(1.dp, groupLine(), RoundedCornerShape(20.dp)), content = content)
}

@Composable
private fun GroupLine() = Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(groupLine()))

@Composable
private fun groupBg() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) androidx.compose.ui.graphics.Color(0xFF1C1C1C) else MaterialTheme.colorScheme.surfaceContainer

@Composable
private fun groupLine() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) androidx.compose.ui.graphics.Color(0xFF2E2E2E) else MaterialTheme.colorScheme.outlineVariant

@Composable
private fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 6.dp, top = 8.dp))

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClickLabel = title) { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, fontSize = 16.sp)
            Text(subtitle, color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, thumbContent = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = cs.onSurface, checkedThumbColor = cs.surface, checkedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                uncheckedTrackColor = cs.surfaceContainerHighest, uncheckedThumbColor = cs.onSurfaceVariant, uncheckedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp,
        modifier = Modifier.padding(start = 6.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** A small picture of each style, drawn from its own colours, font and shapes. */

/** True when the phone has a fingerprint, face or screen lock that can unlock Trace. */
fun canLock(ctx: android.content.Context): Boolean = runCatching {
    val bm = ctx.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
    bm.canAuthenticate(
        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL,
    ) == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
}.getOrDefault(false)

/** Shown while Trace is locked: nothing of your searches, one Unlock button. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxSize().background(cs.surface).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        EmptyState("Trace is locked", "Unlock with your fingerprint, face or screen lock.", LineIcons.Lock, fill = false)
        ClaudeButton("Unlock", { haptics.tap(); onUnlock() }, Modifier.fillMaxWidth(0.6f), true, LineIcons.Lock, true)
    }
}

package com.lahcen.trace
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveable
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

private enum class SettingsPage(val title: String) { MAIN("Settings"), APPEARANCE("Appearance"), SEARCHING("Searching"), ENGINES("Search engines"), PRIVACY("Privacy"), APP("App") }

/** What "Search settings" can find: the setting's name, its page, and other words people may type. */
private val SettingsIndex = listOf(
    Triple("Color mode", SettingsPage.APPEARANCE, listOf("theme", "dark", "light", "system", "night")),
    Triple("Translate pages into", SettingsPage.APPEARANCE, listOf("language", "arabic", "french", "english", "translate")),
    Triple("Clear engine data", SettingsPage.PRIVACY, listOf("cookies", "cache", "sign out", "google account", "clear")),
    Triple("SafeSearch", SettingsPage.SEARCHING, listOf("explicit", "adult", "filter", "strict", "nsfw", "safe")),
    Triple("Start uploading right away", SettingsPage.SEARCHING, listOf("upload", "faster", "instant")),
    Triple("Opens first", SettingsPage.ENGINES, listOf("default engine", "first tab", "google", "bing", "yandex")),
    Triple("Engines on/off and order", SettingsPage.ENGINES, listOf("hide", "show", "order", "reorder", "google", "bing", "yandex")),
    Triple("App lock", SettingsPage.PRIVACY, listOf("lock", "fingerprint", "face", "pin", "password", "biometric")),
    Triple("Incognito", SettingsPage.PRIVACY, listOf("private", "history off", "ghost")),
    Triple("Photo privacy", SettingsPage.PRIVACY, listOf("location", "exif", "metadata")),
    Triple("Haptic feedback", SettingsPage.APP, listOf("vibration", "vibrate", "haptics")),
    Triple("Show welcome screens again", SettingsPage.APP, listOf("onboarding", "intro", "tutorial")),
)

/**
 * Settings laid out like the Claude app: a big "Settings" title, groups of rows with an icon each,
 * and every group opening its own page with a round back button.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onShowWelcome: () -> Unit = {}) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    var page by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }
    var find by rememberSaveable { mutableStateOf("") }
    var order by remember { mutableStateOf(prefs.order) }
    var appLock by remember { mutableStateOf(prefs.appLock) }
    var hidden by remember { mutableStateOf(prefs.hidden) }
    var first by remember { mutableStateOf(prefs.defaultEngine) }
    var lang by remember { mutableStateOf(prefs.translateLang) }
    var instant by remember { mutableStateOf(prefs.instantUpload) }
    var haptic by remember { mutableStateOf(prefs.haptics) }
    var confirmClear by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    fun move(e: Engine, by: Int) {
        val list = order.toMutableList()
        val i = list.indexOf(e)
        val j = (i + by).coerceIn(0, list.lastIndex)
        if (i == j) return
        list.removeAt(i); list.add(j, e)
        order = list; prefs.order = list
    }

    androidx.activity.compose.BackHandler(enabled = page != SettingsPage.MAIN) { page = SettingsPage.MAIN }
    val back = { if (page == SettingsPage.MAIN) onBack() else page = SettingsPage.MAIN }
    val scroll = rememberScrollState()
    val shownEngines = order.filter { it !in Remote.config.hiddenEngines }

    Column(Modifier.fillMaxSize().background(cs.surface).navigationBarsPadding()) {
        // Top bar: round button, and the page title once the big one has scrolled away (main page).
        val bigGone = page != SettingsPage.MAIN || scroll.value > 60
        Row(Modifier.statusBarsPadding().fillMaxWidth().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(LineIcons.Back, "Back", back)
            androidx.compose.animation.AnimatedVisibility(bigGone, enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
                Text(page.title, color = cs.onSurface, fontSize = TextSize.Headline, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp))
            }
        }
        androidx.compose.animation.AnimatedContent(page, label = "settingsPage", transitionSpec = {
            val forward = targetState != SettingsPage.MAIN
            (androidx.compose.animation.slideInHorizontally { if (forward) it / 4 else -it / 4 } + androidx.compose.animation.fadeIn()) togetherWith
                (androidx.compose.animation.slideOutHorizontally { if (forward) -it / 4 else it / 4 } + androidx.compose.animation.fadeOut())
        }) { p ->
            Column(Modifier.fillMaxSize().verticalScroll(if (p == SettingsPage.MAIN) scroll else rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
                when (p) {
                    SettingsPage.MAIN -> {
                        Text("Settings", color = cs.onSurface, fontSize = TextSize.LargeTitle, fontFamily = HeadFont, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp))
                        // Search settings, like Claude's: type and jump straight to the right page.
                        ListSearch(find, { find = it }, "Search settings")
                        Spacer(Modifier.height(10.dp))
                        if (find.isNotBlank()) {
                            val q = find.trim().lowercase()
                            val hits = SettingsIndex.filter { (title, _, words) -> title.lowercase().contains(q) || words.any { it.contains(q) } }
                            if (hits.isEmpty()) Text("No settings match \u201c${find.trim()}\u201d", color = cs.onSurfaceVariant, fontSize = TextSize.Body, modifier = Modifier.padding(8.dp))
                            else Group { hits.forEach { (title, target, _) -> NavRow(null, title, target.title) { find = ""; page = target } } }
                            return@Column
                        }
                        Group {
                            NavRow(LineIcons.Palette, "Appearance", Palette.mode.label) { page = SettingsPage.APPEARANCE }
                            NavRow(LineIcons.Search, "Searching", null) { page = SettingsPage.SEARCHING }
                            NavRow(LineIcons.Lens, "Search engines", "${shownEngines.count { it !in hidden }} of ${shownEngines.size}") { page = SettingsPage.ENGINES }
                        }
                        Gap()
                        Group {
                            NavRow(LineIcons.Shield, "Privacy", if (appLock) "Locked" else if (Store.incognito) "Incognito" else null) { page = SettingsPage.PRIVACY }
                            NavRow(LineIcons.Phone, "App", null) { page = SettingsPage.APP }
                        }
                        Gap()
                        val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
                        Group {
                            NavRow(LineIcons.Share, "Share Trace", null) { shareLink(ctx, "https://github.com/MOUGUI01001100/trace/releases/latest") }
                            NavRow(LineIcons.Info, "Version", version, chevron = false) {}
                        }
                    }
                    SettingsPage.APPEARANCE -> {
                        Group {
                            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Color mode", color = cs.onSurface, fontSize = TextSize.Headline, modifier = Modifier.weight(1f))
                                ThemeMode.entries.forEach { m -> ModeTile(m, Palette.mode == m) { Palette.mode = m; prefs.themeMode = m } }
                            }
                            ChoiceRow("Translate pages into", TranslateLang.entries.map { it.label }, TranslateLang.entries.indexOf(lang)) { i ->
                                val l = TranslateLang.entries[i]; lang = l; prefs.translateLang = l
                            }
                        }
                    }
                    SettingsPage.SEARCHING -> {
                        Group {
                            Column(Modifier.fillMaxWidth().background(ClaudeRow).padding(16.dp)) {
                                Text("SafeSearch", color = cs.onSurface, fontSize = TextSize.Headline)
                                Text("Hide explicit results on Google, Bing and Yandex", color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                                ClaudeSegmented(listOf("Strict", "Moderate", "Off"), Palette.safeSearch, { i -> prefs.safeSearch = i }, Modifier.fillMaxWidth())
                            }
                        }
                        Hint(
                            if (Palette.safeSearch == 2) "Bing may keep Strict in some countries — Google and Yandex follow this. Takes effect on your next search."
                            else "Each engine decides what counts as explicit. Takes effect on your next search.",
                        )
                        Gap()
                        Group {
                            SwitchRow("Start uploading right away", "Results appear faster after you pick a photo", instant) { on -> instant = on; prefs.instantUpload = on }
                        }
                        Hint("Results show in Trace's own list. \"Open full page\" shows an engine's own page any time.")
                    }
                    SettingsPage.ENGINES -> {
                        Group {
                            ChoiceRow("Opens first", shownEngines.map { it.title }, shownEngines.indexOf(first).coerceAtLeast(0)) { i ->
                                first = shownEngines[i]; prefs.defaultEngine = first
                            }
                        }
                        Hint("The tab you see first on the results page.")
                        Gap()
                        Group {
                            shownEngines.forEachIndexed { i, e ->
                                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(engineTint(e)))
                                    Text(e.title, color = cs.onSurface, fontSize = TextSize.Headline, modifier = Modifier.weight(1f).padding(start = 14.dp))
                                    AppIconButton(onClick = { move(e, -1) }, enabled = i > 0) {
                                        Icon(LineIcons.ChevronUp, "Move up", tint = if (i > 0) cs.onSurfaceVariant else cs.outlineVariant, modifier = Modifier.size(18.dp))
                                    }
                                    AppIconButton(onClick = { move(e, 1) }, enabled = i < shownEngines.lastIndex) {
                                        Icon(LineIcons.ChevronDown, "Move down", tint = if (i < shownEngines.lastIndex) cs.onSurfaceVariant else cs.outlineVariant, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    ClaudeSwitch(e !in hidden) { show ->
                                        val next = if (show) hidden - e else hidden + e
                                        if (shownEngines.any { it !in next }) { hidden = next; prefs.hidden = next } // keep at least one
                                    }
                                    Spacer(Modifier.width(8.dp))
                                }
                            }
                        }
                        Hint("Switch engines on or off; the arrows set the order of the tabs.")
                    }
                    SettingsPage.PRIVACY -> {
                        Group {
                            SwitchRow("App lock", "Protect your searches by requiring device unlock to open Trace", appLock) { on ->
                                if (on && !canLock(ctx)) Toast.makeText(ctx, "Set up a screen lock on your phone first", Toast.LENGTH_SHORT).show()
                                else { appLock = on; prefs.appLock = on; (ctx as? android.app.Activity)?.setRecentsScreenshotEnabled(!on) }
                            }
                            SwitchRow("Incognito", "Searches aren't kept in history. Also the ghost at the top of home.", Store.incognito) { on -> prefs.incognito = on }
                            NavRow(LineIcons.Trash, "Clear engine data", null, chevron = false) { confirmClear = true }
                        }
                        Hint("Clear engine data signs Trace out of Google, Bing and Yandex and removes their cookies and cache. History and saved pages stay.")
                        if (confirmClear) AppDialog(
                            onDismiss = { confirmClear = false }, title = "Clear engine data?",
                            message = "You'll be signed out of Google, Bing and Yandex inside Trace, and their cookies, cache and stored data are removed.",
                            confirm = "Clear", destructive = true,
                            onConfirm = {
                                confirmClear = false
                                clearEngineData(ctx) { Toast.makeText(ctx, "Engine data cleared", Toast.LENGTH_SHORT).show() }
                            },
                        )
                        Gap()
                        Group {
                            Text(
                                "Before any upload, Trace redraws your photo as a new image. Location, camera model, " +
                                    "date and all other hidden file details are left behind, so only the pixels are sent.",
                                color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, lineHeight = 20.sp, modifier = Modifier.padding(16.dp),
                            )
                        }
                        Gap()
                        Group {
                            Text("Where your photo goes", color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                            Text(
                                "Google gets its own upload. When Bing or Yandex is on, the photo is uploaded once to Yandex, " +
                                    "and Bing searches that copy by its link, so Yandex receives every photo search even if you only look at Bing. " +
                                    "Switch Bing and Yandex off in Engines to send photos to Google only.",
                                color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, lineHeight = 20.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                            )
                        }
                    }
                    SettingsPage.APP -> {
                        Group {
                            SwitchRow("Haptic feedback", "Small vibrations when you tap and choose", haptic) { on -> haptic = on; prefs.haptics = on }
                            NavRow(null, "Show welcome screens again", null) { prefs.onboarded = false; onShowWelcome() }
                        }
                    }
                }
            }
        }
    }
}

/** Claude-style settings group: rows on their own lighter cards, 2 dp apart, rounded as one block. */
@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
}

@Composable
private fun Gap() = Spacer(Modifier.height(22.dp))

@Composable
private fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.Footnote, lineHeight = 18.sp, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp))

/** A row that opens a page: icon, title, a grey value on the right. 58 dp, 17 sp, like Claude. */
@Composable
private fun NavRow(icon: androidx.compose.ui.graphics.vector.ImageVector?, title: String, value: String?, chevron: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).background(ClaudeRow).clickable(onClickLabel = title) { haptics.tap(); onClick() }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = cs.onSurface, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(16.dp)) }
        Text(title, color = cs.onSurface, fontSize = TextSize.Headline, modifier = Modifier.weight(1f))
        if (value != null) Text(value, color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, maxLines = 1)
        if (chevron && value == null) Icon(LineIcons.ChevronRight, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/** Title with the current choice under it; tap opens Claude's small choice menu. */
@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    var open by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).background(if (open) ClaudeFill else ClaudeRow)
                .clickable(onClickLabel = title) { haptics.tap(); open = true }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(title, color = cs.onSurface, fontSize = TextSize.Headline)
            Text(options.getOrElse(selected) { "" }, color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, modifier = Modifier.padding(top = 2.dp))
        }
        ClaudeChoiceMenu(open, { open = false }, options, selected, onSelect)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).background(ClaudeRow).clickable(onClickLabel = title) { haptics.tick(); onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, fontSize = TextSize.Headline)
            Text(subtitle, color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(14.dp))
        ClaudeSwitch(checked, onChange)
    }
}

/** Claude's colour-mode tiles: a tiny picture of the page in that mode; the chosen one has a blue ring. */
@Composable
private fun ModeTile(m: ThemeMode, on: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val light = androidx.compose.ui.graphics.Color(0xFFF7F6F2); val dark = androidx.compose.ui.graphics.Color(0xFF1E1E1E)
    Box(
        Modifier.padding(start = 8.dp).size(width = 44.dp, height = 32.dp).clip(RoundedCornerShape(9.dp))
            .border(if (on) 2.dp else 1.dp, if (on) ClaudeBlue else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(9.dp))
            .clickable(onClickLabel = m.label) { haptics.tick(); onClick() },
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            when (m) {
                ThemeMode.LIGHT -> drawRect(light)
                ThemeMode.DARK -> drawRect(dark)
                ThemeMode.SYSTEM -> {
                    drawRect(light)
                    drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, dark)
                }
            }
            val ink = if (m == ThemeMode.LIGHT) dark else light
            drawRoundRect(ink.copy(alpha = 0.7f), androidx.compose.ui.geometry.Offset(size.width * 0.18f, size.height * 0.3f), androidx.compose.ui.geometry.Size(size.width * 0.45f, size.height * 0.1f), androidx.compose.ui.geometry.CornerRadius(4f))
            drawCircle(androidx.compose.ui.graphics.Color(0xFFD97757), size.height * 0.1f, androidx.compose.ui.geometry.Offset(size.width * 0.78f, size.height * 0.72f))
        }
    }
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

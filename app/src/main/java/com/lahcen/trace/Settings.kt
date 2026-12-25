package com.lahcen.trace
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import kotlinx.coroutines.launch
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.withContext

private enum class SettingsPage(private val res: Int) {
    MAIN(R.string.settings), APPEARANCE(R.string.appearance), SEARCHING(R.string.searching), ENGINES(R.string.search_engines), PRIVACY(R.string.privacy), APP(R.string.app);
    val title: String get() = str(res)
}

/** What "Search settings" can find: the setting's name, its page, and other words people may type. */
private val SettingsIndex get() = listOf(
    Triple(str(R.string.color_mode), SettingsPage.APPEARANCE, listOf("theme", "dark", "light", "system", "night")),
    Triple(str(R.string.translate_pages_into), SettingsPage.APPEARANCE, listOf("language", "arabic", "french", "english", "translate")),
    Triple(str(R.string.clear_engine_data), SettingsPage.PRIVACY, listOf("cookies", "cache", "sign out", "google account", "clear")),
    Triple(str(R.string.safesearch), SettingsPage.SEARCHING, listOf("explicit", "adult", "filter", "strict", "nsfw", "safe")),
    Triple(str(R.string.start_uploading_right_away), SettingsPage.SEARCHING, listOf("upload", "faster", "instant")),
    Triple(str(R.string.floating_bubble), SettingsPage.SEARCHING, listOf("bubble", "floating", "overlay", "circle", "screen", "bulle", "فقاعة")),
    Triple(str(R.string.opens_first), SettingsPage.ENGINES, listOf("default engine", "first tab", "google", "bing", "yandex")),
    Triple(str(R.string.engines_on_off_and_order), SettingsPage.ENGINES, listOf("hide", "show", "order", "reorder", "google", "bing", "yandex")),
    Triple(str(R.string.app_lock), SettingsPage.PRIVACY, listOf("lock", "fingerprint", "face", "pin", "password", "biometric")),
    Triple(str(R.string.incognito), SettingsPage.PRIVACY, listOf("private", "history off", "ghost")),
    Triple(str(R.string.photo_privacy), SettingsPage.PRIVACY, listOf("location", "exif", "metadata")),
    Triple(str(R.string.language), SettingsPage.APP, listOf("language", "arabic", "french", "english", "spanish", "german", "turkish", "langue", "idioma", "sprache", "dil", "اللغة")),
    Triple(str(R.string.haptic_feedback), SettingsPage.APP, listOf("vibration", "vibrate", "haptics")),
    Triple(str(R.string.show_welcome_screens_again), SettingsPage.APP, listOf("onboarding", "intro", "tutorial")),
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
    var cookieMode by remember { mutableStateOf(prefs.cookieMode) }
    val dataScope = rememberCoroutineScope()
    var used by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(page) { used = withContext(kotlinx.coroutines.Dispatchers.IO) { Store.storageBytes() } }
    // Export: a zip of history, saved pages and their photos, saved where you choose (Drive, Files…).
    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) dataScope.launch {
            val ok = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri)?.use { Store.exportZip(it) } != null }.getOrDefault(false)
            }
            Notice.show(str(if (ok) R.string.export_done else R.string.export_failed))
        }
    }
    // Floating bubble: screen sharing permission (asked each time the bubble is turned on), then start it.
    val projectionAsk = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        val data = r.data
        if (r.resultCode == android.app.Activity.RESULT_OK && data != null) BubbleService.start(ctx, r.resultCode, data)
    }
    fun askProjection() {
        val mpm = ctx.getSystemService(android.media.projection.MediaProjectionManager::class.java)
        runCatching { projectionAsk.launch(mpm.createScreenCaptureIntent()) }
    }
    val notifAsk = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { askProjection() }
    fun turnBubbleOn() {
        if (!BubbleService.canDrawOverlays(ctx)) {
            android.widget.Toast.makeText(ctx, str(R.string.bubble_allow_overlay), android.widget.Toast.LENGTH_LONG).show()
            runCatching {
                ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + ctx.packageName)))
            }
            return
        }
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) askProjection() else notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    val importer = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) dataScope.launch {
            val n = withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { Store.importZip(it) } ?: -1 }.getOrDefault(-1)
            }
            Notice.show(if (n < 0) str(R.string.import_failed) else plural(R.plurals.import_done, n))
            used = withContext(kotlinx.coroutines.Dispatchers.IO) { Store.storageBytes() }
        }
    }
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
    val shownEngines = order.filter { it !in Remote.config.hiddenEngines && !(it == Engine.TINEYE && !Flags.tineye) }

    Column(Modifier.fillMaxSize().background(cs.surface).navigationBarsPadding()) {
        // Top bar: round button, and the page title once the big one has scrolled away (main page).
        val bigGone = page != SettingsPage.MAIN || scroll.value > 60
        Row(Modifier.statusBarsPadding().fillMaxWidth().height(60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(LineIcons.Back, str(R.string.back), back)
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
                        Text(str(R.string.settings), color = cs.onSurface, fontSize = TextSize.LargeTitle, fontFamily = HeadFont, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp))
                        // Search settings, like Claude's: type and jump straight to the right page.
                        ListSearch(find, { find = it }, str(R.string.search_settings))
                        Spacer(Modifier.height(10.dp))
                        if (find.isNotBlank()) {
                            val q = find.trim().lowercase()
                            val hits = SettingsIndex.filter { (title, _, words) -> title.lowercase().contains(q) || words.any { it.contains(q) } }
                            if (hits.isEmpty()) Text(str(R.string.no_settings_match_x, find.trim()), color = cs.onSurfaceVariant, fontSize = TextSize.Body, modifier = Modifier.padding(8.dp))
                            else Group { hits.forEach { (title, target, _) -> NavRow(null, title, target.title) { find = ""; page = target } } }
                            return@Column
                        }
                        Group {
                            NavRow(LineIcons.Palette, str(R.string.appearance), Palette.mode.label) { page = SettingsPage.APPEARANCE }
                            NavRow(LineIcons.Search, str(R.string.searching), null) { page = SettingsPage.SEARCHING }
                            NavRow(LineIcons.Lens, str(R.string.search_engines), str(R.string.x_of_x, shownEngines.count { it !in hidden }, shownEngines.size)) { page = SettingsPage.ENGINES }
                        }
                        Gap()
                        Group {
                            NavRow(LineIcons.Shield, str(R.string.privacy), if (appLock) str(R.string.locked) else if (Store.incognito) str(R.string.incognito) else null) { page = SettingsPage.PRIVACY }
                            NavRow(LineIcons.Phone, str(R.string.app), null) { page = SettingsPage.APP }
                        }
                        Gap()
                        val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
                        Group {
                            NavRow(LineIcons.Share, str(R.string.share_trace), null) { shareLink(ctx, "https://github.com/MOUGUI01001100/trace/releases/latest") }
                            NavRow(LineIcons.Info, str(R.string.version), version, chevron = false) {}
                        }
                    }
                    SettingsPage.APPEARANCE -> {
                        Group {
                            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(str(R.string.color_mode), color = cs.onSurface, fontSize = TextSize.Headline, modifier = Modifier.weight(1f))
                                ThemeMode.entries.forEach { m -> ModeTile(m, Palette.mode == m) { Palette.mode = m; prefs.themeMode = m } }
                            }
                            ChoiceRow(str(R.string.translate_pages_into), TranslateLang.entries.map { it.label }, TranslateLang.entries.indexOf(lang)) { i ->
                                val l = TranslateLang.entries[i]; lang = l; prefs.translateLang = l
                            }
                        }
                    }
                    SettingsPage.SEARCHING -> {
                        Group {
                            Column(Modifier.fillMaxWidth().background(ClaudeRow).padding(16.dp)) {
                                Text(str(R.string.safesearch), color = cs.onSurface, fontSize = TextSize.Headline)
                                Text(str(R.string.hide_explicit_results_on_google_bing), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, modifier = Modifier.padding(top = 2.dp, bottom = 12.dp))
                                ClaudeSegmented(listOf(str(R.string.strict), str(R.string.moderate), str(R.string.off)), Palette.safeSearch, { i -> prefs.safeSearch = i }, Modifier.fillMaxWidth())
                            }
                        }
                        Hint(
                            if (Palette.safeSearch == 2) str(R.string.bing_may_keep_strict_in_some)
                            else str(R.string.each_engine_decides_what_counts_as),
                        )
                        Gap()
                        Group {
                            SwitchRow(str(R.string.start_uploading_right_away), str(R.string.results_appear_faster_after_you_pick), instant) { on -> instant = on; prefs.instantUpload = on }
                            var latest by remember { mutableStateOf(prefs.showLatestPhotos) }
                            SwitchRow(str(R.string.show_latest_photos_on_home), str(R.string.show_latest_photos_hint), latest) { on -> latest = on; prefs.showLatestPhotos = on }
                            var editFirst by remember { mutableStateOf(prefs.editFirst) }
                            SwitchRow(str(R.string.edit_before_searching), str(R.string.edit_before_searching_hint), editFirst) { on -> editFirst = on; prefs.editFirst = on }
                        }
                        Gap()
                        // Extra ways to start a search, grouped and off until you turn them on.
                        Text(str(R.string.more_tools), color = cs.onSurfaceVariant, fontSize = TextSize.Footnote, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp).semantics { heading() })
                        Group {
                            SwitchRow(str(R.string.floating_bubble), str(R.string.floating_bubble_hint), BubbleService.on.value) { on ->
                                if (on) turnBubbleOn() else BubbleService.stop(ctx)
                            }
                            // Android 13+: Trace asks Android to add its tile to Quick Settings (one tap, no editing).
                            NavRow(null, str(R.string.add_quick_settings_tile), str(R.string.add_quick_settings_tile_hint), chevron = false) {
                                runCatching {
                                    val sbm = ctx.getSystemService(android.app.StatusBarManager::class.java)
                                    sbm.requestAddTileService(
                                        android.content.ComponentName(ctx, ScreenshotTileService::class.java), str(R.string.tile_label),
                                        android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_launcher_fg), ctx.mainExecutor,
                                    ) { }
                                }
                            }
                        }
                        Hint(str(R.string.results_show_in_trace_s_own))
                    }
                    SettingsPage.ENGINES -> {
                        Group {
                            ChoiceRow(str(R.string.opens_first), shownEngines.map { it.title }, shownEngines.indexOf(first).coerceAtLeast(0)) { i ->
                                first = shownEngines[i]; prefs.defaultEngine = first
                            }
                        }
                        Hint(str(R.string.the_tab_you_see_first_on))
                        Gap()
                        Group {
                            shownEngines.forEachIndexed { i, e ->
                                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(engineTint(e)))
                                    Text(e.title, color = cs.onSurface, fontSize = TextSize.Headline, modifier = Modifier.weight(1f).padding(start = 14.dp))
                                    AppIconButton(onClick = { move(e, -1) }, enabled = i > 0) {
                                        Icon(LineIcons.ChevronUp, str(R.string.move_up), tint = if (i > 0) cs.onSurfaceVariant else cs.outlineVariant, modifier = Modifier.size(18.dp))
                                    }
                                    AppIconButton(onClick = { move(e, 1) }, enabled = i < shownEngines.lastIndex) {
                                        Icon(LineIcons.ChevronDown, str(R.string.move_down), tint = if (i < shownEngines.lastIndex) cs.onSurfaceVariant else cs.outlineVariant, modifier = Modifier.size(18.dp))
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
                        Hint(str(R.string.switch_engines_on_or_off_the))
                    }
                    SettingsPage.PRIVACY -> {
                        Group {
                            SwitchRow(str(R.string.app_lock), str(R.string.protect_your_searches_by_requiring_device), appLock) { on ->
                                if (on && !canLock(ctx)) Notice.show(str(R.string.set_up_a_screen_lock_on))
                                else { appLock = on; prefs.appLock = on; (ctx as? android.app.Activity)?.setRecentsScreenshotEnabled(!on) }
                            }
                            SwitchRow(str(R.string.incognito), str(if (IncognitoWeb.supported) R.string.incognito_private_desc else R.string.searches_aren_t_kept_in_history), Store.incognito) { on -> prefs.incognito = on }
                            NavRow(LineIcons.Trash, str(R.string.clear_engine_data), null, chevron = false) { confirmClear = true }
                        }
                        Hint(str(R.string.clear_engine_data_signs_trace_out))
                        Gap()
                        Group {
                            val modes = listOf("refuse", "accept", "leave")
                            ChoiceRow(str(R.string.cookie_banners), listOf(str(R.string.cookie_refuse), str(R.string.cookie_accept), str(R.string.cookie_leave)), modes.indexOf(cookieMode).coerceAtLeast(0)) { i ->
                                cookieMode = modes[i]; prefs.cookieMode = modes[i]
                            }
                            NavRow(LineIcons.Shield, str(R.string.privacy_policy), null) { openPrivacyPolicy(ctx) }
                            // What went wrong lately and how fast searches are, in a report the user chooses to send.
                            NavRow(LineIcons.Info, str(R.string.report_a_problem), Diagnostics.speedSummary(ctx)?.let { str(R.string.typical_search_time, it) }) {
                                CrashReports.send(ctx, Diagnostics.report(ctx))
                            }
                        }
                        Hint(str(R.string.cookie_banners_hint))
                        Gap()
                        Group {
                            NavRow(LineIcons.Share, str(R.string.export_data), null) { exporter.launch("trace-export.zip") }
                            NavRow(LineIcons.History, str(R.string.import_data), null) { importer.launch(arrayOf("application/zip", "application/octet-stream")) }
                        }
                        Hint(str(R.string.export_hint) + (used?.let { "\n" + str(R.string.storage_used, android.text.format.Formatter.formatShortFileSize(ctx, it)) } ?: ""))
                        if (confirmClear) AppDialog(
                            onDismiss = { confirmClear = false }, title = str(R.string.clear_engine_data_2),
                            message = str(R.string.you_ll_be_signed_out_of),
                            confirm = str(R.string.clear), destructive = true,
                            onConfirm = {
                                confirmClear = false
                                clearEngineData(ctx) { Notice.show(str(R.string.engine_data_cleared)) }
                            },
                        )
                        Gap()
                        Group {
                            Text(
                                str(R.string.before_any_upload_trace_redraws_your) +
                                    str(R.string.date_and_all_other_hidden_file),
                                color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, lineHeight = 20.sp, modifier = Modifier.padding(16.dp),
                            )
                        }
                        Gap()
                        Group {
                            Text(str(R.string.where_your_photo_goes), color = cs.onSurface, fontSize = TextSize.Body, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                            Text(
                                str(R.string.google_gets_its_own_upload_when) +
                                    str(R.string.and_bing_searches_that_copy_by) +
                                    str(R.string.switch_bing_and_yandex_off_in) + "\n\n" + str(R.string.ads_privacy),
                                color = cs.onSurfaceVariant, fontSize = TextSize.Subhead, lineHeight = 20.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                            )
                        }
                    }
                    SettingsPage.APP -> {
                        Group {
                            // Trace's own language (English, Français, العربية), chosen in Android's per-app language page.
                            NavRow(null, str(R.string.language), java.util.Locale.getDefault().displayLanguage.replaceFirstChar { it.uppercase() }) {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(android.provider.Settings.ACTION_APP_LOCALE_SETTINGS, android.net.Uri.fromParts("package", ctx.packageName, null))
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                            SwitchRow(str(R.string.haptic_feedback), str(R.string.small_vibrations_when_you_tap_and), haptic) { on -> haptic = on; prefs.haptics = on }
                            // Optional: one short video, then no ads for a day.
                            if (Flags.ads && Flags.adsRewarded && !Ads.adFree(ctx)) NavRow(null, str(R.string.no_ads_24h), str(R.string.no_ads_24h_sub)) {
                                (ctx as? android.app.Activity)?.let { act ->
                                    Ads.watchForAdFree(act) { ok -> Notice.show(str(if (ok) R.string.ads_thanks else R.string.ads_unavailable)) }
                                }
                            }
                            NavRow(null, str(R.string.show_welcome_screens_again), null) { prefs.onboarded = false; onShowWelcome() }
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
        // Like Claude's settings: no › arrows, only a value on the right where there is one.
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
            drawCircle(Ui.Accent, size.height * 0.1f, androidx.compose.ui.geometry.Offset(size.width * 0.78f, size.height * 0.72f))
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
        EmptyState(str(R.string.trace_is_locked), str(R.string.unlock_with_your_fingerprint_face_or), LineIcons.Lock, fill = false)
        ClaudeButton(str(R.string.unlock), { haptics.tap(); onUnlock() }, Modifier.fillMaxWidth(0.6f), true, LineIcons.Lock, true)
    }
}

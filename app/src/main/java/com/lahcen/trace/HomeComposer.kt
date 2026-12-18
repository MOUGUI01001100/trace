package com.lahcen.trace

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
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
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

/*
 * "Composer" styles (23 Greeting, 24 Recents), inspired by the Claude Android app:
 * warm neutral colours, serif headings, a ☰ drawer with recent searches, and one rounded
 * box at the bottom that takes a link or a photo. Plain Material 3 parts, so it feels at home on Android.
 */

val AppStyle.composer: Boolean get() = this == AppStyle.CO_GREET || this == AppStyle.CO_RECENTS

/** Headings in the Composer styles (the phone's own serif). */
val ComposerSerif: FontFamily = FontFamily.Serif

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
fun HomeComposer(s: HomeState, act: HomeActions, ui: HomeUi, recents: Boolean) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = { ComposerDrawer(act) { scope.launch { drawer.close() } } },
    ) {
        Column(Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { haptics.tap(); scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Menu", tint = cs.onSurface) }
                Text(
                    "Trace", color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { haptics.tap(); act.clear() }, enabled = s.query != null) {
                    Icon(Icons.Default.Edit, "New search", tint = if (s.query != null) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.5f))
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    s.query != null || s.busy -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HomeNotices(s, act)
                        PhotoPanel(s, act, shape = RoundedCornerShape(28.dp), minHeight = 320.dp, background = cs.surfaceContainer)
                        if (s.photo != null) Text(
                            "Draw around anything to search just that part.", color = cs.onSurfaceVariant, fontSize = 14.sp,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    recents && Store.history.isNotEmpty() -> ComposerRecents(s, act)
                    else -> ComposerGreeting(s, act, ui)
                }
            }

            ComposerBox(s, act, onAdd = { haptics.tap(); sheet = true })
        }
    }
    if (sheet) ComposerAddSheet(act, ui) { sheet = false }
}

/** A1: a calm greeting in serif, and quick chips just above the box. */
@Composable
private fun ComposerGreeting(s: HomeState, act: HomeActions, ui: HomeUi) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 16.dp)) { HomeNotices(s, act) }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(TraceIcons.Lens, null, tint = cs.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(
                Remote.config.text("composerGreeting", greeting()), color = cs.onSurface, fontFamily = ComposerSerif,
                fontSize = 32.sp, lineHeight = 40.sp, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
            )
            Text(
                Remote.config.text("composerSubtitle", "What do you want to trace?"), color = cs.onSurfaceVariant,
                fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ComposerChip(LineIcons.Screenshot, "Screenshot") { haptics.tap(); act.screenshot() }
            ComposerChip(LineIcons.Photo, "Photos") { haptics.tap(); act.gallery() }
            ComposerChip(LineIcons.Link, "Paste link") { haptics.tap(); ui.askLink() }
            ComposerChip(LineIcons.Video, "Video") { haptics.tap(); act.video() }
        }
    }
}

@Composable
private fun ComposerChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainer)
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .clickable(onClickLabel = label, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = cs.onSurface, fontSize = 14.sp)
    }
}

/** A2: past searches grouped by day, under a serif title. */
@Composable
private fun ComposerRecents(s: HomeState, act: HomeActions) {
    val cs = MaterialTheme.colorScheme
    val today = Store.history.filter { DateUtils.isToday(it.time) }
    val yesterday = Store.history.filter { DateUtils.isToday(it.time + DateUtils.DAY_IN_MILLIS) }
    val earlier = Store.history.filter { it !in today && it !in yesterday }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { HomeNotices(s, act) }
        item {
            Text(
                "Recents", color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 30.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 8.dp).semantics { heading() },
            )
        }
        listOf("Today" to today, "Yesterday" to yesterday, "Earlier" to earlier.take(40)).forEach { (title, list) ->
            if (list.isNotEmpty()) {
                item(key = "h_$title") { Text(title, color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 2.dp)) }
                items(list, key = { it.id }) { item -> ComposerRecentRow(item) { act.openHistory(item) } }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ComposerRecentRow(item: HistoryItem, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Search again") { haptics.tap(); onClick() }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HistoryThumb(item, Modifier.size(44.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(itemTitle(item), color = cs.onSurface, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (if (item.link != null) "Link" else "Photo") + " · " + timeAgo(item.time),
                color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 1,
            )
        }
    }
}

/** The rounded box at the bottom: the chosen photo, a link field, + and camera, and the ↑ search button. */
@Composable
private fun ComposerBox(s: HomeState, act: HomeActions, onAdd: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val ctx = LocalContext.current
    val engines = remember { Prefs(ctx).visibleEngines().size }
    var text by rememberSaveable { mutableStateOf("") }
    val canSend = text.isNotBlank() || s.ready
    fun send() {
        when {
            text.isNotBlank() -> { haptics.success(); act.link(text.trim()); text = "" }
            s.ready -> { haptics.success(); act.search() }
        }
    }
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp).fillMaxWidth()
            .shadow(10.dp, shape).clip(shape).background(cs.surfaceContainerHigh)
            .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), shape).padding(12.dp),
    ) {
        val photo = s.photo
        if (photo != null) {
            Box(Modifier.padding(start = 4.dp, top = 4.dp, bottom = 6.dp)) {
                Image(
                    photo.preview.asImageBitmap(), "Chosen photo", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                )
                Box(
                    Modifier.offset(x = 54.dp, y = (-6).dp).size(24.dp).clip(CircleShape).background(cs.surfaceContainerHighest)
                        .border(1.dp, cs.outlineVariant, CircleShape).clickable(onClickLabel = "Remove photo") { haptics.tap(); act.clear() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Close, null, tint = cs.onSurface, modifier = Modifier.size(14.dp)) }
            }
        }
        val hint = when {
            photo != null -> "Ready to search this photo"
            s.query is Query.Link -> "Ready to search this link"
            else -> "Paste a link or add a photo"
        }
        BasicTextField(
            value = text, onValueChange = { text = it },
            textStyle = TextStyle(color = cs.onSurface, fontSize = 16.sp), cursorBrush = SolidColor(cs.primary),
            maxLines = 3,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { send() }),
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 14.dp),
            decorationBox = { field ->
                Box { if (text.isEmpty()) Text(hint, color = cs.onSurfaceVariant, fontSize = 16.sp, maxLines = 1); field() }
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposerSquare(Icons.Default.Add, "Add a photo, screenshot, video or link", onClick = onAdd)
            ComposerSquare(LineIcons.Camera, "Camera") { haptics.tap(); act.camera() }
            if (s.query != null) Text("$engines engines", color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(if (canSend) cs.primary else cs.surfaceContainerHighest)
                    .clickable(enabled = canSend, onClickLabel = "Search") { send() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.KeyboardArrowUp, "Search", tint = if (canSend) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun ComposerSquare(icon: ImageVector, label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, cs.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = cs.onSurface, modifier = Modifier.size(20.dp)) }
}

/** A3: the ☰ drawer: New search, Saved, History, then recent searches. */
@Composable
private fun ComposerDrawer(act: HomeActions, close: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    ModalDrawerSheet(drawerContainerColor = cs.surfaceContainerLow, drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Trace", color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 26.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { haptics.tap(); close(); act.settings() }) { Icon(Icons.Default.Settings, "Settings", tint = cs.onSurfaceVariant) }
            }
            val colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = androidx.compose.ui.graphics.Color.Transparent)
            NavigationDrawerItem(
                label = { Text("New search", fontWeight = FontWeight.SemiBold) },
                icon = { Icon(Icons.Default.Add, null, tint = cs.primary) },
                selected = true, onClick = { haptics.tap(); close(); act.clear() },
                colors = NavigationDrawerItemDefaults.colors(selectedContainerColor = cs.surfaceContainerHighest),
            )
            NavigationDrawerItem(label = { Text("Saved") }, icon = { Icon(LineIcons.Bookmark, null) }, selected = false,
                onClick = { haptics.tap(); close(); act.favorites() }, colors = colors)
            NavigationDrawerItem(label = { Text("History") }, icon = { Icon(LineIcons.History, null) }, selected = false,
                onClick = { haptics.tap(); close(); act.history() }, colors = colors)
            if (Store.history.isNotEmpty()) {
                Text("Recents", color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 4.dp))
                LazyColumn(Modifier.weight(1f)) {
                    items(Store.history.take(30), key = { it.id }) { item ->
                        Box(Modifier.padding(horizontal = 8.dp)) { ComposerRecentRow(item) { close(); act.openHistory(item) } }
                    }
                }
            }
        }
    }
}

/** A4: the + sheet: Camera, Photos, Screenshot, Link, more ways, and recent searches to tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposerAddSheet(act: HomeActions, ui: HomeUi, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    fun go(a: () -> Unit) { haptics.tap(); onDismiss(); a() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = cs.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple(LineIcons.Camera, "Camera", act.camera), Triple(LineIcons.Photo, "Photos", act.gallery),
                    Triple(LineIcons.Screenshot, "Screenshot", act.screenshot), Triple(LineIcons.Link, "Link", ui.askLink),
                ).forEach { (icon, label, a) ->
                    Column(
                        Modifier.weight(1f).height(88.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerHigh)
                            .clickable(onClickLabel = label) { go(a) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, null, tint = cs.onSurface, modifier = Modifier.size(26.dp))
                        Text(label, color = cs.onSurface, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp), maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            listOf(Triple(LineIcons.Video, "Frame from a video", act.video), Triple(LineIcons.Several, "Several photos", act.batch)).forEach { (icon, label, a) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = label) { go(a) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    Text(label, color = cs.onSurface, fontSize = 16.sp, modifier = Modifier.padding(start = 16.dp).weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                }
            }
            val recent = Store.history.filter { it.photoPath != null }.take(6)
            if (recent.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent searches", color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("All", color = cs.primary, fontSize = 14.sp, modifier = Modifier.clickable { go(act.history) })
                }
                recent.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { item ->
                            HistoryThumb(item, Modifier.weight(1f).aspectRatio(1f).clickable(onClickLabel = "Search again") { go { act.openHistory(item) } }, RoundedCornerShape(12.dp))
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * A6: the first thing after searching in the Composer styles: your photo, what it looks like,
 * and one card per engine with its loading state. Tap a card to open that engine's page.
 */
@Composable
fun ComposerOverview(
    query: Query,
    engines: List<Engine>,
    progress: Map<Engine, Int>,
    ready: List<Engine>,
    onClose: () -> Unit,
    onOpen: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val photo = query as? Query.Photo
    var looks by remember(query) { mutableStateOf<String?>(null) }
    LaunchedEffect(query) { if (photo != null) looks = runCatching { labelImage(photo.bitmap) }.getOrDefault(emptyList()).firstOrNull() }
    Column(Modifier.fillMaxSize().background(cs.surface).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tap(); onClose() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back", tint = cs.onSurface) }
            Text(
                looks?.replaceFirstChar { it.uppercase() } ?: "Results", color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(48.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            if (photo != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Image(photo.preview.asImageBitmap(), "Your photo", contentScale = ContentScale.Crop, modifier = Modifier.size(150.dp).clip(RoundedCornerShape(22.dp)))
            } else if (query is Query.Link) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    query.url, color = cs.onSurface, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            Row(Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(TraceIcons.Lens, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                val done = engines.count { it in ready }
                Text(
                    if (done < engines.size) "Searching ${engines.size} engines…" else "Searched ${engines.size} engines",
                    color = cs.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                looks?.let { "Looks like ${article(it)} $it" } ?: "Pick where to look",
                color = cs.onSurface, fontFamily = ComposerSerif, fontSize = 22.sp, lineHeight = 30.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
            )
            engines.forEachIndexed { i, e ->
                val p = progress[e] ?: 0
                val isReady = e in ready
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(cs.surfaceContainer)
                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .clickable(onClickLabel = "Open ${e.title}") { haptics.tap(); onOpen(i) }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(cs.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Text(e.title.take(1), color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(e.title, color = cs.onSurface, fontSize = 16.sp)
                        Text(
                            if (isReady) "Ready · tap to see matches" else if (p in 1..99) "Loading $p%" else "Starting…",
                            color = if (isReady) cs.primary else cs.onSurfaceVariant, fontSize = 13.sp,
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun article(word: String): String = if (word.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o', 'u')) "an" else "a"

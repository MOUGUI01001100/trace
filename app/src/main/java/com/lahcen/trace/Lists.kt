package com.lahcen.trace

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HistoryScreen(onBack: () -> Unit, onOpen: (HistoryItem) -> Unit) {
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenBar("History", onBack) {
            if (Store.history.isNotEmpty()) {
                TextButton(onClick = {
                    if (confirmClear) { Store.clearHistory(); confirmClear = false } else confirmClear = true
                }) { Text(if (confirmClear) "Tap again to clear" else "Clear all", color = if (confirmClear) Accent else Muted) }
            }
        }
        if (Store.history.isEmpty()) {
            Empty("Your searches will show up here.")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(Store.history, key = { it.id }) { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(item) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumb(item.photoPath)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.link ?: "Photo search",
                            color = Ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(ago(item.time), color = Muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = { Store.removeHistory(item.id) }) {
                        Icon(Icons.Default.Delete, "Remove", tint = Muted)
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        ScreenBar("Favorites", onBack)
        if (Store.favorites.isEmpty()) {
            Empty("Tap the star on a results page to save it here.")
            return@Column
        }
        val groups = Store.favorites.groupBy { it.collection }
        LazyColumn(Modifier.fillMaxSize()) {
            for ((collection, favs) in groups) {
                item(key = "h_$collection") {
                    Text(
                        collection,
                        color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
                items(favs, key = { it.id }) { fav ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { openInBrowser(ctx, fav.url) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Thumb(fav.thumbPath, star = true)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(fav.title, color = Ink, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${fav.engine} · ${ago(fav.time)}", color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = { Store.removeFavorite(fav.id) }) {
                            Icon(Icons.Default.Delete, "Remove", tint = Muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumb(path: String?, star: Boolean = false) {
    var img by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) { if (path != null) img = decodeThumb(path) }
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Card),
        contentAlignment = Alignment.Center,
    ) {
        val i = img
        if (i != null) {
            Image(i, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(if (star) Icons.Default.Star else Icons.Default.Search, null, tint = Muted)
        }
    }
}

@Composable
private fun Empty(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Muted, fontSize = 15.sp)
    }
}

private fun ago(time: Long): String =
    DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

package com.lahcen.trace

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Something on the clipboard that Trace can search. */
sealed interface ClipOffer {
    class Image(val uri: Uri) : ClipOffer
    class Link(val url: String) : ClipOffer
}

/** Everything the home screen can ask the app to do. */
class HomeActions(
    val gallery: () -> Unit,
    val camera: () -> Unit,
    val video: () -> Unit,
    val batch: () -> Unit,
    val link: (String) -> Unit,
    val clear: () -> Unit,
    val search: () -> Unit,
    val crop: () -> Unit,
    val ocr: () -> Unit,
    val clipSearch: () -> Unit,
    val clipDismiss: () -> Unit,
    val history: () -> Unit,
    val favorites: () -> Unit,
    val settings: () -> Unit,
)

@Composable
fun HomeScreen(query: Query?, busy: Boolean, clip: ClipOffer?, act: HomeActions) {
    var link by rememberSaveable { mutableStateOf("") }
    val cardShape = RoundedCornerShape(28.dp)

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Trace", color = Ink, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
                Text("Reverse image search", color = Muted, fontSize = 15.sp)
            }
            IconButton(onClick = act.favorites) { Icon(Icons.Default.Star, "Favorites", tint = Muted) }
            IconButton(onClick = act.history) { Icon(Icons.Default.DateRange, "History", tint = Muted) }
            IconButton(onClick = act.settings) { Icon(Icons.Default.Settings, "Settings", tint = Muted) }
        }
        Spacer(Modifier.height(18.dp))

        if (clip != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Card)
                    .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (clip is ClipOffer.Image) "Copied image" else "Copied image link",
                        color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    )
                    if (clip is ClipOffer.Link) {
                        Text(clip.url, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                TextButton(onClick = act.clipSearch) { Text("Search", color = Accent) }
                IconButton(onClick = act.clipDismiss) { Icon(Icons.Default.Close, "Dismiss", tint = Muted) }
            }
            Spacer(Modifier.height(14.dp))
        }

        // Photo card
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp)
                .clip(cardShape)
                .background(Card)
                .border(1.dp, Line, cardShape)
                .clickable(enabled = query == null && !busy, onClick = act.gallery),
            contentAlignment = Alignment.Center,
        ) {
            when {
                busy -> CircularProgressIndicator(color = Accent, strokeWidth = 3.dp)
                query is Query.Photo -> Image(
                    bitmap = query.preview,
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                )
                query is Query.Link -> Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Image link", color = Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        query.url, color = Ink, fontSize = 14.sp,
                        maxLines = 4, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                }
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(Line),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Add, null, tint = Accent) }
                    Spacer(Modifier.height(14.dp))
                    Text("Choose a photo", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("or share one to Trace from any app", color = Muted, fontSize = 13.sp)
                }
            }
            if (query != null && !busy) {
                IconButton(
                    onClick = act.clear,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                ) { Icon(Icons.Default.Close, "Remove", tint = Ink) }
            }
        }

        if (query is Query.Photo && !busy) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallAction("Crop", act.crop)
                SmallAction("Copy text", act.ocr)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.Lock, null, tint = Accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Location & metadata removed", color = Muted, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SoftButton("Gallery", act.gallery, Modifier.weight(1f))
            SoftButton("Camera", act.camera, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SoftButton("Video frame", act.video, Modifier.weight(1f))
            SoftButton("Several photos", act.batch, Modifier.weight(1f))
        }

        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            placeholder = { Text("…or paste an image link", color = Muted) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) act.link(link) }),
            trailingIcon = {
                IconButton(onClick = { if (link.isNotBlank()) act.link(link) }) {
                    Icon(Icons.Default.Search, "Search link", tint = if (link.isBlank()) Muted else Accent)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent.copy(alpha = 0.6f),
                unfocusedBorderColor = Line,
                focusedContainerColor = Card,
                unfocusedContainerColor = Card,
                cursorColor = Accent,
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
            ),
        )

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = act.search,
            enabled = query != null && !busy,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent, contentColor = Bg,
                disabledContainerColor = Card, disabledContentColor = Muted,
            ),
        ) {
            Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
            Text("Search", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "Google Lens · Bing · Yandex · Sources",
            color = Muted, fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Line),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Card, contentColor = Ink),
    ) { Text(label, fontSize = 13.sp) }
}

@Composable
private fun SoftButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Card, contentColor = Ink),
    ) { Text(label, fontSize = 15.sp, maxLines = 1) }
}

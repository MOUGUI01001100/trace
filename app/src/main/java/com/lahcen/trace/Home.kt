package com.lahcen.trace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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

@Composable
fun HomeScreen(
    query: Query?,
    busy: Boolean,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
    onLink: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
) {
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
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text("Trace", color = Ink, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
        Text("Reverse image search", color = Muted, fontSize = 15.sp)
        Spacer(Modifier.height(24.dp))

        // Photo card
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp)
                .clip(cardShape)
                .background(Card)
                .border(1.dp, Line, cardShape)
                .clickable(enabled = query == null && !busy, onClick = onGallery),
            contentAlignment = Alignment.Center,
        ) {
            when {
                busy -> CircularProgressIndicator(color = Accent, strokeWidth = 3.dp)
                query is Query.Photo -> Image(
                    bitmap = query.preview,
                    contentDescription = "Selected photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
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
                    Text(
                        "or share one to Trace from any app",
                        color = Muted, fontSize = 13.sp,
                    )
                }
            }
            if (query != null && !busy) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x99000000)),
                ) { Icon(Icons.Default.Close, "Remove", tint = Ink) }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SoftButton("Gallery", onGallery, Modifier.weight(1f))
            SoftButton("Camera", onCamera, Modifier.weight(1f))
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
            keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) onLink(link) }),
            trailingIcon = {
                IconButton(onClick = { if (link.isNotBlank()) onLink(link) }) {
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

        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onSearch,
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

        Spacer(Modifier.height(16.dp))
        Text(
            "Google Lens · Bing · Yandex · TinEye · SauceNAO",
            color = Muted, fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SoftButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Card, contentColor = Ink),
    ) { Text(label, fontSize = 15.sp) }
}

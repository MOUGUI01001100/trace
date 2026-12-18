package com.lahcen.trace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip

/** The home bottom-bar designs you can pick in Settings → Home bar. */
object DockStyles {
    const val DEFAULT = 4
    val names = listOf(
        "Classic",
        "Circle · box · white circle",
        "Box + white pill",
        "Link line + circles + pill",
        "Circles + pill in one box",
        "+ circle · box · white circle",
        "Circles + white pill",
        "Box + white button outside",
    )
    var current by mutableIntStateOf(DEFAULT)
}

/**
 * The home bottom bar in the chosen design. White is the main action (Claude's accent);
 * outlined circles are the other ways in. [preview] makes it inert (for the Settings list).
 */
@Composable
fun TraceDock(
    style: Int,
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onMore: () -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val cam = if (preview) ({}) else onCamera
    val pho = if (preview) ({}) else onPhotos
    val more = if (preview) ({}) else onMore
    val bar = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 14.dp)
    when (style) {
        1 -> Row(bar, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedCircle(LineIcons.Camera, "Camera", cam)
            LinkBox(onLink, preview, Modifier.weight(1f), leadPlus = more)
            WhiteCircle(pho)
        }
        2 -> Row(bar, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LinkBox(onLink, preview, Modifier.weight(1f), leadPlus = more, trailCamera = cam)
            WhitePill("Photos", pho)
        }
        3 -> Column(bar, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LinkBox(onLink, preview, Modifier.fillMaxWidth(), height = 48.dp, linkIcon = true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedCircle(LineIcons.Camera, "Camera", cam)
                WhitePill("Choose a photo", pho, Modifier.weight(1f))
                OutlinedCircle(LineIcons.Plus, "More ways to search", more)
            }
        }
        4 -> {
            val cs = MaterialTheme.colorScheme
            Row(
                bar.height(68.dp).clip(CircleShape).background(cs.surfaceContainerHigh)
                    .border(1.dp, cs.surfaceContainerHighest, CircleShape).padding(7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledCircle(LineIcons.Camera, "Camera", cam)
                WhitePill("Choose a photo", pho, Modifier.weight(1f), height = 54.dp)
                FilledCircle(LineIcons.Plus, "More ways to search", more)
            }
        }
        5 -> Row(bar, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedCircle(LineIcons.Plus, "More ways to search", more)
            LinkBox(onLink, preview, Modifier.weight(1f), trailCamera = cam)
            WhiteCircle(pho)
        }
        6 -> Row(bar, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedCircle(LineIcons.Camera, "Camera", cam)
            WhitePill("Choose a photo", pho, Modifier.weight(1f))
            OutlinedCircle(LineIcons.Plus, "More ways to search", more)
        }
        else -> Row(bar, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LinkBox(onLink, preview, Modifier.weight(1f), leadPlus = more, trailCamera = cam, height = 60.dp)
            WhiteCircle(pho, 60.dp)
        }
    }
}

@Composable
private fun OutlinedCircle(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = 56.dp) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(CircleShape).background(cs.surfaceContainerHigh).border(1.dp, cs.surfaceContainerHighest, CircleShape)
            .clickable(onClickLabel = label, onClick = withTap(onClick)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = cs.onSurface, modifier = Modifier.size(size * 0.42f)) }
}

@Composable
private fun FilledCircle(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp = 54.dp) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(CircleShape).background(cs.surfaceContainerHighest).clickable(onClickLabel = label, onClick = withTap(onClick)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = cs.onSurface, modifier = Modifier.size(size * 0.42f)) }
}

@Composable
private fun WhiteCircle(onClick: () -> Unit, size: Dp = 56.dp) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(CircleShape).background(cs.onSurface).clickable(onClickLabel = "Choose a photo", onClick = withTap(onClick)),
        contentAlignment = Alignment.Center,
    ) { Icon(LineIcons.Photo, "Choose a photo", tint = cs.surface, modifier = Modifier.size(size * 0.42f)) }
}

@Composable
private fun WhitePill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.height(height).clip(CircleShape).background(cs.onSurface).clickable(onClickLabel = text, onClick = withTap(onClick)).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(LineIcons.Photo, null, tint = cs.surface, modifier = Modifier.size(21.dp))
        Text(text, color = cs.surface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 9.dp), maxLines = 1)
    }
}

/** A rounded field that takes an image link (Search on the keyboard), with optional + and camera inside. */
@Composable
private fun LinkBox(
    onLink: (String) -> Unit, preview: Boolean, modifier: Modifier, height: Dp = 56.dp,
    leadPlus: (() -> Unit)? = null, trailCamera: (() -> Unit)? = null, linkIcon: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    var link by rememberSaveable { mutableStateOf("") }
    Row(
        modifier.height(height).clip(CircleShape).background(cs.surfaceContainerHigh).border(1.dp, cs.surfaceContainerHighest, CircleShape)
            .padding(start = if (leadPlus != null) 4.dp else 18.dp, end = if (trailCamera != null) 4.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadPlus != null) InnerIcon(LineIcons.Plus, "More ways to search", leadPlus)
        if (linkIcon) Icon(LineIcons.Link, null, tint = cs.onSurfaceVariant, modifier = Modifier.padding(end = 10.dp).size(18.dp))
        Box(Modifier.weight(1f)) {
            if (preview) Text("Paste a link…", color = cs.onSurfaceVariant, fontSize = 16.sp, maxLines = 1)
            else BasicTextField(
                value = link, onValueChange = { link = it }, singleLine = true,
                textStyle = TextStyle(color = cs.onSurface, fontSize = 16.sp), cursorBrush = SolidColor(FocusBlue),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (link.isNotBlank()) { onLink(link.trim()); link = "" } }),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { f -> Box { if (link.isEmpty()) Text(if (linkIcon) "Paste an image link" else "Paste a link…", color = cs.onSurfaceVariant, fontSize = 16.sp, maxLines = 1); f() } },
            )
        }
        if (trailCamera != null) InnerIcon(LineIcons.Camera, "Camera", trailCamera)
    }
}

@Composable
private fun InnerIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(46.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = withTap(onClick)), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
    }
}

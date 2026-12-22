package com.lahcen.trace

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp

/**
 * Short messages ("Link copied", "Saved"…) as Claude shows them: a small card at the top of the screen with
 * an icon, the text and ×, that slides away by itself, instead of Android's grey toast at the bottom.
 */
object Notice {
    class Item(val text: String, val long: Boolean, val id: Long = System.nanoTime())
    var current by mutableStateOf<Item?>(null)
    fun show(text: String, long: Boolean = false) { current = Item(text, long) }
}

@Composable
fun NoticeHost(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val item = Notice.current
    var shown by remember { mutableStateOf<Notice.Item?>(null) }
    if (item != null) shown = item
    LaunchedEffect(item?.id) {
        val it = item ?: return@LaunchedEffect
        kotlinx.coroutines.delay(if (it.long) 4500 else 2600)
        if (Notice.current?.id == it.id) Notice.current = null
    }
    AnimatedVisibility(
        item != null, // Below the top bars (62 dp + margins), so a message never covers the menu, back or ⋯ buttons.
        modifier = modifier.statusBarsPadding().padding(start = 14.dp, end = 14.dp, top = 74.dp, bottom = 8.dp),
        enter = slideInVertically(tween(260)) { -it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(180)),
    ) {
        val shape = RoundedCornerShape(18.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).shadow(10.dp, shape).clip(shape).background(ClaudeFill)
                .border(1.dp, cs.onSurface.copy(alpha = 0.08f), shape).padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(cs.onSurface.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                Icon(LineIcons.Check, null, tint = cs.onSurface, modifier = Modifier.size(15.dp))
            }
            Text(shown?.text.orEmpty(), color = cs.onSurface, fontSize = TextSize.Subhead, maxLines = 3,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp))
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = str(R.string.dismiss)) { Notice.current = null },
                contentAlignment = Alignment.Center,
            ) { Icon(LineIcons.Close, str(R.string.dismiss), tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp)) }
        }
    }
}

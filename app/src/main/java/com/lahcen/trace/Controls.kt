package com.lahcen.trace

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/*
 * The controls the rest of the app uses, in Trace's one (Claude-style) look. Screens call these names,
 * so the look of every button, menu, dialog and field is decided here and in Claude.kt.
 */

/** "More" as three dots in a row. */
val Ellipsis: ImageVector by lazy {
    ImageVector.Builder("Ellipsis", 24.dp, 24.dp, 24f, 24f).path(fill = SolidColor(Color.Black)) {
        listOf(5f, 12f, 19f).forEach { x ->
            moveTo(x - 1.8f, 12f)
            arcToRelative(1.8f, 1.8f, 0f, true, true, 3.6f, 0f)
            arcToRelative(1.8f, 1.8f, 0f, true, true, -3.6f, 0f)
            close()
        }
    }.build()
}

@Composable
fun AppTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)

@Composable
fun AppIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) =
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)

class MenuEntry(val text: String, val icon: ImageVector? = null, val destructive: Boolean = false, val onClick: () -> Unit)

@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>, @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier) =
    ClaudeMenu(expanded, onDismiss, entries)

@Composable
fun AppDialog(
    onDismiss: () -> Unit, title: String, confirm: String, onConfirm: () -> Unit,
    dismiss: String? = "Cancel", onDismissClick: () -> Unit = onDismiss, message: String? = null,
    destructive: Boolean = false, confirmEnabled: Boolean = true, content: (@Composable () -> Unit)? = null,
) = ClaudeDialog(onDismiss, title, confirm, onConfirm, dismiss, onDismissClick, message, destructive, confirmEnabled, content)

@Composable
fun AppChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier = Modifier) =
    ClaudeChip(selected, onClick, label, modifier)

@Composable
fun AppSpinner(modifier: Modifier = Modifier) = CircularProgressIndicator(color = Accent, modifier = modifier)

@Composable
fun AppSlider(value: Float, onValueChange: (Float) -> Unit, valueRange: ClosedFloatingPointRange<Float>, enabled: Boolean = true, modifier: Modifier = Modifier) =
    Slider(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled, valueRange = valueRange,
        colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Line),
    )

@Composable
fun AppTextField(
    value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") label: String? = null, leading: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default, keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) = ClaudeField(value, onValueChange, placeholder, modifier, leading, keyboardOptions, keyboardActions, trailing)

@Composable
fun AppSnackbar(data: SnackbarData) = ClaudeSnackbar(data)

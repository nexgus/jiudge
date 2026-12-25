package io.github.nexgus.jiudge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** M3 停用的項目的不透明度. */
private const val DISABLED_ALPHA = 0.38f

/**
 * "更多" 鍵與其選單.
 *
 * @param items 選單的各項. 點選時以引數的函數執行操作, 選單隨之關閉.
 */
@Composable
fun MoreMenu(items: @Composable (onChoose: (action: () -> Unit) -> Unit) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) {
            JiudgeIcon(
                JiudgeIcons.MORE_VERT,
                contentDescription = Messages.Accessibility.MORE,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            items { action ->
                isOpen = false
                action()
            }
        }
    }
}

@Composable
fun MenuItem(
    text: String,
    icon: JiudgeIcons,
    enabled: Boolean = true,
    isFilled: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    DropdownMenuItem(
        text = { Text(text, style = Jiudge.textStyles.body, color = textColor.copy(alpha = alpha)) },
        onClick = onClick,
        leadingIcon = { JiudgeIcon(icon, contentDescription = null, filled = isFilled, tint = iconColor.copy(alpha = alpha)) },
        enabled = enabled,
    )
}

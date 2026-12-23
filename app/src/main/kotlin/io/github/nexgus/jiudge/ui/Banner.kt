package io.github.nexgus.jiudge.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** banner 的三個等級 (UX 表 4-3). */
enum class BannerLevel(
    val icon: JiudgeIcons,
) {
    ERROR(JiudgeIcons.ERROR),
    WARNING(JiudgeIcons.WARNING),
    INFO(JiudgeIcons.INFO),
}

/** banner 內的文字按鍵. */
class BannerAction(
    val label: String,
    val onClick: () -> Unit,
)

/**
 * 地圖上方的 banner (UX §4.7).
 *
 * @param onClick 非 null 時整條可點選, 末端顯示向右的箭頭.
 * @param progress 0 至 1 的進度; 有值時不顯示前置圖示, 文字下方附線性進度指示器.
 * @param icon 前置圖示, 預設依等級.
 */
@Composable
fun Banner(
    level: BannerLevel,
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    action: BannerAction? = null,
    progress: Float? = null,
    icon: JiudgeIcons = level.icon,
) {
    val colors = level.colors()
    val clickModifier =
        if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    // 尾端有按鍵或箭頭時, 其本身已有留白.
    val trailing = onClick != null || action != null
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.container,
        contentColor = colors.content,
        shadowElevation = 3.dp,
    ) {
        // 漣漪回饋由外層的形狀裁切.
        Column(clickModifier.padding(start = 16.dp, end = if (trailing) 8.dp else 16.dp)) {
            Row(
                modifier = Modifier.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (progress == null) {
                    JiudgeIcon(icon, contentDescription = null)
                }
                Text(
                    text = text,
                    style = Jiudge.textStyles.secondary,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                )
                if (action != null) {
                    TextButton(
                        onClick = action.onClick,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.content),
                    ) {
                        Text(action.label, style = Jiudge.textStyles.button)
                    }
                }
                if (onClick != null) {
                    JiudgeIcon(JiudgeIcons.CHEVRON_RIGHT, contentDescription = null)
                }
            }
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(end = if (trailing) 8.dp else 0.dp, bottom = 12.dp),
                )
            }
        }
    }
}

private class BannerColors(
    val container: Color,
    val content: Color,
)

@Composable
@ReadOnlyComposable
private fun BannerLevel.colors(): BannerColors {
    val scheme = MaterialTheme.colorScheme
    val extended = Jiudge.extendedColors
    return when (this) {
        BannerLevel.ERROR -> BannerColors(scheme.errorContainer, scheme.onErrorContainer)
        BannerLevel.WARNING -> BannerColors(extended.warningContainer, extended.onWarningContainer)
        BannerLevel.INFO -> BannerColors(scheme.surfaceContainer, scheme.onSurface)
    }
}

@LightDarkPreview
@Composable
private fun BannerPreview() {
    JiudgeTheme {
        Surface {
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Banner(BannerLevel.ERROR, "手機的定位功能已關閉，目前無法記錄位置。點此開啟。", onClick = {})
                Banner(BannerLevel.WARNING, Messages.Permission.NOT_ALLOWED_BANNER, onClick = {})
                Banner(BannerLevel.INFO, "正在製作影片…40%", action = BannerAction("取消") {}, progress = 0.4f)
                Banner(BannerLevel.INFO, "新版地圖已下載完成，點此套用。", onClick = {})
            }
        }
    }
}

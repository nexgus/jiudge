package io.github.nexgus.jiudge.mockup.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Sym

/** M3 停用樣式: 文字與圖示 38% 不透明, 容器 12% 不透明 (UX 表 2-2). */
const val DISABLED_CONTENT_ALPHA = 0.38f
const val DISABLED_CONTAINER_ALPHA = 0.12f

/**
 * 地圖上的小型浮動操作按鍵 (UX §4.3, 表 4-1): 外觀 40 dp, 點選範圍 48 dp.
 * 開啟為主要容器色加實心圖示, 關閉為高表面容器色加空心圖示.
 *
 * @param on 開啟樣式 (行進方向朝上, 照片, 里程或坡度開啟, 符號說明模式中).
 * @param filledWhenOn 開啟時使用實心圖示; 照片的實心圖示為反白, 不易辨認, 因此開啟時仍為空心.
 * @param contentDescription 無障礙名稱 (UX 表 8-1).
 * @param stateDescription 另行朗讀的狀態, 例如 "開啟".
 * @param iconRotation 圖示的旋轉角度 (度); 方向鍵以此指向北方.
 */
@Composable
fun MapFab(
    icon: Sym,
    contentDescription: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
    iconRotation: Float = 0f,
    filledWhenOn: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val container = if (on) cs.primaryContainer else cs.surfaceContainerHigh
    val content = if (on) cs.onPrimaryContainer else cs.onSurfaceVariant
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier
                .semantics {
                    this.contentDescription = contentDescription
                    if (stateDescription != null) this.stateDescription = stateDescription
                    role = Role.Button
                },
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) container else cs.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA),
        contentColor = content,
        shadowElevation = if (enabled) 6.dp else 0.dp,
    ) {
        // 外觀 40 dp; Surface 的最小點選範圍使版面與點選範圍為 48 dp.
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            JIcon(
                icon,
                contentDescription = null,
                modifier = Modifier.rotate(iconRotation),
                filled = on && filledWhenOn,
                tint = if (enabled) content else cs.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
            )
        }
    }
}

/**
 * 地圖畫面下方的按鍵列容器 (UX 表 4-1): 表面容器色, 延伸到系統導覽列之下.
 * 內容以 [BarButton] 與 RecordingStatusBar 排列, 各以 Modifier.weight 分配寬度.
 */
@Composable
fun ButtonBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier =
                Modifier
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .heightIn(min = 80.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

/**
 * 按鍵列的單鍵 (UX 表 4-1): 外觀依導覽列的項目, 圖示在上, 文字在下, 沒有選定狀態.
 *
 * @param iconTint 圖示的顏色; 預設為表面上的文字色. "錄製" 傳 Jiudge.ext.record (UX §4.3).
 * @param filledIcon 實心圖示 ("錄製" 的圓點為實心).
 */
@Composable
fun BarButton(
    icon: Sym,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconTint: Color = Color.Unspecified,
    filledIcon: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val textColor = cs.onSurface
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 64.dp),
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        contentColor = textColor,
    ) {
        Column(
            modifier = Modifier.alpha(if (enabled) 1f else DISABLED_CONTENT_ALPHA).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            JIcon(icon, contentDescription = null, filled = filledIcon, tint = if (iconTint == Color.Unspecified) textColor else iconTint)
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                textAlign = TextAlign.Center,
                // 手機的字級放大時, 四個字的名稱分為兩行而不截斷 (UX §4.11).
                maxLines = 2,
            )
        }
    }
}

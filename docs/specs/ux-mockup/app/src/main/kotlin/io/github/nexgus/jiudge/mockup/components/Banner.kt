package io.github.nexgus.jiudge.mockup.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.state.BannerKind
import io.github.nexgus.jiudge.mockup.state.BannerLevel
import io.github.nexgus.jiudge.mockup.state.BannerSpec
import io.github.nexgus.jiudge.mockup.state.LocalMock
import io.github.nexgus.jiudge.mockup.state.globalBanners
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym

/**
 * 地圖上方的 banner (UX §4.7, 表 4-3).
 *
 * @param level 等級, 決定底色, 文字色與前置圖示.
 * @param onClick 非 null 時整條可點選, 末端顯示 chevron_right.
 * @param actionLabel 文字按鍵 (例如 "取消"), 與 [onAction] 一併提供.
 * @param progress 0 至 1 的進度; 有值時不顯示前置圖示, 文字下方附線性進度指示器.
 * @param icon 前置圖示; 預設依等級 (error, warning, info). 符號說明模式的提示傳 [Sym.HELP].
 */
@Composable
fun JBanner(
    level: BannerLevel,
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    progress: Float? = null,
    icon: Sym? = null,
) {
    val (container, content) =
        when (level) {
            BannerLevel.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            BannerLevel.WARNING -> Jiudge.ext.warningContainer to Jiudge.ext.onWarningContainer
            BannerLevel.INFO -> MaterialTheme.colorScheme.surfaceContainer to MaterialTheme.colorScheme.onSurface
        }
    val leading =
        icon ?: when (level) {
            BannerLevel.ERROR -> Sym.ERROR
            BannerLevel.WARNING -> Sym.WARNING
            BannerLevel.INFO -> Sym.INFO
        }
    val body: @Composable () -> Unit = {
        BannerContent(text, content, leading.takeIf { progress == null }, actionLabel, onAction, progress, onClick != null)
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = container,
            contentColor = content,
            shadowElevation = 3.dp,
            content = body,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = container,
            contentColor = content,
            shadowElevation = 3.dp,
            content = body,
        )
    }
}

/** 依 [BannerSpec] 繪製; 可點選者以 [onClick] 處理, 有按鍵者以 [onAction] 處理. */
@Composable
fun JBanner(
    spec: BannerSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onAction: () -> Unit = {},
) {
    JBanner(
        level = spec.level,
        text = spec.text.text,
        modifier = modifier,
        onClick = if (spec.clickable) onClick else null,
        actionLabel = spec.text.action,
        onAction = onAction,
        progress = spec.progress,
        icon = if (spec.kind == BannerKind.IDENTIFY_HINT) Sym.HELP else null,
    )
}

/**
 * 地圖上方的全部 banner: 依全域狀態產生 (MockState.globalBanners), 加上地圖畫面自己的 [extra]
 * (例如符號說明模式的提示 IdentifyHintBanner), 依等級由上而下排列 (錯誤, 警示, 資訊).
 * 點選與按鍵交由 MockController.onBannerClick 與 onBannerAction 處理.
 */
@Composable
fun GlobalBannerColumn(
    modifier: Modifier = Modifier,
    extra: List<BannerSpec> = emptyList(),
) {
    val mock = LocalMock.current
    val list = (mock.state.globalBanners() + extra).sortedBy { it.level.ordinal }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { b ->
            JBanner(b, onClick = { mock.onBannerClick(b.kind) }, onAction = { mock.onBannerAction(b.kind) })
        }
    }
}

@Composable
private fun BannerContent(
    text: String,
    content: Color,
    leading: Sym?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    progress: Float?,
    clickable: Boolean,
) {
    Column(Modifier.padding(start = 16.dp, end = if (clickable || actionLabel != null) 8.dp else 16.dp)) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
        ) {
            if (leading != null) {
                JIcon(leading, contentDescription = null, tint = content)
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = text,
                style = Jiudge.type.secondary,
                color = content,
                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            )
            if (actionLabel != null) {
                TextButton(onClick = { onAction?.invoke() }) {
                    Text(actionLabel, style = Jiudge.type.button, color = content)
                }
            }
            if (clickable) {
                JIcon(Sym.CHEVRON_RIGHT, contentDescription = null, tint = content)
            }
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 12.dp),
            )
        }
    }
}

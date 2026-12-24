package io.github.nexgus.jiudge.feature.map

import android.animation.ValueAnimator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.ui.IconSize
import io.github.nexgus.jiudge.ui.Jiudge
import io.github.nexgus.jiudge.ui.JiudgeIcon
import io.github.nexgus.jiudge.ui.JiudgeIcons
import io.github.nexgus.jiudge.ui.Messages
import io.github.nexgus.jiudge.ui.distanceText
import io.github.nexgus.jiudge.ui.durationText
import io.github.nexgus.jiudge.ui.metersText
import kotlinx.coroutines.delay

/** 錄製狀態列的寬度不足此值時, 數字由標題中降為標題小 (UX §4.11). */
private val COMPACT_WIDTH = 240.dp

/** 錄製中的圓點由最亮變為最暗的時間 (UX 表 4-2). */
private const val PULSE_MS = 1_000
private const val PULSE_ALPHA = 0.4f

private const val SECOND_MS = 1_000L

/** 狀態的文字 (PIS 表 6-3). */
internal val RecordingView.statusText: String
    get() =
        when {
            isPaused -> Messages.Recording.PAUSED
            isLocating -> accuracyM?.let(Messages.Recording::locating) ?: Messages.Recording.LOCATING
            else -> Messages.Recording.RECORDING
        }

/** 經過時間, 錄製中每秒更新. 只在顯示它的元件中呼叫, 使其他部分不隨之重組. */
@Composable
private fun elapsedMs(info: RecInfo): Long {
    val now by produceState(System.currentTimeMillis(), info.runningSince) {
        val since = info.runningSince ?: return@produceState
        while (true) {
            value = System.currentTimeMillis()
            // 與目前區段的整秒對齊, 使每次更新恰好增加一秒.
            delay(SECOND_MS - (value - since).coerceAtLeast(0) % SECOND_MS)
        }
    }
    return info.elapsedMs(now)
}

/** 錄製的狀態圖示 (UX 表 4-2). */
@Composable
private fun RecordingIcon(
    view: RecordingView,
    modifier: Modifier = Modifier,
    size: IconSize = IconSize.SMALL,
) {
    val record = Jiudge.extendedColors.record
    when {
        view.hasAlert -> JiudgeIcon(JiudgeIcons.ERROR, null, modifier, size = size, tint = MaterialTheme.colorScheme.error)
        view.isPaused -> JiudgeIcon(JiudgeIcons.PAUSE, null, modifier, size = size, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        view.isLocating -> JiudgeIcon(JiudgeIcons.FIBER_MANUAL_RECORD, null, modifier, size = size, tint = record)
        else -> {
            // 手機設定要求移除動畫時維持不透明.
            val pulse = if (remember { ValueAnimator.areAnimatorsEnabled() }) pulse() else ({ 1f })
            JiudgeIcon(
                JiudgeIcons.FIBER_MANUAL_RECORD,
                contentDescription = null,
                modifier = modifier.graphicsLayer { alpha = pulse() },
                filled = true,
                size = size,
                tint = record,
            )
        }
    }
}

@Composable
private fun pulse(): () -> Float {
    val alpha =
        rememberInfiniteTransition(label = "recording").animateFloat(
            initialValue = 1f,
            targetValue = PULSE_ALPHA,
            animationSpec = infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing), RepeatMode.Reverse),
            label = "recording",
        )
    return { alpha.value }
}

/** 導引的資訊. */
private class GuidanceItem(
    val icon: JiudgeIcons,
    val text: String,
    val color: Color,
)

/** 剩餘距離或已抵達. 沒有導引時為 null. */
@Composable
private fun guidanceItem(view: RecordingView): GuidanceItem? {
    val guidance = view.guidance ?: return null
    val scheme = MaterialTheme.colorScheme
    if (guidance.hasArrived) return GuidanceItem(JiudgeIcons.SPORTS_SCORE, Messages.Recording.ARRIVED, scheme.primary)
    val color = if (view.isPaused) scheme.onSurfaceVariant else scheme.primary
    return GuidanceItem(JiudgeIcons.ROUTE, Messages.Recording.remaining(distanceText(guidance.remainingM)), color)
}

/**
 * 錄製狀態列 (UX §4.4), 位於按鍵列的左側. 點選即開啟或收起錄製面板.
 *
 * 各項依可用的寬度換行, 不省略任何一項.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordingStatusBar(
    recording: () -> RecordingView?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = recording() ?: return
    val scheme = MaterialTheme.colorScheme
    val color = if (view.isPaused) scheme.onSurfaceVariant else scheme.onSurface
    val elapsed = durationText(elapsedMs(view.info))
    val distance = distanceText(view.info.distanceM)
    val ascent = "${Messages.Recording.ASCENT} ${metersText(view.info.ascentM)}"
    val guidance = guidanceItem(view)
    val spoken = listOfNotNull(view.statusText, elapsed, distance, ascent, guidance?.text).joinToString(", ")
    Surface(
        onClick = onClick,
        modifier =
            modifier.semantics {
                contentDescription = Messages.Accessibility.RECORDING_STATUS
                stateDescription = spoken
            },
        shape = MaterialTheme.shapes.medium,
        color = scheme.surfaceContainerHighest,
        contentColor = color,
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
            val style = if (maxWidth < COMPACT_WIDTH) Jiudge.textStyles.numberCompact else Jiudge.textStyles.number
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val cell = Modifier.heightIn(min = 24.dp).widthIn(max = this@BoxWithConstraints.maxWidth)
                Row(cell, verticalAlignment = Alignment.CenterVertically) {
                    RecordingIcon(view)
                    Spacer(Modifier.width(4.dp))
                    Text(view.statusText, style = Jiudge.textStyles.label)
                }
                for (text in listOf(elapsed, distance, ascent)) {
                    Box(cell, contentAlignment = Alignment.CenterStart) { Text(text, style = style) }
                }
                guidance?.let { GuidanceText(it, style, cell, iconSize = 18) }
            }
        }
    }
}

@Composable
private fun GuidanceText(
    item: GuidanceItem,
    style: TextStyle,
    modifier: Modifier,
    iconSize: Int,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        JiudgeIcon(item.icon, contentDescription = null, modifier = Modifier.size(iconSize.dp), size = IconSize.SMALL, tint = item.color)
        Spacer(Modifier.width(4.dp))
        Text(item.text, style = style, color = item.color)
    }
}

/** 按鍵隱藏時與地圖狀態以外的小型標示 (UX §4.4). 不能點選. */
@Composable
internal fun RecordingBadge(
    recording: () -> RecordingView?,
    modifier: Modifier = Modifier,
) {
    val view = recording() ?: return
    Surface(
        modifier.semantics {
            contentDescription = if (view.isPaused) Messages.Recording.PAUSED else Messages.Recording.RECORDING
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 3.dp,
    ) {
        RecordingIcon(view, Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

/** 錄製面板 (PES 表 11-4). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.RecordingPanelContent(recording: () -> RecordingView?) {
    val view = recording() ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        RecordingIcon(view, size = IconSize.STANDARD)
        Spacer(Modifier.width(8.dp))
        CardTitle(view.statusText)
    }
    FlowRow(
        Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Metric(Messages.MapRoutes.DISTANCE, AnnotatedString(distanceText(view.info.distanceM)))
        Metric(Messages.Stats.CURSOR_ELAPSED, AnnotatedString(durationText(elapsedMs(view.info))))
        Metric(Messages.MapRoutes.ASCENT, AnnotatedString(metersText(view.info.ascentM)))
        if (view.photoCount > 0) Metric(Messages.Recording.PHOTOS, photoCountText(Messages.Recording.photoCount(view.photoCount)))
    }
    guidanceItem(view)?.let { GuidanceText(it, Jiudge.textStyles.number, Modifier.padding(top = 12.dp), iconSize = 20) }
}

@Composable
internal fun RecordingPanelButtons(
    recording: () -> RecordingView?,
    actions: MapActions,
) {
    val view = recording() ?: return
    if (view.isPaused) {
        CardButton(
            JiudgeIcons.FIBER_MANUAL_RECORD,
            Messages.Recording.RESUME,
            isRecord = true,
            isPrimary = true,
            onClick = actions::resumeRecording,
        )
    } else {
        CardButton(JiudgeIcons.PAUSE, Messages.Recording.PAUSE, onClick = actions::pauseRecording)
    }
    CardButton(JiudgeIcons.STOP, Messages.Recording.END, onClick = actions::endRecording)
    CardButton(JiudgeIcons.ROUTE, Messages.Recording.GUIDANCE, onClick = actions::openGuidance)
    CardButton(
        JiudgeIcons.ELEVATION,
        Messages.Recording.STATS,
        isEnabled = view.canOpenStats,
        onClick = actions::openRecordingStats,
    )
}

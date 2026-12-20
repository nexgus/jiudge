package io.github.nexgus.jiudge.mockup.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.nexgus.jiudge.mockup.state.GuidancePhase
import io.github.nexgus.jiudge.mockup.state.MockState
import io.github.nexgus.jiudge.mockup.state.RecordingPhase
import io.github.nexgus.jiudge.mockup.text.Format
import io.github.nexgus.jiudge.mockup.text.Labels
import io.github.nexgus.jiudge.mockup.text.Msg
import io.github.nexgus.jiudge.mockup.theme.JIcon
import io.github.nexgus.jiudge.mockup.theme.Jiudge
import io.github.nexgus.jiudge.mockup.theme.Sym
import kotlinx.coroutines.delay

/**
 * 錄製狀態列與小型標示所需的資訊 (PES §9.6, §11.9), 由 [MockState.recordingStatusInfo] 或
 * [rememberRecordingStatusInfo] 產生.
 *
 * @param fault 錄製中而定位功能關閉或定位訊號中斷 (UX 表 4-2 以錯誤圖示取代圓點).
 * @param remaining 導引中的剩餘距離文字; 未導引為 null.
 * @param offRoute 偏離路線的距離文字; 未偏離為 null.
 */
data class RecordingStatusInfo(
    val phase: RecordingPhase,
    val fault: Boolean,
    val accuracyM: Int?,
    val distance: String,
    val elapsed: String,
    val ascent: String,
    val guidance: GuidancePhase,
    val remaining: String?,
    val offRoute: String?,
) {
    /** 狀態文字 (PES 表 11-9 的錄製的狀態). */
    val statusText: String
        get() =
            when (phase) {
                RecordingPhase.LOCATING -> accuracyM?.let { Msg.Recording.statusLocating(it) } ?: Msg.Recording.STATUS_LOCATING
                RecordingPhase.PAUSED, RecordingPhase.UNSAVED -> Msg.Recording.STATUS_PAUSED
                else -> Msg.Recording.STATUS_RECORDING
            }

    val paused: Boolean get() = phase == RecordingPhase.PAUSED || phase == RecordingPhase.UNSAVED
}

/** 由全域狀態產生錄製狀態列的資訊. [extraSeconds] 為錄製中每秒增加的經過時間. */
fun MockState.recordingStatusInfo(extraSeconds: Long = 0): RecordingStatusInfo {
    val st = liveStats
    val guiding = guidance != GuidancePhase.NONE
    return RecordingStatusInfo(
        phase = recording,
        fault = recording.isRecording && (!locationService || signalLost),
        accuracyM = locatingAccuracyM,
        distance = Format.distance(st?.distanceM ?: 0.0),
        elapsed = Format.duration((st?.totalS ?: 0L) + extraSeconds),
        ascent = if (!demAvailable) Format.NONE else Format.meters(st?.ascentM ?: 0.0),
        guidance = guidance,
        remaining = if (guiding && guidance != GuidancePhase.ARRIVED) Format.distance(guidanceRemainingM.toDouble()) else null,
        offRoute = if (guidance == GuidancePhase.OFF_ROUTE) Format.distance(offRouteM.toDouble()) else null,
    )
}

/** 錄製中時經過時間每秒增加的錄製狀態資訊. */
@Composable
fun rememberRecordingStatusInfo(state: MockState): RecordingStatusInfo {
    var extra by remember { mutableLongStateOf(0L) }
    val ticking = state.recording == RecordingPhase.RECORDING
    LaunchedEffect(ticking) {
        while (ticking) {
            delay(1_000)
            extra++
        }
    }
    return state.recordingStatusInfo(if (state.recording == RecordingPhase.RECORDING) extra else 0L)
}

/** 系統要求移除動畫 (動畫時間比例為 0) 時為 true (UX §3.9). */
@Composable
fun animationsDisabled(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * 錄製的狀態圖示 (UX 表 4-2): 錄製中為錄製色的實心圓點, 以 2 秒為週期在 100% 與 40% 不透明之間變化
 * (系統要求移除動畫時不變化); 定位中為錄製色的空心圓點; 已暫停為暫停圖示; 異常為錯誤圖示.
 */
@Composable
fun RecordingStatusIcon(
    phase: RecordingPhase,
    fault: Boolean,
    modifier: Modifier = Modifier,
    small: Boolean = false,
) {
    when {
        fault -> JIcon(Sym.ERROR, null, modifier, small = small, tint = MaterialTheme.colorScheme.error)
        phase == RecordingPhase.PAUSED || phase == RecordingPhase.UNSAVED ->
            JIcon(Sym.PAUSE, null, modifier, small = small, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        phase == RecordingPhase.LOCATING ->
            JIcon(Sym.FIBER_MANUAL_RECORD, null, modifier, small = small, tint = Jiudge.ext.record)
        else -> {
            val still = animationsDisabled()
            val alpha =
                if (still) {
                    1f
                } else {
                    val t = rememberInfiniteTransition(label = "recording-dot")
                    t
                        .animateFloat(
                            initialValue = 1f,
                            targetValue = 0.4f,
                            animationSpec = infiniteRepeatable(tween(1_000, easing = LinearEasing), RepeatMode.Reverse),
                            label = "recording-dot-alpha",
                        ).value
                }
            JIcon(Sym.FIBER_MANUAL_RECORD, null, modifier.alpha(alpha), filled = true, small = small, tint = Jiudge.ext.record)
        }
    }
}

/**
 * 錄製狀態列 (UX §4.4), 放在按鍵列中原本 "錄製" 的位置.
 *
 * 版面: 各項依序為狀態圖示與狀態文字, 經過時間, 距離, 累計爬升, 導引的剩餘距離 (或已抵達) 與偏離的距離,
 * 以兩欄格狀排列並依可用寬度換行, 不省略任何一項. 寬度足夠時第一行為狀態與經過時間, 第二行為距離與累計爬升,
 * 第三行 (導引中) 為剩餘距離, 偏離時偏離的距離接在其後; 寬度不足時依序換行.
 * 寬度小於 240 dp 時數字由標題中降為標題小 (UX §4.11).
 * 建議在按鍵列中以 Modifier.weight(3.5f) 放置 (直式), 使導引中仍只有三行; 橫式以 weight(4f) 放置, 至多兩行.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordingStatusBar(
    info: RecordingStatusInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = MaterialTheme.colorScheme.onSurface
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val numberColor = if (info.paused) dim else text
    val a11y =
        listOfNotNull(
            info.statusText,
            info.distance,
            info.elapsed,
            "${Msg.Recording.ASCENT_PREFIX} ${info.ascent}",
            info.remaining?.let { Msg.Recording.remaining(it) },
            if (info.guidance == GuidancePhase.ARRIVED) Msg.Recording.ARRIVED else null,
            info.offRoute?.let { Msg.Recording.offRoute(it) },
        ).joinToString(", ")
    Surface(
        onClick = onClick,
        modifier =
            modifier.semantics {
                contentDescription = Labels.A11y.RECORDING_STATUS
                stateDescription = a11y
            },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = text,
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            val style: TextStyle = if (maxWidth < 240.dp) Jiudge.type.numberCompact else Jiudge.type.number
            val cell = Modifier.heightIn(min = 24.dp).widthIn(max = maxWidth)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(cell.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                    RecordingStatusIcon(info.phase, info.fault, small = true)
                    Spacer(Modifier.width(4.dp))
                    Text(info.statusText, style = Jiudge.type.label, color = if (info.paused) dim else text, maxLines = 2)
                }
                Text(info.elapsed, style = style, color = numberColor, maxLines = 1, modifier = cell.align(Alignment.CenterVertically))
                Text(info.distance, style = style, color = numberColor, maxLines = 1, modifier = cell.align(Alignment.CenterVertically))
                Text(
                    "${Msg.Recording.ASCENT_PREFIX} ${info.ascent}",
                    style = style,
                    color = numberColor,
                    maxLines = 1,
                    modifier = cell.align(Alignment.CenterVertically),
                )
                if (info.remaining != null) {
                    IconText(Sym.ROUTE, Msg.Recording.remaining(info.remaining), style, if (info.paused) dim else MaterialTheme.colorScheme.primary, cell.align(Alignment.CenterVertically))
                }
                if (info.guidance == GuidancePhase.ARRIVED) {
                    IconText(Sym.SPORTS_SCORE, Msg.Recording.ARRIVED, style, MaterialTheme.colorScheme.primary, cell.align(Alignment.CenterVertically))
                }
                if (info.offRoute != null) {
                    IconText(Sym.WARNING, Msg.Recording.offRoute(info.offRoute), style, Jiudge.ext.warning, cell.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

@Composable
private fun IconText(
    sym: Sym,
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        JIcon(sym, null, Modifier.size(18.dp), small = true, tint = color)
        Spacer(Modifier.width(2.dp))
        Text(text, style = style, color = color, maxLines = 1)
    }
}

/**
 * 小型標示 (UX §4.4): 全圓角的小膠囊, 只有狀態圖示, 不能點選.
 * 用於按鍵隱藏時, 以及地圖狀態以外的狀態中 (PES §9.5, §11.4).
 */
@Composable
fun RecordingBadge(
    info: RecordingStatusInfo,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier =
            modifier.semantics {
                contentDescription = if (info.paused) Labels.A11y.BADGE_PAUSED else Labels.A11y.BADGE_RECORDING
            },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 3.dp,
    ) {
        RecordingStatusIcon(info.phase, info.fault, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), small = true)
    }
}

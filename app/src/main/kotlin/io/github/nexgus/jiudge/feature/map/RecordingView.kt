package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.PhotoMark
import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.service.recording.GuidanceState
import io.github.nexgus.jiudge.service.recording.RecAlert
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToInt

/** 錄製軌跡至少須有的點數, 少於此數時不能儲存, 統計或原路返回. */
internal const val MIN_TRACK_POINTS = 2

/** 導引中顯示的內容. */
internal data class GuidanceView(
    val remainingM: Double,
    val hasArrived: Boolean,
)

/**
 * 錄製狀態列, 小型標示與錄製面板顯示的內容 (PES §9.5, §9.6).
 *
 * @property isLocating 目前的錄製區段尚未寫入第一點.
 * @property accuracyM 定位中的精度. 尚未收到定位, 或 [hasAlert] 使最後的精度過時時為 null.
 * @property hasAlert 定位功能關閉或定位訊號中斷.
 */
internal data class RecordingView(
    val isPaused: Boolean = false,
    val isLocating: Boolean = false,
    val accuracyM: Int? = null,
    val hasAlert: Boolean = false,
    val info: RecInfo = RecInfo(),
    val pointCount: Int = 0,
    val photoCount: Int = 0,
    val guidance: GuidanceView? = null,
) {
    /** "本次統計" 可以使用 (PES §8). */
    val canOpenStats: Boolean get() = pointCount >= MIN_TRACK_POINTS
}

/** 本次錄製可以儲存與原路返回起點 (PES §9.3, §9.8). 接續錄製時 [parts] 包括原檔的點. */
internal fun hasEnoughPoints(parts: List<List<TrackPoint>>): Boolean = parts.sumOf { it.size } >= MIN_TRACK_POINTS

/** 未錄製時為 null. */
internal fun recordingView(
    state: RecState,
    accuracyM: Float?,
    alerts: Set<RecAlert>,
    info: RecInfo,
    parts: List<List<TrackPoint>>,
    photos: List<PhotoMark>,
    guidance: GuidanceState?,
): RecordingView? {
    if (state == RecState.IDLE) return null
    val isRecording = state == RecState.RECORDING
    val isLocating = isRecording && info.runningSince == null
    val hasAlert = isRecording && alerts.any { it is RecAlert.LocationOff || it is RecAlert.NoFix }
    return RecordingView(
        isPaused = !isRecording,
        isLocating = isLocating,
        accuracyM = accuracyM?.roundToInt().takeIf { isLocating && !hasAlert },
        hasAlert = hasAlert,
        info = info,
        pointCount = parts.sumOf { it.size },
        photoCount = photos.size,
        guidance = guidance?.let { GuidanceView(it.remainingM, it.arrived) },
    )
}

/** 目前的內容. 供 [recordingViews] 的第一個值到達之前使用. */
internal fun currentRecordingView(): RecordingView? =
    with(RecordingStatus) {
        recordingView(state.value, accuracyM.value, alerts.value, info.value, parts.value, photos.value, guidance.value)
    }

internal fun recordingViews(): Flow<RecordingView?> =
    combine(
        combine(RecordingStatus.state, RecordingStatus.accuracyM, RecordingStatus.alerts, ::Triple),
        combine(RecordingStatus.info, RecordingStatus.parts, ::Pair),
        RecordingStatus.photos,
        RecordingStatus.guidance,
    ) { (state, accuracyM, alerts), (info, parts), photos, guidance ->
        recordingView(state, accuracyM, alerts, info, parts, photos, guidance)
    }

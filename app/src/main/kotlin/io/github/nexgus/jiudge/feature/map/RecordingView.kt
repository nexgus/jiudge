package io.github.nexgus.jiudge.feature.map

import io.github.nexgus.jiudge.core.paths.TrackPoint
import io.github.nexgus.jiudge.core.photos.PhotoMark
import io.github.nexgus.jiudge.service.recording.RecAlert
import io.github.nexgus.jiudge.service.recording.RecInfo
import io.github.nexgus.jiudge.service.recording.RecState
import io.github.nexgus.jiudge.service.recording.RecordingStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToInt

/** 錄製軌跡至少須有的點數, 少於此數時不能儲存或統計. */
internal const val MIN_TRACK_POINTS = 2

/**
 * 錄製狀態列, 小型標示與錄製面板顯示的內容 (PES §9.5, §9.6).
 *
 * @property isLocating 仍在等待精度足夠的定位.
 * @property accuracyM 定位中的精度. 尚未收到定位, 或 [hasAlert] 使最後的精度過時時為 null.
 * @property hasAlert 定位功能關閉或定位訊號中斷.
 * @property photoCount 在相簿中找到的照片數.
 */
internal data class RecordingView(
    val isPaused: Boolean = false,
    val isLocating: Boolean = false,
    val accuracyM: Int? = null,
    val hasAlert: Boolean = false,
    val info: RecInfo = RecInfo(),
    val pointCount: Int = 0,
    val photoCount: Int = 0,
) {
    /** "本次統計" 可以使用 (PES §8). */
    val canOpenStats: Boolean get() = pointCount >= MIN_TRACK_POINTS
}

/** 本次錄製可以儲存 (PES §9.3). 接續錄製時 [parts] 包括原檔的點. */
internal fun hasEnoughPoints(parts: List<List<TrackPoint>>): Boolean = parts.sumOf { it.size } >= MIN_TRACK_POINTS

/** 未錄製時為 null. */
internal fun recordingView(
    state: RecState,
    isLocating: Boolean,
    accuracyM: Float?,
    alerts: Set<RecAlert>,
    info: RecInfo,
    parts: List<List<TrackPoint>>,
    photos: List<PhotoMark>,
): RecordingView? {
    if (state == RecState.IDLE) return null
    val isRecording = state == RecState.RECORDING
    val hasAlert = isRecording && alerts.any { it is RecAlert.LocationOff || it is RecAlert.NoFix }
    return RecordingView(
        isPaused = !isRecording,
        isLocating = isRecording && isLocating,
        accuracyM = accuracyM?.roundToInt().takeIf { isRecording && isLocating && !hasAlert },
        hasAlert = hasAlert,
        info = info,
        pointCount = parts.sumOf { it.size },
        photoCount = photos.size,
    )
}

/** 目前的內容. 供 [recordingViews] 的第一個值到達之前使用. */
internal fun currentRecordingView(photos: List<PhotoMark>): RecordingView? =
    with(RecordingStatus) {
        recordingView(state.value, isLocating.value, accuracyM.value, alerts.value, info.value, parts.value, photos)
    }

/** @param photos 本次錄製的照片中, 在相簿找得到者. */
internal fun recordingViews(photos: Flow<List<PhotoMark>>): Flow<RecordingView?> =
    combine(
        combine(RecordingStatus.state, RecordingStatus.alerts, ::Pair),
        combine(RecordingStatus.isLocating, RecordingStatus.accuracyM, ::Pair),
        combine(RecordingStatus.info, RecordingStatus.parts, ::Pair),
        photos,
    ) { (state, alerts), (isLocating, accuracyM), (info, parts), found ->
        recordingView(state, isLocating, accuracyM, alerts, info, parts, found)
    }

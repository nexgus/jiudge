package io.github.nexgus.jiudge.service.video

import io.github.nexgus.jiudge.core.storage.ErrorCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 影片製作的狀態. */
sealed interface VideoState {
    data object Idle : VideoState

    /** [file] 為製作中的錄製軌跡的路線指稱. [percent] 涵蓋製作的全部步驟. */
    data class Running(
        val file: String,
        val percent: Int,
    ) : VideoState

    /** [file] 為匯出的檔名. */
    data class Done(
        val file: String,
    ) : VideoState

    data class Failed(
        val error: ErrorCode,
    ) : VideoState
}

/** 行程內共享的影片製作狀態 (PIS §4.1.3). 只由 [VideoService] 寫入. */
object VideoStatus {
    private val stateFlow = MutableStateFlow<VideoState>(VideoState.Idle)
    val state: StateFlow<VideoState> = stateFlow.asStateFlow()

    internal fun set(state: VideoState) {
        stateFlow.value = state
    }
}

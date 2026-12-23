package io.github.nexgus.jiudge.service.download

import io.github.nexgus.jiudge.core.storage.ErrorCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 一個項目目前的階段. */
enum class Phase { DOWNLOADING, INSTALLING }

/** 首次下載, 補下載或地圖更新的狀態. */
sealed interface JobState {
    data object Idle : JobState

    /** [percent] 為 [item] 在 [phase] 中的百分比. [index] 自 1 起算. */
    data class Running(
        val item: String,
        val phase: Phase,
        val percent: Int,
        val index: Int,
        val total: Int,
    ) : JobState

    /** 只用於 [DownloadStatus.install]. */
    data object Done : JobState

    /** 只用於 [DownloadStatus.update]. 是否有待套用的地圖資料以 `MapDataManifest.pending` 為準. */
    data object ReadyToApply : JobState

    /** [httpCode] 只在 [error] 為 `HTTP_ERROR` 時有值. */
    data class Failed(
        val item: String?,
        val error: ErrorCode,
        val httpCode: Int?,
    ) : JobState
}

/** 向網站查詢的狀態. */
sealed interface CheckState {
    data object Idle : CheckState

    data object Checking : CheckState

    data class Checked(
        val items: List<ItemCheck>,
    ) : CheckState

    data class Failed(
        val error: ErrorCode,
    ) : CheckState
}

/** 地圖更新的項目狀態 (PES 表 3-4). */
enum class ItemStatus { UP_TO_DATE, NEWER, UNKNOWN, CHECK_FAILED }

/**
 * 一個項目的查詢結果. [remoteDate] 為網站上各檔案的 `Last-Modified` 中最新者.
 *
 * [downloadBytes] 為尚待下載的位元組數, 已扣除可以續傳與重用的部分. 查詢失敗時兩個大小皆為 0.
 */
data class ItemCheck(
    val item: String,
    val status: ItemStatus,
    val remoteDate: Long?,
    val downloadBytes: Long,
    val unpackedBytes: Long,
)

/** 下載服務的共享狀態 (PIS §4.1.1). 行程重新執行後皆為 Idle. */
object DownloadStatus {
    private val installFlow = MutableStateFlow<JobState>(JobState.Idle)
    private val updateFlow = MutableStateFlow<JobState>(JobState.Idle)
    private val checkFlow = MutableStateFlow<CheckState>(CheckState.Idle)

    /** 首次下載與補下載. */
    val install: StateFlow<JobState> = installFlow.asStateFlow()

    /** 地圖更新的下載. */
    val update: StateFlow<JobState> = updateFlow.asStateFlow()

    /** 下載量的查詢與地圖更新的檢查. */
    val check: StateFlow<CheckState> = checkFlow.asStateFlow()

    /** 畫面已處理 [install] 的結果 [handled]. 狀態已改變時沒有作用. */
    fun consumeInstall(handled: JobState) = consume(installFlow, handled)

    /** 畫面已處理 [update] 的結果 [handled]. 狀態已改變時沒有作用. */
    fun consumeUpdate(handled: JobState) = consume(updateFlow, handled)

    /** 畫面不再使用 [check] 的結果, 使下次開啟時不短暫顯示舊的結果. 查詢中時沒有作用. */
    fun consumeCheck() {
        checkFlow.update { if (it == CheckState.Checking) it else CheckState.Idle }
    }

    internal fun setInstall(state: JobState) {
        installFlow.value = state
    }

    internal fun setUpdate(state: JobState) {
        updateFlow.value = state
    }

    internal fun setCheck(state: CheckState) {
        checkFlow.value = state
    }

    private fun consume(
        flow: MutableStateFlow<JobState>,
        handled: JobState,
    ) {
        if (handled !is JobState.Running) flow.compareAndSet(handled, JobState.Idle)
    }
}

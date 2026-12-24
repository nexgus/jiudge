package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.service.recording.RecState

/**
 * 清單各列的操作可以使用的條件 (PES §6.3).
 *
 * @property source 接續錄製中的原檔.
 */
internal data class RowConditions(
    val isExporting: Boolean = false,
    val recording: RecState = RecState.IDLE,
    val source: String? = null,
) {
    val canExport: Boolean get() = !isExporting

    /** 是接續錄製中的原檔. */
    fun isRecording(path: PathSummary): Boolean = path.file == source

    /** 顯示 "接續錄製". 錄製期間不顯示 (PES §9.2). */
    fun canContinue(path: PathSummary): Boolean = path.kind == PathKind.TRACK && recording == RecState.IDLE

    /** 可以改名與刪除. */
    fun canChange(path: PathSummary): Boolean = !isRecording(path)
}

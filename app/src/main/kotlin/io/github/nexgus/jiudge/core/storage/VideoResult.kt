package io.github.nexgus.jiudge.core.storage

/** 尚未告知使用者的影片製作結果 (PIS §2.11). */
sealed interface VideoResult {
    /** 製作完成. [file] 為匯出的檔名. */
    data class Done(
        val file: String,
    ) : VideoResult

    data class Failed(
        val error: ErrorCode,
    ) : VideoResult
}

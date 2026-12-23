package io.github.nexgus.jiudge.core.storage

import java.io.IOException

/** 以 [code] 表示原因的失敗. 繼承 [IOException], 使讀寫檔案的呼叫者以同一種例外處理. */
class JiudgeException(
    val code: ErrorCode,
    cause: Throwable? = null,
) : IOException(code.name, cause)

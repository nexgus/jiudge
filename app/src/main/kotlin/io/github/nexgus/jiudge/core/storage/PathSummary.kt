package io.github.nexgus.jiudge.core.storage

/**
 * 檔案管理畫面上一個路線檔案的摘要 (PIS §2.9).
 *
 * @property file 指稱檔案的路徑, 形式見 PathStore.
 * @property activityAt 活動日期. 錄製軌跡為第一點的時刻, 規劃路線為 [createdAt].
 */
data class PathSummary(
    val file: String,
    val name: String,
    val kind: PathKind,
    val origin: String,
    val createdAt: Long,
    val activityAt: Long,
    val distanceM: Double,
)

/** 摘要快取的一筆. [size] 與 [mtime] 為判定失效的依據. 無法讀取的檔案 [path] 為 null. */
data class Summary(
    val size: Long,
    val mtime: Long,
    val path: PathSummary?,
)

package io.github.nexgus.jiudge.feature.files

import io.github.nexgus.jiudge.core.paths.Listing
import io.github.nexgus.jiudge.core.storage.ManagerSort
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.PathSummary
import io.github.nexgus.jiudge.ui.Messages
import java.time.Instant
import java.time.ZoneId

/**
 * 檔案管理畫面的內容 (PES §11.5).
 *
 * @property query 搜尋欄的內容.
 * @property counts 各種類的全部數量, 不受搜尋影響.
 * @property rows 目前的分頁中符合搜尋的項目, 依目前的排序.
 * @property note 沒有任何項目時, 清單的位置顯示的說明.
 * @property isLoading 第一次掃描尚未完成.
 * @property isFailed 無法讀取路線子資料夾, 原因為 [note].
 */
data class FileList(
    val kind: PathKind = PathKind.TRACK,
    val sort: ManagerSort = ManagerSort.ADDED,
    val query: String = "",
    val counts: Map<PathKind, Int> = emptyMap(),
    val unreadable: Int = 0,
    val rows: List<PathSummary> = emptyList(),
    val note: String? = null,
    val isLoading: Boolean = false,
    val isFailed: Boolean = false,
)

/** [listing] 為 null 時尚未完成第一次掃描. [failure] 為無法讀取路線子資料夾的原因. */
internal fun fileListOf(
    listing: Listing?,
    failure: String?,
    kind: PathKind,
    sort: ManagerSort,
    query: String,
): FileList {
    val all = listing?.paths.orEmpty()
    val ofKind = all.filter { it.kind == kind }
    val wanted = query.trim()
    val rows =
        ofKind
            .filter { it.name.contains(wanted, ignoreCase = true) }
            // 時刻相同時以名稱決定, 使順序不隨掃描的順序改變.
            .sortedWith(compareByDescending<PathSummary> { it.dateOf(sort) }.thenBy { it.name })
    return FileList(
        kind = kind,
        sort = sort,
        query = query,
        counts = all.groupingBy { it.kind }.eachCount(),
        unreadable = listing?.unreadable ?: 0,
        rows = rows,
        note =
            when {
                failure != null -> failure
                listing == null || rows.isNotEmpty() -> null
                ofKind.isNotEmpty() -> Messages.Files.NO_MATCH
                kind == PathKind.TRACK -> Messages.Files.NO_TRACKS
                else -> Messages.Files.NO_PLANS
            },
        isLoading = listing == null && failure == null,
        isFailed = failure != null,
    )
}

/** 依 [sort] 排序時採用與顯示的時刻 (PES 表 11-6). */
internal fun PathSummary.dateOf(sort: ManagerSort): Long =
    when (sort) {
        ManagerSort.ADDED -> createdAt
        ManagerSort.ACTIVITY -> activityAt
    }

/** YYYY-MM-DD, 依手機的時區 (PES §11.9). */
internal fun dateText(
    timeMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String =
    Instant
        .ofEpochMilli(timeMs)
        .atZone(zone)
        .toLocalDate()
        .toString()

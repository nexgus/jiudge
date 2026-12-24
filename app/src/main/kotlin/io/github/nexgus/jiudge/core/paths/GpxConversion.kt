package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.PathKind

/** 不能匯入為錄製軌跡的原因. */
enum class TimeProblem {
    /** 沒有任何時間. */
    NONE,

    /** 有些點沒有時間. */
    PARTIAL,

    /** 時間依檔案的順序有減少. */
    REVERSED,
}

/** 能匯入為錄製軌跡時為 null. 缺少時間與順序顛倒同時存在時為缺少時間. */
fun GpxContent.timeProblem(): TimeProblem? {
    val times = parts.flatten().map { it.timeMs }
    return when {
        times.all { it == null } -> TimeProblem.NONE
        null in times -> TimeProblem.PARTIAL
        times.filterNotNull().isReversed() -> TimeProblem.REVERSED
        else -> null
    }
}

/** 是否有時刻早於前一個時刻. */
internal fun List<Long>.isReversed(): Boolean = zipWithNext().any { (a, b) -> a > b }

/**
 * 匯入的內容轉換為路線 (PIS §4.4). 保留全部的點與時間, 兩種 [kind] 的內容相同.
 *
 * @param createdAt 匯入的時刻.
 */
fun GpxContent.toSavedPath(
    name: String,
    createdAt: Long,
    kind: PathKind,
): SavedPath =
    SavedPath(
        name = name,
        kind = kind,
        createdAt = createdAt,
        origin = SavedPath.ORIGIN_IMPORT,
        sections = parts.map { part -> TrackSection(part.map { TrackPoint(it.lat, it.lon, it.timeMs) }) },
    )

/** "匯入 GPX" 對話框預填的名稱. [displayName] 為來源的顯示名稱, 只在檔案內沒有名稱時使用. */
fun GpxContent.suggestedName(displayName: String?): String {
    val fromFile = displayName?.let { if ('.' in it) it.substringBeforeLast('.') else it }
    return PathName.take(PathName.trim(name ?: fromFile.orEmpty()), PathName.MAX_LENGTH)
}

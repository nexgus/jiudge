package io.github.nexgus.jiudge.mockup.data

import java.io.Serializable

/**
 * 地圖座標系上的一點. 單位為公尺, x 向東, y 向北, 原點見 [AreaMap.ORIGIN_E]; 涵蓋範圍為 [AreaMap.COVER_MIN_M] 至 [AreaMap.COVER_MAX_M].
 */
data class MapPoint(
    val x: Double,
    val y: Double,
) : Serializable {
    fun distanceTo(o: MapPoint): Double = Math.hypot(x - o.x, y - o.y)
}

/**
 * 路線上的一點.
 *
 * @param ele 高程資料的海拔 (公尺); 涵蓋範圍外為 null.
 * @param time 錄製軌跡的時間 (epoch 毫秒); 規劃路線為 null.
 */
data class PathPoint(
    val x: Double,
    val y: Double,
    val ele: Double?,
    val time: Long? = null,
) : Serializable {
    val p: MapPoint get() = MapPoint(x, y)
}

/** 規劃路線或錄製軌跡 (PES §1 的兩個用語). [label] 為畫面上的種類名稱. */
enum class PathKind(
    val label: String,
) {
    TRACK("錄製軌跡"),
    PLAN("規劃路線"),
}

/**
 * 規劃路線中使用者放下的點 (PES §5.1). [fixed] 為匯入的路段兩端的點, 不能移動或移除.
 * [part] 為所在的不相連部分的索引, [index] 為該點在該部分點列中的索引.
 */
data class PlanWaypoint(
    val part: Int,
    val index: Int,
    val fixed: Boolean = false,
) : Serializable

/**
 * 錄製軌跡的照片 (PES §9.9). [image] 為真實照片的檔名 (resources/realmap/photos); 為 null 時以 [subject] 與 [hue] 畫出示意圖.
 *
 * @param time 拍攝時刻 (epoch 毫秒).
 * @param at 照片在錄製軌跡上的位置.
 * @param hue 示意圖的色相 (0 至 360), 只供空殼繪製示意圖.
 */
data class SamplePhoto(
    val id: String,
    val time: Long,
    val at: MapPoint,
    val subject: String,
    val hue: Float,
    val image: String? = null,
) : Serializable

/**
 * 一條規劃路線或錄製軌跡.
 *
 * @param parts 不相連的部分 (PES §6.1); 錄製軌跡的每個部分即一個錄製區段 (PES §8.1).
 * @param segmentEnds 錄製軌跡各錄製區段暫停或結束的時刻; null 表示沒有紀錄 (匯入的錄製軌跡).
 * @param waypoints 規劃路線中使用者放下的點; 錄製軌跡為空.
 * @param importedParts 規劃路線中屬於匯入的路段的範圍, 以 (部分索引, 起點索引, 終點索引) 表示.
 * @param addedAt 加入時間 (PES 表 11-6), epoch 毫秒.
 * @param activityAt 活動日期 (PES 表 11-6), epoch 毫秒.
 */
data class PathRecord(
    val id: String,
    val name: String,
    val kind: PathKind,
    val imported: Boolean,
    val addedAt: Long,
    val activityAt: Long,
    val parts: List<List<PathPoint>>,
    val segmentEnds: List<Long?> = emptyList(),
    val waypoints: List<PlanWaypoint> = emptyList(),
    val importedParts: List<ImportedRange> = emptyList(),
    val photos: List<SamplePhoto> = emptyList(),
) : Serializable {
    val allPoints: List<PathPoint> get() = parts.flatten()
    val start: PathPoint get() = parts.first().first()
    val end: PathPoint get() = parts.last().last()
}

/** 規劃路線中一段匯入的路段: 第 [part] 部分的點 [from] 至 [to] (含). */
data class ImportedRange(
    val part: Int,
    val from: Int,
    val to: Int,
) : Serializable

/** 地點搜尋的地點 (PES 表 4-6). */
data class Place(
    val name: String,
    val category: PlaceCategory,
    val at: MapPoint,
    /** 底圖標示的海拔; 沒有標示者為 null. */
    val ele: Int?,
    /** 鄰近的行政區名稱. */
    val district: String,
)

/** PES 表 4-6 的 11 個地點類別. */
enum class PlaceCategory(
    val label: String,
) {
    PEAK("山頭"),
    MUD_VOLCANO("泥火山"),
    VALLEY("谷"),
    SADDLE("鞍部"),
    WATERFALL("瀑布"),
    SPRING("湧泉"),
    HOT_SPRING("溫泉"),
    TRAILHEAD("登山口"),
    ATTRACTION("景點"),
    VIEWPOINT("觀景點"),
    RUIN("遺址"),
}

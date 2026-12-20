package io.github.nexgus.jiudge.mockup.data

import java.io.Serializable
import kotlin.math.abs
import kotlin.math.hypot

/** 路線上的一點, 附沿路線的累計距離與所屬的部分. [dist] 與 [PathStats.profile] 的取樣點距離同一基準. */
data class RoutePoint(
    val x: Double,
    val y: Double,
    val dist: Double,
    val time: Long?,
    val part: Int,
)

/**
 * 使用者在剖面圖上自行加入的地點 (PES §8.4): 名稱, 加入處在地圖上的位置, 以及加入處沿路線的距離.
 * [id] 在同一條路線內不重複.
 */
data class CustomPlace(
    val id: Int,
    val name: String,
    val at: MapPoint,
    val atDist: Double,
) : Serializable

/**
 * 一條路線上的地點增減 (PES §8.4), 以記憶體保存, 依路線區分.
 * [removedAuto] 為移除的自動標示的地點, 以 [ProfilePlaces.placeKey] 辨識 (名稱與位置).
 */
data class PlaceEdits(
    val custom: List<CustomPlace> = emptyList(),
    val removedAuto: Set<String> = emptySet(),
    val nextId: Int = 1,
) : Serializable {
    fun add(
        name: String,
        at: MapPoint,
        atDist: Double,
    ): PlaceEdits = copy(custom = custom + CustomPlace(nextId, name, at, atDist), nextId = nextId + 1)

    fun rename(
        id: Int,
        name: String,
    ): PlaceEdits = copy(custom = custom.map { if (it.id == id) it.copy(name = name) else it })

    fun removeCustom(id: Int): PlaceEdits = copy(custom = custom.filter { it.id != id })

    /** 復原已移除的自行加入的地點, 依編號放回原本的順序. */
    fun restoreCustom(place: CustomPlace): PlaceEdits = copy(custom = (custom + place).sortedBy { it.id })

    fun removeAuto(placeKey: String): PlaceEdits = copy(removedAuto = removedAuto + placeKey)

    fun restoreAuto(placeKey: String): PlaceEdits = copy(removedAuto = removedAuto - placeKey)
}

/**
 * 剖面圖上標示的一個地點.
 *
 * @param key 標示的識別; 自動標示的地點每次經過各有一個.
 * @param placeKey 地點的識別; 同一個自動標示的地點的每次經過相同.
 * @param dist 標示處沿路線的距離 (公尺).
 * @param time 標示處的時間 (epoch 毫秒); 規劃路線為 null.
 * @param sampleIdx 標示處最近的取樣點索引 (取樣點為 [PathStats.profile] 中有海拔者).
 */
data class ProfileMark(
    val key: String,
    val placeKey: String,
    val name: String,
    val category: String,
    val custom: Boolean,
    val isPeak: Boolean,
    val ele: Int?,
    val customId: Int,
    val dist: Double,
    val time: Long?,
    val sampleIdx: Int,
)

/**
 * 剖面圖上地點的判定 (PES §8.4). 只依幾何運算, 不依賴 Compose.
 */
object ProfilePlaces {
    /** 路線上的點與地點的水平距離在此以內即經過 (公尺). */
    const val PASS_M = 50.0

    /** 經過後, 路線須離開地點超過此距離, 再回到 [PASS_M] 以內, 才算再次經過 (公尺). */
    const val LEAVE_M = 100.0

    /** 自行加入的地點的類別名稱 (PES 表 11-9). */
    const val CATEGORY_CUSTOM = "自行加入"

    fun placeKey(p: Place): String = "${p.name}|${p.at.x.toLong()}|${p.at.y.toLong()}"

    /** 路線上的點與累計距離, 各部分依序相接, 不計入不相連部分之間的距離 (同 [PathStats.profile]). */
    fun routePoints(parts: List<List<PathPoint>>): List<RoutePoint> {
        val out = ArrayList<RoutePoint>()
        var base = 0.0
        parts.forEachIndexed { partIdx, part ->
            var along = 0.0
            part.forEachIndexed { i, p ->
                if (i > 0) along += hypot(p.x - part[i - 1].x, p.y - part[i - 1].y)
                out += RoutePoint(p.x, p.y, base + along, p.time, partIdx)
            }
            base += along
        }
        return out
    }

    /**
     * 路線經過地點 [at] 的每一次, 回傳各次經過中離地點最近的路線點索引.
     * 水平距離在 [PASS_M] 以內即經過; 須離開 [LEAVE_M] 以外再回到 [PASS_M] 以內才算再次經過.
     */
    fun passes(
        route: List<RoutePoint>,
        at: MapPoint,
        passM: Double = PASS_M,
        leaveM: Double = LEAVE_M,
    ): List<Int> {
        val out = ArrayList<Int>()
        var best = -1
        var bestD = Double.MAX_VALUE
        for (i in route.indices) {
            val d = hypot(route[i].x - at.x, route[i].y - at.y)
            if (best >= 0 && d > leaveM) {
                out += best
                best = -1
                bestD = Double.MAX_VALUE
            }
            if (d <= passM && d < bestD) {
                best = i
                bestD = d
            }
        }
        if (best >= 0) out += best
        return out
    }

    /**
     * 自行加入的地點標示的路線點索引: 離其位置 [PASS_M] 以內的點之中, 沿路線的距離最接近加入時者;
     * 沒有 [PASS_M] 以內的點時為 null (不標示).
     */
    fun resolveCustom(
        route: List<RoutePoint>,
        c: CustomPlace,
        passM: Double = PASS_M,
    ): Int? {
        var best = -1
        var bestGap = Double.MAX_VALUE
        for (i in route.indices) {
            if (hypot(route[i].x - c.at.x, route[i].y - c.at.y) > passM) continue
            val gap = abs(route[i].dist - c.atDist)
            if (gap < bestGap) {
                best = i
                bestGap = gap
            }
        }
        return if (best >= 0) best else null
    }

    /**
     * 剖面圖上全部的地點標示, 依顯示的優先順序排列: 自行加入的地點, 山頭 (海拔高者在前), 其他類別;
     * 順序相同時沿路線在前者在前 (PES §8.4).
     *
     * @param sampleDist 剖面圖各取樣點沿路線的距離, 遞增.
     * @param places 地點索引的地點; [indexReady] 為 false (索引尚在建立或無法讀取) 時只標示自行加入的地點.
     */
    fun marks(
        route: List<RoutePoint>,
        sampleDist: DoubleArray,
        places: List<Place>,
        edits: PlaceEdits,
        indexReady: Boolean,
    ): List<ProfileMark> {
        if (route.isEmpty() || sampleDist.isEmpty()) return emptyList()
        val out = ArrayList<ProfileMark>()
        for (c in edits.custom) {
            val i = resolveCustom(route, c) ?: continue
            out +=
                ProfileMark(
                    key = "c${c.id}",
                    placeKey = "c${c.id}",
                    name = c.name,
                    category = CATEGORY_CUSTOM,
                    custom = true,
                    isPeak = false,
                    ele = null,
                    customId = c.id,
                    dist = route[i].dist,
                    time = route[i].time,
                    sampleIdx = nearestIndex(sampleDist, route[i].dist),
                )
        }
        if (indexReady) {
            for (p in places) {
                val pk = placeKey(p)
                if (pk in edits.removedAuto) continue
                passes(route, p.at).forEachIndexed { n, i ->
                    out +=
                        ProfileMark(
                            key = "$pk#$n",
                            placeKey = pk,
                            name = p.name,
                            category = p.category.label,
                            custom = false,
                            isPeak = p.category == PlaceCategory.PEAK,
                            ele = p.ele,
                            customId = 0,
                            dist = route[i].dist,
                            time = route[i].time,
                            sampleIdx = nearestIndex(sampleDist, route[i].dist),
                        )
                }
            }
        }
        return out.sortedWith(
            compareBy<ProfileMark> { if (it.custom) 0 else if (it.isPeak) 1 else 2 }
                .thenByDescending { if (it.isPeak) it.ele ?: 0 else 0 }
                .thenBy { it.dist },
        )
    }

    /** 以遞增的 [xs] 找最接近 [v] 的索引. */
    fun nearestIndex(
        xs: DoubleArray,
        v: Double,
    ): Int {
        if (xs.isEmpty()) return -1
        var lo = 0
        var hi = xs.lastIndex
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (xs[mid] < v) lo = mid + 1 else hi = mid
        }
        val b = maxOf(0, lo - 1)
        return if (abs(xs[lo] - v) < abs(xs[b] - v)) lo else b
    }
}

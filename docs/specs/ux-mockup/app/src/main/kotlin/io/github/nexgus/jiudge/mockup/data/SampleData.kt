package io.github.nexgus.jiudge.mockup.data

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/** 匯入 GPX 時可選的範例檔案. [gpxName] 為 GPX 檔內的名稱, 沒有時為 null (預填去除副檔名的檔名). */
data class GpxSample(
    val fileName: String,
    val gpxName: String?,
    val record: PathRecord,
)

/**
 * 依 PES 編寫的範例資料. 兩條錄製軌跡 ([PHOTO_TRACK_ID] 與 [OUT_AND_BACK_TRACK_ID]) 為真實的位置與時刻,
 * 其餘路線沿 [AreaMap] 的步道與道路產生 (匯入的溯溪路線除外). 海拔取自 [AreaMap.elevation].
 * 距離, 爬升與時間一律以 [PathStats] 由點列算出, 不另寫數值, 使清單, 卡片與統計畫面一致.
 */
object SampleData {
    val ZONE: ZoneId = ZoneId.of("Asia/Taipei")

    private val PHOTO_NAME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    /** 空殼中的 "現在": 2026-12-20 09:12 (台灣時間). 本次錄製的時間以此為準. */
    val NOW: Long = at(2026, 12, 20, 9, 12)

    private fun at(
        y: Int,
        mo: Int,
        d: Int,
        h: Int,
        mi: Int,
        s: Int = 0,
    ): Long = LocalDateTime.of(y, mo, d, h, mi, s).atZone(ZONE).toInstant().toEpochMilli()

    /** 範例路線 [name] 的第 [index] 段; [reversed] 為 true 時反向. */
    private fun leg(
        name: String,
        index: Int = 0,
        reversed: Boolean = false,
    ): List<MapPoint> = AreaMap.leg(name, index).let { if (reversed) it.reversed() else it }

    /** 真實的錄製軌跡. */
    private fun real(name: String): List<PathPoint> {
        val t = AreaMap.realTrack(name)
        return t.points.mapIndexed { i, p -> PathPoint(p.x, p.y, AreaMap.elevation(p), t.times[i]) }
    }

    private fun densify(
        pts: List<MapPoint>,
        step: Double,
    ): List<MapPoint> {
        val out = ArrayList<MapPoint>()
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val n = maxOf(1, (a.distanceTo(b) / step).toInt())
            for (k in 0 until n) out += MapPoint(a.x + (b.x - a.x) * k / n, a.y + (b.y - a.y) * k / n)
        }
        out += pts.last()
        return out
    }

    /** 錄製軌跡的定位誤差: 平滑的橫向偏移, 以 [seed] 決定, 每次產生的結果相同. */
    private fun jitter(
        pts: List<MapPoint>,
        seed: Int,
        amp: Double = 2.5,
    ): List<MapPoint> =
        pts.mapIndexed { i, p ->
            if (i == 0 || i == pts.lastIndex) {
                p
            } else {
                MapPoint(
                    p.x + amp * sin(i * 0.37 + seed) + 0.8 * sin(i * 1.7 + seed * 3),
                    p.y + amp * sin(i * 0.29 + seed * 2) + 0.8 * sin(i * 2.3 + seed),
                )
            }
        }

    /** 一段步行與其後的休息時間. */
    private class Leg(
        val pts: List<MapPoint>,
        val restMin: Int = 0,
    )

    /** 依 Tobler 步行速度公式 (乘以 0.8, 模擬負重; 陡坡至少每小時 1.2 km) 產生逐點時間. */
    private fun walk(
        startMs: Long,
        seed: Int,
        vararg legs: Leg,
    ): List<PathPoint> {
        val out = ArrayList<PathPoint>()
        var t = startMs
        for (leg in legs) {
            val dense = jitter(densify(leg.pts, 12.0), seed)
            for (p in dense) {
                val last = out.lastOrNull()
                if (last != null) {
                    val d = hypot(p.x - last.x, p.y - last.y)
                    if (d < 0.5) continue
                    val e0 = AreaMap.elevation(last.x, last.y) ?: 0.0
                    val e1 = AreaMap.elevation(p) ?: 0.0
                    val kmh = maxOf(1.2, 6.0 * exp(-3.5 * abs((e1 - e0) / d + 0.05)) * 0.8)
                    t += (d / (kmh / 3.6) * 1000).toLong()
                }
                out += PathPoint(p.x, p.y, AreaMap.elevation(p), t)
            }
            // 休息期間每分鐘記錄一點, 位置只有定位誤差的晃動, 使時間橫軸上停留不動的期間呈水平 (PES §8.3).
            val rest = out.lastOrNull()
            if (rest != null && leg.restMin > 0) {
                for (k in 1 until leg.restMin) {
                    val x = rest.x + 0.4 * sin(k * 1.3 + seed)
                    val y = rest.y + 0.4 * sin(k * 0.9 + seed * 2)
                    out += PathPoint(x, y, AreaMap.elevation(x, y), t + k * 60_000L)
                }
            }
            t += leg.restMin * 60_000L
        }
        return out
    }

    /** 規劃路線的一個部分: 各段沿步道與道路, 段與段的接點即使用者放下的點. 回傳點列與各點的索引. */
    private fun planPart(vararg legs: List<MapPoint>): Pair<List<PathPoint>, List<Int>> {
        val out = ArrayList<PathPoint>()
        val idx = ArrayList<Int>()
        for (leg in legs) {
            val dense = densify(leg, 20.0)
            for ((k, p) in dense.withIndex()) {
                if (k == 0 && out.isNotEmpty()) continue
                out += PathPoint(p.x, p.y, AreaMap.elevation(p))
            }
            if (idx.isEmpty()) idx += 0
            idx += out.lastIndex
        }
        return out to idx
    }

    private fun track(
        id: String,
        name: String,
        parts: List<List<PathPoint>>,
        savedAfterMin: Int = 25,
        imported: Boolean = false,
        importedAt: Long? = null,
        photos: List<SamplePhoto> = emptyList(),
        pausedAt: List<Long?>? = null,
    ): PathRecord {
        val first = parts.first().first().time!!
        val last = parts.last().last().time!!
        return PathRecord(
            id = id,
            name = name,
            kind = PathKind.TRACK,
            imported = imported,
            addedAt = importedAt ?: (last + savedAfterMin * 60_000L),
            activityAt = first,
            parts = parts,
            segmentEnds = pausedAt ?: if (imported) parts.map { null } else parts.map { it.last().time },
            photos = photos,
        )
    }

    private fun photosAlong(
        prefix: String,
        part: List<PathPoint>,
        vararg spec: Pair<Double, String>,
    ): List<SamplePhoto> {
        // 以不含休息期間的點挑選位置, 使照片的位置不受休息期間記錄的點影響.
        val moving = ArrayList<PathPoint>()
        for (p in part) {
            val last = moving.lastOrNull()
            if (last == null || hypot(p.x - last.x, p.y - last.y) >= 1.5) moving += p
        }
        return spec.mapIndexed { i, (f, subject) ->
            val p = moving[(moving.lastIndex * f).toInt()]
            SamplePhoto("$prefix-p$i", p.time!! + 20_000L, p.p, subject, (i * 67f + 140f) % 360f)
        }
    }

    /**
     * 真實的照片. 檔名為拍攝時刻 (世界協調時間); 位置取錄製軌跡在該時刻的位置 (PES §9.9).
     * 只採用沒有拍到人物的照片, 檔案不含拍攝資訊.
     */
    private fun realPhotos(
        part: List<PathPoint>,
        vararg files: Pair<String, String>,
    ): List<SamplePhoto> =
        files.map { (name, subject) ->
            val time = LocalDateTime.parse(name, PHOTO_NAME).toInstant(ZoneOffset.UTC).toEpochMilli()
            val i = part.indexOfFirst { it.time!! >= time }.coerceAtLeast(1)
            val a = part[i - 1]
            val b = part[i]
            val f = ((time - a.time!!).toDouble() / (b.time!! - a.time).coerceAtLeast(1)).coerceIn(0.0, 1.0)
            SamplePhoto("photo-$name", time, MapPoint(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f), subject, 0f, "$name.jpg")
        }

    private val canguangliao = real("main")
    private val nanzilin = real("outAndBack")

    private val loopPart1 = walk(at(2026, 11, 22, 7, 5), 5, Leg(leg("jinzibei", 0)))
    private val loopPart2 =
        walk(loopPart1.last().time!! + 42 * 60_000L, 6, Leg(leg("jinzibei", 1), restMin = 20))

    private val threeDayDay1 =
        walk(
            at(2026, 12, 19, 8, 20),
            8,
            Leg(leg("peaks", 0)),
            Leg(leg("peaks", 1), restMin = 25),
            Leg(leg("peaks", 2), restMin = 15),
            Leg(leg("peaks", 3)),
            Leg(leg("peaks", 4), restMin = 15),
        )

    /** 本次錄製行走的步道: 由草山戰備道經半屏山到無耳茶壺山. */
    val liveTrail: List<MapPoint> = AreaMap.legsJoined("live")

    /** [liveTrail] 已錄製的部分, 越過半屏山不遠. */
    val liveRecorded: List<MapPoint>

    /** [liveTrail] 尚未走到的部分. */
    val liveAhead: List<MapPoint>

    init {
        var d = 0.0
        var k = 0
        while (k < liveTrail.lastIndex && d < 1000.0) {
            d += liveTrail[k].distanceTo(liveTrail[k + 1])
            k++
        }
        liveRecorded = liveTrail.subList(0, k + 1)
        liveAhead = liveTrail.subList(k + 1, liveTrail.size)
    }

    /** 本次錄製的新點. */
    private val liveNewPart = walk(at(2026, 12, 20, 8, 25), 9, Leg(liveRecorded))

    /** 8 條錄製軌跡. */
    val tracks: List<PathRecord> =
        listOf(
            track(
                OUT_AND_BACK_TRACK_ID,
                "2026-10-10 南子吝步道",
                listOf(nanzilin),
                photos =
                    realPhotos(
                        nanzilin,
                        "20261009_235654" to "南子吝山山頂的石頭",
                        "20261009_235725" to "由山頂俯瞰海岸",
                        "20261009_235811" to "由山頂眺望山稜",
                        "20261010_000007" to "雲隙光下的海岸",
                    ),
            ),
            track(
                "trk-keelungshan",
                "基隆山步道",
                listOf(walk(at(2026, 12, 7, 10, 5), 2, Leg(leg("jilong"), restMin = 15), Leg(leg("jilong", reversed = true)))),
            ),
            track(
                PHOTO_TRACK_ID,
                "燦光寮古道-本山-貂山古道",
                listOf(canguangliao),
                photos =
                    realPhotos(
                        canguangliao,
                        "20261101_011635" to "路旁的福德祠",
                        "20261101_014456" to "遠眺無耳茶壺山",
                        "20261101_014752" to "面海的石板步道",
                        "20261101_021405" to "林蔭下的步道",
                        "20261101_025703" to "石階步道",
                        "20261101_031557" to "石砌的駁坎",
                        "20261101_032620" to "古道旁的石碑",
                        "20261101_032851" to "林間的石牆",
                    ),
            ),
            track(
                "trk-default-name",
                "2026-11-29_073012",
                listOf(walk(at(2026, 11, 29, 7, 30, 12), 4, Leg(leg("mudan"), restMin = 20), Leg(leg("mudan", reversed = true)))),
            ),
            track(
                "trk-loop-paused",
                "金字碑古道越三貂嶺山",
                listOf(loopPart1, loopPart2),
                pausedAt = listOf(loopPart1.last().time!! + 2 * 60_000L, loopPart2.last().time),
            ),
            track(
                LONG_NAME_TRACK_ID,
                "燦光寮古道口上大牛埔山再經南草山與草山後沿草山戰備道走到半屏山的單日縱走紀錄，全程十一小時",
                listOf(
                    walk(
                        at(2026, 10, 25, 5, 50),
                        7,
                        Leg(leg("long", 0), restMin = 20),
                        Leg(leg("long", 1), restMin = 15),
                        Leg(leg("long", 2)),
                    ),
                ),
            ),
            track(
                "trk-imported",
                "朋友分享的南雅山軌跡",
                listOf(walk(at(2025, 10, 18, 7, 0), 11, Leg(leg("nanyaPeak")))),
                imported = true,
                importedAt = at(2026, 12, 2, 21, 14),
            ),
            track(CONTINUING_TRACK_ID, "金瓜石群山三日行", listOf(threeDayDay1)),
        )

    /** 總時間為零的錄製軌跡 id (匯入的檔案, 各點的時間相同). 不在 [tracks] 之中, 由統計畫面的情境以 MockState.addedPaths 加入. */
    const val ZERO_TIME_TRACK_ID = "trk-zero-time"

    val zeroTimeTrack: PathRecord =
        track(
            ZERO_TIME_TRACK_ID,
            "朋友分享的基隆山軌跡",
            listOf(densify(leg("jilong"), 15.0).map { PathPoint(it.x, it.y, AreaMap.elevation(it), at(2025, 9, 6, 10, 0)) }),
            imported = true,
            importedAt = at(2026, 12, 5, 20, 30),
        )

    /** 接續錄製中的錄製軌跡 (錄製狀態為接續錄製時, 清單中註明 "錄製中"). */
    const val CONTINUING_TRACK_ID = "trk-continuing"

    /** 大部分為原路來回的錄製軌跡 (真實資料, 有照片). */
    const val OUT_AND_BACK_TRACK_ID = "trk-nanzilin"

    /** 有照片的錄製軌跡 (位置, 時刻與照片皆為真實資料). */
    const val PHOTO_TRACK_ID = "trk-canguangliao"

    /** 兩條真實的錄製軌跡, 空殼啟動時開啟於地圖上. */
    val REAL_TRACK_IDS: List<String> = listOf(PHOTO_TRACK_ID, OUT_AND_BACK_TRACK_ID)

    /** 名稱長到在清單中須截斷的錄製軌跡. */
    const val LONG_NAME_TRACK_ID = "trk-long-name"

    private fun plan(
        id: String,
        name: String,
        savedAt: Long,
        vararg parts: Pair<List<PathPoint>, List<Int>>,
        imported: Boolean = false,
        importedRanges: List<ImportedRange> = emptyList(),
        fixedWaypoints: Set<Pair<Int, Int>> = emptySet(),
    ) = PathRecord(
        id = id,
        name = name,
        kind = PathKind.PLAN,
        imported = imported,
        addedAt = savedAt,
        activityAt = savedAt,
        parts = parts.map { it.first },
        waypoints =
            parts.flatMapIndexed { pi, (_, idx) ->
                idx.map { PlanWaypoint(pi, it, fixed = (pi to it) in fixedWaypoints) }
            },
        importedParts = importedRanges,
    )

    /** 匯入的第一段: 沿茶壺溪上溯, 不經步道. */
    private val riverImport1 = planPart(leg("river"))

    /** 匯入的第二段 (與第一段不相連): 由 555峰越嶺到半屏山, 其後接一段沿步道計算的路線. */
    private val riverImport2 =
        planPart(
            listOf(leg("peak555").first(), MapPoint(3000.0, 3800.0), MapPoint(2880.0, 3600.0), leg("halfDown").first()),
            leg("halfDown"),
        )

    /** 5 條規劃路線. */
    val plans: List<PathRecord> =
        listOf(
            plan(
                "pln-diaoshan",
                "貂山古道到燦光寮山",
                at(2026, 12, 16, 22, 3),
                planPart(leg("overlap", 0), leg("overlap", 1), leg("overlap", 2)),
            ),
            plan("pln-nanya", "南雅山西峰接苦苓嶺", at(2026, 12, 18, 20, 41), planPart(leg("nanya", 0), leg("nanya", 1))),
            plan(
                "pln-river-import",
                "茶壺溪溯溪",
                at(2026, 12, 10, 19, 26),
                riverImport1,
                riverImport2,
                imported = true,
                importedRanges =
                    listOf(
                        ImportedRange(0, 0, riverImport1.first.lastIndex),
                        ImportedRange(1, 0, riverImport2.second[1]),
                    ),
                fixedWaypoints =
                    setOf(0 to 0, 0 to riverImport1.first.lastIndex, 1 to 0, 1 to riverImport2.second[1]),
            ),
            plan("pln-jinguashi", "水湳洞到無耳茶壺山", at(2026, 11, 30, 21, 50), planPart(leg("road", 0), leg("road", 1))),
            plan(
                "pln-teapot",
                "半屏山茶壺山來回",
                at(2026, 12, 19, 23, 8),
                planPart(leg("live", 0), leg("live", 1), leg("live", 1, reversed = true), leg("live", 0, reversed = true)),
            ),
        )

    /** 原檔加本次新點. [continuing] 為 true 時為接續錄製, 包含原錄製軌跡的部分 (PES §8 的本次錄製). */
    fun liveRecording(continuing: Boolean): List<List<PathPoint>> =
        if (continuing) tracks.first { it.id == CONTINUING_TRACK_ID }.parts + listOf(liveNewPart) else listOf(liveNewPart)

    /** 本次錄製的照片 (照片檢視畫面以 Screen.CURRENT_RECORDING 指本次錄製). */
    val livePhotos: List<SamplePhoto> =
        photosAlong("live", liveNewPart, 0.35 to "半屏山步道的繩索路段", 0.8 to "由半屏山回望草山")

    /** 本次錄製的開始時刻 (新錄製), 結束錄製時名稱欄預填 `YYYY-MM-DD_HHMMSS`. */
    val liveRecordingStart: Long = liveNewPart.first().time!!

    /** 路線上離 [fraction] (0 至 1, 沿全程距離) 最近的一點, 作為自行加入的地點. */
    private fun customAlong(
        path: PathRecord,
        fraction: Double,
        id: Int,
        name: String,
    ): CustomPlace {
        val route = ProfilePlaces.routePoints(path.parts)
        val target = route.last().dist * fraction
        val p = route.minBy { abs(it.dist - target) }
        return CustomPlace(id, name, MapPoint(p.x, p.y), p.dist)
    }

    private fun placeOf(name: String): Place = places.first { it.name == name }

    /**
     * 統計畫面情境用的地點增減 (PES §8.4), 依路線 id: 原路來回的錄製軌跡有兩個自行加入的地點 (其一名稱超過 8 字)
     * 與一個移除的自動標示的地點; 另有編輯中的規劃路線與接續錄製中的錄製軌跡各一個自行加入的地點.
     */
    val sampleEdits: Map<String, PlaceEdits> by lazy {
        fun path(id: String) = (tracks + plans).first { it.id == id }
        mapOf(
            OUT_AND_BACK_TRACK_ID to
                PlaceEdits(
                    custom =
                        listOf(
                            customAlong(path(OUT_AND_BACK_TRACK_ID), 0.3, 1, "岩壁下的休息點"),
                            customAlong(path(OUT_AND_BACK_TRACK_ID), 0.78, 2, "南雅漁港旁的集合地點"),
                        ),
                    removedAuto = setOf(ProfilePlaces.placeKey(placeOf("南子吝山東峰"))),
                    nextId = 3,
                ),
            "pln-nanya" to PlaceEdits(custom = listOf(customAlong(path("pln-nanya"), 0.5, 1, "午餐點")), nextId = 2),
            CONTINUING_TRACK_ID to PlaceEdits(custom = listOf(customAlong(path(CONTINUING_TRACK_ID), 0.4, 1, "第一晚紮營地")), nextId = 2),
        )
    }

    /** 全部範例路線, 錄製軌跡在前. */
    val paths: List<PathRecord> = tracks + plans

    private val ridgeImport = planPart(leg("goldRidge"))

    /** GPX 檔內超過 50 字的名稱, 匯入時只預填前 50 字 (PES §6.4). */
    private const val LONG_GPX_NAME =
        "二〇二五年秋季金瓜石地區步道踏查計畫第三梯次黃金七稜與草山段路線規劃與現地記錄合併版本最終修訂稿含補充說明"

    /** 匯入 GPX 時可選的範例檔案. */
    val importableGpx: List<GpxSample> =
        listOf(
            GpxSample(
                "草山_20251102.gpx",
                "草山 2025-11-02",
                track(
                    "imp-caoshan",
                    "草山 2025-11-02",
                    listOf(walk(at(2025, 11, 2, 9, 0), 21, Leg(leg("caoshan"), restMin = 20), Leg(leg("caoshan", reversed = true)))),
                    imported = true,
                    importedAt = NOW,
                ),
            ),
            GpxSample(
                "golden_ridge_7.gpx",
                null,
                plan(
                    "imp-ridge",
                    "golden_ridge_7",
                    NOW,
                    ridgeImport,
                    imported = true,
                    importedRanges = listOf(ImportedRange(0, 0, ridgeImport.first.lastIndex)),
                    fixedWaypoints = setOf(0 to 0, 0 to ridgeImport.first.lastIndex),
                ),
            ),
            GpxSample(
                "long_name.gpx",
                LONG_GPX_NAME,
                plan("imp-long", LONG_GPX_NAME.take(50), NOW, planPart(leg("goldRidge")), imported = true),
            ),
        )

    /** 地點搜尋的地點, 取自真實的地圖資料. */
    val places: List<Place> get() = AreaMap.places

    /** "有無法讀取的檔案" 變化中, 檔案管理畫面顯示的無法讀取檔案數. */
    const val UNREADABLE_FILE_COUNT = 2
}

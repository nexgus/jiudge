package io.github.nexgus.jiudge.mockup.data

import java.time.LocalDateTime
import java.time.ZoneId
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
 * 依 PES 編寫的範例資料. 全部路線沿 [FakeMap] 的步道與道路, 海拔取自 [FakeMap.elevation].
 * 距離, 爬升與時間一律以 [PathStats] 由點列算出, 不另寫數值, 使清單, 卡片與統計畫面一致.
 */
object SampleData {
    val ZONE: ZoneId = ZoneId.of("Asia/Taipei")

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

    /** 取一條線的第 [from] 至 [to] 點 (含); [to] 為 -1 表示到最後一點. [reversed] 為 true 時反向. */
    private fun seg(
        id: String,
        from: Int = 0,
        to: Int = -1,
        reversed: Boolean = false,
    ): List<MapPoint> {
        val pts = FakeMap.line(id).points
        val sub = pts.subList(from, if (to < 0) pts.size else to + 1)
        return if (reversed) sub.reversed() else sub
    }

    private fun join(vararg legs: List<MapPoint>): List<MapPoint> {
        val out = ArrayList<MapPoint>()
        for (leg in legs) for (p in leg) if (out.isEmpty() || out.last() != p) out += p
        return out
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
                    val e0 = FakeMap.elevation(last.x, last.y) ?: 0.0
                    val e1 = FakeMap.elevation(p) ?: 0.0
                    val kmh = maxOf(1.2, 6.0 * exp(-3.5 * abs((e1 - e0) / d + 0.05)) * 0.8)
                    t += (d / (kmh / 3.6) * 1000).toLong()
                }
                out += PathPoint(p.x, p.y, FakeMap.elevation(p), t)
            }
            // 休息期間每分鐘記錄一點, 位置只有定位誤差的晃動, 使時間橫軸上停留不動的期間呈水平 (PES §8.3).
            val rest = out.lastOrNull()
            if (rest != null && leg.restMin > 0) {
                for (k in 1 until leg.restMin) {
                    val x = rest.x + 0.4 * sin(k * 1.3 + seed)
                    val y = rest.y + 0.4 * sin(k * 0.9 + seed * 2)
                    out += PathPoint(x, y, FakeMap.elevation(x, y), t + k * 60_000L)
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
                out += PathPoint(p.x, p.y, FakeMap.elevation(p))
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

    private val northPeakOutAndBack =
        walk(at(2026, 12, 14, 6, 40), 1, Leg(seg("t1"), restMin = 25), Leg(seg("t1", reversed = true)))

    private val eastPeak =
        walk(at(2026, 12, 13, 8, 10), 3, Leg(seg("t4"), restMin = 30), Leg(seg("t4", reversed = true)))

    private val loopPart1 =
        walk(at(2026, 11, 22, 7, 5), 5, Leg(join(seg("t5", 0, 4), seg("t6"))))
    private val loopPart2 =
        walk(
            loopPart1.last().time!! + 42 * 60_000L,
            6,
            Leg(join(seg("t6", reversed = true), seg("t5", 4)), restMin = 20),
            Leg(seg("t5", reversed = true)),
        )

    private val threeDayDay1 =
        walk(at(2026, 12, 19, 13, 20), 8, Leg(join(seg("r1", 9, 17), seg("t4")), restMin = 15), Leg(seg("t4", reversed = true)))

    /** 本次錄製的新點: 由武嶺沿合歡主峰步道上行, 錄到一半. */
    private val liveNewPart =
        walk(at(2026, 12, 20, 8, 25), 9, Leg(seg("t5", 0, 6)))

    /** 8 條錄製軌跡. */
    val tracks: List<PathRecord> =
        listOf(
            track("trk-north-peak", "合歡北峰", listOf(northPeakOutAndBack)),
            track(
                "trk-shimen",
                "石門山步道",
                listOf(walk(at(2026, 12, 7, 10, 5), 2, Leg(seg("t3"), restMin = 15), Leg(seg("t3", reversed = true)))),
            ),
            track(
                "trk-east-peak",
                "合歡東峰賞雪",
                listOf(eastPeak),
                photos =
                    photosAlong(
                        "trk-east-peak",
                        eastPeak,
                        0.12 to "登山口的步道指標",
                        0.38 to "積雪的箭竹草坡",
                        0.49 to "合歡東峰山頂",
                        0.51 to "山頂遠眺奇萊連峰",
                        0.85 to "下山途中的雲海",
                    ),
            ),
            track(
                "trk-default-name",
                "2026-11-29_073012",
                listOf(walk(at(2026, 11, 29, 7, 30, 12), 4, Leg(seg("t5"), restMin = 20), Leg(seg("t5", reversed = true)))),
            ),
            track(
                "trk-loop-paused",
                "合歡主峰小奇萊環走",
                listOf(loopPart1, loopPart2),
                pausedAt = listOf(loopPart1.last().time!! + 2 * 60_000L, loopPart2.last().time),
            ),
            track(
                "trk-long-name",
                "小風口登山口上合歡北峰後沿稜線縱走至石門山再由石門山步道下到昆陽產業道路的單日縱走紀錄，全程十一小時",
                listOf(
                    walk(
                        at(2026, 10, 25, 5, 50),
                        7,
                        Leg(seg("t1"), restMin = 20),
                        Leg(seg("t7"), restMin = 15),
                        Leg(seg("t3", reversed = true)),
                    ),
                ),
            ),
            track(
                "trk-imported",
                "朋友分享的北峰西峰軌跡",
                listOf(walk(at(2025, 10, 18, 7, 0), 11, Leg(join(seg("t1"), seg("t2")), restMin = 0))),
                imported = true,
                importedAt = at(2026, 12, 2, 21, 14),
            ),
            track("trk-continuing", "合歡群峰三日行", listOf(threeDayDay1)),
        )

    /** 總時間為零的錄製軌跡 id (匯入的檔案, 各點的時間相同). 不在 [tracks] 之中, 由統計畫面的情境以 MockState.addedPaths 加入. */
    const val ZERO_TIME_TRACK_ID = "trk-zero-time"

    val zeroTimeTrack: PathRecord =
        track(
            ZERO_TIME_TRACK_ID,
            "朋友分享的石門山軌跡",
            listOf(densify(seg("t3"), 15.0).map { PathPoint(it.x, it.y, FakeMap.elevation(it), at(2025, 9, 6, 10, 0)) }),
            imported = true,
            importedAt = at(2026, 12, 5, 20, 30),
        )

    /** 接續錄製中的錄製軌跡 (錄製狀態為接續錄製時, 清單中註明 "錄製中"). */
    const val CONTINUING_TRACK_ID = "trk-continuing"

    /** 原路來回的錄製軌跡. */
    const val OUT_AND_BACK_TRACK_ID = "trk-north-peak"

    /** 有照片的錄製軌跡. */
    const val PHOTO_TRACK_ID = "trk-east-peak"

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

    /** 匯入的第一段: 沿塔次基里溪上溯, 不經步道. */
    private val riverImport1 = planPart(seg("w1", 0, 4, reversed = true))

    /** 匯入的第二段 (與第一段不相連): 由支流越嶺到合歡主峰, 其後接一段沿步道計算的路線. */
    private val riverImport2 =
        planPart(
            listOf(MapPoint(900.0, 1300.0), MapPoint(1500.0, 1400.0), MapPoint(2000.0, 1450.0), MapPoint(2500.0, 1500.0)),
            seg("t5", 4, 8, reversed = true),
        )

    /** 5 條規劃路線. */
    val plans: List<PathRecord> =
        listOf(
            plan("pln-north-west", "北峰西峰縱走", at(2026, 12, 16, 22, 3), planPart(seg("t1"), seg("t2", 0, 4), seg("t2", 4))),
            plan(
                "pln-shimen-main",
                "石門山接合歡主峰",
                at(2026, 12, 18, 20, 41),
                planPart(seg("t3", reversed = true), join(seg("r2", 0, 4, reversed = true), seg("r1", 13, 15)), seg("t5")),
            ),
            plan(
                "pln-river-import",
                "塔次基里溪溯溪",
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
            plan("pln-east-road", "小風口到合歡東峰", at(2026, 11, 30, 21, 50), planPart(seg("r1", 9, 17), seg("t4"))),
            plan("pln-small-qilai", "小奇萊來回", at(2026, 12, 19, 23, 8), planPart(seg("t5", 0, 4), seg("t6"), seg("t6", reversed = true), seg("t5", 0, 4, reversed = true))),
        )

    /** 原檔加本次新點. [continuing] 為 true 時為接續錄製, 包含原錄製軌跡的部分 (PES §8 的本次錄製). */
    fun liveRecording(continuing: Boolean): List<List<PathPoint>> =
        if (continuing) tracks.first { it.id == CONTINUING_TRACK_ID }.parts + listOf(liveNewPart) else listOf(liveNewPart)

    /** 本次錄製的照片 (照片檢視畫面以 Screen.CURRENT_RECORDING 指本次錄製). */
    val livePhotos: List<SamplePhoto> =
        photosAlong("live", liveNewPart, 0.35 to "步道旁的高山杜鵑", 0.8 to "回望武嶺")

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
                            customAlong(path(OUT_AND_BACK_TRACK_ID), 0.78, 2, "北峰山屋預定地營區"),
                        ),
                    removedAuto = setOf(ProfilePlaces.placeKey(placeOf("北峰水源"))),
                    nextId = 3,
                ),
            "pln-shimen-main" to PlaceEdits(custom = listOf(customAlong(path("pln-shimen-main"), 0.5, 1, "午餐點")), nextId = 2),
            CONTINUING_TRACK_ID to PlaceEdits(custom = listOf(customAlong(path(CONTINUING_TRACK_ID), 0.4, 1, "第一晚紮營地")), nextId = 2),
        )
    }

    /** 全部範例路線, 錄製軌跡在前. */
    val paths: List<PathRecord> = tracks + plans

    private val ridgeImport = planPart(seg("t7"))

    /** GPX 檔內超過 50 字的名稱, 匯入時只預填前 50 字 (PES §6.4). */
    private const val LONG_GPX_NAME =
        "二〇二五年秋季合歡山區步道踏查計畫第三梯次北峰石門山稜線段路線規劃與現地記錄合併版本最終修訂稿含補充說明"

    /** 匯入 GPX 時可選的範例檔案. */
    val importableGpx: List<GpxSample> =
        listOf(
            GpxSample(
                "合歡東峰_20251102.gpx",
                "合歡東峰 2025-11-02",
                track(
                    "imp-east",
                    "合歡東峰 2025-11-02",
                    listOf(walk(at(2025, 11, 2, 9, 0), 21, Leg(join(seg("r1", 15, 17), seg("t4")), restMin = 20), Leg(seg("t4", reversed = true)))),
                    imported = true,
                    importedAt = NOW,
                ),
            ),
            GpxSample(
                "shimen_north_ridge.gpx",
                null,
                plan(
                    "imp-ridge",
                    "shimen_north_ridge",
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
                plan("imp-long", LONG_GPX_NAME.take(50), NOW, planPart(seg("t7", 0, 4)), imported = true),
            ),
        )

    /** 地點搜尋的範例地點, 約 30 筆, 涵蓋 PES 表 4-6 的 11 個類別. 海拔取自假地圖的地形. */
    val places: List<Place> =
        listOf(
            place("合歡北峰", PlaceCategory.PEAK, 1200, 4900),
            place("石門山", PlaceCategory.PEAK, 3300, 3750),
            place("合歡東峰", PlaceCategory.PEAK, 4750, 2900),
            place("合歡主峰", PlaceCategory.PEAK, 2500, 1500),
            place("小奇萊", PlaceCategory.PEAK, 4900, 900),
            place("合歡西峰", PlaceCategory.PEAK, 100, 5950),
            place("石門山北峰", PlaceCategory.PEAK, 3500, 4150),
            place("合歡尖山", PlaceCategory.PEAK, 3650, 2800),
            place("武嶺", PlaceCategory.SADDLE, 3400, 2550),
            place("北峰西峰鞍部", PlaceCategory.SADDLE, 650, 5400),
            place("石門山鞍部", PlaceCategory.SADDLE, 2650, 4230),
            place("合歡北峰登山口", PlaceCategory.TRAILHEAD, 1700, 3850),
            place("石門山登山口", PlaceCategory.TRAILHEAD, 3800, 3300),
            place("合歡東峰登山口", PlaceCategory.TRAILHEAD, 4000, 2250),
            place("合歡主峰登山口", PlaceCategory.TRAILHEAD, 3420, 2580),
            place("小奇萊步道口", PlaceCategory.TRAILHEAD, 2900, 1950),
            place("塔次基里溪谷", PlaceCategory.VALLEY, 1150, 2900),
            place("合歡溪谷", PlaceCategory.VALLEY, 5100, 5400),
            place("塔次基里瀑布", PlaceCategory.WATERFALL, 1000, 2000),
            place("東峰溪瀑布", PlaceCategory.WATERFALL, 5650, 3000),
            place("北峰水源", PlaceCategory.SPRING, 1500, 4350),
            place("東峰湧泉", PlaceCategory.SPRING, 5600, 3300),
            place("合歡溫泉", PlaceCategory.HOT_SPRING, 300, 2250),
            place("合歡泥火山", PlaceCategory.MUD_VOLCANO, 5800, 600),
            place("松雪樓", PlaceCategory.ATTRACTION, 3980, 2200, withEle = false),
            place("合歡山國家森林遊樂區", PlaceCategory.ATTRACTION, 3700, 2350, withEle = false),
            place("武嶺觀景台", PlaceCategory.VIEWPOINT, 3420, 2520),
            place("北峰觀景點", PlaceCategory.VIEWPOINT, 1260, 4800),
            place("石門山觀景台", PlaceCategory.VIEWPOINT, 3330, 3720),
            place("合歡山舊哨所遺址", PlaceCategory.RUIN, 2300, 3400, withEle = false),
            place("昆陽駐在所遺址", PlaceCategory.RUIN, 4300, 3700, withEle = false),
        )

    private fun place(
        name: String,
        category: PlaceCategory,
        x: Int,
        y: Int,
        withEle: Boolean = true,
    ): Place {
        val p = MapPoint(x.toDouble(), y.toDouble())
        return Place(
            name = name,
            category = category,
            at = p,
            ele = if (withEle) FakeMap.elevation(p)?.toInt() else null,
            district = if (x < 3500) "南投縣仁愛鄉" else "花蓮縣秀林鄉",
        )
    }

    /** "有無法讀取的檔案" 變化中, 檔案管理畫面顯示的無法讀取檔案數. */
    const val UNREADABLE_FILE_COUNT = 2
}

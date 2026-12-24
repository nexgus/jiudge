package io.github.nexgus.jiudge.core.routing

import btools.router.OsmNodeNamed
import btools.router.OsmTrack
import btools.router.RoutingContext
import btools.router.RoutingEngine
import io.github.nexgus.jiudge.core.storage.ErrorCode
import org.mapsforge.core.model.LatLong
import java.io.File

/** BRouter 的一次計算. [run] 阻塞至結束, [terminate] 可由其他執行緒呼叫. */
internal interface RoutingRun {
    /** 超過 [timeLimitMs] 時中止. 失敗以 [errorMessage] 表示, 不拋出. */
    fun run(timeLimitMs: Long)

    fun terminate()

    val terminated: Boolean
    val errorMessage: String?

    /** 路網上的路線, 失敗時為 null. */
    val line: RoadLine?
}

/**
 * 路網上的路線.
 *
 * @property points 至少一點.
 * @property tough 相鄰兩點之間是否為艱難路線, 比 [points] 少一個.
 */
internal class RoadLine(
    val points: List<LatLong>,
    val tough: List<Boolean>,
)

internal fun interface RoutingRunFactory {
    /** 解析 [profile] 與同一資料夾中的 lookups.dat, 失敗時拋出. */
    fun create(
        from: LatLong,
        to: LatLong,
        profile: File,
        segmentDir: File,
    ): RoutingRun
}

private const val SCALE = 1_000_000.0
private const val LON_OFFSET = 180.0
private const val LAT_OFFSET = 90.0

// OsmTrack.aggregateMessages 的欄位, 即該路段最後一點的經度與緯度 (百萬分之一度), 以及路的標籤.
private const val MESSAGE_LON = 0
private const val MESSAGE_LAT = 1
private const val MESSAGE_TAGS = 9

private val TOUGH_TAGS =
    setOf(
        "trail_visibility=bad",
        "trail_visibility=horrible",
        "trail_visibility=no",
        "sac_scale=demanding_alpine_hiking",
        "sac_scale=difficult_alpine_hiking",
    )

internal class BRouterRun(
    from: LatLong,
    to: LatLong,
    profile: File,
    segmentDir: File,
) : RoutingRun {
    private val engine =
        RoutingEngine(
            null,
            null,
            segmentDir,
            mutableListOf(waypoint("from", from), waypoint("to", to)),
            RoutingContext().apply { localFunction = profile.absolutePath },
        ).apply { quite = true }

    override fun run(timeLimitMs: Long) = engine.doRun(timeLimitMs)

    override fun terminate() = engine.terminate()

    override val terminated: Boolean get() = engine.isTerminated
    override val errorMessage: String? get() = engine.errorMessage

    override val line: RoadLine?
        get() {
            val track = engine.foundTrack?.takeIf { it.nodes.isNotEmpty() } ?: return null
            return RoadLine(
                track.nodes.map { LatLong(it.iLat / SCALE - LAT_OFFSET, it.iLon / SCALE - LON_OFFSET) },
                toughParts(track),
            )
        }

    /** BRouter 以標籤相同的連續路段為單位提供標籤, 每個路段以其最後一點的座標表示. */
    private fun toughParts(track: OsmTrack): List<Boolean> {
        val nodes = track.nodes
        val tough = mutableListOf<Boolean>()
        for (message in track.aggregateMessages()) {
            val fields = message.split('\t')
            val lon = fields[MESSAGE_LON].toInt() + (LON_OFFSET * SCALE).toInt()
            val lat = fields[MESSAGE_LAT].toInt() + (LAT_OFFSET * SCALE).toInt()
            val end = (tough.size..nodes.lastIndex).firstOrNull { nodes[it].iLon == lon && nodes[it].iLat == lat } ?: break
            val isTough = isTough(fields[MESSAGE_TAGS])
            while (tough.size < end) tough += isTough
        }
        // 無從得知的部分視為艱難路線, 使路線不致在不告知的情形下經過它.
        while (tough.size < nodes.lastIndex) tough += true
        return tough
    }

    private fun waypoint(
        name: String,
        at: LatLong,
    ) = OsmNodeNamed().also {
        it.name = name
        it.ilon = ((at.longitude + LON_OFFSET) * SCALE + 0.5).toInt()
        it.ilat = ((at.latitude + LAT_OFFSET) * SCALE + 0.5).toInt()
    }
}

/** [tags] 為以空白分隔的標籤. 判定的標籤須與 hiking-mountain.brf 的 `is_tough` 及地圖樣式的艱難路線一致 (PIS §5.3). */
internal fun isTough(tags: String): Boolean = tags.split(' ').any { it in TOUGH_TAGS }

// BRouter 1.7.9 的失敗只以文字表示. 以下為路網資料檔無法讀取時的文字, 出自 btools.mapaccess 的
// NodesCache, PhysicalFile 與 OsmFile. "checkum" 為原文的拼法.
private val UNREADABLE_MESSAGES =
    listOf(
        "segment directory ",
        "error reading datafile ",
        "file of size ",
        "checksum error",
        "checkum error",
        "old, unsupported data-format",
        "lookup version mismatch",
    )
private val MISSING_DATAFILE = Regex("""datafile (\S+) not found""")

// RoutingEngine: 航點的搜尋範圍內沒有任何路.
private const val NOT_MAPPED = "position not mapped in existing datafile"

/**
 * 計算結束後的錯誤代碼, 成功時為 null. 被中止的計算不在此判定.
 *
 * @param message BRouter 的錯誤訊息.
 * @param segments 地圖資料清單中的路網資料檔名. 清單以外的檔案不存在表示該處沒有路網資料, 不是資料損毀.
 */
internal fun failureOf(
    message: String?,
    hasTrack: Boolean,
    elapsedMs: Long,
    timeLimitMs: Long,
    segments: Set<String>,
): ErrorCode? {
    if (message == null && hasTrack) return null
    val text = message.orEmpty()
    val missing = MISSING_DATAFILE.find(text)?.groupValues?.get(1)
    return when {
        missing != null -> if (missing in segments) ErrorCode.ROUTING_UNREADABLE else ErrorCode.NO_ROAD_NEARBY
        UNREADABLE_MESSAGES.any { it in text } -> ErrorCode.ROUTING_UNREADABLE
        // 以耗時判定, 不依賴逾時的文字.
        elapsedMs >= timeLimitMs -> ErrorCode.ROUTE_TIMEOUT
        NOT_MAPPED in text -> ErrorCode.NO_ROAD_NEARBY
        else -> ErrorCode.ROUTE_NOT_FOUND
    }
}

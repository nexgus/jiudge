package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.RecordingId
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.mapsforge.core.model.LatLong
import java.io.BufferedReader
import java.io.Reader
import java.io.Writer

/**
 * 路線檔案格式的讀取與序列化 (PIS §2.1). 規劃草稿與錄製暫存檔使用同一種格式, 只有檔頭的必填欄位不同.
 *
 * 不能解析的行一律捨棄. 只有底層串流的讀寫錯誤會拋出.
 */
object TraceCodec {
    const val VERSION = 3

    /**
     * 檔頭 (PIS 表 2-1). 檔案中沒有的欄位為 null.
     *
     * [startedAt] 與 [sourcePoints] 只用於錄製暫存檔 (表 2-3), [source] 另用於規劃草稿 (表 2-4).
     */
    data class Header(
        val name: String?,
        val createdAt: Long? = null,
        val origin: String? = null,
        val recId: String? = null,
        val rev: String? = null,
        val startedAt: Long? = null,
        val source: String? = null,
        val sourcePoints: Int? = null,
        val version: Int = VERSION,
    )

    /** 紀錄 (PIS 表 2-2). */
    sealed interface Record {
        data class Waypoint(
            val index: Int,
            val at: LatLong,
        ) : Record

        data class Segment(
            val index: Int,
            val segment: PlanSegment,
        ) : Record

        data class Point(
            val point: TrackPoint,
        ) : Record

        /** 一個錄製區段的開始. */
        data object Section : Record

        /** 目前的錄製區段暫停或結束. */
        data class SectionEnd(
            val timeMs: Long,
        ) : Record

        data class Photo(
            val file: String,
            val takenAt: Long,
        ) : Record

        data class Added(
            val place: AddedPlace,
        ) : Record

        data class Hidden(
            val place: HiddenPlace,
        ) : Record

        /** 錄製暫存檔已寫成路線檔案 (PIS §2.2). 列為已知的種類, 使它不會隨未知的紀錄寫入路線檔案. */
        data class Commit(
            val file: String,
            val rev: String,
        ) : Record

        /** 未知種類的紀錄的原文. */
        data class Unknown(
            val text: String,
        ) : Record
    }

    data class Parsed(
        val header: Header,
        val records: List<Record>,
    )

    /** 路線檔案的檔頭與紀錄. 檔頭無效 (PIS §2.1.3) 時為 null. */
    fun read(input: Reader): Parsed? = readUnfinished(input)?.takeIf { it.header.name != null && it.header.createdAt != null }

    /** 規劃草稿或錄製暫存檔的檔頭與紀錄. 只要求格式版本有效, 其餘的必填欄位由呼叫者檢查. */
    fun readUnfinished(input: Reader): Parsed? {
        val lines = BufferedReader(input).lineSequence().iterator()
        val header = firstObject(lines)?.let(::headerOf) ?: return null
        return Parsed(header, lines.asSequence().mapNotNull(::recordOf).toList())
    }

    /** 只讀取檔頭. 格式版本無效時為 null. */
    internal fun readHeader(input: Reader): Header? = firstObject(BufferedReader(input).lineSequence().iterator())?.let(::headerOf)

    /** 檔頭的錄製識別碼, 不論檔案的其餘部分能否讀取. */
    internal fun readRecordingId(input: Reader): String? =
        firstObject(BufferedReader(input).lineSequence().iterator())?.let(::recordingIdOf)

    fun write(
        out: Writer,
        header: Header,
        records: List<Record>,
    ) {
        out.append(headerLine(header)).append('\n')
        for (record in records) out.append(line(record)).append('\n')
        out.flush()
    }

    /** [record] 寫成的一行, 不含換行. */
    fun line(record: Record): String =
        when (record) {
            is Record.Waypoint -> json("wpt").put("i", record.index).putAt(record.at).toString()
            is Record.Segment -> segmentLine(record)
            is Record.Point -> pointLine(record.point)
            Record.Section -> json("sec").toString()
            is Record.SectionEnd -> json("end").put("t", record.timeMs).toString()
            is Record.Photo -> json("photo").put("file", record.file).put("t", record.takenAt).toString()
            is Record.Added -> addedLine(record.place)
            is Record.Hidden -> hiddenLine(record.place)
            is Record.Commit -> json("commit").put("file", record.file).put("rev", record.rev).toString()
            is Record.Unknown -> record.text
        }

    private fun firstObject(lines: Iterator<String>): JSONObject? {
        while (lines.hasNext()) parse(lines.next())?.let { return it }
        return null
    }

    private fun parse(line: String): JSONObject? =
        try {
            JSONObject(line)
        } catch (_: JSONException) {
            null
        }

    private fun headerOf(json: JSONObject): Header? {
        val version = json.int("v")?.takeIf { it in 1..VERSION } ?: return null
        return Header(
            name = json.text("name"),
            createdAt = json.long("createdAt")?.takeIf { it > 0 },
            origin = json.text("origin"),
            recId = recordingIdOf(json),
            rev = json.text("rev"),
            startedAt = json.long("startedAt"),
            source = json.text("source"),
            sourcePoints = json.int("sourcePoints"),
            version = version,
        )
    }

    // 識別碼用於組成要刪除的資料夾的路徑, 因此不接受其他格式的文字.
    private fun recordingIdOf(json: JSONObject): String? = json.text("recId")?.takeIf(RecordingId::isValid)

    private fun headerLine(header: Header): String =
        JSONObject()
            .put("v", VERSION)
            .putOpt("name", header.name)
            .putOpt("createdAt", header.createdAt)
            .putOpt("origin", header.origin)
            .putOpt("recId", header.recId)
            .putOpt("rev", header.rev)
            .putOpt("startedAt", header.startedAt)
            .putOpt("source", header.source)
            .putOpt("sourcePoints", header.sourcePoints)
            .toString()

    private fun recordOf(line: String): Record? {
        val json = parse(line) ?: return null
        return when (json.text("k")) {
            "wpt" -> Record.Waypoint(json.index() ?: return null, json.at() ?: return null)
            "seg" -> segmentOf(json)
            "pt" -> pointOf(json)
            "sec" -> Record.Section
            "end" -> Record.SectionEnd(json.long("t") ?: return null)
            "photo" -> Record.Photo(json.text("file")?.takeIf(::isPlainName) ?: return null, json.long("t") ?: return null)
            "place" -> addedOf(json)
            "hide" ->
                Record.Hidden(
                    HiddenPlace(json.text("name") ?: return null, json.text("kind") ?: return null, json.at() ?: return null),
                )
            "commit" -> Record.Commit(json.text("file") ?: return null, json.text("rev") ?: return null)
            else -> Record.Unknown(line.trim())
        }
    }

    private fun segmentOf(json: JSONObject): Record? {
        val index = json.index() ?: return null
        val array = json.opt("pts") as? JSONArray ?: return null
        val points =
            (0 until array.length()).map { i ->
                val pair = array.opt(i) as? JSONArray ?: return null
                latLong(pair.opt(0).finite(), pair.opt(1).finite()) ?: return null
            }
        if (points.size < 2) return null
        // 不明的來源同樣視為匯入, 使無法重新計算的路段不會在編輯時被移除.
        val imported = !json.text("origin").isNullOrEmpty()
        return Record.Segment(index, PlanSegment(points, imported, gap = json.opt("gap") == true))
    }

    private fun segmentLine(record: Record.Segment): String {
        val points = JSONArray()
        for (p in record.segment.points) points.put(JSONArray().put(rounded(p.latitude)).put(rounded(p.longitude)))
        val json = json("seg").put("i", record.index).put("pts", points)
        if (record.segment.imported) json.put("origin", SavedPath.ORIGIN_IMPORT)
        if (record.segment.gap) json.put("gap", true)
        return json.toString()
    }

    private fun pointOf(json: JSONObject): Record? {
        val at = json.at() ?: return null
        return Record.Point(TrackPoint(at.latitude, at.longitude, json.long("t") ?: return null, json.text("src") == NETWORK))
    }

    private fun pointLine(point: TrackPoint): String {
        val json = json("pt").put("lat", rounded(point.lat)).put("lon", rounded(point.lon)).put("t", point.timeMs)
        if (point.network) json.put("src", NETWORK)
        return json.toString()
    }

    private fun addedOf(json: JSONObject): Record? =
        Record.Added(
            AddedPlace(
                id = json.text("id") ?: return null,
                name = json.text("name") ?: return null,
                at = json.at() ?: return null,
                distanceM = json.opt("d").finite() ?: return null,
            ),
        )

    private fun addedLine(place: AddedPlace): String =
        json("place")
            .put("id", place.id)
            .put("name", place.name)
            .putAt(place.at)
            .put("d", place.distanceM)
            .toString()

    private fun hiddenLine(place: HiddenPlace): String =
        json("hide")
            .put("name", place.name)
            .put("kind", place.kind)
            .putAt(place.at)
            .toString()

    private fun json(kind: String): JSONObject = JSONObject().put("k", kind)

    private fun JSONObject.putAt(at: LatLong): JSONObject = put("lat", rounded(at.latitude)).put("lon", rounded(at.longitude))

    private fun JSONObject.at(): LatLong? = latLong(opt("lat").finite(), opt("lon").finite())

    /** 超出值域的座標視為缺少, 因為 [LatLong] 不接受它們. */
    private fun latLong(
        lat: Double?,
        lon: Double?,
    ): LatLong? = if (lat != null && lon != null && isValidPosition(lat, lon)) LatLong(lat, lon) else null

    private fun JSONObject.text(key: String): String? = opt(key) as? String

    private fun JSONObject.long(key: String): Long? = (opt(key) as? Number)?.toLong()

    private fun JSONObject.int(key: String): Int? = (opt(key) as? Number)?.toInt()

    private fun JSONObject.index(): Int? = int("i")?.takeIf { it >= 0 }

    private fun Any?.finite(): Double? = (this as? Number)?.toDouble()?.takeIf { it.isFinite() }

    /** 檔名用於組成要讀取與刪除的路徑, 因此不得指向其他資料夾. */
    private fun isPlainName(name: String): Boolean = name.isNotEmpty() && '/' !in name && !name.startsWith(".")

    private fun rounded(degrees: Double): Double = Math.round(degrees * COORDINATE_SCALE) / COORDINATE_SCALE

    private const val NETWORK = "net"

    /** 經緯度寫入小數 7 位. */
    private const val COORDINATE_SCALE = 1e7
}

internal fun isValidPosition(
    lat: Double,
    lon: Double,
): Boolean = lat in -90.0..90.0 && lon in -180.0..180.0

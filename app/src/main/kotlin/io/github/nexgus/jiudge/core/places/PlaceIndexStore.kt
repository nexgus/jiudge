package io.github.nexgus.jiudge.core.places

import io.github.nexgus.jiudge.core.storage.SafeWrite
import org.mapsforge.core.model.LatLong
import java.io.File
import java.io.IOException

/** 地點索引檔的讀寫 (PIS §2.6). */
object PlaceIndexStore {
    private const val MAGIC = "#jiudge-places"
    private const val VERSION = "3"
    private const val COLUMNS = 6

    /** 建立索引所用底圖的大小與修改時刻. */
    data class Stamp(
        val mapSize: Long,
        val mapMtime: Long,
    )

    fun stampOf(basemap: File): Stamp = Stamp(basemap.length(), basemap.lastModified())

    /** 失敗時拋出, 原有的檔案維持原狀. */
    fun write(
        file: File,
        stamp: Stamp,
        places: List<Place>,
    ) = SafeWrite.write(file) { out ->
        val writer = out.bufferedWriter()
        writer.appendLine(header(stamp, places.size))
        for (place in places) {
            val columns =
                listOf(
                    clean(place.name),
                    place.kind,
                    place.elevationM?.toString().orEmpty(),
                    place.at.latitude.toString(),
                    place.at.longitude.toString(),
                    place.near?.let(::clean).orEmpty(),
                )
            writer.appendLine(columns.joinToString("\t"))
        }
        writer.flush()
    }

    /** [file] 中以 [stamp] 的底圖建立的地點. 依 PIS §2.6 視為不存在, 或無法讀取時為 null. */
    fun read(
        file: File,
        stamp: Stamp,
    ): List<Place>? =
        try {
            if (file.isFile) file.useLines { parse(it.iterator(), stamp) } else null
        } catch (_: IOException) {
            null
        }

    private fun header(
        stamp: Stamp,
        count: Int,
    ): String = listOf(MAGIC, VERSION, "mapSize=${stamp.mapSize}", "mapMtime=${stamp.mapMtime}", "count=$count").joinToString("\t")

    private fun parse(
        lines: Iterator<String>,
        stamp: Stamp,
    ): List<Place>? {
        if (!lines.hasNext()) return null
        val first = lines.next()
        val count = first.substringAfterLast("\tcount=", "").toIntOrNull() ?: return null
        if (first != header(stamp, count)) return null
        val places = ArrayList<Place>()
        while (lines.hasNext()) places += parsePlace(lines.next()) ?: return null
        return places.takeIf { it.size == count }
    }

    private fun parsePlace(line: String): Place? {
        val columns = line.split('\t')
        if (columns.size != COLUMNS) return null
        val (name, kind, elevation) = columns
        val latitude = columns[3].toDoubleOrNull() ?: return null
        val longitude = columns[4].toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || PlaceKind.fromCode(kind) == null) return null
        return Place(
            name = name,
            kind = kind,
            elevationM = if (elevation.isEmpty()) null else elevation.toIntOrNull() ?: return null,
            at = LatLong(latitude, longitude),
            near = columns[5].ifEmpty { null },
        )
    }

    private fun clean(text: String): String = text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
}

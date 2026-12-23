package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.StringReader
import java.nio.charset.Charset
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import javax.xml.parsers.SAXParserFactory

/**
 * GPX 檔的內容. [name] 依 PIS 表 4-7 的順位, 皆沒有時為 null.
 * [parts] 為各 `trkseg` 與 `rte` 的點, 依檔案中的順序, 不含沒有任何點者.
 */
data class GpxContent(
    val name: String?,
    val parts: List<List<GpxPoint>>,
)

/** [timeMs] 在該點沒有時間或時間無法解析時為 null. */
data class GpxPoint(
    val lat: Double,
    val lon: Double,
    val timeMs: Long?,
)

/** 以串流解析 GPX 1.0 與 1.1 (PIS §4.4). 不檢查命名空間, 元素以本地名稱比對. */
object GpxImporter {
    private val TIME: DateTimeFormatter =
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .append(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .appendPattern("[XXX][XX][X]")
            .toFormatter(Locale.ROOT)

    private const val DECLARATION_BYTES = 256
    private val DECLARED_ENCODING = Regex("""^<\?xml[^>]*\sencoding\s*=\s*["']([\w.:-]+)["']""")
    private val PARSER_CHARSETS =
        setOf(Charsets.UTF_8, Charsets.UTF_16, Charsets.UTF_16BE, Charsets.UTF_16LE, Charsets.ISO_8859_1, Charsets.US_ASCII)

    /**
     * 失敗時拋出 GPX_INVALID, 或點數不足 2 點的 GPX_TOO_FEW_POINTS. [input] 讀取失敗時為 SOURCE_UNREADABLE,
     * 但它拋出的 [JiudgeException] 原樣拋出.
     */
    fun parse(input: InputStream): GpxContent {
        val handler = GpxHandler()
        // 不處理命名空間, 使用了未宣告的前綴的檔案因此仍可匯入.
        val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = false }.newSAXParser()
        try {
            parser.parse(inputSource(SourceStream(input).buffered()), handler)
        } catch (e: SourceException) {
            val cause = e.cause
            throw cause as? JiudgeException ?: JiudgeException(ErrorCode.SOURCE_UNREADABLE, cause)
        } catch (e: SAXException) {
            throw JiudgeException(ErrorCode.GPX_INVALID, e)
        } catch (e: IOException) {
            // 解析器以 IOException 表示文字編碼的錯誤.
            throw JiudgeException(ErrorCode.GPX_INVALID, e)
        }
        val content = handler.content()
        if (content.parts.sumOf { it.size } < 2) throw JiudgeException(ErrorCode.GPX_TOO_FEW_POINTS)
        return content
    }

    /**
     * 宣告的文字編碼不是 XML 解析器必定支援者時 (例如 Big5), 先行解碼, 因為 Android 的解析器只支援少數幾種.
     * 沒有宣告或不認得的編碼交由解析器判定.
     */
    private fun inputSource(input: BufferedInputStream): InputSource {
        input.mark(DECLARATION_BYTES)
        val start = ByteArray(DECLARATION_BYTES)
        var length = 0
        while (length < start.size) {
            val count = input.read(start, length, start.size - length)
            if (count < 0) break
            length += count
        }
        input.reset()
        val name = DECLARED_ENCODING.find(String(start, 0, length, Charsets.ISO_8859_1))?.groupValues?.get(1)
        val charset = name?.let { runCatching { Charset.forName(it) }.getOrNull() }
        return if (charset == null || charset in PARSER_CHARSETS) InputSource(input) else InputSource(input.reader(charset))
    }

    /** ISO 8601 的時刻. 不帶時區者視為 UTC, 無法解析時為 null. */
    internal fun parseTime(text: String): Long? =
        try {
            when (val time = TIME.parseBest(text.trim(), OffsetDateTime::from, LocalDateTime::from)) {
                is OffsetDateTime -> time.toInstant()
                else -> (time as LocalDateTime).toInstant(ZoneOffset.UTC)
            }.toEpochMilli()
        } catch (_: DateTimeException) {
            null
        } catch (_: ArithmeticException) {
            null
        }

    private class SourceException(
        override val cause: IOException,
    ) : IOException(cause)

    /** 標明來源本身的讀取錯誤, 使它與解析器的錯誤可以區分. */
    private class SourceStream(
        input: InputStream,
    ) : FilterInputStream(input) {
        override fun read(): Int = guard { super.read() }

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int = guard { super.read(buffer, offset, length) }

        private inline fun guard(read: () -> Int): Int =
            try {
                read()
            } catch (e: IOException) {
                throw SourceException(e)
            }
    }
}

private class GpxHandler : DefaultHandler() {
    private val open = ArrayDeque<String>()
    private val parts = mutableListOf<List<GpxPoint>>()
    private var part: MutableList<GpxPoint>? = null
    private var point: GpxPoint? = null

    /** 正在讀取的文字, 不需要該元素的文字時為 null. */
    private var text: StringBuilder? = null

    private var trackSeen = false
    private var trackName: String? = null
    private var metadataName: String? = null
    private var rootName: String? = null

    fun content(): GpxContent = GpxContent(trackName ?: metadataName ?: rootName, parts)

    override fun startElement(
        uri: String?,
        localName: String?,
        qName: String?,
        attributes: Attributes,
    ) {
        val name = local(localName, qName)
        val parent = open.lastOrNull()
        if (parent == null && name != "gpx") throw SAXException("root element is $name")
        when (name) {
            "trkseg" -> if (parent == "trk") part = mutableListOf()
            "rte" -> if (parent == "gpx") part = mutableListOf()
            "trkpt" -> if (parent == "trkseg") point = pointOf(attributes)
            "rtept" -> if (parent == "rte") point = pointOf(attributes)
            "time" -> if (point != null && (parent == "trkpt" || parent == "rtept")) text = StringBuilder()
            "name" -> if ((parent == "trk" && !trackSeen) || parent == "metadata" || parent == "gpx") text = StringBuilder()
        }
        open.addLast(name)
    }

    override fun characters(
        chars: CharArray,
        start: Int,
        length: Int,
    ) {
        text?.append(chars, start, length)
    }

    override fun endElement(
        uri: String?,
        localName: String?,
        qName: String?,
    ) {
        val name = open.removeLast()
        val parent = open.lastOrNull()
        when (name) {
            "trk" -> trackSeen = true
            "trkseg", "rte" -> {
                part?.takeIf { it.isNotEmpty() }?.let { parts += it }
                part = null
            }
            "trkpt", "rtept" -> {
                point?.let { part?.add(it) }
                point = null
            }
            "time" -> text?.let { point = point?.copy(timeMs = GpxImporter.parseTime(it.toString())) }
            "name" -> text?.let { nameRead(parent, PathName.trim(it.toString()).ifEmpty { null }) }
        }
        if (name == "time" || name == "name") text = null
    }

    /** 外部的 DTD 與實體一律視為空的, 使匯入不會連線網路或讀取其他檔案. */
    override fun resolveEntity(
        publicId: String?,
        systemId: String?,
    ): InputSource = InputSource(StringReader(""))

    private fun nameRead(
        parent: String?,
        name: String?,
    ) {
        when (parent) {
            "trk" -> trackName = trackName ?: name
            "metadata" -> metadataName = metadataName ?: name
            "gpx" -> rootName = rootName ?: name
        }
    }

    private fun pointOf(attributes: Attributes): GpxPoint? {
        val lat = attributes.getValue("lat")?.toDoubleOrNull() ?: return null
        val lon = attributes.getValue("lon")?.toDoubleOrNull() ?: return null
        return if (isValidPosition(lat, lon)) GpxPoint(lat, lon, null) else null
    }

    private fun local(
        localName: String?,
        qName: String?,
    ): String = (localName.orEmpty().ifEmpty { qName.orEmpty() }).substringAfter(':')
}

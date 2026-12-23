package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import io.github.nexgus.jiudge.core.storage.PathKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.InputStream

class GpxImporterTest {
    private fun gpx(
        body: String,
        root: String = """<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">""",
    ) = """<?xml version="1.0" encoding="UTF-8"?>$root$body</gpx>"""

    private fun pt(
        lat: Double,
        time: String? = null,
        element: String = "trkpt",
    ) = """<$element lat="$lat" lon="121.0">${if (time == null) "" else "<time>$time</time>"}</$element>"""

    private fun seg(vararg points: String) = "<trkseg>${points.joinToString("")}</trkseg>"

    private val two = seg(pt(1.0), pt(2.0))

    private fun parse(xml: String) = GpxImporter.parse(xml.byteInputStream())

    private fun lats(content: GpxContent) = content.parts.map { part -> part.map { it.lat } }

    private fun assertFails(
        code: ErrorCode,
        block: () -> Unit,
    ) = assertEquals(code, assertThrows(JiudgeException::class.java, block).code)

    @Test
    fun `tracks and routes become parts in document order and waypoints are ignored`() {
        val xml =
            gpx(
                """<wpt lat="9" lon="9"><name>W</name></wpt>""" +
                    "<rte><name>R</name>${pt(5.0, element = "rtept")}${pt(6.0, element = "rtept")}</rte>" +
                    "<trk>$two${seg()}${seg(pt(3.0))}</trk><trk>${seg(pt(4.0))}</trk>",
            )
        val content = parse(xml)
        assertEquals(listOf(listOf(5.0, 6.0), listOf(1.0, 2.0), listOf(3.0), listOf(4.0)), lats(content))
        assertNull(content.name)
    }

    @Test
    fun `version 1_0, no namespace and undeclared prefixes are accepted`() {
        assertEquals(1, parse(gpx("<trk>$two</trk>", """<gpx version="1.0" xmlns="http://www.topografix.com/GPX/1/0">""")).parts.size)
        assertEquals(1, parse(gpx("<trk>$two</trk>", "<gpx>")).parts.size)
        val prefixed =
            """<g:gpx><g:trk><g:trkseg><g:trkpt lat="1" lon="1"><x:hr>9</x:hr></g:trkpt>""" +
                """<g:trkpt lat="2" lon="1"/></g:trkseg></g:trk></g:gpx>"""
        assertEquals(listOf(listOf(1.0, 2.0)), lats(parse(prefixed)))
    }

    @Test
    fun `points with a missing, unparsable or impossible position are dropped`() {
        val bad = listOf("""lat="1"""", """lat="x" lon="1"""", """lat="NaN" lon="1"""", """lat="90.1" lon="1"""", """lat="1" lon="-181"""")
        val points = bad.map { "<trkpt $it/>" }.toTypedArray()
        assertEquals(listOf(listOf(1.0, 90.0)), lats(parse(gpx("<trk>${seg(pt(1.0), *points, pt(90.0))}</trk>"))))
    }

    @Test
    fun `times accept offsets, fractions and no zone`() {
        val expected = 1_782_887_362_000L
        for (text in listOf(
            "2026-07-01T06:29:22Z",
            " 2026-07-01T14:29:22+08:00\n",
            "2026-07-01T14:29:22+0800",
            "2026-07-01T14:29:22+08",
            "2026-07-01T06:29:22",
        )) {
            assertEquals(text, expected, GpxImporter.parseTime(text))
        }
        assertEquals(expected + 500, GpxImporter.parseTime("2026-07-01T06:29:22.500Z"))
        for (text in listOf("", "2026-07-01", "today", "2026-13-01T00:00:00Z")) assertNull(text, GpxImporter.parseTime(text))
    }

    @Test
    fun `only the time directly under a point is its time`() {
        val nested = """<trkpt lat="1" lon="1"><extensions><time>2026-07-01T06:29:22Z</time></extensions></trkpt>"""
        val content = parse(gpx("<metadata><time>2026-07-01T06:29:22Z</time></metadata><trk>${seg(nested, pt(2.0))}</trk>"))
        assertEquals(listOf(null, null), content.parts.single().map { it.timeMs })
    }

    @Test
    fun `the name comes from the first track, then metadata, then the root`() {
        val meta = "<metadata><name>M &amp; N</name><author><name>A</name></author></metadata>"
        val named = "<trk><name> T\u3000</name>$two</trk>"
        assertEquals("T", parse(gpx("<name>G</name>$meta$named")).name)
        assertEquals("M & N", parse(gpx("<name>G</name>$meta<trk><name> </name>$two</trk>$named")).name)
        assertEquals("M & N", parse(gpx("$meta<trk>$two</trk>$named")).name)
        assertEquals("G", parse(gpx("<name>G</name><trk>$two</trk>")).name)
    }

    @Test
    fun `files that are not gpx are invalid`() {
        val good = gpx("<trk>$two</trk>")
        for (text in listOf("", "text", "<kml/>", good.dropLast(3), good.replace("UTF-8", "no-such-encoding"))) {
            assertFails(ErrorCode.GPX_INVALID) { parse(text) }
        }
        val latin = good.replace("<trk>", "<trk><name>\u00e9</name>").toByteArray(Charsets.ISO_8859_1)
        assertFails(ErrorCode.GPX_INVALID) { GpxImporter.parse(latin.inputStream()) }
    }

    @Test
    fun `the encoding follows the declaration`() {
        val bytes = gpx("<trk><name>大屯山</name>$two</trk>").replace("UTF-8", "Big5").toByteArray(charset("Big5"))
        assertEquals("大屯山", GpxImporter.parse(bytes.inputStream()).name)
        val wide = gpx("<trk><name>大屯山</name>$two</trk>").replace("UTF-8", "UTF-16").toByteArray(Charsets.UTF_16)
        assertEquals("大屯山", GpxImporter.parse(wide.inputStream()).name)
    }

    @Test
    fun `external entities are not fetched`() {
        val text = gpx("<trk>$two</trk>").replace("?><gpx", """?><!DOCTYPE gpx SYSTEM "http://127.0.0.1:9/x.dtd"><gpx""")
        assertEquals(1, parse(text).parts.size)
    }

    @Test
    fun `fewer than two points in the whole file is too few`() {
        assertFails(ErrorCode.GPX_TOO_FEW_POINTS) { parse(gpx("<trk>${seg(pt(1.0))}</trk>")) }
        assertFails(ErrorCode.GPX_TOO_FEW_POINTS) { parse(gpx("")) }
        assertEquals(2, parse(gpx("<trk>${seg(pt(1.0))}${seg(pt(2.0))}</trk>")).parts.size)
    }

    @Test
    fun `a failing source is told apart and its own code is kept`() {
        fun failing(error: IOException) =
            object : InputStream() {
                override fun read(): Int = throw error
            }
        assertFails(ErrorCode.SOURCE_UNREADABLE) { GpxImporter.parse(failing(IOException())) }
        assertFails(ErrorCode.FILE_TOO_LARGE) { GpxImporter.parse(failing(JiudgeException(ErrorCode.FILE_TOO_LARGE))) }
    }

    private fun content(
        vararg parts: List<Pair<Double, Long?>>,
        name: String? = null,
    ) = GpxContent(name, parts.map { part -> part.map { (lat, time) -> GpxPoint(lat, 121.0, time) } })

    @Test
    fun `points with times that never decrease become a track, all kept`() {
        val path = content(listOf(1.0 to 5L, 1.0 to 5L), listOf(2.0 to 7L)).toSavedPath("a", 9)
        assertEquals(PathKind.TRACK, path.kind)
        assertEquals(listOf(listOf(5L, 5L), listOf(7L)), path.sections.map { s -> s.points.map { it.timeMs } })
        assertEquals(SavedPath.ORIGIN_IMPORT to 9L, path.origin to path.createdAt)
        assertTrue(path.sections.all { it.endedAt == null })
        assertNull(path.recId)
    }

    @Test
    fun `a missing time or one going back across parts makes a plan`() {
        assertEquals(PathKind.PLAN, content(listOf(1.0 to 5L, 2.0 to null)).toSavedPath("a", 9).kind)
        assertEquals(PathKind.PLAN, content(listOf(1.0 to 5L, 2.0 to 9L), listOf(3.0 to 8L, 4.0 to 10L)).toSavedPath("a", 9).kind)
    }

    @Test
    fun `a plan simplifies each part, drops single points and keeps the parts apart`() {
        val straight = (0..100).map { 24 + it / 10_000.0 to null }
        val path = content(listOf(1.0 to null), straight, listOf(25.0 to null, 25.1 to null)).toSavedPath("a", 9)
        assertEquals(listOf(2, 2), path.segments.map { it.points.size })
        assertEquals(listOf(false, true), path.segments.map { it.gap })
        assertTrue(path.segments.all { it.imported })
        assertEquals(listOf(24.0, 24.01, 25.0, 25.1), path.waypoints.map { it.latitude })
        assertEquals(path, pathOf(*written(path, "a").toTypedArray()))
    }

    @Test
    fun `deviations beyond three metres survive simplification`() {
        fun size(offsetM: Double) =
            GpxContent(null, listOf(listOf(0.0, offsetM, 0.0).mapIndexed { i, m -> GpxPoint(24 + i / 1000.0, 121 + m / 101_700, null) }))
                .toSavedPath("a", 9)
                .segments
                .single()
                .points.size
        assertEquals(2, size(2.8))
        assertEquals(3, size(3.2))
    }

    @Test
    fun `a plan left without any part has too few points`() {
        assertFails(ErrorCode.GPX_TOO_FEW_POINTS) { content(listOf(1.0 to null), listOf(2.0 to null)).toSavedPath("a", 9) }
    }

    @Test
    fun `the suggested name falls back to the file name and is cut to fifty`() {
        val nameless = content(listOf(1.0 to null))
        assertEquals("大屯.v2", nameless.suggestedName(" 大屯.v2.gpx"))
        assertEquals("route", nameless.suggestedName("route"))
        assertEquals("", nameless.suggestedName(null))
        assertEquals("山".repeat(50), nameless.copy(name = "山".repeat(60)).suggestedName("x.gpx"))
    }
}

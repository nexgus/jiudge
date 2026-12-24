package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.storage.PathKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class GpxExporterTest {
    private fun export(
        path: SavedPath,
        elevation: (Double, Double) -> Elevation = { _, _ -> Elevation.OutOfCoverage },
    ): String = ByteArrayOutputStream().also { GpxExporter.write(path, it, elevation) }.toString("UTF-8")

    private val gapped =
        plan(
            PlanSegment(listOf(ll(24.0, 121.0), ll(24.1, 121.0))),
            PlanSegment(listOf(ll(24.1, 121.0), ll(24.1, 121.1))),
            PlanSegment(listOf(ll(25.0, 121.0), ll(25.1, 121.0)), gap = true),
        ).copy(name = "A & <B> \"C\"\u0001", hidden = listOf(HiddenPlace("涼亭", "peak", ll(24.0, 121.0))))

    @Test
    fun `a plan writes one route per part without waypoints or places`() {
        val text = export(gapped)
        assertEquals(2, Regex("<rte>").findAll(text).count())
        assertEquals(5, Regex("<rtept ").findAll(text).count())
        assertFalse("<wpt" in text || "涼亭" in text || "<trk>" in text)
        assertTrue(text.startsWith("""<?xml version="1.0" encoding="UTF-8"?>"""))
        assertTrue("""<gpx version="1.1" creator="Jiudge" xmlns="http://www.topografix.com/GPX/1/1">""" in text)
        assertEquals(3, Regex(Regex.escape("<name>A &amp; &lt;B&gt; &quot;C&quot;</name>")).findAll(text).count())
        assertTrue("<time>2025-12-19T02:40:00Z</time></metadata>" in text)
    }

    @Test
    fun `a track writes one segment per section with times and no private data`() {
        val path = track(listOf(0, 1), listOf(5), recId = REC_ID, photos = listOf(PhotoMark("a.jpg", at(0), ll(24.0, 121.0))))
        val text = export(path.copy(sections = path.sections + TrackSection(listOf(TrackPoint(1.0, -0.5, CREATED + 9_120)))))
        assertEquals(1, Regex("<trk>").findAll(text).count())
        assertEquals(3, Regex("<trkseg>").findAll(text).count())
        assertTrue("""<trkpt lat="24.0001000" lon="121.0000000"><time>2025-12-19T02:40:01Z</time></trkpt>""" in text)
        assertTrue("""<trkpt lat="1.0000000" lon="-0.5000000"><time>2025-12-19T02:40:09.120Z</time></trkpt>""" in text)
        assertFalse(REC_ID in text || "a.jpg" in text)
    }

    @Test
    fun `elevation has one decimal, precedes the time and is omitted when unknown`() {
        val text =
            export(track(listOf(0, 1, 2))) { lat, _ ->
                when (lat) {
                    24.0 -> Elevation.Value(1234.56f)
                    24.0001 -> Elevation.Unreadable
                    else -> Elevation.OutOfCoverage
                }
            }
        assertTrue("<ele>1234.6</ele><time>" in text)
        assertEquals(1, Regex("<ele>").findAll(text).count())
    }

    @Test
    fun `importing an exported track gives the same points and sections`() {
        val path = track(listOf(0, 1, 7), listOf(20), listOf(30, 31)).copy(name = "晨")
        val content = GpxImporter.parse(export(path).byteInputStream())
        assertEquals("晨", content.name)
        assertEquals(path.sections, content.toSavedPath("晨", CREATED, PathKind.TRACK).sections)
    }

    @Test
    fun `times survive exporting and importing for either kind, and points without one stay without`() {
        val part = TrackSection(listOf(trackPoint(0), trackPoint(3).copy(timeMs = null), trackPoint(5).copy(timeMs = at(5) + 120)))
        for (kind in PathKind.entries) {
            val path = track().copy(kind = kind, sections = listOf(part, TrackSection(listOf(trackPoint(9)))))
            val text = export(path)
            assertEquals(3, Regex("<time>").findAll(text.substringAfter("</metadata>")).count())
            assertEquals(kind == PathKind.PLAN, "<rte>" in text)
            assertEquals(path.sections, GpxImporter.parse(text.byteInputStream()).toSavedPath("a", CREATED, kind).sections)
        }
    }

    @Test
    fun `importing an exported plan gives the same parts`() {
        val content = GpxImporter.parse(export(gapped).byteInputStream())
        assertEquals("A & <B> \"C\"", content.name)
        assertEquals(gapped.parts(), content.toSavedPath("a", CREATED, PathKind.PLAN).parts())
    }
}

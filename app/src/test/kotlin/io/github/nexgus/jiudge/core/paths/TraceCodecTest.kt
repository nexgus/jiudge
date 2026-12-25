package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.storage.AppPaths
import io.github.nexgus.jiudge.core.storage.LegacyFixture
import io.github.nexgus.jiudge.core.storage.LegacyRecording
import io.github.nexgus.jiudge.core.storage.PathKind
import io.github.nexgus.jiudge.core.storage.StorageRule
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.io.Reader
import java.io.StringWriter

class TraceCodecTest {
    @get:Rule
    val dirs = StorageRule()

    private val header = """{"v":3,"name":"上山","createdAt":$CREATED,"origin":"jiudge","rev":"0a1b2c3d"}"""
    private val oldHeader = """{"v":2,"name":"上山","createdAt":$CREATED,"app":"jiudge"}"""

    private fun seg(
        i: Int,
        from: Double,
        to: Double,
        extra: String = "",
    ) = """{"k":"seg","i":$i,"pts":[[$from,121.0],[$to,121.0]]$extra}"""

    private fun wpt(
        i: Int,
        lat: Double,
    ) = """{"k":"wpt","i":$i,"lat":$lat,"lon":121.0}"""

    private fun pt(second: Int) = """{"k":"pt","lat":24.0,"lon":121.0,"t":${at(second)}}"""

    @Test
    fun `a version 3 track keeps sections, ends, sources and photos`() {
        val path =
            pathOf(
                header.replace("\"rev\"", "\"recId\":\"20251219-104000-ab12\",\"rev\""),
                """{"k":"sec"}""",
                pt(0),
                """{"k":"pt","lat":24.1,"lon":121.0,"t":${at(10)},"src":"net"}""",
                """{"k":"photo","file":"a.jpg","t":${at(5)}}""",
                """{"k":"photo","file":"b.HEIC","t":${at(6)}}""",
                """{"k":"end","t":${at(12)}}""",
                """{"k":"sec"}""",
                """{"k":"sec"}""",
                pt(60),
                """{"k":"place","id":"0a1b2c3d","name":"涼亭","lat":24.05,"lon":121.0,"d":12.5}""",
                """{"k":"hide","name":"大屯山","kind":"peak","lat":24.06,"lon":121.0}""",
            )!!
        assertEquals(PathKind.TRACK, path.kind)
        // 用於連結照片複本的識別碼不再使用, 重新寫入時不寫出.
        assertFalse("recId" in written(path).first())
        assertEquals(listOf(at(12), null), path.sections.map { it.endedAt })
        assertEquals(listOf(listOf(false, true), listOf(false)), path.sections.map { s -> s.points.map { it.network } })
        assertEquals(listOf(photo("a.jpg", 5), photo("b.HEIC", 6)), path.photos)
        assertEquals(listOf(HiddenPlace("大屯山", "peak", ll(24.06, 121.0))), path.hidden)
        // 較早的版本寫入的自行加入的地點不再使用, 而照原樣保留.
        assertEquals(listOf("""{"k":"place","id":"0a1b2c3d","name":"涼亭","lat":24.05,"lon":121.0,"d":12.5}"""), path.unknown)
    }

    @Test
    fun `points before the first section form a section of their own`() {
        val path = pathOf(header, pt(0), """{"k":"sec"}""", pt(9))!!
        assertEquals(listOf(1, 1), path.sections.map { it.points.size })
    }

    @Test
    fun `a version 1 track becomes one section and ignores type`() {
        val path =
            pathOf(
                """{"v":1,"type":"plan","name":"a","createdAt":$CREATED,"app":"jiudge","appVersion":"0.1"}""",
                pt(0),
                """{"k":"pt","lat":24.0,"lon":121.0,"t":${at(1)},"src":"net"}""",
            )!!
        assertEquals(PathKind.TRACK, path.kind)
        assertEquals(SavedPath.ORIGIN_JIUDGE, path.origin)
        assertEquals(
            listOf(false, true),
            path.sections
                .single()
                .points
                .map { it.network },
        )
        assertNull(path.sections.single().endedAt)
    }

    @Test
    fun `an old plan with an imported leg is imported and disconnected legs become gaps`() {
        val imported = ""","origin":"gpx""""
        val lines =
            arrayOf(
                oldHeader,
                wpt(0, 1.0),
                wpt(1, 2.0),
                seg(3, 6.0, 7.0),
                seg(0, 1.0, 2.0, imported),
                seg(1, 2.0, 3.0, imported),
                seg(2, 5.0, 6.0, imported),
            )
        val path = pathOf(*lines)!!
        val segments = parse(*lines)!!.planSegments()
        assertEquals(SavedPath.ORIGIN_IMPORT, path.origin)
        assertEquals(listOf(true, true, true, false), segments.map { it.imported })
        assertEquals(listOf(false, false, true, false), segments.map { it.gap })
        assertEquals(listOf(1.0, 2.0, 3.0, 5.0, 6.0, 7.0), path.waypoints.map { it.latitude })
        val (plan, fixed) = WaypointMark.PLAN to WaypointMark.FIXED
        assertEquals(listOf(listOf(null, fixed, fixed), listOf(null, fixed, plan)), path.sections.map { s -> s.points.map { it.mark } })
        assertEquals(listOf(listOf(1.0, 2.0, 3.0), listOf(5.0, 6.0, 7.0)), path.parts().map { p -> p.map { it.latitude } })
    }

    @Test
    fun `an old plan without imported legs is made by jiudge and has no gap`() {
        val path = pathOf(oldHeader, seg(0, 1.0, 2.0), seg(1, 2.5, 3.0))!!
        assertEquals(SavedPath.ORIGIN_JIUDGE, path.origin)
        assertEquals(1, path.sections.size)
        assertTrue(
            path.sections
                .single()
                .points
                .filter { it.mark != null }
                .all { it.mark == WaypointMark.PLAN },
        )
    }

    @Test
    fun `version 3 waypoints are kept only when their number matches the legs`() {
        val legs = arrayOf(seg(0, 1.0, 2.0), seg(1, 5.0, 6.0, ""","gap":true"""))
        val snapped = arrayOf(wpt(1, 2.1), wpt(0, 1.1), wpt(3, 6.1), wpt(2, 5.1))
        assertEquals(listOf(1.1, 2.1, 5.1, 6.1), pathOf(header, *snapped, *legs)!!.waypoints.map { it.latitude })
        assertEquals(listOf(1.0, 2.0, 5.0, 6.0), pathOf(header, *snapped.drop(1).toTypedArray(), *legs)!!.waypoints.map { it.latitude })
    }

    @Test
    fun `losing a leg in the middle does not join its neighbours`() {
        val waypoints = (0..3).map { wpt(it, it + 1.0) }.toTypedArray()
        val path = pathOf(header, *waypoints, seg(0, 1.0, 2.0), seg(1, 2.0, 3.0).dropLast(4), seg(2, 3.0, 4.0))!!
        assertEquals(2, path.parts().size)
        assertEquals(listOf(1.0, 2.0, 3.0, 4.0), path.waypoints.map { it.latitude })
    }

    @Test
    fun `damaged lines and lines without required fields are dropped`() {
        val damaged =
            listOf(
                "",
                "[1,2]",
                pt(3).dropLast(1),
                """{"k":"pt","lat":"24","lon":121.0,"t":1}""",
                """{"k":"pt","lat":91.0,"lon":121.0,"t":1}""",
                """{"k":"seg","i":0,"pts":[[24.0,121.0]]}""",
                """{"k":"seg","i":0,"pts":[[24.0,121.0],[24.0]]}""",
                """{"k":"seg","i":0,"pts":[[24.0,121.0],[24.0,181.0]]}""",
                """{"k":"wpt","i":0,"lat":95.0,"lon":121.0}""",
                """{"k":"photo","file":"","t":1}""",
                """{"k":"photo","t":1,"desc":"x"}""",
                """{"k":"photo","file":"a.jpg","desc":"x"}""",
                """{"k":"hide","name":"n","lat":24.0,"lon":121.0}""",
                """{"k":"hide","name":"n","kind":"peak","lat":-91.0,"lon":121.0}""",
            )
        assertEquals(emptyList<TraceCodec.Record>(), parse(header, *damaged.toTypedArray())!!.records)
    }

    @Test
    fun `a point without a readable time is kept without it`() {
        for (time in listOf("", ""","t":null""", ""","t":"1"""")) {
            val path = pathOf(header, """{"k":"pt","lat":24.0,"lon":121.0$time}""")!!
            assertEquals(listOf(TrackPoint(24.0, 121.0, null)), path.sections.single().points)
        }
    }

    @Test
    fun `an incomplete last line does not lose the lines before it`() {
        val path = pathOf(header, pt(0), pt(1), pt(2).dropLast(7))!!
        assertEquals(
            listOf(at(0), at(1)),
            path.sections
                .single()
                .points
                .map { it.timeMs },
        )
    }

    @Test
    fun `unknown records are written back unchanged after the known ones`() {
        val unknown = listOf("""{"k":"mile","z":1.50,"a":[ 1 ]}""", """{"note":"no kind"}""")
        val path = pathOf(header, unknown[0], pt(0), unknown[1], pt(1))!!
        assertEquals(unknown, written(path).takeLast(2))
        assertEquals(path, pathOf(*written(path).toTypedArray())!!.copy(name = path.name))
    }

    @Test
    fun `invalid headers make the file unreadable`() {
        val invalid =
            listOf(
                """{"v":6,"name":"a","createdAt":1}""",
                """{"v":0,"name":"a","createdAt":1}""",
                """{"name":"a","createdAt":1}""",
                """{"v":3,"createdAt":1}""",
                """{"v":3,"name":"a"}""",
                """{"v":3,"name":"a","createdAt":0}""",
                pt(0),
            )
        for (line in invalid) assertNull(line, parse(line, header, pt(0)))
        assertNotNull(parse("garbage", header, pt(0)))
        assertNull(parse())
    }

    @Test
    fun `a file without legs and points is not a path`() {
        assertNull(pathOf(header, wpt(0, 1.0), """{"k":"sec"}"""))
    }

    @Test
    fun `photo records of versions 1 to 5 are read, with a description when there is one`() {
        for (version in 1..5) {
            val old = """{"v":$version,"name":"a","createdAt":$CREATED,"recId":"20251219-104000-ab12"}"""
            val path =
                pathOf(
                    old,
                    pt(0),
                    """{"k":"photo","file":"a.jpg","t":${at(5)}}""",
                    """{"k":"photo","file":"b.jpg","t":${at(6)},"desc":"三角點"}""",
                )!!
            assertEquals("v$version", listOf(photo("a.jpg", 5), photo("b.jpg", 6, "三角點")), path.photos)
            val rewritten = written(path)
            assertEquals(5, JSONObject(rewritten.first()).getInt("v"))
            assertFalse(JSONObject(rewritten.first()).has("recId"))
            assertEquals(path.photos, pathOf(*rewritten.toTypedArray())!!.photos)
        }
    }

    @Test
    fun `the last record of the same photo counts`() {
        fun record(
            second: Int,
            description: String,
        ) = """{"k":"photo","file":"a.jpg","t":${at(second)},"desc":"$description"}"""
        val path = pathOf(header, pt(0), record(5, "舊"), record(6, "另一張"), record(5, "新"))!!
        assertEquals(listOf(photo("a.jpg", 5, "新"), photo("a.jpg", 6, "另一張")), path.photos)
        val cleared = pathOf(header, pt(0), record(5, "舊"), """{"k":"photo","file":"a.jpg","t":${at(5)}}""")!!
        assertEquals(listOf(photo("a.jpg", 5)), cleared.photos)
    }

    @Test
    fun `line breaks in a description become spaces and a long one is kept`() {
        val long = "字".repeat(80)
        for ((stored, shown) in listOf(" a\\nb\\u2028c " to "a b c", "\\n \\t" to null, "" to null, long to long)) {
            val path = pathOf(header, pt(0), """{"k":"photo","file":"a.jpg","t":${at(5)},"desc":"$stored"}""")!!
            assertEquals(listOf(photo("a.jpg", 5, shown)), path.photos)
        }
    }

    @Test
    fun `a removal in a journal cancels the records before it only`() {
        val key = photo("a.jpg", 5).key
        val removed = TraceCodec.line(TraceCodec.Record.PhotoRemoved(key))
        assertEquals("unphoto", JSONObject(removed).getString("k"))
        val added = TraceCodec.line(TraceCodec.Record.Photo(key))
        assertEquals(emptyList<PathPhoto>(), pathOf(header, pt(0), added, added, removed)!!.photos)
        val again = pathOf(header, pt(0), added, removed, added)!!
        assertEquals(listOf(PathPhoto(key)), again.photos)
        assertEquals(emptyList<String>(), again.unknown)
    }

    @Test
    fun `the written header is version 5 and omits absent fields`() {
        val json = JSONObject(written(plan(), "山").first())
        assertEquals(setOf("v", "name", "createdAt", "origin"), json.keys().asSequence().toSet())
        assertEquals(5, json.getInt("v"))
        assertEquals("山", json.getString("name"))
    }

    @Test
    fun `coordinates are rounded to seven decimals and survive further rewriting`() {
        val path = plan(PlanSegment(listOf(ll(24.123456789, -0.00000004), ll(1.0, 121.99999996))))
        val once = pathOf(*written(path).toTypedArray())!!
        assertEquals(ll(24.1234568, -0.0).latitude, once.waypoints.first().latitude, 0.0)
        assertEquals(122.0, once.waypoints.last().longitude, 0.0)
        assertEquals(once, pathOf(*written(once, once.name).toTypedArray()))
    }

    @Test
    fun `optional record fields are written only when they apply`() {
        val points =
            listOf(
                TrackPoint(1.0, 1.0, null),
                TrackPoint(2.0, 1.0, 7, network = true, mark = WaypointMark.FIXED),
                TrackPoint(3.0, 1.0, null, mark = WaypointMark.PLAN),
            )
        val lines = written(plan().copy(sections = listOf(TrackSection(points)))).drop(2).map { JSONObject(it) }
        assertEquals(setOf("k", "lat", "lon"), lines[0].keys().asSequence().toSet())
        assertEquals(setOf("k", "lat", "lon", "t", "src", "wpt"), lines[1].keys().asSequence().toSet())
        assertEquals(listOf("fixed", "plan"), lines.drop(1).map { it.getString("wpt") })
        assertEquals(setOf("k", "lat", "lon", "wpt"), lines[2].keys().asSequence().toSet())
    }

    @Test
    fun `an older plan is written without legs and reads back the same`() {
        val path = pathOf(header, seg(0, 1.0, 2.0), seg(1, 3.0, 4.0, ""","origin":"import","gap":true"""))!!
        val lines = written(path)
        assertEquals(listOf("sec", "pt", "pt", "sec", "pt", "pt"), lines.drop(1).map { JSONObject(it).getString("k") })
        assertEquals(path.sections, pathOf(*lines.toTypedArray())!!.sections)
    }

    @Test
    fun `an unknown mark is treated as none`() {
        val point = """{"k":"pt","lat":24.0,"lon":121.0,"wpt":"new"}"""
        assertNull(
            pathOf(header, point)!!
                .sections
                .single()
                .points
                .single()
                .mark,
        )
    }

    @Test
    fun `photos are written in time order between the points`() {
        val photos = listOf(15, 3, -1, 11, 99).map { photo("$it.jpg", it) }
        val base = track(listOf(0, 10), listOf(20, 30), photos = photos)
        val path = base.copy(sections = base.sections.map { it.copy(endedAt = it.points.last().timeMs!! + 2_000) })
        val order =
            written(path).drop(1).map { line ->
                val json = JSONObject(line)
                json.optString("file").ifEmpty { json.getString("k") }
            }
        assertEquals("sec -1.jpg pt 3.jpg pt 11.jpg end 15.jpg sec pt pt end 99.jpg", order.joinToString(" "))
    }

    @Test
    fun `a commit record never becomes part of a path`() {
        val commit = TraceCodec.line(TraceCodec.Record.Commit("上山-1.jsonl", "0a1b2c3d"))
        val parsed = parse(header, pt(0), commit)!!
        assertEquals(TraceCodec.Record.Commit("上山-1.jsonl", "0a1b2c3d"), parsed.records.last())
        assertEquals(emptyList<String>(), parsed.toSavedPath(PathKind.TRACK, CREATED)!!.unknown)
    }

    @Test
    fun `a journal header is readable only as an unfinished file`() {
        val journal = TraceCodec.Header(name = "", startedAt = 5, source = "a.jsonl", sourcePoints = 7, sourcePhotos = 2)
        val text = StringWriter().also { TraceCodec.write(it, journal, listOf(TraceCodec.Record.Section)) }.toString()
        assertEquals(journal, TraceCodec.readUnfinished(text.reader())!!.header)
        assertNull(TraceCodec.read(text.reader()))
        assertFalse("createdAt" in text)
    }

    @Test
    fun `a converted recording of the previous version is readable`() {
        val points = arrayOf(LegacyFixture.point(at(1)), LegacyFixture.point(at(2), "net"))
        LegacyFixture.installRecording(
            dirs.jiudge,
            CREATED,
            (listOf(LegacyFixture.header(CREATED, "早")) + points).joinToString("\n", postfix = "\n"),
        )
        assertTrue(LegacyRecording.convert(dirs.jiudge, AppPaths.journal))
        val parsed = AppPaths.journal.bufferedReader().use(TraceCodec::readUnfinished)!!
        assertEquals(CREATED, parsed.header.startedAt)
        val path = parsed.toSavedPath(PathKind.TRACK, at(9))!!
        assertEquals("早", path.name)
        assertEquals(
            listOf(at(1) to false, at(2) to true),
            path.sections
                .single()
                .points
                .map { it.timeMs to it.network },
        )
    }

    @Test
    fun `reading errors are thrown`() {
        val broken =
            object : Reader() {
                override fun read(
                    buffer: CharArray,
                    offset: Int,
                    length: Int,
                ): Int = throw IOException("disk")

                override fun close() = Unit
            }
        assertThrows(IOException::class.java) { TraceCodec.read(broken) }
    }
}

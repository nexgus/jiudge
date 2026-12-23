package io.github.nexgus.jiudge.core.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mapsforge.core.model.LatLong
import java.io.File

class PlaceIndexStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val stamp = PlaceIndexStore.Stamp(mapSize = 123_456, mapMtime = 1_766_112_000_000)
    private val places =
        listOf(
            Place("玉山", "summit", 3952, LatLong(23.47, 120.957), "同富村"),
            Place("無名登山口", "trailhead", null, LatLong(23.0, 121.0), null),
        )
    private lateinit var file: File

    @Before
    fun setUp() {
        file = File(folder.root, "places/places.index")
        PlaceIndexStore.write(file, stamp, places)
    }

    @Test
    fun `writes the layout of the specification`() {
        assertEquals(
            "#jiudge-places\t3\tmapSize=123456\tmapMtime=1766112000000\tcount=2\n" +
                "玉山\tsummit\t3952\t23.47\t120.957\t同富村\n" +
                "無名登山口\ttrailhead\t\t23.0\t121.0\t\n",
            file.readText(),
        )
    }

    @Test
    fun `reads back what it wrote and leaves no temporary file`() {
        assertEquals(places, PlaceIndexStore.read(file, stamp))
        assertEquals(listOf("places.index"), file.parentFile!!.list()!!.toList())
    }

    @Test
    fun `tabs and line breaks in names keep the columns aligned`() {
        PlaceIndexStore.write(file, stamp, listOf(Place("甲\t乙\r丙", "spring", null, LatLong(23.0, 121.0), "丁\n戊")))
        val read = PlaceIndexStore.read(file, stamp)!!.single()
        assertEquals("甲 乙 丙", read.name)
        assertEquals("丁 戊", read.near)
    }

    @Test
    fun `missing file or another basemap counts as no index`() {
        assertNull(PlaceIndexStore.read(File(folder.root, "none"), stamp))
        assertNull(PlaceIndexStore.read(file, stamp.copy(mapSize = 1)))
        assertNull(PlaceIndexStore.read(file, stamp.copy(mapMtime = 1)))
    }

    @Test
    fun `damaged content counts as no index`() {
        val good = file.readText()
        val damaged =
            mapOf(
                "marker" to good.replace("#jiudge-places", "#jiudge-peaks"),
                "version" to good.replace("\t3\tmapSize", "\t2\tmapSize"),
                "fewer lines" to good.substringBefore("無名"),
                "more lines" to good + "甲\tsummit\t1\t23.0\t121.0\t\n",
                "five columns" to good.replace("121.0\t\n", "121.0\n"),
                "seven columns" to good.replace("同富村", "同富村\t甲"),
                "bad latitude" to good.replace("23.47", "abc"),
                "unknown kind" to good.replace("trailhead", "hut"),
                "empty" to "",
            )
        for ((case, text) in damaged) {
            file.writeText(text)
            assertNull(case, PlaceIndexStore.read(file, stamp))
        }
    }
}

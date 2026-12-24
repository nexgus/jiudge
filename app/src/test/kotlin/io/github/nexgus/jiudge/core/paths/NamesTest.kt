package io.github.nexgus.jiudge.core.paths

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NamesTest {
    @Test
    fun `a character outside the basic plane counts as one`() {
        assertEquals(2, PathName.length("𠮷野"))
        assertEquals("𠮷", PathName.take("𠮷野", 1))
    }

    @Test
    fun `names are the same regardless of case and surrounding spaces`() {
        assertTrue(PathName.isSame("\u3000Tour ß ", "tour SS"))
        assertFalse(PathName.isSame("上 山", "上山"))
    }

    @Test
    fun `the file name of a path replaces every run of other characters`() {
        assertEquals("a_b-c_山-5", pathBaseName("a (b-c) 山", 5))
        assertEquals("_-5", pathBaseName("/../", 5))
        assertEquals("山".repeat(40) + "-5", pathBaseName("山".repeat(50), 5))
    }

    @Test
    fun `the file name of a path never ends with half a character`() {
        assertEquals("a" + "𠮷".repeat(19) + "-5", pathBaseName("a" + "𠮷".repeat(30), 5))
    }

    @Test
    fun `exported names replace characters other systems reject`() {
        assertEquals("a-b-c-d-e-f-g-h-i-j.gpx", exportFileName("a\\b/c:d*e?f\"g<h>i|j", ".gpx"))
        assertEquals("a-b.png", exportFileName("a\nb. . ", ".png"))
        assertEquals("-.mp4", exportFileName(" ..", ".mp4"))
        assertEquals("-晨走.gpx", exportFileName(".晨走", ".gpx"))
    }

    @Test
    fun `a long exported name is cut between characters`() {
        val name = exportFileName("𠮷".repeat(50) + "👨‍👩‍👧".repeat(30), ".gpx")
        assertTrue(name.toByteArray().size <= 241)
        assertTrue(name.startsWith("𠮷".repeat(50)))
        assertFalse(name.removeSuffix(".gpx").last().isHighSurrogate())
        assertEquals("山".repeat(50) + ".gpx", exportFileName("山".repeat(50), ".gpx"))
        val numbered = numberedExportFileName("𠮷".repeat(80), ".gpx") { it.endsWith("(2).gpx") }
        assertTrue(numbered.toByteArray().size <= 241)
        assertTrue(numbered.endsWith("𠮷 (3).gpx"))
    }
}

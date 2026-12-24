package io.github.nexgus.jiudge.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong

class RecordedLineTest {
    private val line = RecordedLine()
    private val first = section(24.0 to 121.0, 24.1 to 121.0)

    @Test
    fun `only the changed section is converted again`() {
        line.update(listOf(first, section(24.2 to 121.0)))
        val before = line.parts
        line.update(listOf(first, section(24.2 to 121.0, 24.3 to 121.0)))
        assertSame(before[0], line.parts[0])
        assertNotSame(before[1], line.parts[1])
        assertEquals(listOf(LatLong(24.2, 121.0), LatLong(24.3, 121.0)), line.parts[1])
    }

    @Test
    fun `a different recording replaces the line`() {
        line.update(listOf(first))
        line.update(listOf(section(23.0 to 120.0, 24.1 to 121.0)))
        assertEquals(LatLong(23.0, 120.0), line.parts.single().first())
        line.update(emptyList())
        assertTrue(line.parts.isEmpty())
        assertEquals(0, line.cellCount)
    }

    @Test
    fun `crossing a degree adds a cell`() {
        line.update(listOf(first))
        assertEquals(1, line.cellCount)
        line.update(listOf(first + section(25.1 to 121.0)))
        assertEquals(2, line.cellCount)
    }
}

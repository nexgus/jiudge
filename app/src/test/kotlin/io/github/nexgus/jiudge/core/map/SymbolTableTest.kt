package io.github.nexgus.jiudge.core.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SymbolTableTest {
    private val table =
        SymbolTable.parse(
            """
            {
              "keyPriority": ["man_made", "natural"],
              "symbols": {
                "natural=peak": {"name": "山峰", "svg": "s_peak.svg"},
                "man_made=survey_point": {"name": "測量基準點", "svg": null},
                "building=museum": {"name": "博物館", "svg": null}
              },
              "surface": {"raw": "原始地面"},
              "adminLevel": {"4": "縣市界線"}
            }
            """,
        )

    @Test
    fun `earlier key wins and an unknown value falls to the next key`() {
        assertEquals("測量基準點", name("natural" to "peak", "man_made" to "survey_point"))
        assertEquals(SymbolInfo("山峰", "s_peak.svg"), table.lookup(mapOf("natural" to "peak", "man_made" to "other")))
    }

    @Test
    fun `boundary is named by its level and any building is a building`() {
        assertEquals("縣市界線", name("boundary" to "administrative", "admin_level" to "4"))
        assertNull(name("boundary" to "administrative"))
        assertEquals("建築物", name("building" to "yes"))
        assertNull(name("note" to "x"))
    }

    @Test
    fun `surface without a name is omitted`() {
        assertEquals("原始地面", table.surface(mapOf("surface" to "raw")))
        assertNull(table.surface(mapOf("surface" to "other")))
        assertNull(table.surface(emptyMap()))
    }

    private fun name(vararg tags: Pair<String, String>) = table.lookup(tags.toMap())?.name
}
